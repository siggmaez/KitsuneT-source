package cat.narezany.kitsunetstore.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.data.AppCard
import cat.narezany.kitsunetstore.data.Person
import cat.narezany.kitsunetstore.data.Prefs
import cat.narezany.kitsunetstore.data.Store
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(go: (String) -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val me by Store.me.collectAsStateWithLifecycle()
    val fresh by Shelf.fresh.collectAsStateWithLifecycle()
    val looked by Shelf.looked.collectAsStateWithLifecycle()
    val self by Shelf.self.collectAsStateWithLifecycle()
    val selfUpdate by Shelf.selfUpdate.collectAsStateWithLifecycle()
    val behaviour = TopAppBarDefaults.pinnedScrollBehavior()

    val prefs by Prefs.of(context).now.collectAsStateWithLifecycle()
    val unread by Shelf.unread.collectAsStateWithLifecycle()
    // KitsuStore's own apps first; the whole store, and for those who asked the unreviewed, a tap away
    var scope by rememberSaveable { mutableStateOf("margy") }
    if ((scope == "unverified" || scope == "plugins_unverified") && !prefs.unverified) scope = "all"
    val pluginScope = scope == "plugins" || scope == "plugins_unverified"
    var plugins by remember { mutableStateOf<List<PluginCard>?>(null) }
    var apps by remember { mutableStateOf<List<AppCard>?>(null) }
    var failed by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(scope, fresh) {
        loading = true
        try {
            if (pluginScope) {
                plugins = null
                plugins = Store.io { Plugins.list(verified = scope == "plugins") }
            } else apps = Store.io { Store.apps(context, scope, "") }
            failed = ""
        } catch (failure: Store.Failure) {
            failed = failure.message ?: ""
        } catch (failure: Exception) {
            if (failure is kotlinx.coroutines.CancellationException) throw failure
            failed = words.t("Каталог плагинов сейчас не читается", "Каталог плагінів зараз не читається",
                "The plugin catalogue cannot be read now")
        }
        loading = false
    }
    // new messages are looked for while the front page is open
    LaunchedEffect(me?.person?.nick) {
        while (me != null) {
            try {
                Shelf.unread.value = Store.io { Store.unread(context) }
            } catch (ignored: Store.Failure) {
            }
            delay(20_000)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(behaviour.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("KitsuStore", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { go("search") }) {
                        Icon(Icons.Rounded.Search, contentDescription = words.t("Поиск", "Пошук", "Search"))
                    }
                    if (me != null) IconButton(onClick = { go("chats") }) {
                        val waiting = unread.first + unread.second
                        BadgedBox(badge = { if (waiting > 0) Badge { Text(waiting.toString()) } }) {
                            Icon(Icons.Rounded.MailOutline, contentDescription = words.t("Сообщения", "Повідомлення", "Messages"))
                        }
                    }
                    IconButton(onClick = { go("account") }) {
                        val who = me
                        if (who != null) Avatar(who.person, 32.dp)
                        else Icon(Icons.Rounded.AccountCircle, contentDescription = words.account)
                    }
                    FilledTonalIconButton(onClick = { go("settings") }, modifier = Modifier.padding(end = 8.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = words.settings)
                    }
                },
                scrollBehavior = behaviour,
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = inner.calculateTopPadding() + 4.dp,
                bottom = inner.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val newer = self
            if (newer != null) {
                item {
                    Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Roundel(Icons.Rounded.SystemUpdate,
                                    container = MaterialTheme.colorScheme.tertiary,
                                    content = MaterialTheme.colorScheme.onTertiary)
                                Spacer(Modifier.width(16.dp))
                                Text(words.patcherUpdateTitle(newer.version),
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(words.pick(newer.notes).ifEmpty { words.patcherUpdateText },
                                style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(16.dp))
                            val progress = selfUpdate
                            if (progress != null) {
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            } else {
                                Button(onClick = {
                                    if (Launch.canInstall(context)) Shelf.updateSelf(context, newer)
                                    else Launch.allowInstalls(context)
                                }) { Text(words.update) }
                            }
                        }
                    }
                }
            }

            item {
                val scopes = buildList {
                    add("margy" to "KitsuStore")
                    add("all" to words.t("Все", "Усі", "All"))
                    add("plugins" to words.t("Плагины", "Плагіни", "Plugins"))
                    if (prefs.unverified) {
                        add("unverified" to words.t("Непроверенные", "Неперевірені", "Unreviewed"))
                        add("plugins_unverified" to words.t("Непроверенные плагины", "Неперевірені плагіни", "Unreviewed plugins"))
                    }
                }
                // five tabs do not fit side by side on a phone: a row of chips that scrolls
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(scopes, key = { it.first }) { (key, label) ->
                        androidx.compose.material3.FilterChip(selected = scope == key, onClick = { scope = key },
                            label = { Text(label, maxLines = 1) })
                    }
                }
            }
            if (scope == "unverified") {
                item { UnverifiedWarning() }
            }
            if (scope == "plugins_unverified") {
                item { UnverifiedPluginsWarning() }
            }
            if (pluginScope) {
                val list = plugins
                if (list == null && failed.isEmpty()) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (list != null && list.isEmpty() || list == null && failed.isNotEmpty()) item {
                    Text(if (failed.isNotEmpty()) failed else words.t("Здесь пока нет плагинов", "Тут поки немає плагінів",
                        "No plugins here yet"), style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), textAlign = TextAlign.Center)
                }
                if (list != null) items(list, key = { "plugin:" + it.id }) { PluginRow(it) }
            }
            if (!pluginScope && loading && apps == null) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            val shown = apps
            if (!pluginScope && (shown == null && failed.isNotEmpty() || shown != null && shown.isEmpty())) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(when {
                            failed.isNotEmpty() -> failed
                            else -> words.nothingYet
                        }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (failed.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = { Shelf.refresh(context, lists = true) }) { Text(words.retry) }
                        }
                    }
                }
            }
            if (!pluginScope && shown != null) {
                items(shown, key = { it.id }) { card ->
                    AppRow(card, looked, open = { go("app/" + card.id) })
                }
            }
            if (scope == "all") item(key = "community") { CommunityApps(verified = true) }
            if (scope == "unverified") item(key = "community-waiting") { CommunityApps(verified = false) }
            if (scope == "margy") {
                item {
                    Card(
                        onClick = { Launch.link(context, "https://github.com/siggmaez/KitsuneT") },
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Roundel(Icons.AutoMirrored.Rounded.Send,
                                container = MaterialTheme.colorScheme.secondary,
                                content = MaterialTheme.colorScheme.onSecondary, size = 48.dp)
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(words.channelTitle, style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold)
                                Text(words.channelText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** An app in a list: its icon and name, who made it, how it is rated, and whether it is on the phone. */
@Composable
fun AppRow(card: AppCard, looked: Int, open: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val installed = remember(card.packageName, looked) {
        try {
            context.packageManager.getPackageInfo(card.packageName, 0)
            true
        } catch (gone: PackageManager.NameNotFoundException) {
            false
        }
    }
    Card(
        onClick = open,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ModIcon(card.icon, 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(card.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (card.official) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Verified, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
                Text(card.author.display, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                val summary = words.pick(card.summaryTr)
                if (summary.isNotEmpty()) {
                    Text(summary, style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (card.ratings > 0) RatingShort(card.rating)
                    if (card.version.isNotEmpty()) Pill(card.version, MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurfaceVariant)
                    if (installed) Pill(words.t("установлено", "встановлено", "installed"),
                        MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

/** What an unreviewed app is: nobody has looked at it yet. */
@Composable
fun UnverifiedWarning() {
    val words = LocalWords.current
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(words.t("Эти приложения ещё никто не проверял. В них может быть что угодно, вплоть до вирусов: ставьте только то, чему доверяете.",
                "Ці застосунки ще ніхто не перевіряв. У них може бути що завгодно, аж до вірусів: ставте лише те, чому довіряєте.",
                "Nobody has reviewed these apps yet. They could contain anything, malware included: install only what you trust."),
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
