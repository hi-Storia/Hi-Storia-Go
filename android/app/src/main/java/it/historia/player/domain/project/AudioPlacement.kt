package it.historia.player.domain.project

/** Dove vanno più file scelti insieme: ognuno a un attivatore ancora senza audio. */
object AudioPlacement {
    /**
     * Per ogni nome in [names], già in ordine, l'attivatore a cui va, o `null` se resta non usato.
     * Se i nomi sono numerati ("01_ingresso.mp3") vale il numero; altrimenti, o se a quei numeri non
     * manca niente, si riempiono in ordine gli attivatori [missing].
     */
    fun targets(names: List<String>, missing: List<Int>, activatorCount: Int): List<Int?> {
        val numbers = names.map(::numberIn)
        val inRange = numbers.count { it != null && it in 1..activatorCount }
        val numbered = numbers.none { it == null } &&
            numbers.distinct().size == numbers.size &&
            inRange * 2 > names.size &&
            numbers.any { it in missing }
        return if (numbered) {
            numbers.map { number -> number?.takeIf { it in missing } }
        } else {
            names.indices.map { missing.getOrNull(it) }
        }
    }

    /** Il numero di un file: quello con cui comincia, o l'unico che c'è nel nome. */
    internal fun numberIn(fileName: String): Int? {
        val groups = NUMBERS.findAll(fileName.substringBeforeLast('.')).toList()
        val first = groups.firstOrNull() ?: return null
        val leading = first.range.first == 0
        if (!leading && groups.size > 1) return null
        return first.value.trimStart('0').takeIf { it.length in 1..2 }?.toInt()
    }

    private val NUMBERS = Regex("\\d+")
}

/** L'ordine in cui una persona mette dei file: "2.mp3" prima di "10.mp3". */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            if (a[i].isAsciiDigit() && b[j].isAsciiDigit()) {
                val first = a.digitsFrom(i)
                val second = b.digitsFrom(j)
                val x = first.trimStart('0')
                val y = second.trimStart('0')
                if (x.length != y.length) return x.length - y.length
                x.compareTo(y).let { if (it != 0) return it }
                i += first.length
                j += second.length
            } else {
                val order = a[i].lowercaseChar().compareTo(b[j].lowercaseChar())
                if (order != 0) return order
                i++
                j++
            }
        }
        val rest = (a.length - i) - (b.length - j)
        return if (rest != 0) rest else a.compareTo(b)
    }

    private fun Char.isAsciiDigit() = this in '0'..'9'

    private fun String.digitsFrom(start: Int): String = drop(start).takeWhile { it.isAsciiDigit() }
}
