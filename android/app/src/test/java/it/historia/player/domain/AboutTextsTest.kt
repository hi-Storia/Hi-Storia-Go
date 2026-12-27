package it.historia.player.domain

import it.historia.player.domain.about.AboutTexts
import it.historia.player.domain.about.AboutTexts.Piece
import it.historia.player.domain.about.Credit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AboutTextsTest {
    private fun read(name: String) = File("src/main/assets/${AboutTexts.FOLDER}/$name").readText()

    @Test
    fun aParagraphIsOneLineAgain() {
        val text = "-----\nTHE LICENSE\n-----\n\nPREAMBLE\nThe goals are\n   many.\n\nCopyright (c) 2011 A\nCopyright (c) 2013 B\n\n" +
            "- use it,\r\n  always,\r\n- modify it."
        assertEquals(
            listOf(
                "THE LICENSE", "PREAMBLE", "The goals are many.", "Copyright (c) 2011 A", "Copyright (c) 2013 B",
                "- use it, always,", "- modify it."
            ),
            AboutTexts.pieces(text).map(Piece::text)
        )
        assertEquals(listOf(Piece("Titolo", heading = true), Piece("Testo.")), AboutTexts.pieces("## Titolo\nTesto."))
    }

    /** Nessuna parola di una licenza deve andare persa. */
    @Test
    fun everyLicenseKeepsAllItsWords() {
        Credit.entries.forEach { credit ->
            val text = read(credit.file)
            val pieces = AboutTexts.pieces(text)
            assertEquals(credit.title, wordsOf(text), pieces.flatMap { wordsOf(it.text) })
            assertTrue(credit.title, pieces.size > 3)
        }
    }

    /** Al posto del suo testo, la licenza del brano ammette il suo indirizzo: quello deve esserci. */
    @Test
    fun theMusicLicenseSaysWhomToCreditAndWhereItsTextIs() {
        val text = read(Credit.Music.file)
        assertTrue("“${Credit.Music.title}” di Stefano Colarelli, ${Credit.Music.license}" in text)
        assertTrue("creativecommons.org/licenses/by-sa/4.0" in text)
    }

    private fun wordsOf(text: String) =
        text.split(Regex("\\s+")).filterNot { word -> word.all { it == '-' } }

    @Test
    fun theAppShowsTheLicenseAndTheNoticeOfTheProject() {
        assertEquals(File("../../LICENSE").readLines(), read(Credit.App.file).lines().dropLastWhile(String::isEmpty))
        assertEquals(File("../../docs/privacy.md").readLines(), read(AboutTexts.PRIVACY).lines().dropLastWhile(String::isEmpty))
    }
}
