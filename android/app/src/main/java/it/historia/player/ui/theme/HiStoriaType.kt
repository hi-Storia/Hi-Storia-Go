@file:OptIn(ExperimentalTextApi::class)

package it.historia.player.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import it.historia.player.R

/**
 * Inter variabile, in tre tagli ottici: più il testo è grande, più le lettere si stringono.
 * L'arabo ha il suo carattere, Noto Sans Arabic (vedi [styledText]).
 */
object HiStoriaFonts {
    private val WEIGHTS = listOf(400, 500, 600, 650, 700, 800, 850, 900)

    private val body = inter(opticalSize = 16f)
    private val title = inter(opticalSize = 22f)
    private val display = inter(opticalSize = 32f)

    val arabic = FontFamily(
        WEIGHTS.map { weight ->
            Font(
                resId = R.font.noto_sans_arabic_variable,
                weight = FontWeight(weight),
                variationSettings = FontVariation.Settings(FontVariation.weight(weight))
            )
        }
    )

    fun forSize(size: Float): FontFamily = when {
        size < 19f -> body
        size < 27f -> title
        else -> display
    }

    private fun inter(opticalSize: Float) = FontFamily(
        WEIGHTS.map { weight ->
            Font(
                resId = R.font.inter_variable,
                weight = FontWeight(weight),
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight),
                    FontVariation.Setting("opsz", opticalSize)
                )
            )
        }
    )
}

/** Gli stili dell'interfaccia. Le misure sono nelle unità del disegno (vedi `HiStoriaTheme`). */
object HiStoriaType {
    private const val BLACK_TRACKING = -0.045f

    /** Il nero di titoli, strisce e numeri. */
    fun black(size: Float, line: Float, tracking: Float = BLACK_TRACKING): TextStyle =
        style(size, line, 900, tracking)

    /** Voci di elenco e nomi. */
    fun strong(size: Float = 19f, line: Float = 23f, weight: Int = 850, tracking: Float = -0.035f): TextStyle =
        style(size, line, weight, tracking)

    /** Testo corrente. */
    fun body(size: Float = 17f, line: Float = 24f, weight: Int = 400, tracking: Float = -0.02f): TextStyle =
        style(size, line, weight, tracking)

    private fun style(size: Float, line: Float, weight: Int, tracking: Float) = TextStyle(
        fontFamily = HiStoriaFonts.forSize(size),
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.em,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None
        )
    )
}

/**
 * Rifinisce un testo per lo stile dato: l'arabo passa a Noto Sans Arabic senza spaziatura (le
 * lettere sono legate) e nei testi neri, molto stretti, gli spazi tra le parole restano leggibili.
 * [language] dice al lettore di schermo con che voce leggerlo.
 */
fun styledText(
    text: String,
    style: TextStyle,
    color: Color = Color.Unspecified,
    language: String? = null
): AnnotatedString {
    val black = (style.fontWeight?.weight ?: 400) >= 900
    val tracking = style.letterSpacing.value
    return AnnotatedString.Builder(text).apply {
        if (color != Color.Unspecified) addStyle(SpanStyle(color = color), 0, text.length)
        if (language != null) addStyle(SpanStyle(localeList = LocaleList(language)), 0, text.length)
        if (black) {
            text.forEachIndexed { index, char ->
                if (char == ' ' || char == '\u00A0') {
                    addStyle(SpanStyle(letterSpacing = (tracking + BLACK_WORD_SPACING).em), index, index + 1)
                }
            }
        }
        arabicRuns(text).forEach { range ->
            addStyle(
                SpanStyle(fontFamily = HiStoriaFonts.arabic, letterSpacing = 0.em),
                range.first,
                range.last + 1
            )
        }
    }.toAnnotatedString()
}

/** Tratti di testo in alfabeto arabo (arabo, persiano, urdu, pashto, sindhi), spazi interni compresi. */
internal fun arabicRuns(text: String): List<IntRange> {
    val runs = mutableListOf<IntRange>()
    var start = -1
    var end = -1
    text.forEachIndexed { index, char ->
        if (char.isArabic()) {
            if (start < 0) start = index
            end = index
        } else if (start >= 0 && !char.isWhitespace()) {
            runs += start..end
            start = -1
        }
    }
    if (start >= 0) runs += start..end
    return runs
}

internal fun Char.isArabic(): Boolean {
    return this in '\u0600'..'\u06FF' || this in '\u0750'..'\u077F' || this in '\u08A0'..'\u08FF' ||
        this in '\uFB50'..'\uFDFF' || this in '\uFE70'..'\uFEFE'
}

private const val BLACK_WORD_SPACING = 0.07f
