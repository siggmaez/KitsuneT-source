package cat.narezany.kitsunetstore.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.data.Store
import cat.narezany.kitsunetstore.data.TgAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Reviews, sending a plugin or an app, and the admin's queue; the server side is community.js. */
private object Community {
    /** The server's answer; an "error" key when it refused or could not be reached. */
    suspend fun ask(context: Context, path: String, body: JSONObject? = null, file: ByteArray? = null): JSONObject =
        withContext(Dispatchers.IO) {
            try {
                val link = URL(Plugins.SERVER + path).openConnection() as HttpURLConnection
                link.connectTimeout = 15_000
                link.readTimeout = 30_000
                link.setRequestProperty("User-Agent", "KitsuStore")
                val token = TgAuth.token(context)
                if (body != null || file != null) {
                    link.requestMethod = "POST"
                    link.doOutput = true
                    if (file != null) {
                        link.setRequestProperty("x-kitsu-token", token)
                        link.outputStream.use { it.write(file) }
                    } else {
                        link.setRequestProperty("content-type", "application/json")
                        link.outputStream.use { it.write(body!!.put("token", token).toString().toByteArray()) }
                    }
                }
                val ok = link.responseCode in 200..299
                val text = (if (ok) link.inputStream else link.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) }
                JSONObject(text ?: "{}").also { if (!ok && !it.has("error")) it.put("error", "server ${link.responseCode}") }
            } catch (failed: Exception) {
                JSONObject().put("error", "offline")
            }
        }
}

private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

@Composable
private fun said(error: String): String {
    val words = LocalWords.current
    return when (error) {
        "offline" -> words.t("Нет связи с сервером", "Немає зв'язку із сервером", "No connection")
        "sign in first" -> words.t("Сначала войдите через Telegram", "Спершу увійдіть через Telegram", "Sign in first")
        "too often" -> words.t("Слишком часто, попробуйте завтра", "Занадто часто, спробуйте завтра", "Too often, try tomorrow")
        "this version is already here: raise the version" -> words.t("Такая версия уже есть, поднимите номер",
            "Така версія вже є, підніміть номер", error)
        "this repository is already in the store" -> words.t("Этот репозиторий уже есть в магазине",
            "Цей репозиторій уже є в магазині", error)
        "a name and a repository link" -> words.t("Нужны название и ссылка на репозиторий вида https://github.com/автор/проект",
            "Потрібні назва і посилання на репозиторій", error)
        "the tag format, like vX.X.X" -> words.t("Формат тега: буквы и X вместо цифр версии, например vX.X.X",
            "Формат тега, наприклад vX.X.X", error)
        "the package name, like com.example.app" -> words.t("Имя пакета вида com.example.app или пусто",
            "Назва пакета на кшталт com.example.app або порожньо", error)
        "a png or jpeg picture" -> words.t("Нужна иконка (png или jpeg)", "Потрібна іконка (png або jpeg)", error)
        "this plugin belongs to someone else" -> words.t("Этот плагин уже выложил другой человек",
            "Цей плагін уже виклала інша людина", error)
        else -> words.t("Не получилось: ", "Не вийшло: ", "Failed: ") + error
    }
}

@Composable
private fun Stars(value: Int, pick: ((Int) -> Unit)? = null) {
    Row {
        for (i in 1..5) {
            val icon = if (i <= value) Icons.Rounded.Star else Icons.Rounded.StarBorder
            if (pick == null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp))
            else IconButton(onClick = { pick(i) }) {
                Icon(icon, contentDescription = "$i", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
        }
    }
}

@Composable
private fun Box(content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) { content() }
    }
}

