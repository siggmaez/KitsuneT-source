package cat.narezany.kitsunetstore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.data.TgAuth
import kotlinx.coroutines.launch

/** The account: signing in through the Telegram bot, and out again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(go: (String) -> Unit, back: () -> Unit) {
    val words = LocalWords.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val who by TgAuth.who.collectAsStateWithLifecycle()
    var signing by remember { mutableStateOf(false) }
    var trouble by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { TgAuth.load(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(words.account) },
                navigationIcon = {
                    IconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = words.back)
                    }
                },
            )
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val now = who
            Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(96.dp),
                tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            if (now != null) {
                Text(now.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (now.username.isNotEmpty()) Text("@" + now.username, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(24.dp))
                Button(modifier = Modifier.fillMaxWidth().height(56.dp), onClick = { go("submit") }) {
                    Text(words.t("Выложить плагин или приложение", "Викласти плагін чи застосунок", "Publish a plugin or an app"))
                }
                Spacer(Modifier.height(8.dp))
                if (isAdmin()) {
                    Button(modifier = Modifier.fillMaxWidth().height(56.dp), onClick = { go("admin") }) {
                        Text(words.t("Админка: проверка", "Адмінка: перевірка", "Admin: review queue"))
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(onClick = { scope.launch { TgAuth.signOut(context) } }) {
                    Text(words.t("Выйти", "Вийти", "Sign out"))
                }
            } else {
                Text(when {
                    signing -> words.t("Нажмите в боте «Да, это я» и вернитесь сюда", "Натисніть у боті «Да, это я» і поверніться сюди",
                        "Confirm in the bot and come back")
                    trouble -> words.t("Не получилось, попробуйте ещё раз", "Не вийшло, спробуйте ще раз", "It did not work, try again")
                    else -> words.t("Вход через Telegram, по желанию", "Вхід через Telegram, за бажанням", "Sign in with Telegram, if you like")
                }, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                if (signing) CircularProgressIndicator()
                else Button(modifier = Modifier.fillMaxWidth().height(56.dp), onClick = {
                    scope.launch {
                        signing = true
                        trouble = false
                        trouble = !TgAuth.signIn(context)
                        signing = false
                    }
                }) { Text(words.t("Войти через Telegram", "Увійти через Telegram", "Sign in with Telegram")) }
            }
        }
    }
}
