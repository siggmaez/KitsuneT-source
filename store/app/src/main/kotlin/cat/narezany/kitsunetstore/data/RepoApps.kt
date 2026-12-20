package cat.narezany.kitsunetstore.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Apps that are a repository. The server keeps only the link, the tag format, the words and the
 * picture; the versions are read from the repository's own releases, so a new version needs
 * nothing from anybody but its author.
 *
 * A release may carry an apk, a patch (.kpatch or .mpatch), or both. A patch says what it was
 * made from on its first lines, so the store learns the original it needs without downloading it.
 */
object RepoApps {
    private const val SERVER = "https://kitsunet-badges.sonic-nurali.workers.dev"
    private const val MOST_RELEASES = 15

    /** The mods the server lists, with the releases found in their repositories; the last good answer if it cannot be had. */
    fun load(context: Context): List<Mod> {
        val cache = context.applicationContext.getSharedPreferences("repo_apps", Context.MODE_PRIVATE)
        val listed = try {
            JSONObject(Net.text("$SERVER/store/catalog") ?: return fromCache(cache)).getJSONArray("apps")
        } catch (failed: Exception) {
            return fromCache(cache)
        }
        val pool = Executors.newFixedThreadPool(6)
        try {
            val jobs = (0 until listed.length()).map { listed.getJSONObject(it) }.map { app ->
                pool.submit(Callable { resolve(app, cache) })
            }
            val out = ArrayList<Mod>()
            for (job in jobs) try { job.get(25, TimeUnit.SECONDS)?.let { out.add(it) } } catch (slow: Exception) { }
            if (out.isNotEmpty()) cache.edit().putString("catalog", listed.toString()).apply()
            return out
        } finally {
            pool.shutdownNow()
        }
    }

    private fun fromCache(cache: android.content.SharedPreferences): List<Mod> {
        val text = cache.getString("catalog", null) ?: return emptyList()
        return try {
            val listed = JSONArray(text)
            (0 until listed.length()).mapNotNull { resolve(listed.getJSONObject(it), cache, offline = true) }
        } catch (broken: Exception) {
            emptyList()
        }
    }

    private fun resolve(app: JSONObject, cache: android.content.SharedPreferences, offline: Boolean = false): Mod? {
        val id = app.getInt("id")
        val key = "releases_$id"
        val found = try {
            if (offline) throw java.io.IOException("offline")
            releases(app).also { if (it.isNotEmpty()) cache.edit().putString(key, toJson(it).toString()).apply() }
        } catch (failed: Exception) {
            emptyList()
        }
        val kept = found.ifEmpty {
            try { fromJson(JSONArray(cache.getString(key, "[]"))) } catch (broken: Exception) { emptyList() }
        }
        if (kept.isEmpty()) return null
        val about = app.optString("about")
        return Mod(
            id = "app-$id", name = app.getString("name"), icon = "$SERVER/store/icon/$id",
            about = mapOf("" to about, "ru" to about), packageName = app.optString("pkg"),
            releases = kept, ownPackage = false, detect = "version", repo = app.getString("repo"),
        )
    }

    // ------------------------------------------------------------ reading the repository

    /** "vX.X.X" as a pattern: the X's stand for the version, everything else is the tag's own letters. */
    fun tagRegex(format: String): Regex {
        val out = StringBuilder("^")
        var i = 0
        while (i < format.length) {
            if (format[i] == 'X') {
                var j = i + 1
                while (j + 1 < format.length && format[j] == '.' && format[j + 1] == 'X') j += 2
                out.append("(\\d+(?:\\.\\d+)*)")
                i = j
            } else {
                out.append(Regex.escape(format[i].toString()))
                i++
            }
        }
        return Regex(out.append("$").toString())
    }

    private fun releases(app: JSONObject): List<Release> {
        val repo = URL(app.getString("repo"))
        val path = repo.path.trim('/')
        val api = if (repo.host == "github.com") "https://api.github.com/repos/$path/releases?per_page=$MOST_RELEASES"
        else "${repo.protocol}://${repo.host}/api/v1/repos/$path/releases?limit=$MOST_RELEASES"
        // GitHub lets one address ask 60 times an hour, and phones share addresses: then the server's copy is read
        val list = try {
            JSONArray(get(api))
        } catch (refused: Exception) {
            JSONObject(get("$SERVER/store/releases?id=${app.getInt("id")}")).getJSONArray("releases")
        }
        val tag = tagRegex(app.optString("tag").ifEmpty { "vX.X.X" })
        val out = ArrayList<Release>()
        for (i in 0 until list.length()) {
            val r = list.optJSONObject(i) ?: continue
            if (r.optBoolean("draft")) continue
            val version = tag.find(r.optString("tag_name"))?.groupValues?.get(1) ?: continue
            val beta = r.optBoolean("prerelease")
            val notes = r.optString("body").trim()
            val said = mapOf("" to notes, "ru" to notes)
            val assets = r.optJSONArray("assets") ?: JSONArray()
            val files = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            val apk = pickApk(files)
            if (apk != null) out.add(Release(version, beta, "", "", 0L, emptyList(), "", "", 0L, apk.optLong("size"), said,
                apkUrl = apk.getString("browser_download_url"), apkSha256 = hashOf(apk)))
            // every patch of the release is an offer: the store takes the one made for what the person has
            for (patch in files.filter { val n = it.optString("name").lowercase(); isPatchFile(n) }) {
                patchRelease(version, beta, said, patch, files)?.let { out.add(it) }
            }
        }
        return out
    }

