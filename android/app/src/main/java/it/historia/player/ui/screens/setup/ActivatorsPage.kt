package it.historia.player.ui.screens.setup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.historia.player.domain.project.AudioGuide
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.WedgeField
import it.historia.player.ui.components.Wedges
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

/** Quanti attivatori ha il modello: si contano toccandoli. */
@Composable
fun ActivatorsPage(
    guide: AudioGuide,
    touches: SharedFlow<Int>,
    movingWedges: Boolean,
    step: SentenceStep,
    edit: Edit
) {
    val screen = LocalScreen.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var count by rememberSaveable { mutableIntStateOf(guide.activatorCount) }
    var wedges by remember { mutableStateOf<WedgeField?>(null) }
    val flash = remember { Animatable(1f) }
    val change = { value: Int ->
        val next = value.coerceIn(0, MAX_ACTIVATORS)
        if (next != count) {
            count = next
            edit { setActivatorCount(next) }
        }
        if (screen.animated) {
            scope.launch {
                flash.snapTo(0f)
                flash.animateTo(1f, tween(FLASH_MS, easing = FLASH_EASING))
            }
        }
    }
    LaunchedEffect(touches) {
        // Vale il numero più alto sentito: si possono toccare in qualsiasi ordine, anche due volte.
        touches.collect { number -> change(maxOf(count, number)) }
    }
    StepLayout(
        background = HiStoriaColors.Night,
        color = HiStoriaColors.White,
        step = step,
        ready = count > 0,
        hint = "Il modello non è collegato? Aggiungili da qui, uno alla volta.",
        hintColor = HiStoriaColors.Ice,
        header = {
            AppText(
                text = "Tocca gli attivatori uno per uno",
                style = HiStoriaType.black(37f, 37f),
                color = HiStoriaColors.White,
                modifier = Modifier
                    .padding(start = 20.dp + LocalEdges.current.start, top = 6.dp, end = 20.dp)
                    .semantics { heading() }
            )
            AppText(
                text = "Sono le parti lisce e nere del modello.",
                style = HiStoriaType.body(18f, 24f),
                color = HiStoriaColors.Ice,
                modifier = Modifier.padding(start = 20.dp + LocalEdges.current.start, top = 8.dp, end = 20.dp)
            )
        },
        behind = {
            wedges?.let { field ->
                Wedges(
                    field = field,
                    color = HiStoriaColors.WedgeOnNight,
                    moving = movingWedges,
                    modifier = Modifier.graphicsLayer {
                        // A ogni tocco gli spicchi scattano verso il numero.
                        val zoom = 1.3f - 0.3f * flash.value
                        transformOrigin = TransformOrigin(field.centerX / field.width, field.centerY / field.height)
                        scaleX = zoom
                        scaleY = zoom
                        alpha = 0.3f + 0.7f * flash.value
                    }
                )
            }
        }
    ) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        val center = coordinates.boundsInRoot().center
                        val root = coordinates.findRootCoordinates().size
                        wedges = with(density) {
                            WedgeField(
                                centerX = center.x.toDp().value,
                                centerY = center.y.toDp().value,
                                width = root.width.toDp().value,
                                height = root.height.toDp().value,
                                clearX = 158f,
                                clearY = if (screen.landscape) 130f else 172f,
                                count = 72,
                                seed = 7
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // Una cifra è alta tre quarti del suo corpo; con due serve più larghezza.
                val size = minOf(if (count > 9) 236f else 340f, maxHeight.value * 0.95f, maxWidth.value * 0.95f)
                AppText(
                    text = count.toString(),
                    style = HiStoriaType.black(size, size, tracking = -0.08f),
                    color = if (count > 0) HiStoriaColors.White else HiStoriaColors.Yellow,
                    modifier = Modifier
                        .offset(y = (-0.025f * size).dp)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = if (count == 1) "1 attivatore" else "$count attivatori"
                        },
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp + contentEdge(),
                        end = 20.dp + LocalEdges.current.end,
                        bottom = if (screen.landscape) 20.dp else 0.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (count > 0) {
                    Box(Modifier.weight(1f)) { CountPill("Uno in meno") { change(count - 1) } }
                }
                Box(Modifier.weight(1f)) { CountPill("Uno in più") { change(count + 1) } }
            }
        }
    }
}

@Composable
private fun CountPill(text: String, onClick: () -> Unit) {
    Pill(
        text = text,
        style = PillStyle.OutlineLight,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        size = 18f,
        line = 22f,
        minHeight = 52.dp,
        sidePadding = 8.dp
    )
}

private const val MAX_ACTIVATORS = 99
private const val FLASH_MS = 500
private val FLASH_EASING = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1f)
