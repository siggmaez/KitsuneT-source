package cat.narezany.kitsunetstore.core

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLongArray
import java.util.concurrent.atomic.AtomicReference

/**
 * A big file fetched in several pieces at once.
 *
 * The road from the servers into Russia gives each connection only so much,
 * and how much changes from minute to minute: one connection was getting
 * between 0.2 and 6 MB/s. Six at once, each with its own piece of the file,
 * get six shares. Each piece goes on from where it stopped after a dropped
 * connection, and after a restart of the app too: how far each one got is
 * kept beside the file. A server that will not give pieces gets one
 * connection from the start to the end, as before.
 */
object Fetch {

    class Cancelled : IOException("cancelled")

    /** How many pieces at once; the server allows sixteen connections a person. */
    private const val STREAMS = 6

    /** Below this a file is not worth cutting up. */
    private const val SMALLEST_SPLIT = 8L shl 20

    private const val TRIES = 8

    private fun open(address: String, agent: String, range: String?): HttpURLConnection {
        val link = URL(address).openConnection() as HttpURLConnection
        link.connectTimeout = 15_000
        link.readTimeout = 30_000
        link.instanceFollowRedirects = true
        link.setRequestProperty("User-Agent", agent)
        if (range != null) link.setRequestProperty("Range", "bytes=$range")
        return link
    }

