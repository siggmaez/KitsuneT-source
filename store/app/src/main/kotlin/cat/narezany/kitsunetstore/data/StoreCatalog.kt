package cat.narezany.kitsunetstore.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * KitsuStore's catalogue. There is no server: the list of mods is a plain
 * file in the public GitHub repository, read from GitHub's raw host, the same
 * file the patcher reads. Accounts, reviews, comments, people and messages
 * are not part of this store, so those calls answer with nothing.
 */
object Store {

    class Failure(message: String, val code: Int) : IOException(message)

    /** The catalogue file. Changing it in the repository changes the store for everybody. */
    const val CATALOG = "https://raw.githubusercontent.com/siggmaez/KitsuneT/main/patcher/catalog.json"

    /**
     * Where KitsuneT's own releases are read from, through the GitHub API. A
     * release offers whatever of these it carries:
     *   KitsuneT.apk    -- the whole mod, installed as it is
     *   KitsuneT.mpatch -- the patch, applied to the original kept on the phone
     *   KitsuneT.json   -- for the patch: {"base_name", "base_sha256", "base_size", "result_size"}
     * Hashes come from the asset's own "digest" that GitHub computes, or from
     * KitsuneT.json ("apk_sha256", "patch_sha256"). The repository must be
     * public: GitHub does not hand a private release's files to anybody.
     */
    const val RELEASES_REPO = "siggmaez/KitsuneT-releases"
    private const val MOD_ID = "kitsunet"

    /** KitsuStore has no accounts, so nobody is ever signed in. */
    val me = MutableStateFlow<Me?>(null)

    @Volatile
    private var mods: List<Mod>? = null

    suspend fun <T> io(work: () -> T): T = withContext(Dispatchers.IO) { work() }

    fun refreshMe(context: Context) {}

    /** The catalogue is read again next time it is asked for: an app was added or taken away. */
    fun invalidate() { mods = null }

    /** Nothing here talks to a server any more. */
    fun request(context: Context, method: String, path: String, body: JSONObject? = null): JSONObject =
        throw Failure("KitsuStore работает без сервера", 0)

    private fun words(o: JSONObject?): Map<String, String> {
        val out = HashMap<String, String>()
        if (o != null) for (key in o.keys()) out[key] = o.optString(key)
        return out
    }

    private fun release(o: JSONObject): Release {
        val base = o.getJSONObject("base")
        val patch = o.getJSONObject("patch")
        val sources = ArrayList<Source>()
        val list = base.optJSONArray("sources") ?: JSONArray()
        for (i in 0 until list.length()) {
            val s = list.getJSONObject(i)
            sources.add(Source(s.getString("name"), s.getString("url"), s.optBoolean("direct", false)))
        }
        return Release(
            o.getString("version"), o.optBoolean("beta", false),
            base.getString("name"), base.getString("sha256"), base.getLong("size"), sources,
            patch.getString("url"), patch.getString("sha256"), patch.getLong("size"),
            o.getJSONObject("result").getLong("size"),
            words(o.optJSONObject("notes")),
            tiktok = tiktokOf(base.getString("name")),
        )
    }

    private fun parse(text: String): List<Mod> {
        val root = JSONObject(text)
        val list = root.getJSONArray("mods")
        val out = ArrayList<Mod>()
        for (i in 0 until list.length()) {
            val m = list.getJSONObject(i)
            val given = m.getJSONArray("releases")
            val releases = ArrayList<Release>()
            for (j in 0 until given.length()) releases.add(release(given.getJSONObject(j)))
            out.add(Mod(m.getString("id"), m.getString("name"), m.optString("icon"),
                words(m.optJSONObject("about")), m.getString("package"), releases,
                m.optBoolean("own_package", false)))
        }
        return out
    }

    /** The catalogue, read once and kept for the rest of this run of the app. */
    private fun catalog(context: Context): List<Mod> {
        mods?.let { return it }
        // the catalogue file is optional: its repository may be private (GitHub answers 404 to
        // everybody else), and KitsuneT itself comes from the public releases repository anyway
        val listed = try {
            parse(get(CATALOG))
        } catch (failed: Exception) {
            emptyList()
        }
        // apps the admins (and, once approved, anybody) added: their versions come from their repositories
        val parsed = withReleases(listed) + try { RepoApps.load(context) } catch (failed: Exception) { emptyList() }
        if (parsed.isEmpty()) throw Failure("ни каталог, ни релизы KitsuneT сейчас не читаются", 0)
        mods = parsed
        return parsed
    }

    private fun get(url: String): String {
        val link = URL(url).openConnection() as HttpURLConnection
        link.connectTimeout = 15_000
        link.readTimeout = 30_000
        link.setRequestProperty("User-Agent", "KitsuStore")
        if (url.startsWith("https://api.github.com/")) link.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (link.responseCode !in 200..299) throw Failure("GitHub ответил ${link.responseCode}", link.responseCode)
            return link.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (offline: IOException) {
            if (offline is Failure) throw offline
            throw Failure("нет связи с GitHub", 0)
        } finally {
            link.disconnect()
        }
    }

