package cat.narezany.kitsunetstore.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import cat.narezany.kitsunetstore.core.Patch
import cat.narezany.kitsunetstore.data.Net
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** A KitsuneT plugin (.mtp) as the plugin catalogue lists it. */
data class PluginCard(
    val id: String, val name: String, val version: String, val author: String, val about: String,
    val url: String, val sha256: String, val size: Long, val verified: Boolean,
)

/**
 * KitsuneT's plugins, kept on KitsuneT's Cloudflare Worker. Every version of a plugin carries its
 * own "reviewed" mark: «Плагины» lists the newest reviewed version of each, «Непроверенные плагины»
 * (seen only by those who turned on unreviewed apps) the plugins whose newest version is not
 * reviewed yet.
 */
object Plugins {

    const val SERVER = "https://kitsunet-badges.sonic-nurali.workers.dev"
    const val MOD_PACKAGE = "com.zhiliaoapp.musically"

    fun list(verified: Boolean): List<PluginCard> {
        val text = Net.text(SERVER + "/plugins?verified=" + (if (verified) "1" else "0"))
            ?: throw java.io.IOException("no catalogue")
        return parse(text, SERVER + "/", null).filter { it.verified == verified }
    }

    /** [forced]: a catalogue with no "verified" field takes this for every plugin. */
    fun parse(text: String, base: String, forced: Boolean?): List<PluginCard> {
        val list = JSONObject(text).optJSONArray("plugins") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i ->
            val o = list.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optString("url")
            if (o.optString("id").isEmpty() || url.isEmpty() || o.optString("sha256").length != 64) return@mapNotNull null
            val absolute = if (url.startsWith("https://")) url else java.net.URI(base).resolve(url).toString()
            if (!absolute.startsWith("https://")) return@mapNotNull null
            PluginCard(o.getString("id"), o.optString("name", o.getString("id")), o.optString("version"),
                o.optString("author"), o.optString("about"), absolute, o.getString("sha256").lowercase(),
                o.optLong("size"), forced ?: o.optBoolean("verified", false))
        }
    }

    /** Fetches a plugin, checks it against its hash and hands it to KitsuneT to install. */
    fun install(context: Context, plugin: PluginCard) {
        val folder = File(context.getExternalFilesDir(null) ?: context.filesDir, "made")
        folder.mkdirs()
        val file = File(folder, plugin.id.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".mtp")
        Net.file(plugin.url, file, plugin.size, { false }) { _, _ -> }
        if (Patch.sha256(file) != plugin.sha256) {
            file.delete()
            throw Patch.Refused("the plugin did not arrive whole")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val open = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(Intent(open).setPackage(MOD_PACKAGE))
        } catch (noMod: android.content.ActivityNotFoundException) {
            context.startActivity(Intent.createChooser(open, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

@Composable
fun UnverifiedPluginsWarning() {
    val words = LocalWords.current
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(words.t("Эти плагины ещё никто не проверял. Плагин работает внутри TikTok и видит то же, что и мод: ставьте только то, чему доверяете.",
                "Ці плагіни ще ніхто не перевіряв. Плагін працює всередині TikTok і бачить те саме, що й мод: ставте лише те, чому довіряєте.",
                "Nobody has reviewed these plugins. A plugin runs inside TikTok and sees what the mod sees: install only what you trust."),
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun PluginRow(plugin: PluginCard) {
    val words = LocalWords.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf("") }
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Roundel(Icons.Rounded.Extension)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(plugin.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(plugin.version, plugin.author).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (plugin.about.isNotEmpty()) Text(plugin.about, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (said.isNotEmpty()) Text(said, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.width(12.dp))
            if (busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            else FilledTonalButton(onClick = {
                busy = true
                said = ""
                scope.launch {
                    val failure = withContext(Dispatchers.IO) {
                        try { Plugins.install(context, plugin); null } catch (e: Throwable) { e }
                    }
                    busy = false
                    if (failure != null) said = words.t("Не получилось скачать плагин", "Не вдалося завантажити плагін",
                        "Could not fetch the plugin")
                }
            }) { Text(words.install) }
        }
    }
}
