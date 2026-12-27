package it.historia.player.domain.project

/**
 * Le narrazioni proposte dall'app. Il nome è quello che nella frase segue "per": "adulti",
 * "bambini", "approfondire". Queste quattro sono già tradotte per chi visita.
 */
object NarrationCatalog {
    const val ADULTS = "adulti"

    val suggested: List<String> = listOf(ADULTS, "bambini", "non vedenti", "approfondire")

    private val translations: Map<String, Map<String, String>> = mapOf(
        ADULTS to mapOf(
            "it" to "per adulti",
            "en" to "for adults",
            "ar" to "للكبار",
            "es" to "para adultos",
            "fr" to "pour adultes",
            "de" to "für Erwachsene"
        ),
        "bambini" to mapOf(
            "it" to "per bambini",
            "en" to "for children",
            "ar" to "للأطفال",
            "es" to "para niños",
            "fr" to "pour enfants",
            "de" to "für Kinder"
        ),
        "non vedenti" to mapOf(
            "it" to "per non vedenti",
            "en" to "for blind visitors",
            "ar" to "للمكفوفين",
            "es" to "para personas ciegas",
            "fr" to "pour non-voyants",
            "de" to "für Blinde"
        ),
        "approfondire" to mapOf(
            "it" to "per approfondire",
            "en" to "to learn more",
            "ar" to "للتعمّق",
            "es" to "para saber más",
            "fr" to "pour approfondir",
            "de" to "zum Vertiefen"
        )
    )

    /** Come la legge chi visita, nella lingua [textLanguage]; quelle aggiunte da voi restano in italiano. */
    fun phrase(name: String, textLanguage: String): String {
        return translations[name.lowercase()]?.get(textLanguage) ?: "per $name"
    }
}
