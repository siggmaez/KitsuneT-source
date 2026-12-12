package cat.narezany.kitsunetstore.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Badge(val id: String, val title: Map<String, String>, val text: Map<String, String>, val image: String,
                 val colour: String)

data class Person(val nick: String, val display: String, val avatar: String, val badges: List<Badge>)

data class AppCard(
    val id: Int, val slug: String, val name: String, val summary: String, val icon: String, val cover: String,
    val packageName: String, val official: Boolean, val author: Person, val rating: Double, val ratings: Int,
    val version: String, val status: String, val summaryTr: Map<String, String> = emptyMap(),
)

data class StoreRelease(val id: Int, val version: String, val notes: String, val beta: Boolean, val status: String,
                        val note: String, val release: Release, val notesTr: Map<String, String> = emptyMap())

/** The person's own review of an app: one each, and its stars are their rating. */
data class Review(val id: Int, val text: String, val stars: Int)

/** A button of the app's own: a link, or a window of text. */
data class AppButton(val title: String, val url: String, val text: String)

data class AppFull(
    val card: AppCard, val description: String, val git: String, val license: String, val detect: String,
    val note: String, val canEdit: Boolean, val releases: List<StoreRelease>, val myRating: Int,
    val descriptionTr: Map<String, String>, val buttons: List<AppButton>, val myReview: Review? = null,
) {
    /** The same app as the engine that installs it knows apps. */
    fun mod(): Mod = Mod(
        id = card.slug, name = card.name, icon = card.icon, about = card.summaryTr + ("" to card.summary),
        packageName = card.packageName,
        releases = releases.filter { it.status == "approved" }.map { it.release },
        ownPackage = detect == "hash", detect = detect.ifEmpty { "version" },
    )
}

data class Comment(val id: Int, val text: String, val created: Long, val author: Person, val stars: Int,
                   val canDelete: Boolean, val likes: Int, val dislikes: Int, val myVote: Int,
                   val pinned: Boolean = false, val canPin: Boolean = false, val makerVote: Int = 0,
                   val reply: Reply? = null, val canReply: Boolean = false)

/** The app's maker answering a review. */
data class Reply(val text: String, val created: Long, val author: Person)

data class Me(val person: Person, val bio: String, val admin: Boolean, val supporter: Boolean,
              val nickSet: Boolean, val telegram: String, val google: String, val dmOpen: Boolean = true)

data class Profile(val person: Person, val bio: String, val created: Long, val apps: List<AppCard>,
                   val canMessage: Boolean = false, val chatId: Int = 0)

/** A conversation: [left] is how many more messages a request may carry, null once it is accepted. */
data class Chat(val id: Int, val with: Person, val state: String, val mine: Boolean, val updated: Long, val unread: Int,
                val left: Int?, val last: String, val lastMine: Boolean)

data class Reaction(val emoji: String, val count: Int, val mine: Boolean)

data class Message(val id: Int, val text: String, val mine: Boolean, val created: Long,
                   val reactions: List<Reaction> = emptyList())

/** Somebody as the admin sees them. */
data class Member(val person: Person, val banned: Boolean, val admin: Boolean, val created: Long, val telegram: String,
                  val google: String, val apps: Int, val reviews: Int)

data class Queue(val apps: List<Pair<AppCard, JSONObject>>, val releases: List<Pair<AppCard, StoreRelease>>)

/** The old server client, kept out of the build path. Everything here blocks: call it off the main thread. */
object ServerStore {
    const val BASE = "https://github.com/siggmaez/KitsuneT"

    class Failure(message: String, val code: Int) : IOException(message)

    /** Who is signed in, for every screen to watch. */
    val me = MutableStateFlow<Me?>(null)

    private fun token(context: Context) = Prefs.of(context).now.value.storeToken

