package it.historia.player.ui.screens.management

import android.os.SystemClock
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.historia.player.data.usb.UsbConnectionState
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.TwoChoices
import it.historia.player.ui.player.BoardDiagnostics
import it.historia.player.ui.player.EventCount
import it.historia.player.ui.player.NowPlaying
import it.historia.player.ui.player.PlayerUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/** Che cosa sta succedendo sul filo e nel telefono, per chi ripara. */
@Composable
fun DiagnosticsPage(
    startOnBoard: Boolean,
    state: PlayerUiState,
    diagnostics: StateFlow<BoardDiagnostics>,
    back: String,
    onBack: () -> Unit
) {
    var board by rememberSaveable { mutableStateOf(startOnBoard) }
    val events by diagnostics.collectAsStateWithLifecycle()
    val now by produceState(SystemClock.elapsedRealtime()) {
        while (true) {
            delay(1_000L)
            value = SystemClock.elapsedRealtime()
        }
    }
    SettingsPage(
        back = back,
        onBack = onBack,
        title = "Diagnostica",
        // L'altro elenco comincia dall'inizio.
        scroll = rememberSaveable(board, saver = ScrollState.Saver) { ScrollState(0) },
        header = {
            TwoChoices(
                first = "Scheda",
                second = "Telefono",
                firstSelected = board,
                onFirst = { board = true },
                onSecond = { board = false },
                modifier = Modifier.padding(bottom = 14.dp)
            )
        }
    ) {
        FactSheet(
            if (board) {
                boardFacts(events, state.needsPermission, now)
            } else {
                phoneFacts(events, state, now, rememberPhoneReadings())
            }
        )
    }
}

private fun boardFacts(events: BoardDiagnostics, needsPermission: Boolean, now: Long): List<Fact> {
    val connected = events.connection == UsbConnectionState.CONNECTED
    fun stale(atMs: Long?) = connected && (atMs == null || now - atMs > STALE_AFTER_MS)
    fun happened(count: EventCount) =
        if (count.count == 0) "0" else "${count.count}, ${PhoneStatus.ago(now, count.lastAtMs)}"
    return listOf(
        Fact(
            "Collegamento USB",
            when (events.connection) {
                UsbConnectionState.CONNECTED -> "attivo"
                UsbConnectionState.WAITING_PERMISSION -> "aspetta il permesso"
                UsbConnectionState.DISCONNECTED -> if (needsPermission) "senza permesso" else "assente"
            }
        ),
        Fact("Ultimo cambio", events.connectionChangedAtMs?.let { PhoneStatus.moment(it, now) } ?: "mai"),
        Fact("Dati ricevuti", PhoneStatus.size(events.byteCount)),
        Fact("Ultimo dato", PhoneStatus.ago(now, events.lastByteAtMs), stale(events.lastByteAtMs)),
        Fact("Ultima riga", PhoneStatus.ago(now, events.lastLineAtMs), stale(events.lastLineAtMs)),
        Fact("Ultima attesa a vuoto", PhoneStatus.ago(now, events.lastReadTimeoutAtMs)),
        Fact(
            "Riga a metà",
            if (events.partialLineLength == 0) "nessuna" else "${events.partialLineLength} caratteri"
        ),
        Fact(
            "Ultimo tocco",
            events.lastTouch?.let { "attivatore $it, ${PhoneStatus.ago(now, events.lastTouchAtMs)}" } ?: "nessuno"
        ),
        Fact(
            "Ultimo comando",
            if (events.lastCommand.isEmpty()) {
                "nessuno"
            } else {
                "${events.lastCommand}, ${PhoneStatus.ago(now, events.lastCommandAtMs)}"
            }
        ),
        Fact(
            "Ultimo evento",
            if (events.lastEvent.isEmpty()) {
                "nessuno"
            } else {
                "${events.lastEvent.replaceFirstChar { it.lowercase() }}, ${PhoneStatus.ago(now, events.lastEventAtMs)}"
            }
        ),
        Fact("Accensioni", happened(events.boots)),
        Fact("Scheda pronta", happened(events.ready)),
        Fact("Blocchi dei sensori", happened(events.freezes), events.freezes.count > 0),
        Fact("Riavvii dei sensori", happened(events.sensorRestarts)),
        Fact("Riavvii della scheda", happened(events.boardResets), events.boardResets.count > 0),
        Fact("Errori USB", happened(events.usbErrors), events.usbErrors.count > 0)
    )
}

private class PhoneReadings(val latest: PhoneReading, val cpuPercent: Int?)

@Composable
private fun rememberPhoneReadings(): PhoneReadings {
    val context = LocalContext.current
    val readings by produceState(PhoneReadings(PhoneStatus.read(context), null)) {
        while (true) {
            delay(CPU_WINDOW_MS)
            val next = PhoneStatus.read(context)
            value = PhoneReadings(next, PhoneStatus.cpuPercent(value.latest, next))
        }
    }
    return readings
}

private fun phoneFacts(
    events: BoardDiagnostics,
    state: PlayerUiState,
    now: Long,
    readings: PhoneReadings
): List<Fact> {
    val phone = readings.latest
    val music = state.guide.music
    return listOf(
        Fact("App accesa da", PhoneStatus.span(now - events.startedAtMs)),
        Fact("Versione scelta", state.version?.let(GuidePhrases::version) ?: "nessuna"),
        Fact("Racconto", voiceOf(state)),
        Fact(
            "Musica",
            when {
                !music.enabled -> "spenta"
                music.onlyUnderVoices -> "solo sotto le voci, ${GuidePhrases.atPercent(music.underVoicesPercent)}"
                else -> "in attesa ${GuidePhrases.atPercent(music.waitingPercent)}, " +
                    "sotto le voci ${GuidePhrases.atPercent(music.underVoicesPercent)}"
            }
        ),
        Fact("Tocchi ricevuti", events.touchCount.toString()),
        Fact(
            "Ultimo tocco",
            events.lastTouch?.let { "attivatore $it, ${PhoneStatus.ago(now, events.lastTouchAtMs)}" } ?: "nessuno"
        ),
        Fact("Memoria libera", "${PhoneStatus.size(phone.availableRamBytes)} su ${PhoneStatus.size(phone.totalRamBytes)}"),
        Fact("Memoria dell’app", "${PhoneStatus.size(phone.usedHeapBytes)} su ${PhoneStatus.size(phone.maxHeapBytes)}"),
        Fact("Spazio libero", "${PhoneStatus.size(phone.freeStorageBytes)} su ${PhoneStatus.size(phone.totalStorageBytes)}"),
        Fact("Processore", readings.cpuPercent?.let { "$it%" } ?: "un attimo")
    )
}

private fun voiceOf(state: PlayerUiState): String = when (val voice = state.nowPlaying) {
    NowPlaying.Nothing -> if (state.exploring) "esplorazione" else "nessuno"
    is NowPlaying.Story -> "attivatore ${voice.number}"
    NowPlaying.Presentation -> "presentazione"
    NowPlaying.Invite -> "invito"
    is NowPlaying.Preview -> "prova dell’attivatore ${voice.number}"
}

private const val STALE_AFTER_MS = 3_000L
private const val CPU_WINDOW_MS = 3_000L
