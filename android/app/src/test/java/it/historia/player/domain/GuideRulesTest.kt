package it.historia.player.domain

import it.historia.player.domain.board.BoardLines
import it.historia.player.domain.project.AudioPlacement
import it.historia.player.domain.project.GuideLanguage
import it.historia.player.domain.project.GuideNames
import it.historia.player.domain.project.LanguageCatalog
import it.historia.player.domain.project.NaturalOrder
import it.historia.player.domain.visitor.VisitorTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideRulesTest {
    @Test
    fun languagesAreRecognizedHoweverTheyAreWritten() {
        listOf("inglese", " Inglese ", "english", "EN", "eng").forEach { assertEquals("en", LanguageCatalog.match(it)?.id) }
        assertEquals("fr", LanguageCatalog.match("Français")?.id)
        assertEquals("ar", LanguageCatalog.match("العربية")?.id)
        assertNull(LanguageCatalog.match("napoletano"))
        assertEquals(61, LanguageCatalog.all.map { it.id }.distinct().size)
        assertEquals(listOf("it", "en", "ar", "es", "fr", "ro"), LanguageCatalog.suggested.map { it.id })
    }

    @Test
    fun knownLanguagesRecognizeThemselves() {
        LanguageCatalog.all.forEach { language ->
            assertEquals(language.id, LanguageCatalog.match(language.name)?.id)
            assertEquals(language.id, LanguageCatalog.match(GuideNames.language(GuideNames.label(language.name)))?.id)
            assertEquals(language.id, LanguageCatalog.match(language.ownName)?.id)
            assertFalse(GuideLanguage(language.id, language.name).renamable)
        }
        assertTrue(GuideLanguage("custom_lang_1", "napoletano").renamable)
        assertTrue(GuideLanguage("it", "siciliano").renamable)
        assertTrue(GuideLanguage("it", "inglese").renamable)
    }

    @Test
    fun searchPutsTheClosestFirst() {
        assertEquals(listOf("spagnolo"), LanguageCatalog.search("spa").map { it.name })
        assertEquals("tedesco", LanguageCatalog.search("deu").first().name)
        assertEquals("portoghese", LanguageCatalog.search("Port").first().name)
        assertTrue(LanguageCatalog.search("an").size <= 5)
        assertEquals(emptyList<Any>(), LanguageCatalog.search("  "))
    }

    @Test
    fun namesEnterTheSentenceAsWritten() {
        assertEquals("bambini", GuideNames.narration("Per Bambini"))
        assertEquals("non vedenti", GuideNames.narration("  non   vedenti "))
        assertEquals("DSA", GuideNames.narration("DSA"))
        assertEquals("esperti di Roma", GuideNames.narration("Esperti di Roma"))
        assertEquals("napoletano", GuideNames.language("in Napoletano"))
        assertEquals("", GuideNames.narration("per "))
        assertEquals("Napoletano", GuideNames.label("napoletano"))
    }

    @Test
    fun numberedFilesFollowTheirNumber() {
        val names = listOf("01_ingresso.mp3", "02_arena.mp3", "04_uscita.mp3")
        assertEquals(listOf(1, 2, 4), AudioPlacement.targets(names, listOf(1, 2, 3, 4), 4))
        // Quello già a posto non spinge avanti gli altri.
        assertEquals(listOf(null, 2, 4), AudioPlacement.targets(names, listOf(2, 3, 4), 4))
        assertEquals(listOf(1, 2, null), AudioPlacement.targets(listOf("a.mp3", "b.mp3", "c.mp3"), listOf(1, 2), 2))
        assertEquals(listOf(3, 5), AudioPlacement.targets(listOf("Traccia 3.mp3", "Traccia 5.mp3"), listOf(1, 3, 5), 5))
        // Date e numeri fuori misura non sono attivatori: vale l'ordine.
        assertEquals(
            listOf(1, 2),
            AudioPlacement.targets(listOf("2026-05-01 voce.mp3", "2026-05-02 voce.mp3"), listOf(1, 2, 3), 3)
        )
        assertEquals(listOf(1, 2), AudioPlacement.targets(listOf("10.mp3", "20.mp3"), listOf(1, 2), 2))
        // Anche il numero messo dal registratore, se quell'attivatore il suo audio ce l'ha già.
        assertEquals(listOf(5), AudioPlacement.targets(listOf("Registrazione 002.m4a"), listOf(5), 5))
        assertEquals(listOf(4, 5), AudioPlacement.targets(listOf("audio1.mp3", "audio2.mp3"), listOf(4, 5), 5))
    }

    @Test
    fun filesAreSortedLikeAPersonWould() {
        val sorted = listOf("10.mp3", "2.mp3", "b.mp3", "A.mp3", "02 bis.mp3", "1.mp3").sortedWith(NaturalOrder)
        assertEquals(listOf("1.mp3", "02 bis.mp3", "2.mp3", "10.mp3", "A.mp3", "b.mp3"), sorted)
        assertEquals(0, NaturalOrder.compare("a1", "a1"))
        assertTrue(NaturalOrder.compare("a1", "a01") != 0)
    }

    @Test
    fun boardLinesAreRead() {
        assertEquals(listOf(5226, 5317, 21968), BoardLines.sensorLevels("S1:5226\tS2:5317\tS3:21968\r"))
        assertNull(BoardLines.sensorLevels("-> NUOVA TRACCIA: 1 (Raw: 21968)"))
        assertNull(BoardLines.sensorLevels("S1:5226\tS3:5317"))
        assertNull(BoardLines.sensorLevels("S1:52x"))
        assertEquals(6500, BoardLines.threshold("Soglia attuale: 6500"))
        assertEquals(7200, BoardLines.threshold("MSG:Soglia salvata a 7200"))
        assertNull(BoardLines.threshold("MSG:ERRORE soglia"))
        assertTrue(BoardLines.isReady("MSG:HI-STORIA READY"))
        assertFalse(BoardLines.isReady("PONG"))
    }

    @Test
    fun visitorsReadTheirLanguage() {
        fun texts(id: String, name: String) = VisitorTexts.forLanguage(GuideLanguage(id, name))
        assertEquals("Collega il\u00A0modello", texts("it", "italiano").connectTheModel)
        assertEquals("oppure scegli un numero", texts("it", "italiano").orChooseNumber)
        assertEquals("Touch the model", texts("en", "inglese").touchTheModel)
        assertEquals("for children", texts("en", "inglese").narration("bambini"))
        assertEquals("per curiosi", texts("en", "inglese").narration("curiosi"))
        assertTrue(texts("ar", "arabo").rightToLeft)
        // Rumeno: conosciuto ma non ancora tradotto. Napoletano: aggiunto da voi.
        assertEquals("Română", texts("ro", "rumeno").inLanguage)
        assertEquals("Touch the model", texts("ro", "rumeno").touchTheModel)
        assertEquals("in\u00A0napoletano", texts("custom_lang_1", "napoletano").inLanguage)
        assertEquals("Tocca il modello", texts("custom_lang_1", "napoletano").touchTheModel)
        assertEquals("Napoletano", VisitorTexts.ownNameOf(GuideLanguage("custom_lang_1", "napoletano")))
        // Conta il nome: una lingua può averne uno diverso dal suo codice.
        assertEquals("Touch the model", texts("it", "inglese").touchTheModel)
        assertEquals("Română", texts("custom_lang_2", "rumeno").inLanguage)
        assertEquals("in\u00A0siciliano", texts("it", "siciliano").inLanguage)
        assertEquals("Touch the model", texts("en", "inglese semplice").touchTheModel)
        assertEquals("Inglese semplice", texts("en", "inglese semplice").inLanguage)
        assertEquals("Punto 3", texts("it", "italiano").activator(3, ""))
        assertEquals("Ingresso", texts("it", "italiano").activator(3, "Ingresso"))
    }
}
