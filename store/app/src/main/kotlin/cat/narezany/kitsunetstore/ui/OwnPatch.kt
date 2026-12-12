package cat.narezany.kitsunetstore.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.narezany.kitsunetstore.core.Patch
import cat.narezany.kitsunetstore.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Updating an app with a .mpatch file the person has. The patch says which apk it is for
 * (its size and sha256), so the store finds that app among the installed ones by itself;
 * only when none matches is the person asked to point at the apk.
 */
object OwnPatch {

    sealed class State {
        data object Idle : State()
        data class Working(val what: String, val done: Long, val of: Long) : State()
        /** No installed app is the one the patch is for: the person may pick the apk. */
        data object NeedBase : State()
        data class Ready(val apk: File, val app: String) : State()
        data class Failed(val why: String) : State()
    }

    val state = MutableStateFlow<State>(State.Idle)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var stop = false

    private fun room(context: Context) = File(context.getExternalFilesDir(null) ?: context.filesDir, "own")
    private fun patchFile(context: Context) = File(room(context), "own.mpatch")

    fun cancel() { stop = true; state.value = State.Idle }

    /** The person picked a .mpatch file. */
    fun picked(context: Context, uri: Uri, words: Strings) {
        val app = context.applicationContext
        stop = false
        scope.launch {
            try {
                state.value = State.Working(words.t("Читаю патч", "Читаю патч", "Reading the patch"), 0, 0)
                val patch = patchFile(app)
                patch.parentFile?.mkdirs()
                copy(app, uri, patch)
                val about = Patch.about(patch)
                state.value = State.Working(words.t("Ищу приложение для патча", "Шукаю застосунок для патча",
                    "Looking for the app the patch is for"), 0, 0)
                val found = installedBase(app, about)
                if (found == null) { state.value = State.NeedBase; return@launch }
                make(app, found.first, found.second, about, words)
            } catch (cancelled: Patch.Cancelled) {
                state.value = State.Idle
            } catch (failed: Throwable) {
                state.value = State.Failed(failed.message ?: failed.toString())
            }
        }
    }

    /** The person pointed at the apk the patch is for. */
    fun pickedBase(context: Context, uri: Uri, words: Strings) {
        val app = context.applicationContext
        stop = false
        scope.launch {
            try {
                val patch = patchFile(app)
                val about = Patch.about(patch)
                val base = File(room(app), "base.apk")
                state.value = State.Working(words.t("Копирую apk", "Копіюю apk", "Copying the apk"), 0, about.baseSize)
                copy(app, uri, base)
                state.value = State.Working(words.t("Проверяю apk", "Перевіряю apk", "Checking the apk"), 0, base.length())
                if (base.length() != about.baseSize || Patch.sha256(base, { stop }) { seen ->
                        state.value = State.Working(words.t("Проверяю apk", "Перевіряю apk", "Checking the apk"), seen, base.length())
                    } != about.baseSha256) {
                    base.delete()
                    state.value = State.Failed(words.t("Этот apk не тот, для которого сделан патч",
                        "Цей apk не той, для якого зроблено патч", "This is not the apk the patch was made for"))
                    return@launch
                }
                make(app, base, base.name, about, words)
                base.delete()
            } catch (cancelled: Patch.Cancelled) {
                state.value = State.Idle
            } catch (failed: Throwable) {
                state.value = State.Failed(failed.message ?: failed.toString())
            }
        }
    }

    /** An installed app whose apk is the patch's base: its file and its name. */
    private fun installedBase(context: Context, about: Patch.About): Pair<File, String>? {
        val pm = context.packageManager
        for (info in pm.getInstalledApplications(0)) {
            val apk = File(info.sourceDir ?: continue)
            if (!apk.canRead() || apk.length() != about.baseSize) continue
            if (Patch.sha256(apk, { stop }) == about.baseSha256) return apk to pm.getApplicationLabel(info).toString()
        }
        return null
    }

