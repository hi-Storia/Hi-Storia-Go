package it.historia.player.ui.player

import it.historia.player.data.usb.UsbConnectionState
import it.historia.player.data.usb.UsbConnectionStatus
import it.historia.player.data.usb.UsbDisconnectReason
import it.historia.player.data.usb.UsbIoStatus
import java.util.Locale

/** Che cosa è successo sul filo tra telefono e scheda, per chi ripara. I tempi sono `elapsedRealtime`. */
data class BoardDiagnostics(
    val startedAtMs: Long = 0L,
    val connection: UsbConnectionState = UsbConnectionState.DISCONNECTED,
    val connectionChangedAtMs: Long? = null,
    val byteCount: Long = 0L,
    val lastByteAtMs: Long? = null,
    val lastReadTimeoutAtMs: Long? = null,
    val readingSinceMs: Long? = null,
    val partialLineLength: Int = 0,
    val lineCount: Long = 0L,
    val lastLineAtMs: Long? = null,
    val lastLine: String = "",
    val touchCount: Long = 0L,
    val lastTouchAtMs: Long? = null,
    val lastTouch: Int? = null,
    val lastCommandAtMs: Long? = null,
    val lastCommand: String = "",
    val boots: EventCount = EventCount(),
    val ready: EventCount = EventCount(),
    val freezes: EventCount = EventCount(),
    val sensorRestarts: EventCount = EventCount(),
    val boardResets: EventCount = EventCount(),
    val usbErrors: EventCount = EventCount(),
    val lastEvent: String = "",
    val lastEventAtMs: Long? = null
) {
    fun withConnection(status: UsbConnectionStatus, nowMs: Long): BoardDiagnostics {
        val changed = copy(connection = status.state, connectionChangedAtMs = nowMs)
        val error = status.state == UsbConnectionState.DISCONNECTED && status.reason == UsbDisconnectReason.ERROR
        return if (error) changed.event("Errore USB", nowMs).copy(usbErrors = usbErrors.next(nowMs)) else changed
    }

    fun withIo(status: UsbIoStatus): BoardDiagnostics = copy(
        byteCount = status.byteCount,
        lastByteAtMs = status.lastByteAtMs,
        lastReadTimeoutAtMs = status.lastReadTimeoutAtMs,
        readingSinceMs = status.readLoopStartedAtMs,
        partialLineLength = status.partialLineLength
    )

    fun withTouch(number: Int, nowMs: Long): BoardDiagnostics {
        return copy(touchCount = touchCount + 1, lastTouchAtMs = nowMs, lastTouch = number)
    }

    fun withCommand(command: String, nowMs: Long): BoardDiagnostics {
        return copy(lastCommandAtMs = nowMs, lastCommand = command.take(MAX_LINE))
    }

    fun withLine(line: String, nowMs: Long): BoardDiagnostics {
        val read = copy(lineCount = lineCount + 1, lastLineAtMs = nowMs, lastLine = line.take(MAX_LINE))
        val text = line.uppercase(Locale.ROOT)
        return when {
            "SISTEMA AVVIATO" in text -> read.event("Accensione", nowMs).copy(boots = boots.next(nowMs))
            "HI-STORIA READY" in text -> read.event("Scheda pronta", nowMs).copy(ready = ready.next(nowMs))
            "TOUCH FREEZE STUCK" in text -> read.event("Sensori bloccati", nowMs).copy(freezes = freezes.next(nowMs))
            "TOUCH RESTART FREEZE" in text -> read.event("Sensori bloccati e riavviati", nowMs)
                .copy(freezes = freezes.next(nowMs), sensorRestarts = sensorRestarts.next(nowMs))
            "TOUCH RESTART" in text -> read.event("Sensori riavviati", nowMs)
                .copy(sensorRestarts = sensorRestarts.next(nowMs))
            "BOARD RESET" in text -> read.event("Scheda riavviata", nowMs).copy(boardResets = boardResets.next(nowMs))
            text.startsWith("ERR: USB") || "USB CONNECT FAILED" in text || "USB READ LOOP TERMINATED" in text ->
                read.event("Errore USB", nowMs).copy(usbErrors = usbErrors.next(nowMs))
            else -> read
        }
    }

    private fun event(name: String, nowMs: Long) = copy(lastEvent = name, lastEventAtMs = nowMs)

    private companion object {
        const val MAX_LINE = 160
    }
}

/** Quante volte è successo, e quando l'ultima. */
data class EventCount(val count: Int = 0, val lastAtMs: Long? = null) {
    fun next(nowMs: Long) = EventCount(count + 1, nowMs)
}
