package it.historia.player.domain.about

/** I testi lunghi che l'app porta con sé: le licenze e l'informativa sulla privacy. */
object AboutTexts {
    /** La cartella, fra gli asset. */
    const val FOLDER = "about"

    /** La stessa informativa è in `docs/privacy.md`, per chi la legge dal web. */
    const val PRIVACY = "privacy.md"

    /** Un titolo o un paragrafo. */
    data class Piece(val text: String, val heading: Boolean = false)

    /**
     * Le licenze vanno a capo ogni 80 caratteri: su un telefono ogni riga si spezzerebbe di nuovo.
     * Qui le righe di un paragrafo tornano unite e le righe di soli trattini spariscono; le parole
     * restano tutte, nello stesso ordine.
     */
    fun pieces(text: String): List<Piece> {
        val pieces = mutableListOf<Piece>()
        var open = false
        text.removePrefix("\uFEFF").lineSequence().map(String::trim).forEach { line ->
            when {
                line.isEmpty() || line.all { it == '-' } -> open = false
                line.startsWith("#") -> {
                    pieces += Piece(line.trimStart('#').trim(), heading = true)
                    open = false
                }
                open && !startsItem(line) -> {
                    val before = pieces.removeAt(pieces.lastIndex)
                    pieces += before.copy(text = "${before.text} $line")
                }
                else -> {
                    pieces += Piece(line)
                    // "PREAMBLE", "DEFINITIONS": il paragrafo comincia alla riga dopo.
                    open = !(line.length < 40 && line.none(Char::isLowerCase))
                }
            }
        }
        return pieces
    }

    /** Una voce di elenco o un'altra riga di copyright: comincia da capo anche senza riga vuota. */
    private fun startsItem(line: String): Boolean = line.startsWith("- ") || line.startsWith("Copyright (")
}
