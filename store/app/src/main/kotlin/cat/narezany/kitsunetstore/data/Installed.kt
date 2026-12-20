package cat.narezany.kitsunetstore.data

import android.content.Context
import android.content.pm.PackageManager
import cat.narezany.kitsunetstore.core.Patch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** What is on the phone under the name a mod installs as. */
sealed class Installed {
    /** Nothing. */
    data object Nothing : Installed()

    /**
     * The mod; which version, when that is known. Releases from before the
     * patcher do not say, and [sure] is false while it is still being found out.
     */
    data class Ours(val version: String?, val sure: Boolean = true, val tiktok: String? = null) : Installed()

    /**
     * The app as its own maker signed it. Android will not put the mod over
     * it: it has to be removed first, and its accounts signed in to again.
     */
    data object Theirs : Installed()

    companion object {
        /**
         * The mod's own version, as KitsuneT's build writes it into the manifest. The
         * app's versionName is TikTok's (47.2.41), so it says nothing about the mod.
         */
        private const val VERSION = "cat.narezany.kitsunet.version"
        private const val OLD_VERSION = "cat.narezany.margyt.version"

        /** [wait]: off the main thread, where reading a whole apk to know it is no trouble. */
        fun of(context: Context, mod: Mod, wait: Boolean = false): Installed {
            val manager = context.packageManager
            if (mod.packageName.isEmpty()) return Nothing
            val info = try {
                manager.getApplicationInfo(mod.packageName, PackageManager.GET_META_DATA)
            } catch (missing: PackageManager.NameNotFoundException) {
                return Nothing
            }
            // An app from a repository is versioned by its release tags, and its apk may say something
            // else altogether (a YouTube mod says YouTube's version). So the installed apk is matched
            // against the releases' own apks first. By the id: the screens' copy of a mod has no repo.
            if (mod.id.startsWith("app-")) {
                val length = File(info.sourceDir).length()
                val same = mod.releases.filter { it.resultSize == length }
                var found = same.map { it.version }.distinct().singleOrNull()
                if (found == null && same.isNotEmpty()) {
                    val updated = try { manager.getPackageInfo(mod.packageName, 0).lastUpdateTime } catch (gone: Exception) { 0L }
                    val hash = ApkHashes.of(context, info.sourceDir, updated, wait) ?: return Ours(null, sure = false)
                    found = same.firstOrNull { it.apkSha256 == hash }?.version
                }
                if (found != null) return Ours(found)
            }
            if (mod.detect == "version") {
                // an app from the store at large says its version the usual way
                val name = try { manager.getPackageInfo(mod.packageName, 0).versionName } catch (gone: Exception) { null }
                return Ours(name)
            }
            // KitsuneT says its version in its own key; builds from before the rename used MargyT's
            val said = (info.metaData?.get(VERSION) ?: info.metaData?.get(OLD_VERSION))?.toString()
            // the app's versionName is TikTok's own
            val tiktok = try { manager.getPackageInfo(mod.packageName, 0).versionName } catch (gone: Exception) { null }
            if (!said.isNullOrEmpty()) return Ours(said, tiktok = tiktok)
            if (mod.ownPackage) {
                // A mod that does not say which version it is, is known by
                // its file: the same bytes as a release are that release.
                val updated = try {
                    manager.getPackageInfo(mod.packageName, 0).lastUpdateTime
                } catch (gone: Exception) {
                    0L
                }
                val hash = ApkHashes.of(context, info.sourceDir, updated, wait) ?: return Ours(null, sure = false)
                return Ours(mod.releases.firstOrNull { it.whole && it.apkSha256 == hash }?.version)
            }
            // a release from before it said: known by MargyT's key. The store
            // used to share that key and compared against itself; it has its
            // own now, so the key is named here
            return if (signedBy(manager, mod.packageName, MARGYT_KEY)) Ours(null, tiktok = tiktok) else Theirs
        }

        /** SHA-256 of the certificate MargyT's releases are signed with. */
        private const val MARGYT_KEY = "1e08a903aef9c3a721510b64ec764d01d3d094eb954161b62544ea8f187b5953"

        @Suppress("DEPRECATION")
        private fun signedBy(manager: PackageManager, name: String, sha256: String): Boolean = try {
            val certs = if (android.os.Build.VERSION.SDK_INT >= 28) {
                val info = manager.getPackageInfo(name, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
                if (info == null) emptyArray()
                else if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
            } else {
                manager.getPackageInfo(name, PackageManager.GET_SIGNATURES).signatures
            }
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            certs.orEmpty().any { cert ->
                digest.digest(cert.toByteArray()).joinToString("") { "%02x".format(it) } == sha256
            }
        } catch (e: Exception) {
            false
        }
    }
}

/** The sha256 of installed apks, worked out once for each install and remembered. */
object ApkHashes {
    private val known = ConcurrentHashMap<String, String>()
    private val busy = ConcurrentHashMap.newKeySet<String>()
    private val worker = Executors.newSingleThreadExecutor()

    /** Told when a hash that was asked for has been worked out. */
    @Volatile var learnt: () -> Unit = {}

    fun of(context: Context, path: String, updated: Long, wait: Boolean): String? {
        val key = "$path|$updated"
        known[key]?.let { return it }
        val store = context.applicationContext.getSharedPreferences("hashes", Context.MODE_PRIVATE)
        store.getString(key, null)?.let {
            known[key] = it
            return it
        }
        val work = Runnable {
            try {
                val hash = Patch.sha256(File(path))
                known[key] = hash
                store.edit().putString(key, hash).apply()
            } catch (unreadable: Exception) {
                known[key] = ""
            } finally {
                busy.remove(key)
            }
        }
        if (wait) {
            work.run()
            return known[key]
        }
        if (busy.add(key)) worker.execute {
            work.run()
            learnt()
        }
        return null
    }
}

/** Where a mod stands for this person: what they have and what they could have. */
data class Standing(val mod: Mod, val installed: Installed, val latest: Release?) {
    /** The mod is there but on an older TikTok: it is removed and the new one installed. */
    val oldTikTok: Boolean
        get() {
            val have = (installed as? Installed.Ours)?.tiktok ?: return false
            val wanted = latest?.tiktok.orEmpty()
            return wanted.isNotEmpty() && Versions.compare(wanted, have) > 0
        }

    val outdated: Boolean
        get() {
            val have = installed as? Installed.Ours ?: return false
            val newest = latest ?: return false
            if (!have.sure) return false
            if (oldTikTok) return true
            return have.version == null || Versions.compare(newest.version, have.version) > 0
        }

    companion object {
        fun of(context: Context, mod: Mod, beta: Boolean, wait: Boolean = false) =
            Standing(mod, Installed.of(context, mod, wait), mod.latest(beta))
    }
}
