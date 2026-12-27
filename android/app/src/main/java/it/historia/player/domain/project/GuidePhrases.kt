package it.historia.player.domain.project

import kotlin.math.roundToInt

/** Le parole della gestione: la frase dell'audioguida, gli elenchi, i numeri. */
object GuidePhrases {
    /** Lo spazio che non va a capo. */
    internal const val NBSP = '\u00A0'
    private const val MAX_LISTED = 3
    private val LEADING_ARTICLE = Regex("^((Il|Lo|La|I|Gli|Le|Un|Uno|Una) |(L|Un)[’'])")

    /** "Il Colosseo" in mezzo alla frase diventa "il Colosseo"; gli altri nomi restano com'è. */
    fun inSentence(title: String): String {
        val clean = title.trim()
        return if (LEADING_ARTICLE.containsMatchIn(clean)) clean.replaceFirstChar { it.lowercaseChar() } else clean
    }

    /** Il pezzo di frase per [step]; se manca ancora è la domanda a cui rispondere. */
    fun piece(guide: AudioGuide, step: GuideStep): String = when (step) {
        GuideStep.What -> inSentence(guide.name).ifEmpty { "che cosa?" }
        GuideStep.Who ->
            if (guide.narrations.isEmpty()) "per chi?" else "per ${list(guide.narrations.map { it.name })}"
        GuideStep.Languages ->
            if (guide.languages.isEmpty()) "in che lingua?" else "in ${list(guide.languages.map { it.name })}"
        GuideStep.Activators, GuideStep.Audio -> when (guide.activatorCount) {
            0 -> "con quanti attivatori?"
            1 -> "con un attivatore."
            else -> "con ${guide.activatorCount} attivatori."
        }
    }

    /** Un elenco che non va a capo dentro i nomi; oltre tre nomi li riassume. */
    fun list(names: List<String>): String {
        val items = names.map { it.replace(' ', NBSP) }
        return when {
            items.size > MAX_LISTED -> "${items.take(2).joinToString(", ")} e${NBSP}altre$NBSP${items.size - 2}"
            else -> joined(items)
        }
    }

    /** "per adulti, in italiano": una versione, com'è scritta nella frase. */
    fun version(version: Version): String = "per ${version.narration.name}, in ${version.language.name}"

    fun missingAudio(count: Int): String = if (count == 1) "Manca un audio" else "Mancano $count audio"

    /** Che cosa resta da fare prima di aprire ai visitatori. */
    fun notice(guide: AudioGuide): String {
        val ready = guide.readyVersions.size
        val active = guide.activeVersions.size
        return when {
            !guide.sentenceComplete -> "Completa la frase, un pezzo alla volta."
            ready == 0 -> "Per aprire ai visitatori serve una versione completa."
            ready == active -> "Tutto pronto per i visitatori."
            ready == 1 -> "Pronta una versione su $active."
            else -> "Pronte $ready versioni su $active."
        }
    }

    /** A che cosa serve un file: "Attivatori 1 e 3, Invito"; vuoto se non serve a niente. */
    fun uses(uses: List<AudioUse>): String {
        val numbers = uses.filterIsInstance<AudioUse.Activator>().map { it.number.toString() }
        val parts = listOfNotNull(
            numbers.takeIf { it.isNotEmpty() }?.let { (if (it.size > 1) "Attivatori " else "Attivatore ") + joined(it) },
            "Presentazione".takeIf { AudioUse.Presentation in uses },
            "Invito".takeIf { AudioUse.Invite in uses },
            "Esplorazione".takeIf { AudioUse.ExplorationIntro in uses }
        )
        return parts.joinToString(", ")
    }

    /** "8%", "0,2%". */
    fun percent(value: Float): String {
        val tenths = (value * 10).roundToInt()
        return if (tenths % 10 == 0) "${tenths / 10}%" else "${tenths / 10},${tenths % 10}%"
    }

    /** "al 10%", "all’8%", "allo 0,5%". */
    fun atPercent(value: Float): String {
        val number = percent(value)
        return when (number.takeWhile { it.isDigit() }.toInt()) {
            0 -> "allo $number"
            1, 8, 11, in 80..89 -> "all’$number"
            else -> "al $number"
        }
    }

    fun minutes(value: Int): String = if (value == 1) "1 minuto" else "$value minuti"

    fun files(count: Int): String = "$count file"

    /** "2:05"; oltre l'ora i minuti continuano a salire. */
    fun clock(milliseconds: Long): String {
        val seconds = milliseconds.coerceAtLeast(0L) / 1_000L
        return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    }

    /** Come [clock], ma un audio cortissimo non dura mai "0:00". */
    fun duration(milliseconds: Long): String = clock(milliseconds.coerceAtLeast(1_000L))

    private fun joined(items: List<String>): String {
        return if (items.size < 2) items.firstOrNull().orEmpty()
        else "${items.dropLast(1).joinToString(", ")} e$NBSP${items.last()}"
    }
}