    fun request(context: Context, method: String, path: String, body: JSONObject? = null): JSONObject {
        val link = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            link.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") link.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            link.connectTimeout = 15_000
            link.readTimeout = 30_000
            link.setRequestProperty("User-Agent", "KitsuStore")
            val token = token(context)
            if (token.isNotEmpty()) link.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                link.doOutput = true
                link.setRequestProperty("Content-Type", "application/json")
                link.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = link.responseCode
            val text = (if (code in 200..299) link.inputStream else link.errorStream)
                ?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            val said = try { JSONObject(text) } catch (broken: Exception) { JSONObject() }
            if (code !in 200..299) throw Failure(said.optString("error").ifEmpty { "сервер ответил $code" }, code)
            return said
        } catch (failure: Failure) {
            throw failure
        } catch (offline: IOException) {
            throw Failure("нет связи с сервером", 0)
        } finally {
            link.disconnect()
        }
    }

    /** Sends a file the person picked, telling [sent] how far it has got. */
    fun upload(context: Context, path: String, file: Uri, type: String, sent: (Long, Long) -> Unit = { _, _ -> }): JSONObject {
        val resolver = context.contentResolver
        val size = resolver.query(file, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) it.getLong(0) else -1L
        } ?: -1L
        if (size <= 0) throw Failure("не получилось прочитать файл", 0)
        val link = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            link.requestMethod = "POST"
            link.doOutput = true
            link.connectTimeout = 15_000
            link.readTimeout = 600_000
            link.setFixedLengthStreamingMode(size)
            link.setRequestProperty("Content-Type", type)
            link.setRequestProperty("User-Agent", "KitsuStore")
            link.setRequestProperty("Authorization", "Bearer ${token(context)}")
            resolver.openInputStream(file)?.use { input ->
                link.outputStream.use { output ->
                    val block = ByteArray(1 shl 16)
                    var done = 0L
                    while (true) {
                        val got = input.read(block)
                        if (got < 0) break
                        output.write(block, 0, got)
                        done += got
                        sent(done, size)
                    }
                }
            } ?: throw Failure("не получилось открыть файл", 0)
            val code = link.responseCode
            val text = (if (code in 200..299) link.inputStream else link.errorStream)
                ?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            val said = try { JSONObject(text) } catch (broken: Exception) { JSONObject() }
            if (code !in 200..299) throw Failure(said.optString("error").ifEmpty { "сервер ответил $code" }, code)
            return said
        } catch (failure: Failure) {
            throw failure
        } catch (offline: IOException) {
            throw Failure("файл не дошёл до сервера", 0)
        } finally {
            link.disconnect()
        }
    }

    // ---------------------------------------------------------------- reading

    /** A text in several languages; "" holds the one it was first written in. */
    fun texts(o: JSONObject?, base: String): Map<String, String> {
        val out = HashMap<String, String>()
        if (o != null) for (key in o.keys()) o.optString(key).takeIf { it.isNotBlank() }?.let { out[key] = it }
        if (base.isNotEmpty()) out[""] = base
        return out
    }

    fun badge(o: JSONObject) = Badge(o.optString("id"), texts(o.optJSONObject("title_tr"), o.optString("title")),
        texts(o.optJSONObject("text_tr"), o.optString("text")), o.optString("image"), o.optString("colour"))

    fun person(o: JSONObject?): Person {
        if (o == null) return Person("", "KitsuStore", "", emptyList())
        val list = o.optJSONArray("badges") ?: JSONArray()
        return Person(o.optString("nick"), o.optString("display").ifEmpty { o.optString("nick") }, o.optString("avatar"),
            (0 until list.length()).map { badge(list.getJSONObject(it)) })
    }

    fun card(o: JSONObject) = AppCard(
        o.getInt("id"), o.optString("slug"), o.optString("name"), o.optString("summary"), o.optString("icon"),
        o.optString("cover"), o.optString("package"), o.optBoolean("official"), person(o.optJSONObject("author")),
        o.optDouble("rating", 0.0), o.optInt("ratings"), o.optString("version"), o.optString("status"),
        texts(o.optJSONObject("summary_tr"), o.optString("summary")),
    )

    private fun release(o: JSONObject): StoreRelease {
        val notes = texts(o.optJSONObject("notes_tr"), o.optString("notes"))
        val engine = if (o.optString("kind") == "patch") {
            val base = o.getJSONObject("base")
            val patch = o.getJSONObject("patch")
            val sources = base.optJSONArray("sources") ?: JSONArray()
            Release(
                o.getString("version"), o.optBoolean("beta"), base.getString("name"), base.getString("sha256"),
                base.getLong("size"),
                (0 until sources.length()).map { sources.getJSONObject(it) }
                    .map { Source(it.getString("name"), it.getString("url"), it.optBoolean("direct")) },
                patch.getString("url"), patch.getString("sha256"), patch.getLong("size"),
                o.getJSONObject("result").getLong("size"), notes,
            )
        } else {
            val apk = o.optJSONObject("apk") ?: JSONObject()
            Release(o.getString("version"), o.optBoolean("beta"), "", "", 0, emptyList(), "", "", 0,
                apk.optLong("size"), notes, apk.optString("url"), apk.optString("sha256"))
        }
        return StoreRelease(o.getInt("id"), o.getString("version"), o.optString("notes"), o.optBoolean("beta"),
            o.optString("status"), o.optString("note"), engine, notes)
    }

    fun me(o: JSONObject) = Me(person(o), o.optString("bio"), o.optBoolean("admin"), o.optBoolean("supporter"),
        o.optBoolean("nick_set", true), o.optString("telegram"), o.optString("google"), o.optBoolean("dm_open", true))

    // ---------------------------------------------------------------- asking

    suspend fun <T> io(work: () -> T): T = withContext(Dispatchers.IO) { work() }

    fun apps(context: Context, all: Boolean, query: String): List<AppCard> = apps(context, if (all) "all" else "margy", query)

    /** [scope]: "margy", "all", or "unverified" (waiting for review, never the rejected ones). */
    fun apps(context: Context, scope: String, query: String): List<AppCard> {
        val said = request(context, "GET", "/apps?scope=$scope&q=${Uri.encode(query)}")
        val list = said.getJSONArray("apps")
        return (0 until list.length()).map { card(list.getJSONObject(it)) }
    }

    fun app(context: Context, id: Int): AppFull {
        val o = request(context, "GET", "/apps/$id")
        val list = o.optJSONArray("releases") ?: JSONArray()
        return AppFull(card(o), o.optString("description"), o.optString("git"), o.optString("license"),
            o.optString("detect"), o.optString("note"), o.optBoolean("can_edit"),
            (0 until list.length()).mapNotNull { runCatching { release(list.getJSONObject(it)) }.getOrNull() },
            o.optInt("my_rating"), texts(o.optJSONObject("description_tr"), o.optString("description")),
            (o.optJSONArray("buttons") ?: JSONArray()).let { b ->
                (0 until b.length()).map { b.getJSONObject(it) }
                    .map { AppButton(it.optString("title"), it.optString("url"), it.optString("text")) }
            }, o.optJSONObject("my_review")?.let { Review(it.getInt("id"), it.optString("text"), it.optInt("stars")) })
    }

    fun comments(context: Context, id: Int, top: Boolean = false): List<Comment> {
        val list = request(context, "GET", "/apps/$id/comments?sort=${if (top) "top" else "new"}").getJSONArray("comments")
        return (0 until list.length()).map { list.getJSONObject(it) }.map {
            Comment(it.getInt("id"), it.getString("text"), it.getLong("created"), person(it.optJSONObject("author")),
                it.optInt("stars"), it.optBoolean("can_delete"), it.optInt("likes"), it.optInt("dislikes"),
                it.optInt("my_vote"), it.optBoolean("pinned"), it.optBoolean("can_pin"), it.optInt("maker_vote"),
                it.optJSONObject("reply")?.let { r -> Reply(r.optString("text"), r.optLong("created"), person(r.optJSONObject("author"))) },
                it.optBoolean("can_reply"))
        }
    }

    fun people(context: Context, query: String): List<Person> {
        val list = request(context, "GET", "/users?q=${Uri.encode(query)}").getJSONArray("users")
        return (0 until list.length()).map { person(list.getJSONObject(it)) }
    }

    fun profile(context: Context, nick: String): Profile {
        val o = request(context, "GET", "/users/${Uri.encode(nick)}")
        val list = o.optJSONArray("apps") ?: JSONArray()
        return Profile(person(o), o.optString("bio"), o.optLong("created"),
            (0 until list.length()).map { card(list.getJSONObject(it)) }, o.optBoolean("can_message"), o.optInt("chat_id"))
    }

    fun myApps(context: Context): List<AppCard> {
        val list = request(context, "GET", "/me/apps").getJSONArray("apps")
        return (0 until list.length()).map { card(list.getJSONObject(it)) }
    }

    fun queue(context: Context): Queue {
        val o = request(context, "GET", "/admin/queue")
        val apps = o.getJSONArray("apps")
        val releases = o.getJSONArray("releases")
        return Queue(
            (0 until apps.length()).map { apps.getJSONObject(it) }.map { card(it) to it },
            (0 until releases.length()).map { releases.getJSONObject(it) }.mapNotNull {
                val app = card(it.getJSONObject("app"))
                runCatching { app to release(it) }.getOrNull()
            },
        )
    }

    /** The store's own newest version, for it to update itself. */
    fun self(context: Context): PatcherRelease? = try {
        val o = request(context, "GET", "/self")
        if (!o.has("version")) null
        else PatcherRelease(o.getString("version"), o.getString("url"), o.optString("sha256"), o.optLong("size"),
            o.optJSONObject("notes")?.let { n -> n.keys().asSequence().associateWith { n.optString(it) } } ?: emptyMap())
    } catch (failed: Exception) {
        null
    }

    fun badges(context: Context): List<Badge> {
        val list = request(context, "GET", "/badges").getJSONArray("badges")
        return (0 until list.length()).map { badge(list.getJSONObject(it)) }
    }

    // ---------------------------------------------------------------- messages

    fun chat(o: JSONObject): Chat {
        val last = o.optJSONObject("last")
        return Chat(o.getInt("id"), person(o.optJSONObject("with")), o.optString("state"), o.optBoolean("mine"),
            o.optLong("updated"), o.optInt("unread"), if (o.isNull("left")) null else o.optInt("left"),
            last?.optString("text") ?: "", last?.optBoolean("mine") ?: false)
    }

    /** The trusted conversations, and the requests waiting for an answer. */
    fun chats(context: Context): Pair<List<Chat>, List<Chat>> {
        val o = request(context, "GET", "/chats")
        fun list(name: String) = o.getJSONArray(name).let { a -> (0 until a.length()).map { chat(a.getJSONObject(it)) } }
        return list("chats") to list("requests")
    }

    /** Unread messages, and requests not yet answered. */
    fun unread(context: Context): Pair<Int, Int> {
        val o = request(context, "GET", "/chats/unread")
        return o.optInt("unread") to o.optInt("requests")
    }

    fun messages(o: JSONObject): List<Message> {
        val list = o.optJSONArray("messages") ?: JSONArray()
        return (0 until list.length()).map { list.getJSONObject(it) }
            .map {
                val felt = it.optJSONArray("reactions") ?: JSONArray()
                Message(it.getInt("id"), it.getString("text"), it.optBoolean("mine"), it.optLong("created"),
                    (0 until felt.length()).map { i -> felt.getJSONObject(i) }
                        .map { r -> Reaction(r.optString("emoji"), r.optInt("count"), r.optBoolean("mine")) })
            }
    }

    /** The reactions a message can be answered with; none until the conversation is accepted. */
    fun reactions(o: JSONObject): List<String> {
        val list = o.optJSONArray("can_react") ?: return emptyList()
        return (0 until list.length()).map { list.getString(it) }
    }

    fun members(context: Context, query: String): List<Member> {
        val list = request(context, "GET", "/admin/users?q=${Uri.encode(query)}").getJSONArray("users")
        return (0 until list.length()).map { list.getJSONObject(it) }.map {
            Member(person(it), it.optBoolean("banned"), it.optBoolean("admin"), it.optLong("created"), it.optString("telegram"),
                it.optString("google"), it.optInt("apps"), it.optInt("reviews"))
        }
    }

    fun adminApps(context: Context, status: String, query: String): List<AppCard> {
        val list = request(context, "GET", "/admin/apps?status=$status&q=${Uri.encode(query)}").getJSONArray("apps")
        return (0 until list.length()).map { card(list.getJSONObject(it)) }
    }

    /** Signed in: the token is kept, and who it is told to everybody watching. */
    fun signedIn(context: Context, said: JSONObject) {
        Prefs.of(context).set { it.copy(storeToken = said.getString("token")) }
        me.value = me(said.getJSONObject("me"))
    }

    fun refreshMe(context: Context) {
        if (token(context).isEmpty()) {
            me.value = null
            return
        }
        try {
            me.value = me(request(context, "GET", "/me"))
        } catch (failure: Failure) {
            if (failure.code == 401) {
                Prefs.of(context).set { it.copy(storeToken = "") }
                me.value = null
            }
        }
    }

    fun signOut(context: Context) {
        try { request(context, "POST", "/auth/logout") } catch (ignored: Exception) { }
        Prefs.of(context).set { it.copy(storeToken = "") }
        me.value = null
    }
}
