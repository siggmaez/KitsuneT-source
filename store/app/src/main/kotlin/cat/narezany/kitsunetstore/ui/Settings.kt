package cat.narezany.kitsunetstore.ui

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.BuildConfig
import cat.narezany.kitsunetstore.Strings
import cat.narezany.kitsunetstore.data.Prefs
import cat.narezany.kitsunetstore.data.Store
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.AccountCircle
import cat.narezany.kitsunetstore.work.Engine
import cat.narezany.kitsunetstore.data.TgAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(back: () -> Unit, go: (String) -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val store = Prefs.of(context)
    val prefs by store.now.collectAsStateWithLifecycle()
    val loading by Shelf.loading.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf("") }
    var kept by remember { mutableStateOf(0L) }
    val me by Store.me.collectAsStateWithLifecycle()
    var checked by remember { mutableStateOf(false) }
    val telegram by TgAuth.who.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { TgAuth.load(context) }

    val ownPatch = ownPatchHost()
    LaunchedEffect(Unit) { kept = withContext(Dispatchers.IO) { Engine.kept(context) } }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(words.settings) },
                navigationIcon = {
                    IconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = words.back)
                    }
                },
            )
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).navigationBarsPadding()) {
            Group(words.look) {
                row(Icons.Rounded.Translate, words.language,
                    Strings.LANGUAGES.firstOrNull { it.first == prefs.language }?.second ?: words.languageSystem,
                    pressed = { choosing = "language" })
                row(Icons.Rounded.DarkMode, words.theme, when (prefs.theme) {
                    "light" -> words.themeLight
                    "dark" -> words.themeDark
                    else -> words.themeSystem
                }, pressed = { choosing = "theme" })
                row(Icons.Rounded.Palette, words.dynamicColour, words.dynamicColourNote,
                    pressed = { store.set { it.copy(dynamic = !it.dynamic) } }) {
                    Switch(checked = prefs.dynamic, onCheckedChange = { on -> store.set { it.copy(dynamic = on) } })
                }
            }

            Group(words.updates) {
                row(Icons.Rounded.NotificationsActive, words.notifications, words.notificationsNote,
                    pressed = { store.set { it.copy(notify = !it.notify) } }) {
                    Switch(checked = prefs.notify, onCheckedChange = { on -> store.set { it.copy(notify = on) } })
                }
                row(Icons.Rounded.Refresh, words.checkNow, if (checked && !loading) words.upToDate else null,
                    pressed = { checked = true; Shelf.refresh(context, lists = true) }) {
                    if (loading) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            }

            Group(words.storage) {
                row(Icons.Rounded.Build, words.t("Обновить своим патчем", "Оновити своїм патчем", "Update with own patch"),
                    words.t("выберите файл .mpatch — магазин сам найдёт приложение и соберёт обновление",
                        "виберіть файл .mpatch — магазин сам знайде застосунок і збере оновлення",
                        "pick a .mpatch file: the store finds the app and makes the update"),
                    pressed = ownPatch)
                row(Icons.Rounded.Inventory2, words.keepOriginal, words.keepOriginalNote,
                    pressed = { store.set { it.copy(keepOriginal = !it.keepOriginal) } }) {
                    Switch(checked = prefs.keepOriginal,
                        onCheckedChange = { on -> store.set { it.copy(keepOriginal = on) } })
                }
                row(Icons.Rounded.DeleteSweep, words.clearStorage,
                    words.clearStorageNote(Formatter.formatShortFileSize(context, kept)),
                    pressed = {
                        scope.launch {
                            kept = withContext(Dispatchers.IO) { Engine.clear(context); Engine.kept(context) }
                        }
                    })
            }

            Group(words.account) {
                val who = telegram
                row(Icons.Rounded.AccountCircle,
                    who?.name ?: words.t("Войти через Telegram", "Увійти через Telegram", "Sign in with Telegram"),
                    who?.username?.takeIf { it.isNotEmpty() }?.let { "@$it" },
                    pressed = { go("account") })
            }

            Group(words.t("Магазин", "Магазин", "Store")) {
                row(Icons.Rounded.GppMaybe, words.t("Показывать непроверенные приложения", "Показувати неперевірені застосунки",
                    "Show unreviewed apps"), words.t("отдельная вкладка с приложениями, которые ещё ждут проверки",
                    "окрема вкладка із застосунками, що ще чекають перевірки", "a tab of apps still waiting for review"),
                    pressed = { if (prefs.unverified) store.set { it.copy(unverified = false) } else choosing = "unverified" }) {
                    Switch(checked = prefs.unverified, onCheckedChange = { on ->
                        if (on) choosing = "unverified" else store.set { it.copy(unverified = false) }
                    })
                }
            }

            Group(words.about) {
                row(Icons.Rounded.Info, words.version(BuildConfig.VERSION_NAME) + " · основа: @narezany", "github.com/siggmaez/KitsuneT",
                    pressed = { Launch.link(context, "https://github.com/siggmaez/KitsuneT") })
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (choosing == "language") {
        Choice(words.language,
            listOf(Prefs.SYSTEM to words.languageSystem) + Strings.LANGUAGES,
            prefs.language, close = { choosing = "" }) { picked -> store.set { it.copy(language = picked) } }
    }
    if (choosing == "unverified") {
        AlertDialog(
            onDismissRequest = { choosing = "" },
            icon = { Icon(Icons.Rounded.GppMaybe, contentDescription = null) },
            title = { Text(words.t("Точно показывать?", "Точно показувати?", "Are you sure?")) },
            text = { Text(words.t("Непроверенные приложения ещё никто не смотрел. В них могут быть вирусы, слежка или что-то, что сломает телефон. Проверяйте автора и исходный код и ставьте только то, чему доверяете. Отклонённые заявки там не показываются.",
                "Неперевірені застосунки ще ніхто не дивився. У них можуть бути віруси, стеження чи щось, що зламає телефон. Перевіряйте автора й вихідний код і ставте лише те, чому довіряєте. Відхилені заявки там не показуються.",
                "Nobody has looked at unreviewed apps yet. They may carry malware, tracking or something that breaks the phone. Check the author and the source code, and install only what you trust. Rejected requests are never shown.")) },
            confirmButton = {
                TextButton(onClick = { store.set { it.copy(unverified = true) }; choosing = "" }) {
                    Text(words.t("Да, показывать", "Так, показувати", "Yes, show them"))
                }
            },
            dismissButton = { TextButton(onClick = { choosing = "" }) { Text(words.cancel) } },
        )
    }
    if (choosing == "theme") {
        Choice(words.theme,
            listOf(Prefs.SYSTEM to words.themeSystem, "light" to words.themeLight, "dark" to words.themeDark),
            prefs.theme, close = { choosing = "" }) { picked -> store.set { it.copy(theme = picked) } }
    }
}

@Composable
private fun Choice(title: String, options: List<Pair<String, String>>, chosen: String,
                   close: () -> Unit, pick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column {
                for ((value, label) in options) {
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected = value == chosen, onClick = { pick(value); close() })
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == chosen, onClick = { pick(value); close() })
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(LocalWords.current.cancel) } },
    )
}
