package cat.narezany.kitsunetstore.data


/** Somewhere an apk can be had from. */
data class Source(val name: String, val url: String, val direct: Boolean)

/** One release of a mod: which apk it is made from, and the patch that makes it. */
data class Release(
    val version: String,
    val beta: Boolean,
    val baseName: String,
    val baseSha256: String,
    val baseSize: Long,
    val sources: List<Source>,
    val patchUrl: String,
    val patchSha256: String,
    val patchSize: Long,
    val resultSize: Long,
    val notes: Map<String, String>,
    /** For a mod handed out whole rather than as a patch: where its apk is, and its hash. */
    val apkUrl: String = "",
    val apkSha256: String = "",
    /** The version of TikTok this release is made of, or "" when it does not say. */
    val tiktok: String = "",
) {
    val whole: Boolean get() = apkUrl.isNotEmpty()
}

data class Mod(
    val id: String,
    val name: String,
    val icon: String,
    val about: Map<String, String>,
    val packageName: String,
    val releases: List<Release>,
    /** Installed under a name of its own, beside the app it is a mod of: whatever has that name is the mod. */
    val ownPackage: Boolean = false,
    /** How the installed version is told: "meta" (MargyT's own mark), "hash" (the apk's bytes), "version" (versionName). */
    val detect: String = if (ownPackage) "hash" else "meta",
    /** The repository an app of the community is read from, or "" for the mods of the catalogue. */
    val repo: String = "",
) {
    /** The newest release this person may have: betas only if they asked for them. */
    fun latest(beta: Boolean): Release? =
        releases.filter { beta || !it.beta }.maxWithOrNull { a, b -> Versions.compare(a.version, b.version) }
}

data class PatcherRelease(val version: String, val url: String, val sha256: String, val size: Long,
                          val notes: Map<String, String>)

/** "TikTok 47.9.3" to "47.9.3"; "" for any other base. */
fun tiktokOf(base: String): String = if (base.startsWith("TikTok ")) base.removePrefix("TikTok ").trim() else ""

object Versions {
    /** Dotted versions by their numbers: 0.9 is behind 0.15. */
    fun compare(a: String, b: String): Int {
        val left = a.split('.')
        val right = b.split('.')
        for (i in 0 until maxOf(left.size, right.size)) {
            val one = left.getOrNull(i)?.trim()?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
            val two = right.getOrNull(i)?.trim()?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
            if (one != two) return one.compareTo(two)
        }
        return 0
    }
}
