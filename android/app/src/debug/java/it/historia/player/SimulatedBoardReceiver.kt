package it.historia.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import it.historia.player.data.usb.UsbDisconnectReason

/**
 * Fa finta che il modello sia collegato, per provare l'app su un emulatore. Esiste solo nelle build
 * di debug e si comanda da `adb`:
 *
 * ```
 * adb shell am broadcast -n it.historia.go/it.historia.player.SimulatedBoardReceiver --ez connected true
 * adb shell am broadcast -n it.historia.go/it.historia.player.SimulatedBoardReceiver --es line T1
 * ```
 *
 * Con `connected false` si può dire anche perché, per esempio `--es reason NO_PERMISSION`.
 */
class SimulatedBoardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val board = (context.applicationContext as App).graph.board ?: return
        if (intent.hasExtra(CONNECTED)) {
            val reason = UsbDisconnectReason.entries.firstOrNull { it.name == intent.getStringExtra(REASON) }
            board.simulateConnection(intent.getBooleanExtra(CONNECTED, true), reason ?: UsbDisconnectReason.DETACHED)
        }
        intent.getStringExtra(LINE)?.let(board::simulateLine)
    }

    private companion object {
        const val CONNECTED = "connected"
        const val REASON = "reason"
        const val LINE = "line"
    }
}
