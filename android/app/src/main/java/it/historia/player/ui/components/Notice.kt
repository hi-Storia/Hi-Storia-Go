package it.historia.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType

/** Qualcosa che non è andato, da dire a chi gestisce nella pagina in cui si trova. */
@Immutable
class Notice(val text: String, val onDismiss: () -> Unit)

val LocalNotice = staticCompositionLocalOf<Notice?> { null }

/** Una striscia sopra i tasti: resta finché non la si legge e la si chiude, o si cambia pagina. */
@Composable
fun NoticeStrip(modifier: Modifier = Modifier) {
    val notice = LocalNotice.current ?: return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(HiStoriaColors.Night)
            .heightIn(min = 56.dp)
            .padding(start = 20.dp + LocalEdges.current.start, end = LocalEdges.current.end),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(
            text = notice.text,
            style = HiStoriaType.body(16f, 21f, weight = 600),
            color = HiStoriaColors.White,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Assertive }
        )
        TextAction("Chiudi", notice.onDismiss, color = HiStoriaColors.White)
    }
}
