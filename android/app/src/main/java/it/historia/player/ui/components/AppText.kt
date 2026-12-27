package it.historia.player.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import it.historia.player.ui.theme.styledText
import kotlin.math.ceil
import kotlin.math.floor

/** La lingua dei testi di una pagina, se non è quella del telefono. */
val LocalTextLanguage = staticCompositionLocalOf<String?> { null }

/** Il testo dell'app: con gli spazi e i caratteri giusti, allineato al verso della pagina. */
@Composable
fun AppText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    align: TextAlign = startAlign(),
    balanced: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null
) {
    val language = LocalTextLanguage.current
    val lines = remember { Ref<TextLayoutResult>() }
    BasicText(
        text = remember(text, style, language) { styledText(text, style, language = language) },
        modifier = modifier.tightLines(style.lineHeight, lines),
        style = style.copy(
            color = color,
            textAlign = align,
            lineBreak = if (balanced) LineBreak.Heading else LineBreak.Paragraph
        ),
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        maxLines = maxLines,
        onTextLayout = {
            lines.value = it
            onTextLayout?.invoke(it)
        }
    )
}

/**
 * Con righe strette Compose rimette sopra e sotto al testo lo spazio tolto alle lettere: per l'arabo
 * è più di una riga intera. Qui l'altezza torna quella delle righe e le lettere possono sporgere,
 * come nel disegno. [lines] va riempito mentre il testo si misura.
 */
internal fun Modifier.tightLines(lineHeight: TextUnit, lines: Ref<TextLayoutResult>): Modifier {
    return layout { measurable, constraints ->
        val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val excess = lines.value?.let { text.height - it.lineCount * linePx(lineHeight) }?.coerceAtLeast(0) ?: 0
        layout(text.width, constraints.constrainHeight(text.height - excess)) {
            text.place(0, -(excess + 1) / 2)
        }
    }
}

/** L'altezza vera di una riga: il sistema la arrotonda in su. */
private fun Density.linePx(lineHeight: TextUnit): Int = ceil(lineHeight.toPx()).toInt()

/** L'inizio riga della pagina, anche quando il testo è scritto nell'altro verso. */
@Composable
fun startAlign(): TextAlign {
    return if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left
}

/**
 * Il corpo più grande, fra [min] e [max], con cui [text] sta in [width] × [height] andando a capo
 * solo tra una parola e l'altra. [style] dà lo stile per ogni corpo provato.
 */
@Composable
fun rememberFittedSize(
    text: String,
    width: Dp,
    height: Dp,
    max: Float,
    min: Float = 20f,
    style: (Float) -> TextStyle
): Float {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    return remember(text, width, height, max, min, density) {
        val maxWidth = with(density) { width.roundToPx() }
        val maxHeight = with(density) { height.toPx() }
        largestFitting(min.toInt(), max.toInt()) { size ->
            val tried = style(size.toFloat())
            measurer.fits(styledText(text, tried), tried, maxWidth, maxHeight, density.linePx(tried.lineHeight))
        }.toFloat()
    }
}

/** Il corpo più grande, fino a [max], con cui ciascuna delle righe date sta intera in [width]. */
@Composable
fun rememberLineSize(
    lines: List<String>,
    width: Dp,
    max: Float,
    min: Float = 14f,
    style: (Float) -> TextStyle
): Float {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    return remember(lines, width, max, min, density) {
        val available = with(density) { width.toPx() }
        val probe = style(max)
        val widest = lines.maxOfOrNull { line ->
            measurer.measure(styledText(line, probe), probe, softWrap = false, maxLines = 1).size.width
        } ?: 0
        if (widest == 0) max else floor(minOf(max, max * available / widest)).coerceAtLeast(min)
    }
}

/** Ricerca binaria del valore più alto che va bene; se nessuno va bene resta il minimo. */
internal fun largestFitting(min: Int, max: Int, fits: (Int) -> Boolean): Int {
    var low = min
    var high = max.coerceAtLeast(min)
    while (low < high) {
        val middle = (low + high + 1) / 2
        if (fits(middle)) low = middle else high = middle - 1
    }
    return low
}

private fun TextMeasurer.fits(
    text: AnnotatedString,
    style: TextStyle,
    maxWidth: Int,
    maxHeight: Float,
    linePx: Int
): Boolean {
    if (maxWidth <= 0) return false
    val result = measure(text, style, constraints = Constraints(maxWidth = maxWidth))
    if (result.lineCount * linePx > maxHeight + 1f) return false
    return (0 until result.lineCount - 1).all { line ->
        val end = result.getLineEnd(line)
        end >= text.length || isBreakPoint(text.text, end)
    }
}

/** Vero se tra il carattere prima di [index] e quello dopo si può andare a capo senza spezzare una parola. */
internal fun isBreakPoint(text: String, index: Int): Boolean {
    if (index <= 0 || index >= text.length) return true
    val before = text[index - 1]
    val after = text[index]
    if (before.breaksLine() || after.breaksLine()) return true
    if (before == '-' || before == '/' || before == '\u2013' || before == '\u2014') return true
    // Cinese, giapponese e thai vanno a capo anche senza spazi.
    return before.breaksAnywhere() || after.breaksAnywhere()
}

private fun Char.breaksLine(): Boolean = isWhitespace() && this != '\u00A0'

private fun Char.breaksAnywhere(): Boolean {
    return this in '\u2E80'..'\uD7FF' || this in '\uF900'..'\uFAFF' || this in '\u0E00'..'\u0E7F'
}