/** The stars and words people left on an app, and the form for one's own. */
@Composable
fun ReviewsSection(app: String, go: (String) -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val who by TgAuth.who.collectAsStateWithLifecycle()
    var got by remember { mutableStateOf<JSONObject?>(null) }
    var stars by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var changed by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { TgAuth.load(context) }
    LaunchedEffect(app, who, changed) {
        val answer = Community.ask(context, "/store/reviews", JSONObject().put("app", app))
        if (answer.has("error")) error = answer.getString("error") else got = answer
    }
    val list = got?.optJSONArray("reviews").objects()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val count = got?.optInt("count") ?: 0
        Text(words.t("Отзывы", "Відгуки", "Reviews") +
            if (count > 0) " · " + String.format("%.1f", got!!.optDouble("rating")) + " ★ (" + count + ")" else "",
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Box {
            if (who == null) {
                Text(words.t("Войдите, чтобы оставить отзыв", "Увійдіть, щоб залишити відгук", "Sign in to leave a review"))
                TextButton(onClick = { go("account") }) { Text(words.t("Войти", "Увійти", "Sign in")) }
            } else {
                Stars(stars) { stars = it }
                OutlinedTextField(value = text, onValueChange = { text = it.take(1000) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text(words.t("Ваш отзыв", "Ваш відгук", "Your review")) })
                Spacer(Modifier.height(8.dp))
                Button(enabled = stars > 0, onClick = {
                    scope.launch {
                        val answer = Community.ask(context, "/store/review",
                            JSONObject().put("app", app).put("stars", stars).put("text", text))
                        error = answer.optString("error")
                        if (error.isEmpty()) { text = ""; stars = 0; changed++ }
                    }
                }) { Text(words.t("Отправить", "Надіслати", "Send")) }
            }
            if (error.isNotEmpty()) Text(said(error), color = MaterialTheme.colorScheme.error)
        }
        for (r in list) Box {
            Text(r.optString("name"), fontWeight = FontWeight.SemiBold)
            Stars(r.optInt("stars"))
            if (r.optString("text").isNotEmpty()) Text(r.optString("text"))
            if (r.optBoolean("removable")) TextButton(onClick = {
                scope.launch {
                    error = Community.ask(context, "/store/review/delete", JSONObject().put("id", r.optInt("id"))).optString("error")
                    changed++
                }
            }) { Text(words.remove) }
        }
    }
}

