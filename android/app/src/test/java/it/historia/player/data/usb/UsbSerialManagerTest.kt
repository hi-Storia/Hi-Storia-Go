package it.historia.player.data.usb

import it.historia.player.data.util.SerialLogBuffer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UsbSerialManagerTest {
    /** Chi visita non deve leggere "Collega il modello" mentre l'app lo sta ancora cercando. */
    @Test
    fun aBoardIsMissingOnlyAfterTheSearch() {
        val board = UsbSerialManager(RuntimeEnvironment.getApplication(), SerialLogBuffer())
        assertNull(board.connectionStatus.value.reason)
        board.startUsbAutoconnect()
        val searched = runBlocking {
            withTimeout(5_000L) { board.connectionStatus.first { it.reason != null } }
        }
        assertEquals(UsbConnectionStatus(UsbConnectionState.DISCONNECTED, UsbDisconnectReason.NO_DEVICE), searched)
        board.close()
    }
}