    /**
     * Fetch [address] into [into]. The part that has arrived is kept beside
     * the file under another name until all of it is there, so a file with
     * the right name is a whole one.
     */
    fun file(
        address: String, into: File, expected: Long, agent: String,
        cancelled: () -> Boolean, seen: (done: Long, of: Long) -> Unit,
    ) {
        into.parentFile?.mkdirs()
        val part = File(into.path + ".part")
        val map = File(into.path + ".part.map")

        // one small question first: how long the file is, whether it comes in
        // pieces, and where the redirects end, so each piece goes there directly
        var where = address
        var total = expected
        var pieces = false
        var asked: HttpURLConnection? = null
        try {
            asked = open(address, agent, "0-0")
            val code = asked.responseCode
            where = asked.url.toString()
            val whole = asked.getHeaderField("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
            if (code == 206 && whole != null && whole > 0) {
                pieces = true
                if (total <= 0) total = whole
                else if (total != whole) throw IOException("the server has $whole bytes, not $total")
            }
        } catch (failed: IOException) {
            if (failed.message?.startsWith("the server has") == true) throw failed
            // asking failed: the one-connection way asks again and tries harder
        } finally {
            asked?.disconnect()
        }

        if (!pieces || total < SMALLEST_SPLIT) {
            // what pieces left is a file of full length with holes in it
            if (map.delete()) part.delete()
            single(where, part, total, agent, cancelled, seen)
        } else {
            several(where, part, map, total, agent, cancelled, seen)
            map.delete()
        }
        if (!part.renameTo(into)) throw IOException("could not keep the file")
    }

    /** The pieces, each from [starts] to the next start, and how far each got. */
    private fun plan(map: File, part: File, total: Long): Pair<LongArray, AtomicLongArray> {
        try {
            val lines = map.readLines().filter { it.isNotBlank() }
            if (part.length() == total && lines.size >= 2 && lines[0].toLong() == total) {
                val starts = LongArray(lines.size - 1)
                val done = AtomicLongArray(lines.size - 1)
                for (i in 1 until lines.size) {
                    val (start, got) = lines[i].split(' ').map { it.toLong() }
                    starts[i - 1] = start
                    done.set(i - 1, got)
                }
                return starts to done
            }
        } catch (ignored: Exception) {
        }
        // a fresh start: what an older version left is one piece from the
        // beginning, which these cannot take up, so it goes
        part.delete()
        RandomAccessFile(part, "rw").use { it.setLength(total) }
        val size = (total + STREAMS - 1) / STREAMS
        val starts = LongArray(STREAMS) { minOf(it * size, total) }
        return starts to AtomicLongArray(STREAMS)
    }

    private fun keep(map: File, total: Long, starts: LongArray, done: AtomicLongArray) {
        val text = StringBuilder().append(total).append('\n')
        for (i in starts.indices) text.append(starts[i]).append(' ').append(done.get(i)).append('\n')
        val fresh = File(map.path + ".new")
        fresh.writeText(text.toString())
        fresh.renameTo(map)
    }

    private fun several(
        address: String, part: File, map: File, total: Long, agent: String,
        cancelled: () -> Boolean, seen: (done: Long, of: Long) -> Unit,
    ) {
        val (starts, done) = plan(map, part, total)
        val ends = LongArray(starts.size) { if (it + 1 < starts.size) starts[it + 1] else total }
        val links = arrayOfNulls<HttpURLConnection>(starts.size)
        val stop = AtomicBoolean(false)
        val trouble = AtomicReference<Throwable?>(null)

        val workers = starts.indices.map { i ->
            Thread({
                var tries = 0
                while (!stop.get() && starts[i] + done.get(i) < ends[i]) {
                    var link: HttpURLConnection? = null
                    try {
                        val from = starts[i] + done.get(i)
                        link = open(address, agent, "$from-${ends[i] - 1}")
                        links[i] = link
                        if (link.responseCode != 206) throw IOException("HTTP ${link.responseCode} for a piece")
                        RandomAccessFile(part, "rw").use { out ->
                            out.seek(from)
                            val block = ByteArray(1 shl 16)
                            link.inputStream.use { input ->
                                while (!stop.get()) {
                                    val left = ends[i] - starts[i] - done.get(i)
                                    if (left <= 0) break
                                    val got = input.read(block, 0, minOf(block.size.toLong(), left).toInt())
                                    if (got < 0) break
                                    out.write(block, 0, got)
                                    done.addAndGet(i, got.toLong())
                                    tries = 0
                                }
                            }
                        }
                    } catch (failed: Exception) {
                        if (stop.get()) break
                        // a piece over a phone's network is cut more often than
                        // not; it is taken up again, and only a stubborn one stops all
                        if (++tries > TRIES) {
                            trouble.compareAndSet(null, failed)
                            stop.set(true)
                            break
                        }
                        try { Thread.sleep(1500L * tries) } catch (ignored: InterruptedException) {}
                    } finally {
                        links[i] = null
                        link?.disconnect()
                    }
                }
            }, "fetch-$i").apply { start() }
        }

        var kept = System.currentTimeMillis()
        try {
            while (workers.any { it.isAlive }) {
                if (cancelled()) {
                    stop.set(true)
                    links.forEach { it?.disconnect() }
                }
                workers.firstOrNull { it.isAlive }?.join(300)
                var sum = 0L
                for (i in starts.indices) sum += done.get(i)
                seen(sum, total)
                if (System.currentTimeMillis() - kept > 2000) {
                    keep(map, total, starts, done)
                    kept = System.currentTimeMillis()
                }
            }
        } finally {
            keep(map, total, starts, done)
        }
        if (cancelled()) throw Cancelled()
        trouble.get()?.let { throw if (it is IOException) it else IOException(it) }
        for (i in starts.indices) {
            if (starts[i] + done.get(i) != ends[i]) throw IOException("a piece did not arrive whole")
        }
    }

    /** The one-connection way, for a server that does not give pieces, and for small files. */
    private fun single(
        address: String, part: File, expected: Long, agent: String,
        cancelled: () -> Boolean, seen: (done: Long, of: Long) -> Unit,
    ) {
        var have = if (part.exists()) part.length() else 0L
        if (expected > 0 && have > expected) {
            part.delete()
            have = 0
        }
        var tries = 0
        // how long the whole file is: told beforehand, or by the server
        var target = expected
        while (true) {
            if (target > 0 && have == target) break
            var link: HttpURLConnection? = null
            try {
                link = open(address, agent, if (have > 0) "$have-" else null)
                val code = link.responseCode
                if (code == 416 && have > 0) {
                    // asked for what is past the end: it was all here already
                    break
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                if (code == 200 && have > 0) {
                    // a server that does not go on from the middle starts over
                    part.delete()
                    have = 0
                }
                val length = link.contentLengthLong
                if (target <= 0 && length > 0) target = have + length
                val whole = target
                RandomAccessFile(part, "rw").use { out ->
                    out.seek(have)
                    val block = ByteArray(1 shl 16)
                    var told = have
                    link.inputStream.use { input ->
                        while (true) {
                            if (cancelled()) throw Cancelled()
                            val got = input.read(block)
                            if (got < 0) break
                            out.write(block, 0, got)
                            have += got
                            if (have - told >= 256 * 1024) {
                                told = have
                                seen(have, whole)
                            }
                        }
                    }
                }
                seen(have, whole)
                // an answer that ends early is a connection that dropped
                if (target <= 0 || have >= target) break
                throw IOException("cut short")
            } catch (stopped: Cancelled) {
                throw stopped
            } catch (failed: IOException) {
                if (++tries > 6) throw failed
                Thread.sleep(1500L * tries)
            } finally {
                link?.disconnect()
            }
        }
        if (target > 0 && have != target) throw IOException("the file is ${have} bytes, not $target")
    }
}