/** The apps people sent in: the reviewed ones, or those still waiting. */
@Composable
fun CommunityApps(verified: Boolean) {
    val words = LocalWords.current
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    LaunchedEffect(verified) {
        apps = Community.ask(context, "/store/apps?verified=" + if (verified) "1" else "0").optJSONArray("apps").objects()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (app in apps) Box {
            Text(app.optString("name"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(app.optString("author"), style = MaterialTheme.typography.bodySmall)
            if (app.optString("about").isNotEmpty()) Text(app.optString("about"))
            Text(app.optString("link"), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = { Launch.link(context, app.optString("link")) }) {
                Text(words.t("Открыть ссылку", "Відкрити посилання", "Open the link"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(title: String, back: () -> Unit, content: @Composable () -> Unit) {
    val words = LocalWords.current
    Scaffold(topBar = {
        TopAppBar(title = { Text(title) }, navigationIcon = {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = words.back) }
        })
    }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
            .navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun read(context: Context, uri: Uri): ByteArray? = try {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val piece = ByteArray(65536)
        // the server takes 1 MB; no more than that is read into memory
        while (out.size() <= 1024 * 1024) {
            val n = input.read(piece)
            if (n < 0) break
            out.write(piece, 0, n)
        }
        out.toByteArray().takeIf { it.size <= 1024 * 1024 }
    }
} catch (unreadable: Exception) {
    null
}

/** An icon from the phone: the middle square, 192 px, as png in base64. */
private fun iconOf(context: Context, uri: Uri): android.graphics.Bitmap? = try {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 192) sample *= 2
    val whole = context.contentResolver.openInputStream(uri)?.use {
        android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
    }
    whole?.let {
        val side = minOf(it.width, it.height)
        android.graphics.Bitmap.createScaledBitmap(
            android.graphics.Bitmap.createBitmap(it, (it.width - side) / 2, (it.height - side) / 2, side, side), 192, 192, true)
    }
} catch (unreadable: Exception) {
    null
}

/**
 * An app that is a repository: the link, the format of its tags, the words and a picture. Its versions are
 * read from the repository's releases, an apk and/or a patch (.kpatch or .mpatch). An admin's goes straight
 * into the main section, with no update of the store; anyone else's waits for an admin.
 */
@Composable
private fun RepoAppForm(admin: Boolean, sent: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var repo by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("vX.X.X") }
    var pkg by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("android") }
    var icon by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var result by remember { mutableStateOf("") }
    var done by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { chosen ->
        if (chosen != null) scope.launch { icon = withContext(Dispatchers.IO) { iconOf(context, chosen) } }
    }
    Box {
        Text(words.t("Приложение из репозитория", "Застосунок із репозиторію", "App from a repository"),
            style = MaterialTheme.typography.titleMedium)
        Text(words.t("Версии берутся из релизов репозитория: apk и/или патч (любой файл *patch: .kpatch, .mpatch, .tgapatch). Новая версия не требует ничего здесь.",
            "Версії беруться з релізів репозиторію: apk та/або патч (будь-який файл *patch).",
            "Versions come from the repository's releases: an apk and/or a patch (any *patch file: .kpatch, .mpatch, .tgapatch)."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (done.isNotEmpty()) Text(done, color = MaterialTheme.colorScheme.primary)
        if (result.isNotEmpty()) Text(said(result), color = MaterialTheme.colorScheme.error)
        OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text(words.t("Название", "Назва", "Name")) })
        OutlinedTextField(value = repo, onValueChange = { repo = it.trim().take(200) }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text(words.t("Ссылка на репозиторий", "Посилання на репозиторій", "Repository link")) },
            placeholder = { Text("https://github.com/автор/проект") })
        OutlinedTextField(value = tag, onValueChange = { tag = it.trim().take(40) }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text(words.t("Формат тега (X = цифры версии)", "Формат тега (X = цифри версії)", "Tag format (X = version digits)")) })
        OutlinedTextField(value = pkg, onValueChange = { pkg = it.trim().take(100) }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text(words.t("Имя пакета (чтобы видеть, что установлено)", "Назва пакета", "Package name (to see what is installed)")) },
            placeholder = { Text("com.example.app") })
        OutlinedTextField(value = about, onValueChange = { about = it.take(400) }, modifier = Modifier.fillMaxWidth(),
            label = { Text(words.t("Описание", "Опис", "Description")) })
        if (admin) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(words.t("Для:", "Для:", "For:"))
            for ((key, label) in listOf("android" to "Android", "pc" to words.t("ПК", "ПК", "PC"),
                    "both" to words.t("Оба", "Обидва", "Both"))) {
                androidx.compose.material3.FilterChip(selected = platform == key, onClick = { platform = key },
                    label = { Text(label) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            icon?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(56.dp)) }
            OutlinedButton(onClick = { picker.launch("image/*") }) {
                Text(if (icon == null) words.t("Выбрать иконку", "Вибрати іконку", "Pick an icon")
                    else words.t("Другая иконка", "Інша іконка", "Another icon"))
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(enabled = name.length >= 2 && repo.startsWith("https://") && icon != null, onClick = {
            scope.launch {
                val bytes = java.io.ByteArrayOutputStream()
                icon!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bytes)
                val answer = Community.ask(context, "/store/repo-app", JSONObject().put("name", name).put("about", about)
                    .put("repo", repo).put("tag", tag.ifEmpty { "vX.X.X" }).put("pkg", pkg).put("platform", platform)
                    .put("icon", android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)))
                result = answer.optString("error")
                if (result.isEmpty()) {
                    done = if (answer.optBoolean("published")) words.t("Опубликовано в основном разделе",
                        "Опубліковано в основному розділі", "Published in the main section")
                    else words.t("Отправлено, ждёт проверки", "Надіслано, чекає перевірки", "Sent, waiting for review")
                    Store.invalidate()
                    name = ""; repo = ""; pkg = ""; about = ""; icon = null
                    sent()
                }
            }
        }) { Text(if (admin) words.t("Опубликовать", "Опублікувати", "Publish") else words.t("Отправить", "Надіслати", "Send")) }
    }
}

/** Sending a plugin file or an app for review. */
@Composable
fun SubmitScreen(back: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf("") }
    val sent = words.t("Отправлено, ждёт проверки", "Надіслано, чекає перевірки", "Sent, waiting for review")
    var done by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { chosen ->
        if (chosen != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) { read(context, chosen) }
            val answer = if (bytes == null) JSONObject().put("error", "1 MB max")
                else Community.ask(context, "/store/plugin", file = bytes)
            done = !answer.has("error")
            result = answer.optString("error")
        }
    }
    Page(words.t("Выложить", "Викласти", "Publish"), back) {
        if (done) Text(sent, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        if (result.isNotEmpty()) Text(said(result), color = MaterialTheme.colorScheme.error)
        Box {
            Text(words.t("Плагин", "Плагін", "Plugin"), style = MaterialTheme.typography.titleMedium)
            Text(words.t("Файл .mtp, до 1 МБ", "Файл .mtp, до 1 МБ", "An .mtp file, up to 1 MB"))
            Spacer(Modifier.height(8.dp))
            Button(onClick = { done = false; picker.launch(arrayOf("*/*")) }) {
                Text(words.t("Выбрать файл", "Вибрати файл", "Pick a file"))
            }
        }
        RepoAppForm(admin = false) { }
    }
}

