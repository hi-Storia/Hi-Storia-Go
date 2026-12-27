package it.historia.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import it.historia.player.domain.project.LevelScale
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Un valore su una scala: si vede subito mentre si regola, si salva appena ci si ferma. */
@Stable
class LevelState internal constructor(val scale: LevelScale, saved: Float) {
    /** Quello salvato, anche se cade tra due passi della scala: resta così finché non lo si sposta. */
    var value by mutableFloatStateOf(saved)
        private set
    val step: Int get() = scale.indexOf(value)

    /** Falso finché nessuno tocca il cursore: un valore fuori scala non va riscritto da solo. */
    internal var changed = false

    fun moveTo(step: Int) {
        val target = scale[step]
        if (target == value) return
        value = target
        changed = true
    }

    /** Il valore è cambiato altrove (lo dice la scheda, o un'altra pagina). */
    internal fun follow(saved: Float) {
        if (!changed) value = saved
    }
}

/** [owner] distingue un cursore da un altro: cambiandolo si riparte dal valore salvato. */
@Composable
fun rememberLevel(owner: Any, saved: Float, scale: LevelScale, onSave: (Float) -> Unit): LevelState {
    val level = remember(owner, scale) { LevelState(scale, saved) }
    val save by rememberUpdatedState(onSave)
    LaunchedEffect(level, saved) { level.follow(saved) }
    LaunchedEffect(level, level.value) {
        if (!level.changed) return@LaunchedEffect
        delay(SAVE_DELAY_MS)
        level.changed = false
        save(level.value)
    }
    DisposableEffect(level) {
        onDispose {
            if (level.changed) {
                level.changed = false
                save(level.value)
            }
        }
    }
    return level
}

/** Il cursore: una striscia piena fino al valore, con meno e più per i passi piccoli. */
@Composable
fun LevelBar(
    name: String,
    level: LevelState,
    text: (Float) -> String,
    modifier: Modifier = Modifier,
    /** Dopo ogni spostamento fatto da chi regola. */
    onMoved: () -> Unit = {}
) {
    val shown = text(level.value)
    val position = level.scale.positionOf(level.value)
    val lower = level.scale.below(level.value)
    val higher = level.scale.above(level.value)
    val moved by rememberUpdatedState(onMoved)
    fun move(step: Int?) {
        level.moveTo(step ?: return)
        moved()
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = contentEnd()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(54.dp)
                .background(HiStoriaColors.Ice)
                .pointerInput(level) {
                    detectTapGestures { move((it.x / size.width * level.scale.last).roundToInt()) }
                }
                .pointerInput(level) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        move((change.position.x / size.width * level.scale.last).roundToInt())
                    }
                }
                .focusable()
                .semantics(mergeDescendants = true) {
                    contentDescription = name
                    stateDescription = shown
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = position * level.scale.last,
                        range = 0f..level.scale.last.toFloat(),
                        steps = level.scale.last - 1
                    )
                    setProgress { target ->
                        move(target.roundToInt())
                        true
                    }
                }
        ) {
            LevelText(shown, HiStoriaColors.Night)
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .drawWithContent {
                        clipRect(right = size.width * position) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    .background(HiStoriaColors.Petrol)
            ) {
                LevelText(shown, HiStoriaColors.White)
            }
        }
        StepKey(Glyph.Minus, "$name, meno", enabled = lower != null) { move(lower) }
        StepKey(Glyph.Plus, "$name, più", enabled = higher != null) { move(higher) }
    }
}

@Composable
private fun LevelText(text: String, color: Color) {
    AppText(
        text = text,
        style = HiStoriaType.black(28f, 50f),
        color = color,
        modifier = Modifier.padding(start = contentStart()).clearAndSetSemantics { },
        maxLines = 1
    )
}

@Composable
private fun StepKey(glyph: Glyph, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(HiStoriaColors.Ice)
            .press(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description }
            .size(54.dp),
        contentAlignment = Alignment.Center
    ) {
        GlyphIcon(glyph, if (enabled) HiStoriaColors.Night else HiStoriaColors.Sky, size = 20.dp)
    }
}

private const val SAVE_DELAY_MS = 150L
