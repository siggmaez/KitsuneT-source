package cat.narezany.kitsunetstore.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cat.narezany.kitsunetstore.BuildConfig
import cat.narezany.kitsunetstore.Strings
import cat.narezany.kitsunetstore.data.Store
import cat.narezany.kitsunetstore.data.Prefs
import cat.narezany.kitsunetstore.data.Standing
import cat.narezany.kitsunetstore.data.Versions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Looks at the list of mods a few times a day and says so when something the
 * person has installed has a newer version. Each version is announced once.
 */
class News(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        val prefs = Prefs.of(context)
        if (!prefs.now.value.notify) return@withContext Result.success()
        try {
            tell(context)
        } catch (offline: Store.Failure) {
            return@withContext Result.retry()
        }
        Result.success()
    }

    companion object {
        /** Blocks: the apps on the phone that the store has, each asked about. */
        fun tell(context: Context) {
            val prefs = Prefs.of(context)
            val words = Strings.of(context)
            val manager = context.packageManager
            val there = Store.apps(context, all = true, query = "").filter {
                try { manager.getPackageInfo(it.packageName, 0); true } catch (gone: Exception) { false }
            }
            for (card in there) {
                val mod = Store.app(context, card.id).mod()
                val standing = Standing.of(context, mod, false, wait = true)
                val latest = standing.latest ?: continue
                val key = "${mod.id}_${latest.version}"
                if (standing.outdated && !prefs.told(key)) {
                    prefs.tell(key)
                    Notify.news(context, 100 + card.id, words.newsModTitle(mod.name, latest.version),
                        words.pick(latest.notes).ifEmpty { words.newsModText })
                }
            }
            val self = Store.self(context) ?: return
            if (Versions.compare(self.version, BuildConfig.VERSION_NAME) > 0
                    && !prefs.told("patcher_${self.version}")) {
                prefs.tell("patcher_${self.version}")
                Notify.news(context, 99, words.newsPatcherTitle(self.version),
                    words.pick(self.notes).ifEmpty { words.patcherUpdateText })
            }
        }

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<News>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("news", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
