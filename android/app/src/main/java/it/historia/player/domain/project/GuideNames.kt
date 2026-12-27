package it.historia.player.domain.project

import java.util.Locale

/** Come i nomi scritti da qualcuno entrano nella frase, e come si conservano. */
object GuideNames {
    const val MAX_TITLE_LENGTH = 120
    const val MAX_NAME_LENGTH = 60

    /** "Per Bambini" scritto alla tastiera diventa "bambini"; una sigla resta com'è. */
    fun narration(text: String): String = inSentence(text, "per ")

    /** "in Napoletano" diventa "napoletano". */
    fun language(text: String): String = inSentence(text, "in ")

    /** Come si salva, e come sta da solo: "Bambini", "Napoletano". */
    fun label(name: String): String = capitalize(name)

    fun same(first: String, second: String): Boolean = first.trim().equals(second.trim(), ignoreCase = true)

    fun capitalize(text: String): String = text.replaceFirstChar { it.titlecase(Locale.ITALIAN) }

    private fun inSentence(text: String, preposition: String): String {
        // Lo spazio in fondo serve a riconoscere anche la sola preposizione, che non è un nome.
        val clean = text.replace(SPACES, " ").trim() + " "
        val name = (if (clean.startsWith(preposition, ignoreCase = true)) clean.drop(preposition.length) else clean).trim()
        val firstWord = name.substringBefore(' ')
        val acronym = firstWord.length > 1 && firstWord.none { it.isLowerCase() }
        val written = if (acronym) name else name.replaceFirstChar { it.lowercase(Locale.ITALIAN) }
        return written.take(MAX_NAME_LENGTH).trim()
    }

    private val SPACES = Regex("\\s+")
}
