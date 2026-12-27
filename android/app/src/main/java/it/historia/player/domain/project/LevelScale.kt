package it.historia.player.domain.project

/** I valori su cui si ferma un cursore, più fitti dove la differenza si sente di più. */
class LevelScale(val values: List<Float>) {
    val last: Int get() = values.lastIndex

    /** Il primo valore che raggiunge [value]; l'ultimo se nessuno ci arriva. */
    fun indexOf(value: Float): Int {
        return values.indexOfFirst { it >= value - TOLERANCE }.let { if (it < 0) last else it }
    }

    operator fun get(index: Int): Float = values[index.coerceIn(0, last)]

    /** Il passo subito sopra [value]; niente se non ce n'è. */
    fun above(value: Float): Int? = values.indexOfFirst { it > value + TOLERANCE }.takeIf { it >= 0 }

    /** Il passo subito sotto [value]; niente se non ce n'è. */
    fun below(value: Float): Int? = values.indexOfLast { it < value - TOLERANCE }.takeIf { it >= 0 }

    /** Dove cade [value] lungo il cursore, da 0 a 1, anche se sta tra due passi. */
    fun positionOf(value: Float): Float {
        val low = below(value) ?: return 0f
        val high = indexOf(value)
        if (high == low) return 1f
        return (low + (value - values[low]) / (values[high] - values[low])) / last
    }

    companion object {
        private const val TOLERANCE = 0.001f

        /** Volume della musica, in percentuale: sotto le voci basta pochissimo. */
        val Music = of(
            0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f, 2f, 3f, 4f, 5f, 6f, 8f, 10f, 12f, 15f, 20f, 25f, 30f, 40f, 50f, 60f, 70f,
            80f, 90f, 100f
        )

        /** Volume di un attivatore, in percentuale. */
        val Voice = LevelScale((10..100 step 5).map { it.toFloat() })

        /** Soglia del tocco: la scheda rifiuta 1000 e 20000 esatti. */
        val Threshold = LevelScale((1_100..19_900 step 100).map { it.toFloat() })

        /** Minuti senza tocchi prima dell'invito. */
        val InviteMinutes = of(
            1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 15f, 20f, 25f, 30f, 45f, 60f, 90f, 120f
        )

        /** Durata dell'esplorazione, in minuti. */
        val ExplorationMinutes = LevelScale(InviteMinutes.values.filter { it <= 30f })

        private fun of(vararg values: Float) = LevelScale(values.toList())
    }
}
