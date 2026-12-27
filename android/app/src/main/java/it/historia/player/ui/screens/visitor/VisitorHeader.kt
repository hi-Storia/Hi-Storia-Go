package it.historia.player.ui.screens.visitor

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuideNames
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.HiStoriaLogo
import it.historia.player.ui.components.LOGO_SPACE
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.LocalPressOrigin
import it.historia.player.ui.components.LocalTextLanguage
import it.historia.player.ui.components.dividerAfterLogo
import it.historia.player.ui.components.rememberLineSize
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen

/** Logo, bene culturale e scuola. Cinque tocchi sul logo aprono la gestione. */
@Composable
internal fun VisitorHeader(guide: AudioGuide, onOpenManagement: () -> Unit, modifier: Modifier = Modifier) {
    val landscape = LocalScreen.current.landscape
    val title = GuideNames.capitalize(guide.name)
    val words = remember(title) { title.split(' ', '\u00A0').filter { it.isNotEmpty() } }
    val largest = when {
        title.length > 60 -> 18f
        title.length > 34 -> if (landscape) 18f else 21f
        else -> if (landscape) 24f else 27f
    }
    val size = rememberLineSize(words, width = if (landscape) 160.dp else 222.dp, max = largest) {
        HiStoriaType.black(it, it * TITLE_LINE)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp + LocalEdges.current.start, top = 16.dp, end = 20.dp)
            .dividerAfterLogo(70.dp),
        horizontalArrangement = Arrangement.spacedBy(LOGO_SPACE),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(70.dp, 74.dp).tapsToManage(onOpenManagement)) {
            HiStoriaLogo(HiStoriaColors.LogoOnDark, 70.dp, 64.dp)
        }
        Column(Modifier.weight(1f).heightIn(min = 64.dp), verticalArrangement = Arrangement.Center) {
            // Il titolo e la scuola sono in italiano anche quando la visita non lo è.
            CompositionLocalProvider(LocalTextLanguage provides "it") {
                AppText(
                    text = title,
                    style = HiStoriaType.black(size, size * TITLE_LINE),
                    color = HiStoriaColors.White,
                    modifier = Modifier.semantics { heading() }
                )
                if (guide.school.isNotBlank()) {
                    AppText(
                        text = guide.school,
                        style = HiStoriaType.body(14f, 17f),
                        color = HiStoriaColors.Ice,
                        modifier = Modifier.padding(top = 4.dp),
                        balanced = true
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.tapsToManage(onOpen: () -> Unit): Modifier {
    val counter = remember { TapCounter() }
    val open by rememberUpdatedState(onOpen)
    val origin = LocalPressOrigin.current
    val coordinates = remember { Ref<LayoutCoordinates>() }
    return this
        .onGloballyPositioned { coordinates.value = it }
        .pointerInput(Unit) {
            detectTapGestures {
                if (counter.tap()) {
                    coordinates.value?.takeIf { it.isAttached }?.let { origin.record(it.boundsInRoot()) }
                    open()
                }
            }
        }
}

/** Cinque tocchi entro 2,2 secondi dal primo, come nelle versioni precedenti. */
internal class TapCounter(private val clock: () -> Long = SystemClock::uptimeMillis) {
    private var count = 0
    private var firstAt = 0L

    /** Vero al quinto tocco. */
    fun tap(): Boolean {
        val now = clock()
        if (count == 0 || now - firstAt > WINDOW_MS) {
            count = 0
            firstAt = now
        }
        count += 1
        if (count < TAPS) return false
        count = 0
        return true
    }

    private companion object {
        const val TAPS = 5
        const val WINDOW_MS = 2_200L
    }
}

private const val TITLE_LINE = 1.03f