    /**
     * A patch of the phone's kind: any name ending in "patch" (.kpatch, .mpatch, .tgapatch ...), except those
     * ending in "pcpatch", which are made for the PC store. What is inside decides whether it is a patch at all
     * (its first entry must be patch.json), so a plain git ".patch" is left out when it is read.
     */
    fun isPatchFile(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith("patch") && !n.endsWith("pcpatch") && n.contains('.')
    }

    private fun hashOf(asset: JSONObject) = asset.optString("digest").removePrefix("sha256:").takeIf { it.length == 64 } ?: ""

    /** One apk of several: the one for this phone's processor, then a universal one, then the first. */
    private fun pickApk(files: List<JSONObject>): JSONObject? {
        val apks = files.filter { it.optString("name").lowercase().endsWith(".apk") }
        if (apks.size <= 1) return apks.firstOrNull()
        for (abi in android.os.Build.SUPPORTED_ABIS) apks.firstOrNull { it.optString("name").contains(abi, true) }?.let { return it }
        return apks.firstOrNull { it.optString("name").contains("universal", true) } ?: apks.first()
    }

    /** A patch release: the original it needs is read from the patch's own first entry (patch.json), a few hundred bytes in. */
    private fun patchRelease(version: String, beta: Boolean, notes: Map<String, String>, patch: JSONObject, files: List<JSONObject>): Release? {
        val about = try { aboutPatch(patch.getString("browser_download_url")) } catch (failed: Exception) { null } ?: return null
        if (about.optInt("format") != 1) return null
        val base = about.getJSONObject("base")
        return Release(version, beta, originalName(files, base.getString("sha256")), base.getString("sha256"), base.getLong("size"), emptyList(),
            patch.getString("browser_download_url"), hashOf(patch), patch.optLong("size"),
            about.getJSONObject("result").getLong("size"), notes)
    }

    /**
     * What the original is called, as a release says it beside the patch ({"base_name", "base_sha256"} in a
     * .json asset). The app's own name would ask the person for the very app they are trying to get.
     */
    private fun originalName(files: List<JSONObject>, sha: String): String {
        for (file in files.filter { it.optString("name").endsWith(".json", true) && it.optLong("size") < 65536 }) {
            val said = try { JSONObject(get(file.getString("browser_download_url"))) } catch (failed: Exception) { continue }
            if (said.optString("base_sha256") == sha && said.optString("base_name").isNotEmpty()) return said.getString("base_name")
        }
        return "оригинальное приложение"
    }

    /** patch.json is the first entry of the zip and stored as it is: read it from the first bytes. */
    private fun aboutPatch(url: String): JSONObject? {
        val link = URL(url).openConnection() as HttpURLConnection
        try {
            link.connectTimeout = 15_000
            link.readTimeout = 30_000
            link.setRequestProperty("User-Agent", "KitsuStore")
            link.setRequestProperty("Range", "bytes=0-8191")
            if (link.responseCode !in 200..299) return null
            val head = ByteArray(8192)
            var got = 0
            link.inputStream.use { while (got < head.size) { val n = it.read(head, got, head.size - got); if (n < 0) break; got += n } }
            fun u16(at: Int) = (head[at].toInt() and 0xFF) or ((head[at + 1].toInt() and 0xFF) shl 8)
            fun u32(at: Int) = u16(at).toLong() or (u16(at + 2).toLong() shl 16)
            if (got < 30 || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte() || u16(8) != 0) return null
            val size = u32(18).toInt()
            val data = 30 + u16(26) + u16(28)
            if (size <= 0 || data + size > got) return null
            if (String(head, 30, u16(26)) != "patch.json") return null
            return JSONObject(String(head, data, size, Charsets.UTF_8))
        } finally {
            link.disconnect()
        }
    }

    private fun get(url: String): String {
        val link = URL(url).openConnection() as HttpURLConnection
        try {
            link.connectTimeout = 15_000
            link.readTimeout = 30_000
            link.setRequestProperty("User-Agent", "KitsuStore")
            if (url.startsWith("https://api.github.com/")) link.setRequestProperty("Accept", "application/vnd.github+json")
            if (link.responseCode !in 200..299) throw java.io.IOException("repository answered ${link.responseCode}")
            return link.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            link.disconnect()
        }
    }

    // ------------------------------------------------------------ the last good answer

    private fun toJson(list: List<Release>) = JSONArray().also { out ->
        for (r in list) out.put(JSONObject().put("version", r.version).put("beta", r.beta).put("baseName", r.baseName)
            .put("baseSha", r.baseSha256).put("baseSize", r.baseSize).put("patchUrl", r.patchUrl).put("patchSha", r.patchSha256)
            .put("patchSize", r.patchSize).put("resultSize", r.resultSize).put("notes", r.notes[""] ?: "")
            .put("apkUrl", r.apkUrl).put("apkSha", r.apkSha256))
    }

    private fun fromJson(list: JSONArray) = (0 until list.length()).map { list.getJSONObject(it) }.map { o ->
        val notes = o.optString("notes")
        Release(o.getString("version"), o.optBoolean("beta"), o.optString("baseName"), o.optString("baseSha"),
            o.optLong("baseSize"), emptyList(), o.optString("patchUrl"), o.optString("patchSha"), o.optLong("patchSize"),
            o.optLong("resultSize"), mapOf("" to notes, "ru" to notes), o.optString("apkUrl"), o.optString("apkSha"))
    }
}
