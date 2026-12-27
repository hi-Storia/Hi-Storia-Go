package it.historia.player.ui.theme

import android.provider.Settings
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Lo schermo nelle unità del disegno (360 × 720 in verticale, 720 × 360 in orizzontale). */
@Immutable
data class ScreenLayout(
    val width: Dp,
    val height: Dp,
    val landscape: Boolean,
    /** Falso se nelle impostazioni di Android le animazioni sono spente. */
    val animated: Boolean
)

val LocalScreen = staticCompositionLocalOf { ScreenLayout(360.dp, 720.dp, landscape = false, animated = true) }

/**
 * Tema dell'app. Le schermate sono disegnate su una misura sola: qui la densità viene scalata
 * perché 1 dp valga una unità del disegno, su telefoni piccoli, grandi e tablet. La dimensione
 * del testo scelta in Android resta rispettata (vedi [DesignDensity]).
 */
@Composable
fun HiStoriaTheme(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val width = with(density) {
            (constraints.maxWidth - bars.getLeft(this, direction) - bars.getRight(this, direction)).toDp()
        }
        val height = with(density) {
            (constraints.maxHeight - bars.getTop(this) - bars.getBottom(this)).toDp()
        }
        val landscape = constraints.maxWidth > constraints.maxHeight
        val scale = designScale(width.value, height.value, landscape)
        val resolver = LocalContext.current.contentResolver
        val animated = remember(resolver) {
            Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }
        val screen = remember(width, height, landscape, scale, animated) {
            ScreenLayout(width / scale, height / scale, landscape, animated)
        }
        CompositionLocalProvider(
            LocalDensity provides DesignDensity(
                density.density * scale,
                density.fontScale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
            ),
            LocalScreen provides screen,
            LocalIndication provides PressIndication,
            content = content
        )
    }
}

/**
 * Chi ha scelto in Android un testo più grande lo trova più grande dove serve, cioè nei testi
 * piccoli. Dai titoli in su le lettere sono già enormi: ingrandirle ancora spezzerebbe le parole.
 */
internal data class DesignDensity(override val density: Float, override val fontScale: Float) : Density {
    override fun TextUnit.toDp(): Dp {
        val size = value
        return when {
            size <= SMALL_TEXT -> size * fontScale
            size >= LARGE_TEXT -> size
            else -> SMALL_TEXT * fontScale + (size - SMALL_TEXT) * middleSlope
        }.dp
    }

    override fun Dp.toSp(): TextUnit {
        val size = value
        return when {
            size <= SMALL_TEXT * fontScale -> size / fontScale
            size >= LARGE_TEXT -> size
            else -> SMALL_TEXT + (size - SMALL_TEXT * fontScale) / middleSlope
        }.sp
    }

    private val middleSlope: Float get() = (LARGE_TEXT - SMALL_TEXT * fontScale) / (LARGE_TEXT - SMALL_TEXT)

    private companion object {
        const val SMALL_TEXT = 20f
        const val LARGE_TEXT = 40f
    }
}

/** Quante volte le unità del disegno entrano nello spazio disponibile, barre di sistema escluse. */
internal fun designScale(widthDp: Float, heightDp: Float, landscape: Boolean): Float {
    val fit = if (landscape) minOf(widthDp / 720f, heightDp / 360f) else minOf(widthDp / 360f, heightDp / 720f)
    return fit.coerceIn(MIN_SCALE, MAX_SCALE)
}

private const val MIN_SCALE = 0.85f
private const val MAX_SCALE = 1.6f
private const val MIN_FONT_SCALE = 0.85f
private const val MAX_FONT_SCALE = 1.3f

/** Il segno del dito su tutto ciò che si preme, e il bordo di chi arriva da tastiera o interruttori. */
private object PressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 1

    private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private var pressed = false
        private var focused = false

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> pressed = true
                        is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                        is FocusInteraction.Focus -> focused = true
                        is FocusInteraction.Unfocus -> focused = false
                    }
                    invalidateDraw()
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (pressed) drawRect(HiStoriaColors.Night.copy(alpha = 0.16f))
            if (focused) {
                val line = 3.dp.toPx()
                border(HiStoriaColors.Night, line, inset = 0f)
                border(HiStoriaColors.FocusRing, line, inset = line)
            }
        }

        private fun ContentDrawScope.border(color: Color, line: Float, inset: Float) {
            val half = inset + line / 2f
            drawRect(
                color = color,
                topLeft = Offset(half, half),
                size = Size(size.width - 2f * half, size.height - 2f * half),
                style = Stroke(line)
            )
        }
    }
}
