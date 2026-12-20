package cat.narezany.kitsunetstore.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Signing in through the Telegram bot; the server side is server/cloudflare/tg.js. */
object TgAuth {
    private const val SERVER = "https://kitsunet-badges.sonic-nurali.workers.dev"

    data class Who(val name: String, val username: String)

    val who = MutableStateFlow<Who?>(null)

    private fun store(context: Context) = context.applicationContext.getSharedPreferences("telegram", Context.MODE_PRIVATE)

    fun token(context: Context): String = store(context).getString("token", "").orEmpty()

    fun load(context: Context) {
        val s = store(context)
        who.value = if (s.getString("token", null) == null) null
            else Who(s.getString("name", "").orEmpty(), s.getString("username", "").orEmpty())
    }

    private suspend fun post(path: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val link = URL(SERVER + path).openConnection() as HttpURLConnection
        link.connectTimeout = 15_000
        link.readTimeout = 20_000
        link.requestMethod = "POST"
        link.doOutput = true
        link.setRequestProperty("content-type", "application/json")
        link.setRequestProperty("User-Agent", "KitsuStore")
        try {
            link.outputStream.use { it.write(body.toString().toByteArray()) }
            check(link.responseCode in 200..299) { "server ${link.responseCode}" }
            JSONObject(link.inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
        } finally {
            link.disconnect()
        }
    }

    /** Opens the bot and waits for the person to confirm there. False when it did not work out. */
    suspend fun signIn(context: Context): Boolean = try {
        val start = post("/tg/start", JSONObject())
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(start.getString("link"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val poll = JSONObject().put("poll", start.getString("poll"))
        var done = false
        var left = 100
        while (!done && left-- > 0) {
            delay(3000)
            // a request lost while the app is in the background is simply asked again
            val got = runCatching { post("/tg/poll", poll) }.getOrNull() ?: continue
            val token = got.optString("token")
            if (token.isEmpty()) continue
            store(context).edit().putString("token", token).putString("name", got.optString("name"))
                .putString("username", got.optString("username")).apply()
            load(context)
            done = true
        }
        done
    } catch (failed: Exception) {
        false
    }

    suspend fun signOut(context: Context) {
        val token = store(context).getString("token", null) ?: return
        store(context).edit().clear().apply()
        who.value = null
        runCatching { post("/tg/logout", JSONObject().put("token", token)) }
    }
}
