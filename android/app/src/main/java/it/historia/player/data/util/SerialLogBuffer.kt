package it.historia.player.data.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Le ultime righe scambiate con la scheda, dalla più vecchia alla più recente. */
data class SerialLog(
    val lines: List<String> = emptyList(),
    /** Quante righe più vecchie sono già uscite. */
    val dropped: Long = 0L
) {
    /** Il numero di una riga: resta suo anche quando ne arrivano altre. */
    fun numberOf(index: Int): Long = dropped + index
}

class SerialLogBuffer(
    private val maxLines: Int = DEFAULT_MAX_LINES
) {
    private val lock = Any()
    private val deque = ArrayDeque<String>(maxLines)
    private var dropped = 0L
    private val _state = MutableStateFlow(SerialLog())
    val state: StateFlow<SerialLog> = _state.asStateFlow()

    fun append(line: String) {
        synchronized(lock) {
            // I valori dei sensori arrivano di continuo: di quelli di seguito resta solo l'ultimo,
            // altrimenti in pochi secondi coprirebbero tutto il resto.
            if (line.startsWith(SENSOR_LEVELS) && deque.lastOrNull()?.startsWith(SENSOR_LEVELS) == true) {
                deque.removeLast()
            }
            deque.addLast(line)
            while (deque.size > maxLines) {
                deque.removeFirst()
                dropped += 1
            }
            _state.value = SerialLog(deque.toList(), dropped)
        }
    }

    companion object {
        private const val DEFAULT_MAX_LINES = 300
        private const val SENSOR_LEVELS = "RX: S1:"
    }
}
