package it.historia.player.ui.screens.management

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.historia.player.data.util.SerialLog
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.contentEnd
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.theme.HiStoriaColors
import kotlinx.coroutines.flow.StateFlow

/** Le righe scambiate con la scheda, dal vivo: la più recente è in fondo, e si apre lì. */
@Composable
fun SerialMonitorPage(serialLog: StateFlow<SerialLog>, back: String, onBack: () -> Unit) {
    val log by serialLog.collectAsStateWithLifecycle()
    SettingsPage(back = back, onBack = onBack, title = "Monitor seriale", scroll = null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(HiStoriaColors.DeepInk),
            contentPadding = PaddingValues(start = contentStart(), top = 12.dp, end = contentEnd()),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.Top)
        ) {
            // Il margine in fondo fa da àncora: finché si vede, le righe nuove spingono in su le
            // altre. Scorrendo in su sparisce, e quello che si sta leggendo resta fermo.
            item(key = "fine") { Spacer(Modifier.height(9.dp)) }
            items(log.lines.size, key = { log.numberOf(log.lines.lastIndex - it) }) { fromLast ->
                SerialLine(log.lines[log.lines.lastIndex - fromLast])
            }
        }
    }
}

@Composable
private fun SerialLine(line: String) {
    BasicText(
        text = line,
        style = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            color = colorOf(line)
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Quello che scrive la scheda, quello che fa il telefono sul filo, e quello che non è andato. */
private fun colorOf(line: String): Color = when {
    line.startsWith("ERR:") -> HiStoriaColors.LightOff
    line.startsWith("USB:") -> HiStoriaColors.LightOn
    else -> HiStoriaColors.Ice
}
