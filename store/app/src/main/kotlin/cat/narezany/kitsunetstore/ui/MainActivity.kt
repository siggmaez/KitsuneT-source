package cat.narezany.kitsunetstore.ui

import android.Manifest
import android.os.Build
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.Strings
import cat.narezany.kitsunetstore.data.Prefs
import cat.narezany.kitsunetstore.data.Store
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.platform.LocalFocusManager

@OptIn(ExperimentalLayoutApi::class)
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val prefs = Prefs.of(this)
        take(intent)
        setContent {
            val now by prefs.now.collectAsStateWithLifecycle()
            PatcherTheme(now) {
                CompositionLocalProvider(LocalWords provides Strings.of(now.language)) {
                    // where the person is, and where they came from: "" is the store's front page
                    var stack by rememberSaveable { mutableStateOf(listOf("")) }
                    var forward by remember { mutableStateOf(true) }
                    val go: (String) -> Unit = { forward = true; stack = stack + it }
                    val back: () -> Unit = { forward = false; stack = stack.dropLast(1).ifEmpty { listOf("") } }
                    val ask = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()) { }
                    LaunchedEffect(Unit) {
                        if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    BackHandler(stack.size > 1) { back() }
                    // a link from the site, or a notification: open where it points
                    val opening by Shelf.opening.collectAsStateWithLifecycle()
                    LaunchedEffect(opening) {
                        val where = opening ?: return@LaunchedEffect
                        Shelf.opening.value = null
                        if (stack.last() != where) go(where)
                    }
                    // a keyboard put away leaves nothing focused: otherwise it comes back by itself with the app
                    val focus = LocalFocusManager.current
                    val typing = WindowInsets.isImeVisible
                    LaunchedEffect(typing) { if (!typing) focus.clearFocus() }
                    val me by Store.me.collectAsStateWithLifecycle()
                    me?.takeIf { !it.nickSet }?.let { NickChooser(it) }
                    AnimatedContent(
                        targetState = stack.last(),
                        transitionSpec = {
                            if (forward) {
                                (slideInHorizontally { it / 6 } + fadeIn()) togetherWith fadeOut()
                            } else {
                                fadeIn() togetherWith (slideOutHorizontally { it / 6 } + fadeOut())
                            }
                        },
                        label = "screen",
                    ) { shown ->
                        val what = shown.substringBefore('/')
                        val which = shown.substringAfter('/', "")
                        when (what) {
                            "" -> HomeScreen(go)
                            "settings" -> SettingsScreen(back, go)
                            "account" -> AccountScreen(go, back)
                            "submit" -> SubmitScreen(back)
                            "admin" -> AdminScreen(back)
                            "app" -> AppScreen(which.toInt(), go, back)
                            "user" -> ProfileScreen(which, go, back)
                            "search" -> SearchScreen(go, back)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    /** https://margy.narez.xyz/app/12 and /u/nick are pages of the site and of the store alike. */
    private fun take(intent: Intent?) {
        intent?.getStringExtra("open")?.let { Shelf.opening.value = it }
        val link = intent?.data ?: return
        val parts = link.pathSegments
        if (parts.size >= 2) when (parts[0]) {
            "app" -> parts[1].toIntOrNull()?.let { Shelf.opening.value = "app/$it" }
            "u" -> Shelf.opening.value = "user/" + parts[1]
        }
    }

    override fun onResume() {
        super.onResume()
        Shelf.refresh(this)
        // coming back from the installer or from removing an app: look again
        Shelf.looked.value += 1
    }
}
