package it.historia.player.domain.board

/** Le righe della scheda che non sono tocchi: valori dei sensori e soglia. */
object BoardLines {
    /** `S1:5226⇥S2:5317` diventa [5226, 5317]; `null` se la riga non è di sensori. */
    fun sensorLevels(line: String): List<Int>? {
        val text = line.trim()
        if (!text.startsWith("S1:")) return null
        val levels = text.split('\t', ' ').filter { it.isNotEmpty() }.mapIndexed { index, field ->
            val value = field.removePrefix("S${index + 1}:")
            if (value == field) return null
            value.toIntOrNull() ?: return null
        }
        return levels.takeIf { it.isNotEmpty() }
    }

    /** La soglia dichiarata dalla scheda, all'accensione o dopo un comando `SET:`. */
    fun threshold(line: String): Int? {
        return THRESHOLD.find(line.trim())?.groupValues?.get(1)?.toIntOrNull()
    }

    /** La scheda ha finito di accendersi. */
    fun isReady(line: String): Boolean = line.contains("HI-STORIA READY", ignoreCase = true)

    private val THRESHOLD = Regex("^(?:MSG:\\s*)?Soglia (?:salvata a|attuale:)\\s*(\\d+)$", RegexOption.IGNORE_CASE)
}
