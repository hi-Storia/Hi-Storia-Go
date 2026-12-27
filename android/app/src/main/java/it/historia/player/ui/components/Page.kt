package it.historia.player.ui.components

import android.app.Activity
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import it.historia.player.ui.theme.LocalScreen

/**
 * Spazio occupato ai lati da fotocamera e barre di sistema. Strisce e righe arrivano fino al bordo
 * dello schermo, il loro testo no.
 */
@Immutable
data class PageEdges(val start: Dp = 0.dp, val end: Dp = 0.dp)

val LocalEdges = compositionLocalOf { PageEdges() }

/**
 * Una pagina: riempie lo schermo di [background] e dice al contenuto quanto stare lontano dai lati.
 * [behindNext] è il colore che resta sotto alla pagina successiva mentre si apre.
 */
@Composable
fun PageFrame(
    background: Color,
    modifier: Modifier = Modifier,
    behindNext: Color = background,
    content: @Composable BoxScope.() -> Unit
) {
    val stage = LocalStage.current
    SideEffect { stage.background = behindNext }
    SystemBarIcons(dark = behindNext.luminance() > DARK_ICONS_FROM)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val left = with(density) { bars.getLeft(this, direction).toDp() }
    val right = with(density) { bars.getRight(this, direction).toDp() }
    val edges = if (direction == LayoutDirection.Rtl) PageEdges(right, left) else PageEdges(left, right)
    CompositionLocalProvider(LocalEdges provides edges) {
        Box(modifier.fillMaxSize().background(background), content = content)
    }
}

/** Orologio e batteria si leggono su ogni fondo. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

/** Tiene il contenuto sotto la barra di stato, sopra quella di navigazione e sopra la tastiera. */
@Composable
fun Modifier.pageInsets(): Modifier = windowInsetsPadding(
    WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.ime)
        .only(WindowInsetsSides.Vertical)
)

/**
 * La colonna di sinistra in orizzontale: in alto dove si è, in basso il tasto per andare avanti.
 * Se lo spazio non basta scorre quello che sta in alto, e il tasto resta intero.
 */
@Composable
fun SideColumn(footer: @Composable () -> Unit, top: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.width(302.dp + LocalEdges.current.start).fillMaxHeight()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), content = top)
        if (!keyboardLeavesLessThan(200.dp)) footer()
    }
}

/**
 * Vero se sopra la tastiera resta meno di [room]. Lo spazio è allora del campo in cui si scrive, e
 * il tasto in fondo alla pagina aspetta che la tastiera si chiuda.
 */
@Composable
fun keyboardLeavesLessThan(room: Dp): Boolean {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val height = LocalScreen.current.height
    val crowded by remember(ime, density, height, room) {
        derivedStateOf {
            val keyboard = with(density) { ime.getBottom(this).toDp() }
            keyboard > 0.dp && height - keyboard < room
        }
    }
    return crowded
}

/**
 * Il palco delle pagine. Quando [page] cambia, quella nuova si apre dall'elemento appena premuto:
 * la striscia, o la riga, diventa lo schermo. Sotto resta il colore della pagina di prima.
 */
@Composable
fun PageStage(page: Any, content: @Composable () -> Unit) {
    val memory = remember { StageMemory() }
    val origin = LocalPressOrigin.current
    val animated = LocalScreen.current.animated
    key(page) {
        val under = remember { memory.background }
        val from = remember { origin.take() }
        val opening = remember { Animatable(if (under == null || !animated) 1f else 0f) }
        val touchableFrom = remember { if (under == null) 0L else SystemClock.uptimeMillis() + OPENING_MS }
        LaunchedEffect(Unit) { opening.animateTo(1f, tween(OPENING_MS, easing = OPENING_EASING)) }
        Box(
            Modifier
                .fillMaxSize()
                .background(under ?: Color.Transparent)
                .ignoreTouchesUntil(touchableFrom)
                .drawWithContent {
                    val progress = opening.value
                    val start = from ?: Rect(0f, size.height * 0.4f, size.width * 0.9f, size.height * 0.6f)
                    clipRect(
                        left = start.left * (1f - progress),
                        top = start.top * (1f - progress),
                        right = start.right + (size.width - start.right) * progress,
                        bottom = start.bottom + (size.height - start.bottom) * progress
                    ) {
                        this@drawWithContent.drawContent()
                    }
                }
        ) {
            CompositionLocalProvider(LocalStage provides memory, content = content)
        }
    }
}

internal class StageMemory {
    /** Colore della pagina che si vede; `null` prima della prima. */
    var background: Color? = null
}

private val LocalStage = staticCompositionLocalOf { StageMemory() }

/**
 * Mentre la pagina si apre i tocchi non contano: il sesto tocco sul logo, o un doppio tocco, non
 * deve premere quello che è appena comparso sotto il dito.
 */
private fun Modifier.ignoreTouchesUntil(time: Long): Modifier = pointerInput(time) {
    awaitPointerEventScope {
        // Conta l'ora del tocco: Compose avvia questo blocco solo quando arriva il primo.
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val early = event.changes.any { it.uptimeMillis < time }
            if (early) event.changes.forEach { it.consume() }
        } while (early)
    }
}

private const val OPENING_MS = 440

/** Da questa luminosità in su le icone nere si leggono meglio di quelle bianche. */
private const val DARK_ICONS_FROM = 0.18f
private val OPENING_EASING = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