/** Whether the signed-in account is one of the admins, as the server says. */
@Composable
fun isAdmin(): Boolean {
    val context = LocalContext.current
    val who by TgAuth.who.collectAsStateWithLifecycle()
    var admin by remember { mutableStateOf(false) }
    LaunchedEffect(who) {
        admin = who != null && Community.ask(context, "/store/me", JSONObject()).optBoolean("admin")
    }
    return admin
}

/** What waits for an admin: each is approved or thrown out. */
@Composable
fun AdminScreen(back: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var queue by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf("") }
    var changed by remember { mutableStateOf(0) }
    LaunchedEffect(changed) {
        val answer = Community.ask(context, "/store/admin/queue", JSONObject())
        if (answer.has("error")) error = answer.getString("error") else queue = answer
    }
    fun decide(body: JSONObject) = scope.launch {
        error = Community.ask(context, "/store/admin/decide", body).optString("error")
        changed++
    }

    @Composable
    fun Verdict(body: () -> JSONObject) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { decide(body().put("ok", true)) }) { Text(words.t("Одобрить", "Схвалити", "Approve")) }
            OutlinedButton(onClick = { decide(body().put("ok", false)) }) { Text(words.t("Отклонить", "Відхилити", "Reject")) }
        }
    }

    Page(words.t("Админка", "Адмінка", "Admin"), back) {
        if (error.isNotEmpty()) Text(said(error), color = MaterialTheme.colorScheme.error)
        val plugins = queue?.optJSONArray("plugins").objects()
        val apps = queue?.optJSONArray("apps").objects()
        val repos = queue?.optJSONArray("repos").objects()
        RepoAppForm(admin = true) { changed++ }
        if (queue != null && plugins.isEmpty() && apps.isEmpty() && repos.isEmpty())
            Text(words.t("Проверять нечего", "Перевіряти нічого", "Nothing to review"))
        for (p in plugins) Column {
            PluginRow(PluginCard(p.optString("id"), p.optString("name"), p.optString("version"), p.optString("author"),
                p.optString("about"), Plugins.SERVER + p.optString("url"), p.optString("sha256"), p.optLong("size"), false))
            Verdict { JSONObject().put("kind", "plugin").put("id", p.optString("id")).put("version", p.optString("version")) }
        }
        for (r in repos) Box {
            val waiting = r.optInt("verified") == 0
            Text(r.optString("name") + if (waiting) "" else "  ✓", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(r.optString("author") + " · " + when (r.optString("platform")) { "pc" -> "ПК"; "both" -> "Android + ПК"; else -> "Android" } +
                " · " + r.optString("tag") + if (r.optString("pkg").isNotEmpty()) " · " + r.optString("pkg") else "",
                style = MaterialTheme.typography.bodySmall)
            if (r.optString("about").isNotEmpty()) Text(r.optString("about"))
            TextButton(onClick = { Launch.link(context, r.optString("repo")) }) { Text(r.optString("repo")) }
            val body = { JSONObject().put("kind", "repoapp").put("id", r.optInt("id")) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (waiting) Button(onClick = { scope.launch { error = Community.ask(context, "/store/admin/decide", body().put("ok", true)).optString("error"); Store.invalidate(); changed++ } }) {
                    Text(words.t("Одобрить", "Схвалити", "Approve"))
                }
                OutlinedButton(onClick = { scope.launch { error = Community.ask(context, "/store/admin/decide", body().put("ok", false)).optString("error"); Store.invalidate(); changed++ } }) {
                    Text(if (waiting) words.t("Отклонить", "Відхилити", "Reject") else words.t("Убрать из магазина", "Прибрати з магазину", "Take down"))
                }
            }
        }
        for (a in apps) Box {
            Text(a.optString("name"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(a.optString("author"), style = MaterialTheme.typography.bodySmall)
            Text(a.optString("about"))
            TextButton(onClick = { Launch.link(context, a.optString("link")) }) { Text(a.optString("link")) }
            Verdict { JSONObject().put("kind", "app").put("id", a.optInt("id")) }
        }
    }
}
