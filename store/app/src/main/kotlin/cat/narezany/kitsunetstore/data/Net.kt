package cat.narezany.kitsunetstore.data

import cat.narezany.kitsunetstore.core.Fetch

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The little of the network the app needs: a page of text, and a file with its progress. */
object Net {

    private const val AGENT = "MargyPatcher"

    class Cancelled : IOException("cancelled")

    private fun open(address: String, from: Long = 0L): HttpURLConnection {
        val link = URL(address).openConnection() as HttpURLConnection
        link.connectTimeout = 15_000
        link.readTimeout = 30_000
        link.instanceFollowRedirects = true
        link.setRequestProperty("User-Agent", AGENT)
        if (from > 0) link.setRequestProperty("Range", "bytes=$from-")
        return link
    }

    /** The body of a page, or null when there was no answering it. */
    fun text(address: String, post: String? = null, bearer: String? = null): String? {
        var link: HttpURLConnection? = null
        return try {
            link = open(address)
            if (bearer != null) link.setRequestProperty("Authorization", "Bearer $bearer")
            if (post != null) {
                link.requestMethod = "POST"
                link.doOutput = true
                link.setRequestProperty("Content-Type", "application/json")
                link.outputStream.use { it.write(post.toByteArray()) }
            }
            if (link.responseCode !in 200..299) null
            else link.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (failed: Exception) {
            null
        } finally {
            link?.disconnect()
        }
    }

    /**
     * Fetch [address] into [into], in several pieces at once where the server
     * allows it, going on from where an earlier try stopped (Fetch).
     */
    fun file(
        address: String, into: File, expected: Long,
        cancelled: () -> Boolean, seen: (done: Long, of: Long) -> Unit,
    ) {
        try {
            Fetch.file(address, into, expected, AGENT, cancelled, seen)
        } catch (stopped: Fetch.Cancelled) {
            throw Cancelled()
        }
    }
}