    private fun make(context: Context, base: File, name: String, about: Patch.About, words: Strings) {
        val made = File(context.getExternalFilesDir(null) ?: context.filesDir, "made")
        made.mkdirs()
        val out = File(made, "own-" + about.resultSha256.take(12) + ".apk")
        val title = words.t("Собираю обновление", "Збираю оновлення", "Making the update")
        Patch.apply(base, patchFile(context), out, { stop }) { done, of -> state.value = State.Working(title, done, of) }
        state.value = State.Working(words.t("Проверяю результат", "Перевіряю результат", "Checking the result"), 0, out.length())
        if (out.length() != about.resultSize || Patch.sha256(out, { stop }) != about.resultSha256) {
            out.delete()
            throw Patch.Refused(words.t("Собранный apk не совпал с патчем", "Зібраний apk не збігся з патчем",
                "The made apk does not match the patch"))
        }
        patchFile(context).delete()
        state.value = State.Ready(out, name)
    }

    private fun copy(context: Context, uri: Uri, to: File) {
        val input = context.contentResolver.openInputStream(uri) ?: throw Patch.Refused("the file could not be opened")
        input.use { from -> to.outputStream().use { from.copyTo(it, 1 shl 16) } }
    }

    fun done() {
        (state.value as? State.Ready)?.apk?.delete()
        state.value = State.Idle
    }
}

/** The dialogs of an own patch; gives back what the settings row does when pressed. */
@Composable
fun ownPatchHost(): () -> Unit {
    val context = LocalContext.current
    val words = LocalWords.current
    val now by OwnPatch.state.collectAsStateWithLifecycle()
    val pickPatch = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) OwnPatch.picked(context, uri, words)
    }
    val pickBase = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) OwnPatch.pickedBase(context, uri, words) else OwnPatch.cancel()
    }

    val title = words.t("Свой патч", "Свій патч", "Own patch")
    when (val s = now) {
        OwnPatch.State.Idle -> {}
        is OwnPatch.State.Working -> AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Rounded.Build, null) },
            title = { Text(title) },
            text = {
                Column {
                    Text(s.what)
                    Spacer(Modifier.height(12.dp))
                    if (s.of > 0) LinearProgressIndicator(progress = { (s.done.toFloat() / s.of).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { OwnPatch.cancel() }) { Text(words.cancel) } },
        )
        OwnPatch.State.NeedBase -> AlertDialog(
            onDismissRequest = { OwnPatch.cancel() },
            title = { Text(title) },
            text = { Text(words.t("На телефоне нет приложения, для которого сделан этот патч. Выберите исходный apk вручную.",
                "На телефоні немає застосунку, для якого зроблено цей патч. Виберіть вихідний apk вручну.",
                "No installed app is the one this patch was made for. Pick the original apk yourself.")) },
            confirmButton = { TextButton(onClick = { pickBase.launch(arrayOf("*/*")) }) {
                Text(words.t("Выбрать apk", "Вибрати apk", "Pick apk")) } },
            dismissButton = { TextButton(onClick = { OwnPatch.cancel() }) { Text(words.cancel) } },
        )
        is OwnPatch.State.Ready -> AlertDialog(
            onDismissRequest = { OwnPatch.done() },
            title = { Text(title) },
            text = { Text(words.t("Обновление для «${s.app}» собрано и проверено.",
                "Оновлення для «${s.app}» зібрано й перевірено.", "The update for “${s.app}” is made and checked.")) },
            confirmButton = { TextButton(onClick = {
                if (Launch.canInstall(context)) Launch.install(context, s.apk) else Launch.allowInstalls(context)
            }) { Text(words.t("Установить", "Встановити", "Install")) } },
            dismissButton = { TextButton(onClick = { OwnPatch.done() }) { Text(words.t("Закрыть", "Закрити", "Close")) } },
        )
        is OwnPatch.State.Failed -> AlertDialog(
            onDismissRequest = { OwnPatch.cancel() },
            title = { Text(title) },
            text = { Text(words.t("Не получилось: ", "Не вийшло: ", "Did not work: ") + s.why) },
            confirmButton = { TextButton(onClick = { OwnPatch.cancel() }) { Text("OK") } },
        )
    }
    return { pickPatch.launch(arrayOf("*/*")) }
}