    /** The mod's releases as the GitHub API lists them, newest first; nothing if they cannot be read. */
    private fun releases(): List<Release> {
        val list = try {
            JSONArray(get("https://api.github.com/repos/$RELEASES_REPO/releases?per_page=10"))
        } catch (failed: Exception) {
            return latestDirect()
        }
        val out = ArrayList<Release>()
        for (i in 0 until list.length()) {
            val r = list.optJSONObject(i) ?: continue
            if (r.optBoolean("draft")) continue
            val version = r.optString("tag_name").removePrefix("v").removePrefix("kitsunet-")
            if (version.isEmpty() || !version[0].isDigit()) continue
            val body = r.optString("body")
            val notes = mapOf("ru" to body, "" to body)
            val beta = r.optBoolean("prerelease")
            var apk: JSONObject? = null
            var patch: JSONObject? = null
            var meta: JSONObject? = null
            val assets = r.optJSONArray("assets") ?: JSONArray()
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                when (a.optString("name").lowercase()) {
                    "kitsunet.apk" -> apk = a
                    "kitsunet.mpatch" -> patch = a
                    "kitsunet.json" -> meta = a
                }
            }
            val info = meta?.let { runCatching { JSONObject(get(it.getString("browser_download_url"))) }.getOrNull() }
            val tiktok = tiktokOf(info?.optString("base_name").orEmpty())
            fun hash(asset: JSONObject, key: String): String =
                asset.optString("digest").removePrefix("sha256:").ifEmpty { info?.optString(key).orEmpty() }
            val whole = apk
            if (whole != null) {
                val sha = hash(whole, "apk_sha256")
                if (sha.isNotEmpty()) out.add(Release(version, beta, "", "", 0L, emptyList(), "", "", 0L,
                    whole.optLong("size"), notes, whole.getString("browser_download_url"), sha, tiktok))
            }
            // updates from earlier releases of the mod: applied to the installed KitsuneT itself,
            // so neither TikTok's original nor the whole apk is needed
            val updates = info?.optJSONArray("updates") ?: JSONArray()
            for (k in 0 until updates.length()) {
                val u = updates.optJSONObject(k) ?: continue
                var asset: JSONObject? = null
                for (j in 0 until assets.length()) {
                    val a = assets.optJSONObject(j) ?: continue
                    if (a.optString("name").equals(u.optString("asset"), ignoreCase = true)) asset = a
                }
                val a = asset ?: continue
                val sha = a.optString("digest").removePrefix("sha256:").ifEmpty { u.optString("patch_sha256") }
                if (sha.isEmpty() || u.optString("from_sha256").isEmpty()) continue
                out.add(Release(version, beta, "KitsuneT " + u.optString("from_version"),
                    u.getString("from_sha256"), u.optLong("from_size"), emptyList(),
                    a.getString("browser_download_url"), sha, a.optLong("size"),
                    info?.optLong("result_size", whole?.optLong("size") ?: 0L) ?: 0L, notes, tiktok = tiktok))
            }
            val p = patch
            if (p != null && info != null && info.optString("base_sha256").isNotEmpty()) {
                val sha = hash(p, "patch_sha256")
                if (sha.isNotEmpty()) out.add(Release(version, beta, info.optString("base_name", "TikTok"),
                    info.getString("base_sha256"), info.optLong("base_size"), emptyList(),
                    p.getString("browser_download_url"), sha, p.optLong("size"),
                    info.optLong("result_size", whole?.optLong("size") ?: 0L), notes, tiktok = tiktok))
            }
        }
        return out
    }

    /**
     * The newest release read without the GitHub API (whose 60 requests an hour per address run
     * out): its KitsuneT.json from the release's download links, which have no such limit.
     */
    private fun latestDirect(): List<Release> {
        val root = "https://github.com/$RELEASES_REPO/releases/latest/download/"
        val info = try { JSONObject(get(root + "KitsuneT.json")) } catch (failed: Exception) { return emptyList() }
        val version = info.optString("version")
        if (version.isEmpty()) return emptyList()
        val notes = mapOf("ru" to info.optString("notes"), "" to info.optString("notes"))
        val out = ArrayList<Release>()
        val result = info.optLong("result_size")
        val apkSha = info.optString("apk_sha256")
        val tiktok = tiktokOf(info.optString("base_name"))
        if (apkSha.isNotEmpty()) out.add(Release(version, false, "", "", 0L, emptyList(), "", "", 0L,
            result, notes, root + "KitsuneT.apk", apkSha, tiktok))
        val updates = info.optJSONArray("updates") ?: JSONArray()
        for (k in 0 until updates.length()) {
            val u = updates.optJSONObject(k) ?: continue
            if (u.optString("from_sha256").isEmpty() || u.optString("patch_sha256").isEmpty()) continue
            out.add(Release(version, false, "KitsuneT " + u.optString("from_version"),
                u.getString("from_sha256"), u.optLong("from_size"), emptyList(),
                root + u.optString("asset", "KitsuneT-update.mpatch"), u.getString("patch_sha256"),
                u.optLong("size"), result, notes, tiktok = tiktok))
        }
        if (info.optString("base_sha256").isNotEmpty() && info.optString("patch_sha256").isNotEmpty())
            out.add(Release(version, false, info.optString("base_name", "TikTok"),
                info.getString("base_sha256"), info.optLong("base_size"), emptyList(),
                root + "KitsuneT.mpatch", info.getString("patch_sha256"), info.optLong("patch_size"),
                result, notes, tiktok = tiktok))
        return out
    }

    /** KitsuneT's entry with its GitHub releases in place of the catalogue's. */
    private fun withReleases(catalog: List<Mod>): List<Mod> {
        val found = releases()
        if (found.isEmpty()) return catalog
        val out = ArrayList<Mod>()
        var placed = false
        for (m in catalog) {
            if (m.id == MOD_ID) {
                out.add(m.copy(releases = found))
                placed = true
            } else out.add(m)
        }
        if (!placed) out.add(0, Mod(MOD_ID, "KitsuneT", "kitsunet",
            mapOf("ru" to "Мод TikTok", "en" to "A TikTok mod"), "com.zhiliaoapp.musically", found))
        return out
    }

    /** An update patch: made from an earlier KitsuneT, not from TikTok's original. */
    fun isUpdate(r: Release): Boolean = !r.whole && r.baseName.startsWith("KitsuneT")

    /** Every offer of one version of a mod, from the catalogue as read (the screen's copy may hold only one). */
    fun offers(mod: Mod, version: String): List<Release> =
        ((mods?.firstOrNull { it.id == mod.id }?.releases ?: emptyList()) + mod.releases).filter { it.version == version }

    private fun card(id: Int, m: Mod): AppCard {
        val summary = m.about["ru"] ?: m.about["en"] ?: m.about.values.firstOrNull() ?: ""
        val newest = m.releases.filter { !it.beta }.maxWithOrNull { a, b -> Versions.compare(a.version, b.version) }
        return AppCard(
            id = id, slug = m.id, name = m.name, summary = summary, icon = m.icon, cover = "",
            packageName = m.packageName, official = false,
            author = Person("siggmaez", "siggmaez", "", emptyList()),
            rating = 0.0, ratings = 0,
            version = newest?.version ?: "", status = "approved",
            summaryTr = m.about,
        )
    }

    /** The mods, filtered by [query] on name and summary. [scope] is kept for the screens that pass it. */
    fun apps(context: Context, all: Boolean, query: String): List<AppCard> = apps(context, "all", query)

    fun apps(context: Context, scope: String, query: String): List<AppCard> {
        val q = query.trim().lowercase()
        return catalog(context).mapIndexed { i, m -> card(i + 1, m) }.filter { c ->
            q.isEmpty() || c.name.lowercase().contains(q) || c.summary.lowercase().contains(q)
        }
    }

    fun app(context: Context, id: Int): AppFull {
        val m = catalog(context).getOrNull(id - 1) ?: throw Failure("нет такого приложения", 404)
        val c = card(id, m)
        // of two offers of the same version, the patch goes first when the original it needs is
        // already kept on the phone, or when the mod is installed already (an update: the original
        // is asked for once and kept, and every later update is only the small patch); otherwise
        // the whole apk, which needs nothing
        val here = cat.narezany.kitsunetstore.work.Engine.installedApk(context, m)
        val installed = here != null
        val ownSize = here?.length() ?: -1L
        val ordered = m.releases.sortedWith(compareBy<Release> { r ->
            when {
                // an update made for exactly the mod that is installed: the smallest, and nothing to ask
                !r.whole && r.baseSize == ownSize -> -1
                // an update made for another version than the one installed: of no use here
                isUpdate(r) -> 9
                !r.whole && cat.narezany.kitsunetstore.work.Engine.original(context, r).exists() -> 0
                // only KitsuneT's installed mod says the person already went the patch's way
                !r.whole && installed && m.repo.isEmpty() -> 0
                r.whole -> 1
                else -> 2
            }
        })
        val releases = ordered.mapIndexed { i, r ->
            StoreRelease(i + 1, r.version, r.notes["ru"] ?: r.notes["en"] ?: "", r.beta, "approved", "", r, r.notes)
        }
        val description = c.summary
        return AppFull(
            card = c, description = description, git = m.repo.ifEmpty { "https://github.com/siggmaez/KitsuneT" },
            license = if (m.repo.isEmpty()) "GPL-3.0-or-later" else "", detect = if (m.repo.isEmpty()) "meta" else "version", note = "", canEdit = false,
            releases = releases, myRating = 0, descriptionTr = m.about, buttons = emptyList(), myReview = null,
        )
    }

    fun comments(context: Context, id: Int, top: Boolean = false): List<Comment> = emptyList()

    fun people(context: Context, query: String): List<Person> = emptyList()

    fun unread(context: Context): Pair<Int, Int> = 0 to 0

    /** The store does not update itself yet: it has no version of its own in the catalogue. */
    fun self(context: Context): PatcherRelease? = null

    fun badges(context: Context): List<Badge> = emptyList()
}
