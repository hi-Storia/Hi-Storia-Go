package it.historia.player.ui.screens.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.HiStoriaLogo
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.PageFrame
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.pageInsets
import it.historia.player.ui.components.press
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import kotlinx.coroutines.delay

/** Il primo avvio: una frase da completare, e il modo di ricevere un'audioguida già pronta. */
@Composable
fun EmptyPage(
    note: String,
    receiving: Boolean,
    onWhat: () -> Unit,
    onWho: () -> Unit,
    onLanguages: () -> Unit,
    onReceive: () -> Unit
) {
    val strips: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            QuestionStrip("che cosa?", HiStoriaColors.Yellow, onWhat, blinking = true)
            QuestionStrip("per chi?", HiStoriaColors.Ice, onWho)
            QuestionStrip("in che lingua?", HiStoriaColors.Sky, onLanguages)
        }
    }
    val title: @Composable (Float, Modifier) -> Unit = { size, modifier ->
        AppText(
            text = "Questa audioguida racconta",
            style = HiStoriaType.black(size, size * 0.9f, tracking = -0.05f),
            color = HiStoriaColors.Ink,
            modifier = modifier.semantics { heading() }
        )
    }
    val receive: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AppText(
                text = note,
                style = HiStoriaType.body(18f, 24f),
                color = HiStoriaColors.Muted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Pill(
                text = if (receiving) "Un attimo" else "Apri un progetto ricevuto",
                style = PillStyle.Outline,
                onClick = onReceive,
                modifier = Modifier.fillMaxWidth(),
                enabled = !receiving
            )
        }
    }
    PageFrame(HiStoriaColors.Paper) {
        val start = 20.dp + LocalEdges.current.start
        if (LocalScreen.current.landscape) {
            Row(Modifier.fillMaxSize().pageInsets()) {
                Column(
                    modifier = Modifier
                        .width(322.dp + LocalEdges.current.start)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = start, top = 16.dp, end = 8.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    HiStoriaLogo(HiStoriaColors.Petrol, 75.dp, 68.dp)
                    title(44f, Modifier)
                    receive(Modifier)
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { strips() }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().pageInsets()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight)
                        .padding(vertical = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        HiStoriaLogo(HiStoriaColors.Petrol, 75.dp, 68.dp, Modifier.padding(start = start))
                        title(58f, Modifier.padding(start = start, top = 30.dp, end = 20.dp, bottom = 16.dp))
                        strips()
                    }
                    receive(Modifier.padding(start = start, top = 24.dp, end = 20.dp + LocalEdges.current.end))
                }
            }
        }
    }
}

@Composable
private fun QuestionStrip(text: String, background: Color, onClick: () -> Unit, blinking: Boolean = false) {
    val landscape = LocalScreen.current.landscape
    Row(
        modifier = Modifier
            .background(background)
            .press(onClick = onClick)
            .heightIn(min = 76.dp)
            .padding(start = if (landscape) 20.dp else 20.dp + LocalEdges.current.start, end = 28.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        AppText(text, HiStoriaType.black(47f, 56f), HiStoriaColors.Night)
        if (blinking) BlinkingCursor()
    }
}

/** Il cursore di chi sta per scrivere: lampeggia per qualche secondo, poi resta acceso. */
@Composable
private fun BlinkingCursor() {
    val animated = LocalScreen.current.animated
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        repeat(BLINKS) {
            delay(BLINK_MS)
            visible = false
            delay(BLINK_MS)
            visible = true
        }
    }
    Box(
        Modifier
            .size(5.dp, 45.dp)
            .alpha(if (visible) 1f else 0f)
            .background(HiStoriaColors.Night)
    )
}

private const val BLINKS = 12
private const val BLINK_MS = 550L
