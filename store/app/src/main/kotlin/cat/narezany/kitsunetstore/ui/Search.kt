package cat.narezany.kitsunetstore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.data.AppCard
import cat.narezany.kitsunetstore.data.Person
import cat.narezany.kitsunetstore.data.Store
import kotlinx.coroutines.delay

/** Looking for an app or a person: a screen of its own, opened by the magnifier. */
@Composable
fun SearchScreen(go: (String) -> Unit, back: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val looked by Shelf.looked.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("all") }
    var apps by remember { mutableStateOf<List<AppCard>>(emptyList()) }
    var people by remember { mutableStateOf<List<Person>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    LaunchedEffect(query, kind) {
        val term = query.trim()
        if (term.isEmpty()) {
            apps = emptyList(); people = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        busy = true
        try {
            apps = if (kind != "people") Store.io { Store.apps(context, "all", term) } else emptyList()
            people = if (kind != "apps") Store.io { Store.people(context, term) } else emptyList()
        } catch (ignored: Store.Failure) {
        }
        busy = false
    }

    Scaffold(
        topBar = {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp, start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = words.back) }
                TextField(
                    value = query, onValueChange = { query = it.take(60) },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    singleLine = true, shape = RoundedCornerShape(28.dp),
                    placeholder = { Text(words.t("Приложение или человек", "Застосунок або людина", "An app or a person")) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Clear, contentDescription = null) } }
                    } else null,
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent),
                )
            }
        },
    ) { inner ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp,
            top = inner.calculateTopPadding() + 8.dp, bottom = inner.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((key, label) in listOf("all" to words.t("Всё", "Усе", "All"),
                            "apps" to words.t("Приложения", "Застосунки", "Apps"), "people" to words.t("Люди", "Люди", "People"))) {
                        FilterChip(selected = kind == key, onClick = { kind = key }, label = { Text(label) })
                    }
                }
            }
            if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (people.isNotEmpty()) {
                if (kind == "all") item { Heading(words.t("Люди", "Люди", "People")) }
                items(people.take(if (kind == "all") 5 else 30), key = { "u" + it.nick }) { person ->
                    Row(Modifier.fillMaxWidth().clickableRow { go("user/" + person.nick) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Avatar(person, 48.dp)
                        Spacer(Modifier.width(14.dp))
                        androidx.compose.foundation.layout.Column {
                            NameLine(person)
                            Text("@" + person.nick, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (apps.isNotEmpty()) {
                if (kind == "all") item { Heading(words.t("Приложения", "Застосунки", "Apps")) }
                items(apps, key = { "a" + it.id }) { card -> AppRow(card, looked, open = { go("app/" + card.id) }) }
            }
            if (!busy && query.isNotBlank() && apps.isEmpty() && people.isEmpty()) {
                item {
                    Text(words.t("Ничего не нашлось", "Нічого не знайшлося", "Nothing found"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp))
                }
            }
        }
    }
}

@Composable
private fun Heading(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
}
