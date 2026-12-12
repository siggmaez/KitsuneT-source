package cat.narezany.kitsunetstore

import android.app.Application
import cat.narezany.kitsunetstore.work.News
import cat.narezany.kitsunetstore.work.Notify

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val words = Strings.of(this)
        Notify.channels(this, words.workChannel, words.newsChannel)
        News.schedule(this)
    }
}
