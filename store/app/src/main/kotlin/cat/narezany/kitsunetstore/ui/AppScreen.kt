package cat.narezany.kitsunetstore.ui

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.data.AppButton
import cat.narezany.kitsunetstore.data.AppFull
import cat.narezany.kitsunetstore.data.Versions
import cat.narezany.kitsunetstore.work.Engine
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.vector.ImageVector
import cat.narezany.kitsunetstore.data.Comment
import cat.narezany.kitsunetstore.data.Prefs
import cat.narezany.kitsunetstore.data.Standing
import cat.narezany.kitsunetstore.data.Store
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppScreen(id: Int, go: (String) -> Unit, back: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me by Store.me.collectAsStateWithLifecycle()
    val looked by Shelf.looked.collectAsStateWithLifecycle()
    val fresh by Shelf.fresh.collectAsStateWithLifecycle()
    val prefs by Prefs.of(context).now.collectAsStateWithLifecycle()
    var app by remember { mutableStateOf<AppFull?>(null) }
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var failed by remember { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    var popup by remember { mutableStateOf<AppButton?>(null) }
    var versions by remember { mutableStateOf(false) }
    var top by remember { mutableStateOf(true) }
    var removing by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    val judge = rememberJudge { reload += 1; Shelf.fresh.value += 1 }

    LaunchedEffect(id, fresh, me?.person?.nick, reload) {
        try {
            app = Store.io { Store.app(context, id) }
        } catch (failure: Store.Failure) {
            failed = failure.message ?: ""
        }
    }
    LaunchedEffect(id, fresh, me?.person?.nick, top) {
        try {
            comments = Store.io { Store.comments(context, id, top) }
        } catch (ignored: Store.Failure) {
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(app?.card?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = words.back)
                    }
                },
                actions = {
                    if (app?.canEdit == true) {
                        IconButton(onClick = { go("edit/$id") }) {
                            Icon(Icons.Rounded.Edit, contentDescription = words.t("Изменить", "Змінити", "Edit"))
                        }
                    }
                },
            )
        },
    ) { inner ->
        val full = app
        if (full == null) {
            Column(Modifier.fillMaxSize().padding(inner).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (failed.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                else Text(failed, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        val card = full.card
        val mod = remember(full) { full.mod() }
        // updates follow the stable releases; a newer beta is offered beside them, never instead
        val stable = remember(mod, looked) { Standing.of(context, mod, false) }
        val standing = remember(stable) { if (stable.latest == null) Standing.of(context, mod, true) else stable }
        val release = standing.latest
        val newerBeta = remember(mod, release) {
            mod.latest(true)?.takeIf { it.beta && release != null && Versions.compare(it.version, release.version) > 0 }
        }
        val description = words.pick(full.descriptionTr).ifEmpty { words.pick(card.summaryTr) }

        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // the cover, with the icon over its lower edge
            Box(Modifier.fillMaxWidth()) {
                if (card.cover.isNotEmpty()) {
                    Picture(card.cover, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(28.dp)),
                        most = 1280)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ModIcon(card.icon, 88.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(card.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f, fill = false))
                        if (card.official) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.Verified, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    // who made it; their page is a tap away
                    Row(Modifier.clip(RoundedCornerShape(12.dp))
                        .let { if (card.author.nick.isNotEmpty()) it.clickableRow { go("user/" + card.author.nick) } else it }
                        .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(card.author, 24.dp)
                        Spacer(Modifier.width(8.dp))
                        NameLine(card.author)
                    }
                    Text(standingText(words, standing), style = MaterialTheme.typography.bodyMedium,
                        color = if (standing.outdated) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (card.ratings > 0) {
                    Stars(card.rating)
                    Text("%.1f · %d".format(card.rating, card.ratings), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (release != null) Pill(release.version, MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.onPrimaryContainer)
                if (release?.beta == true) Pill(words.betaTag, MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer)
                if (full.license.isNotEmpty()) Pill(full.license, MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (card.status != "approved") {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(when (card.status) {
                        "pending" -> if (full.canEdit) words.t("Заявка ждёт проверки", "Заявка чекає перевірки", "Waiting for review")
                            else words.t("Это приложение ещё никто не проверял. В нём может быть что угодно, вплоть до вирусов.",
                                "Цей застосунок ще ніхто не перевіряв. У ньому може бути що завгодно, аж до вірусів.",
                                "Nobody has reviewed this app yet. It could contain anything, malware included.")
                        "rejected" -> words.t("Заявка отклонена", "Заявку відхилено", "Rejected")
                        else -> words.t("Скрыто", "Приховано", "Hidden")
                    } + if (full.note.isNotEmpty()) ": " + full.note else "",
                        color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(16.dp))
                }
            }

            // the admin sees all of it, and decides here
            if (me?.admin == true) {
                Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(words.t("Админ", "Адмін", "Admin") + " · " + statusWord(words, card.status) +
                            if (full.note.isNotEmpty()) ": " + full.note else "", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (card.status != "approved") Button(onClick = { judge("/admin/apps/$id", "approve") }) {
                                Text(words.t("Одобрить", "Схвалити", "Approve"))
                            }
                            if (card.status == "pending") OutlinedButton(onClick = { judge("/admin/apps/$id", "reject") }) {
                                Text(words.t("Отклонить", "Відхилити", "Reject"))
                            }
                            if (card.status == "approved") OutlinedButton(onClick = { judge("/admin/apps/$id", "hide") }) {
                                Text(words.t("Скрыть", "Приховати", "Hide"))
                            }
                            FilledTonalButton(onClick = { judge("/admin/apps/$id", if (card.official) "unofficial" else "official") }) {
                                Text(if (card.official) words.t("Убрать из Margy", "Прибрати з Margy", "Not Margy")
                                else words.t("В Margy", "До Margy", "Make Margy"))
                            }
                        }
                        for (waiting in full.releases.filter { it.status == "pending" }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(waiting.version + if (waiting.beta) " · beta" else "", modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge)
                                TextButton(onClick = { Launch.link(context, waiting.release.apkUrl) }) { Text("apk") }
                                Button(onClick = { judge("/admin/releases/${waiting.id}", "approve") }) {
                                    Text(words.t("Выпустить", "Випустити", "Release"))
                                }
                                TextButton(onClick = { judge("/admin/releases/${waiting.id}", "reject") }) { Text("✕") }
                            }
                        }
                    }
                }
            }

            if (release == null) {
                Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Roundel(Icons.Rounded.Schedule)
                        Spacer(Modifier.width(16.dp))
                        Text(words.noRelease, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            } else {
                InstallPanel(mod, standing)
            }

            if (newerBeta != null) {
                Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Roundel(Icons.Rounded.Science, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(words.t("Бета ", "Бета ", "Beta ") + newerBeta.version,
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(words.t("для тех, кто поддержал Margy", "для тих, хто підтримав Margy",
                                    "for those who support Margy"), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        val betaNotes = words.pick(newerBeta.notes)
                        if (betaNotes.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Markdown(betaNotes, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(enabled = !Engine.busy, onClick = { Engine.start(context, mod, newerBeta) }) {
                            Text(words.t("Скачать бету ", "Завантажити бету ", "Get beta ") + newerBeta.version)
                        }
                    }
                }
            }

            // the description: three lines fading out, the rest a tap away
            if (description.isNotEmpty()) {
                Card(onClick = { reading = true }, shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text(words.t("Описание", "Опис", "About"), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Box {
                            Markdown(description, maxLines = 3)
                            val back = MaterialTheme.colorScheme.surfaceContainerHigh
                            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                                0.35f to back.copy(alpha = 0f), 1f to back)))
                        }
                        Text(words.t("Читать полностью", "Читати повністю", "Read more"),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // the source first, then whatever buttons the author added
            val links = buildList {
                if (full.git.isNotEmpty()) add(AppButton(words.t("Исходный код", "Вихідний код", "Source code"), full.git, ""))
                addAll(full.buttons)
            }
            if (links.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (button in links) {
                        OutlinedButton(onClick = {
                            if (button.url.isNotEmpty()) Launch.link(context, button.url) else popup = button
                        }) {
                            Icon(buttonIcon(button), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(button.title)
                        }
                    }
                }
            }

            // every version there is, to have one that is not the newest
            val approved = full.releases.filter { it.status == "approved" }
            if (approved.size > 1) {
                TextButton(onClick = { versions = !versions }) {
                    Text(words.t("Все версии", "Усі версії", "All versions") + " (${approved.size})")
                }
                if (versions) Group {
                    for (one in approved) {
                        row(null, one.version + if (one.beta) " · beta" else "",
                            Formatter.formatShortFileSize(context, one.release.resultSize),
                            pressed = { if (!Engine.busy) Engine.start(context, mod, one.release) }) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                        }
                    }
                }
            }

            if (release != null) {
                Group {
                    if (!release.whole) {
                        row(Icons.Rounded.Android, words.original, release.baseName)
                        row(Icons.Rounded.Healing, words.patch, Formatter.formatShortFileSize(context, release.patchSize))
                    }
                    row(Icons.Rounded.Inventory2, words.finishedApk,
                        Formatter.formatShortFileSize(context, release.resultSize))
                }
                val notes = words.pick(release.notes)
                if (notes.isNotEmpty()) {
                    Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Text(words.whatsNew, style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Markdown(notes)
                        }
                    }
                }
            }

            // ratings and comments
            Text(words.t("Отзывы", "Відгуки", "Reviews"), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            val mine = full.myReview
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    when {
                        me == null -> {
                            Text(words.t("Войдите, чтобы оценить приложение и написать отзыв",
                                "Увійдіть, щоб оцінити застосунок і написати відгук",
                                "Sign in to rate the app and write a review"), style = MaterialTheme.typography.bodyLarge)
                            TextButton(onClick = { go("account") }, modifier = Modifier.padding(top = 4.dp)) {
                                Text(words.t("Войти", "Увійти", "Sign in"))
                            }
                        }
                        mine == null -> {
                            Text(words.t("Оцените приложение", "Оцініть застосунок", "Rate this app"),
                                style = MaterialTheme.typography.titleMedium)
                            Text(words.t("Оценка засчитается вместе с отзывом", "Оцінка зарахується разом із відгуком",
                                "The rating counts once the review is posted"), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            // a tap only picks the stars: nothing is sent until the review is
                            Stars(0.0, 36.dp) { stars -> go("review/$id/$stars") }
                        }
                        else -> {
                            Text(words.t("Ваш отзыв", "Ваш відгук", "Your review"), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Stars(mine.stars.toDouble(), 20.dp)
                            if (mine.text.isNotEmpty()) Text(mine.text, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 4.dp))
                            Row {
                                TextButton(onClick = { go("review/$id/${mine.stars}") }) {
                                    Text(words.t("Изменить", "Змінити", "Edit"))
                                }
                                TextButton(onClick = { removing = true }) { Text(words.remove) }
                            }
                        }
                    }
                }
            }
            if (removing && mine != null) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { removing = false },
                    title = { Text(words.t("Удалить ваш отзыв?", "Видалити ваш відгук?", "Delete your review?")) },
                    text = { Text(words.t("Оценка удалится вместе с ним.", "Оцінка видалиться разом із ним.",
                        "Your rating goes with it.")) },
                    confirmButton = {
                        TextButton(onClick = {
                            removing = false
                            scope.act(context) {
                                Store.io { Store.request(context, "DELETE", "/comments/${mine.id}") }
                                app = Store.io { Store.app(context, id) }
                                comments = Store.io { Store.comments(context, id, top) }
                            }
                        }) { Text(words.remove) }
                    },
                    dismissButton = { TextButton(onClick = { removing = false }) { Text(words.cancel) } },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = top, onClick = { top = true },
                    label = { Text(words.t("Популярные", "Популярні", "Top")) })
                FilterChip(selected = !top, onClick = { top = false },
                    label = { Text(words.t("Новые", "Нові", "Newest")) })
            }
            if (comments.isEmpty()) {
                Text(words.t("Пока никто ничего не написал", "Поки ніхто нічого не написав", "No comments yet"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            for (comment in comments) {
                CommentRow(comment, signed = me != null, open = { go("user/" + comment.author.nick) }, vote = { wanted ->
                    scope.act(context) {
                        val said = Store.io {
                            Store.request(context, "POST", "/comments/${comment.id}/vote", JSONObject().put("vote", wanted))
                        }
                        comments = comments.map {
                            if (it.id != comment.id) it
                            else it.copy(likes = said.optInt("likes"), dislikes = said.optInt("dislikes"), myVote = said.optInt("my_vote"))
                        }
                    }
                }, pin = {
                    scope.act(context) {
                        Store.io {
                            Store.request(context, "POST", "/comments/${comment.id}/pin", JSONObject().put("pinned", !comment.pinned))
                        }
                        comments = Store.io { Store.comments(context, id, top) }
                    }
                }, answer = { said ->
                    scope.act(context) {
                        Store.io { Store.request(context, "POST", "/comments/${comment.id}/reply", JSONObject().put("text", said)) }
                        comments = Store.io { Store.comments(context, id, top) }
                    }
                }, delete = {
                    scope.act(context) {
                        Store.io { Store.request(context, "DELETE", "/comments/${comment.id}") }
                        comments = comments.filter { it.id != comment.id }
                    }
                })
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
            }
            Spacer(Modifier.height(24.dp))
        }

        val shownPopup = popup
        if (shownPopup != null) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { popup = null },
                title = { Text(shownPopup.title) },
                text = { Markdown(shownPopup.text, Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { popup = null }) { Text("OK") } },
            )
        }

        if (reading) {
            Dialog(onDismissRequest = { reading = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { reading = false }) { Icon(Icons.Rounded.Close, contentDescription = null) }
                            Text(card.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                        Markdown(description,
                            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRow(comment: Comment, signed: Boolean, open: () -> Unit, vote: (Int) -> Unit, pin: () -> Unit,
                       delete: () -> Unit, answer: (String) -> Unit = {}) {
    var answering by remember { mutableStateOf(false) }
    val words = LocalWords.current
    var asking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Box(Modifier.clip(RoundedCornerShape(50)).clickableRow(open)) { Avatar(comment.author, 40.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (comment.pinned) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(words.t("Закреплено", "Закріплено", "Pinned"), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            NameLine(comment.author, modifier = Modifier.clickableRow(open))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (comment.stars > 0) Stars(comment.stars.toDouble(), 12.dp)
                Text(when_(comment.created), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
            // what the app's maker thought of it, apart from everybody's likes
            if (comment.makerVote != 0) {
                Row(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50))
                    .background(if (comment.makerVote > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (comment.makerVote > 0) "👍" else "👎", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(6.dp))
                    Text(if (comment.makerVote > 0) words.t("Понравилось автору", "Сподобалося автору", "The author liked this")
                    else words.t("Не понравилось автору", "Не сподобалося автору", "The author disliked this"),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (comment.makerVote > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (comment.canReply) TextButton(onClick = { answering = true }) {
                    Text(if (comment.reply == null) words.t("Ответить", "Відповісти", "Reply") else words.t("Изменить ответ", "Змінити відповідь", "Edit reply"),
                        style = MaterialTheme.typography.labelMedium)
                }
                for ((way, count) in listOf(1 to comment.likes, -1 to comment.dislikes)) {
                    val on = comment.myVote == way
                    Row(Modifier.clip(RoundedCornerShape(50)).clickableRow { if (signed) vote(if (on) 0 else way) }
                        .padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (way > 0) (if (on) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp)
                            else (if (on) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown),
                            contentDescription = null, modifier = Modifier.size(16.dp),
                            tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (count > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(count.toString(), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            val reply = comment.reply
            if (reply != null) {
                Column(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(reply.author, 22.dp)
                        Spacer(Modifier.width(8.dp))
                        NameLine(reply.author)
                    }
                    Text(words.t("Ответ разработчика · ", "Відповідь розробника · ", "Developer's reply · ") + when_(reply.created),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(reply.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (comment.canPin) {
            IconButton(onClick = pin) {
                Icon(if (comment.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin, contentDescription = null,
                    tint = if (comment.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (comment.canDelete) {
            IconButton(onClick = { asking = true }) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (answering) {
        var said by remember { mutableStateOf(comment.reply?.text ?: "") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { answering = false },
            title = { Text(words.t("Ответ на отзыв", "Відповідь на відгук", "Reply to the review")) },
            text = {
                androidx.compose.material3.OutlinedTextField(said, { said = it.take(1000) }, minLines = 3,
                    placeholder = { Text(words.t("Ответ увидят все, под отзывом", "Відповідь побачать усі, під відгуком",
                        "Everyone sees it under the review")) })
            },
            confirmButton = { TextButton(onClick = { answering = false; answer(said.trim()) }) {
                Text(if (said.isBlank() && comment.reply != null) words.t("Убрать ответ", "Прибрати відповідь", "Remove reply")
                else words.t("Ответить", "Відповісти", "Reply"))
            } },
            dismissButton = { TextButton(onClick = { answering = false }) { Text(words.cancel) } },
        )
    }
    if (asking) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(words.t("Удалить комментарий?", "Видалити коментар?", "Delete the comment?")) },
            confirmButton = { TextButton(onClick = { asking = false; delete() }) { Text(words.remove) } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(words.cancel) } },
        )
    }
}

/** The icon a button gets from where it leads. */
fun buttonIcon(button: AppButton): ImageVector {
    val url = button.url.lowercase()
    return when {
        url.isEmpty() -> Icons.Rounded.Info
        "t.me/" in url || url.startsWith("tg:") || "telegram" in url -> Icons.AutoMirrored.Rounded.Send
        "tiktok.com" in url -> Icons.Rounded.MusicNote
        "youtube.com" in url || "youtu.be" in url -> Icons.Rounded.PlayArrow
        "github.com" in url || "git." in url || "gitlab" in url || "codeberg" in url -> Icons.Rounded.Code
        else -> Icons.Rounded.Link
    }
}
