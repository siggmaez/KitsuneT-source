package cat.narezany.kitsunetstore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cat.narezany.kitsunetstore.Strings
import cat.narezany.kitsunetstore.data.Badge
import cat.narezany.kitsunetstore.data.Person
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** The store's words: there are many of them and they are said once each, so they live where they are said. */
fun Strings.t(ru: String, uk: String, en: String) = when (code) {
    "ru" -> ru
    "uk" -> uk
    else -> en
}

fun when_(seconds: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(seconds * 1000))

private fun colour(hex: String, fallback: Color): Color = try {
    Color(0xFF000000 or hex.trim('#').toLong(16))
} catch (bad: Exception) {
    fallback
}

/** A person's picture, or the first letter of their name on a round patch. */
@Composable
fun Avatar(person: Person, size: Dp) {
    val letter = @Composable {
        Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center) {
            Text(person.display.take(1).uppercase().ifEmpty { "M" },
                style = if (size >= 64.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
        }
    }
    if (person.avatar.isEmpty()) letter()
    else Picture(person.avatar, Modifier.size(size).clip(CircleShape), most = 256, placeholder = letter)
}

/**
 * A badge as MargyT shows it: its white picture painted in the badge's
 * colour, or MargyT's note in that colour when it has no picture. Pressed,
 * it says what it is.
 */
@Composable
fun BadgeIcon(badge: Badge, size: Dp = 18.dp) {
    val words = LocalWords.current
    var telling by remember { mutableStateOf(false) }
    val paint = colour(badge.colour, Mint)
    @Composable
    fun drawn(at: Dp, modifier: Modifier) {
        if (badge.image.isNotEmpty()) {
            Picture(badge.image, modifier.size(at), most = 192, crop = false,
                tint = if (badge.colour.isNotEmpty()) paint else null, placeholder = { Box(modifier.size(at)) })
        } else {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = paint, modifier = modifier.size(at))
        }
    }
    drawn(size, Modifier.clip(CircleShape).clickable { telling = true })
    if (telling) {
        AlertDialog(
            onDismissRequest = { telling = false },
            icon = { drawn(56.dp, Modifier) },
            title = { Text(words.pick(badge.title)) },
            text = words.pick(badge.text).takeIf { it.isNotEmpty() }?.let { said -> { Text(said) } },
            confirmButton = { TextButton(onClick = { telling = false }) { Text("OK") } },
        )
    }
}

/** The project's mint, for a badge that names no colour of its own. */
private val Mint = Color(0xFF8DD1B0)

/** A name with the badges after it. */
@Composable
fun NameLine(person: Person, big: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(person.display, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (person.badges.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (badge in person.badges.take(if (big) 8 else 4)) BadgeIcon(badge, if (big) 32.dp else 22.dp)
            }
        }
    }
}

/** A rating in little room: one star and the number, 4.5 or 5. */
@Composable
fun RatingShort(value: Double, count: Int = 0) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(3.dp))
        val shown = if (value % 1.0 < 0.05 || value % 1.0 > 0.95) "%.0f".format(value) else "%.1f".format(value)
        Text(shown + if (count > 0) " ($count)" else "", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Five stars; [pick] makes them pressable. */
@Composable
fun Stars(value: Double, size: Dp = 16.dp, pick: ((Int) -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (n in 1..5) {
            val full = value >= n - 0.25
            Icon(if (full) Icons.Rounded.Star else Icons.Rounded.StarBorder, contentDescription = null,
                tint = if (full) Color(0xFFFFB300) else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(size).let { m -> if (pick != null) m.clip(CircleShape).clickable { pick(n) } else m }
                    .padding(if (pick != null) 2.dp else 0.dp))
        }
    }
}

/** Does [work], and says what went wrong if the server refused it. */
fun kotlinx.coroutines.CoroutineScope.act(context: android.content.Context, work: suspend () -> Unit) = launch {
    try {
        work()
    } catch (failure: cat.narezany.kitsunetstore.data.Store.Failure) {
        android.widget.Toast.makeText(context, failure.message, android.widget.Toast.LENGTH_LONG).show()
    }
}
