package cat.narezany.kitsunetstore.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

/**
 * The little of Markdown that an app's description and its release notes
 * need: headings, lists, quotes, code, bold, italics, strikes and links.
 * Drawn as one text, so it can be cut to a few lines like any other.
 */
@Composable
fun Markdown(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyLarge,
             maxLines: Int = Int.MAX_VALUE) {
    val colours = MaterialTheme.colorScheme
    val shaped = remember(text, colours) { markdown(text, colours.primary, colours.onSurfaceVariant, colours.surfaceContainerHighest) }
    Text(shaped, modifier = modifier, style = style, maxLines = maxLines,
        overflow = TextOverflow.Clip)
}

private val INLINE = Regex(
    """\*\*(.+?)\*\*|__(.+?)__|~~(.+?)~~|`([^`]+)`|\[([^\]]+)]\(([^)\s]+)\)|(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*|(?<![\w_])_(?!\s)(.+?)(?<!\s)_|(https?://[^\s)]+)""")

fun markdown(source: String, link: Color, quiet: Color, shade: Color): AnnotatedString = buildAnnotatedString {
    val linkStyle = TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline))
    val code = SpanStyle(fontFamily = FontFamily.Monospace, background = shade)

    fun inline(line: String) {
        var at = 0
        for (match in INLINE.findAll(line)) {
            append(line.substring(at, match.range.first))
            val g = match.groupValues
            when {
                g[1].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { inline(g[1]) }
                g[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { inline(g[2]) }
                g[3].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { inline(g[3]) }
                g[4].isNotEmpty() -> withStyle(code) { append(g[4]) }
                g[5].isNotEmpty() -> withLink(LinkAnnotation.Url(g[6], linkStyle)) { append(g[5]) }
                g[7].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { inline(g[7]) }
                g[8].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { inline(g[8]) }
                g[9].isNotEmpty() -> withLink(LinkAnnotation.Url(g[9], linkStyle)) { append(g[9]) }
            }
            at = match.range.last + 1
        }
        append(line.substring(at))
    }

    val lines = source.replace("\r\n", "\n").trimEnd().split('\n')
    var fenced = false
    var first = true
    for (raw in lines) {
        if (raw.trimStart().startsWith("```")) {
            fenced = !fenced
            continue
        }
        if (!first) append('\n')
        first = false
        if (fenced) {
            withStyle(code) { append(raw) }
            continue
        }
        val line = raw.trimEnd()
        val heading = Regex("^(#{1,6})\\s+(.*)$").find(line)
        val bullet = Regex("^(\\s*)[-*+]\\s+(.*)$").find(line)
        val numbered = Regex("^(\\s*)(\\d+)[.)]\\s+(.*)$").find(line)
        when {
            heading != null -> {
                val level = heading.groupValues[1].length
                withStyle(SpanStyle(fontWeight = FontWeight.Bold,
                    fontSize = when (level) { 1 -> 1.4.em; 2 -> 1.25.em; 3 -> 1.1.em; else -> 1.em })) {
                    inline(heading.groupValues[2])
                }
            }
            line.startsWith(">") -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = quiet)) {
                append("▍ ")
                inline(line.removePrefix(">").trimStart())
            }
            Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(line.trim()) -> withStyle(SpanStyle(color = quiet)) { append("――――――") }
            bullet != null -> {
                append("    ".repeat(bullet.groupValues[1].length / 2))
                append("•  ")
                inline(bullet.groupValues[2])
            }
            numbered != null -> {
                append("    ".repeat(numbered.groupValues[1].length / 2))
                append(numbered.groupValues[2] + ".  ")
                inline(numbered.groupValues[3])
            }
            else -> inline(line)
        }
    }
}
