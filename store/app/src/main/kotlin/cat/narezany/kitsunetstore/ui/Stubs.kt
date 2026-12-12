package cat.narezany.kitsunetstore.ui

import androidx.compose.runtime.Composable
import cat.narezany.kitsunetstore.data.Me

/** Removed with the accounts and the admin screens; kept so the rest compiles until they are cut out. */
@Composable
fun rememberJudge(done: () -> Unit): (String, String) -> Unit = { _, _ -> }

fun statusWord(words: Any?, status: String): String = status

@Composable
fun NickChooser(me: Me) {}

@Composable
fun ProfileScreen(nick: String, go: (String) -> Unit, back: () -> Unit) {}
