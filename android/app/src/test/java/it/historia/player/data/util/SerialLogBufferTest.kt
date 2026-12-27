package it.historia.player.data.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SerialLogBufferTest {
    @Test
    fun sensorValuesDoNotCoverTheRest() {
        val log = SerialLogBuffer()
        log.append("RX: READY")
        repeat(500) { log.append("RX: S1:${5_000 + it} S2:5200") }
        log.append("RX: T1")
        log.append("RX: S1:7000 S2:5200")
        log.append("RX: S1:7001 S2:5200")
        assertEquals(
            listOf("RX: READY", "RX: S1:5499 S2:5200", "RX: T1", "RX: S1:7001 S2:5200"),
            log.state.value.lines
        )
    }

    @Test
    fun theOldestLinesLeaveFirst() {
        val log = SerialLogBuffer(maxLines = 3)
        (1..5).forEach { log.append("RX: T$it") }
        // Le righe uguali restano: due tocchi sono due tocchi.
        log.append("RX: T5")
        assertEquals(listOf("RX: T4", "RX: T5", "RX: T5"), log.state.value.lines)
    }

    /** È così che il monitor resta fermo su quello che si sta leggendo. */
    @Test
    fun everyLineKeepsItsNumber() {
        val log = SerialLogBuffer(maxLines = 3)
        fun numbers() = log.state.value.run { lines.indices.map { lines[it] to numberOf(it) } }
        (1..4).forEach { log.append("RX: T$it") }
        assertEquals(listOf("RX: T2" to 1L, "RX: T3" to 2L, "RX: T4" to 3L), numbers())
        // I valori dei sensori si aggiornano sul posto: la riga è sempre quella.
        log.append("RX: S1:5200")
        log.append("RX: S1:7000")
        assertEquals(listOf("RX: T3" to 2L, "RX: T4" to 3L, "RX: S1:7000" to 4L), numbers())
    }
}
