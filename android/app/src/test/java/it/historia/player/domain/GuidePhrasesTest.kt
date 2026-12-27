package it.historia.player.domain

import it.historia.player.domain.project.Activator
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuideLanguage
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.GuideStep
import it.historia.player.domain.project.LevelScale
import it.historia.player.domain.project.Narration
import it.historia.player.domain.project.Version
import it.historia.player.domain.project.Voice
import org.junit.Assert.assertEquals
import org.junit.Test

class GuidePhrasesTest {
    private val adults = Narration("adult", "adulti")
    private val italian = GuideLanguage("it", "italiano")
    private val english = GuideLanguage("en", "inglese")

    private fun version(language: GuideLanguage, vararg withAudio: Boolean) = Version(
        narration = adults,
        language = language,
        enabled = true,
        activators = withAudio.mapIndexed { index, has ->
            Activator(index + 1, "", if (has) Voice.Own("audio/$index.mp3", "$index.mp3") else null, 100)
        },
        presentation = Voice.None,
        invite = Voice.None,
        explorationIntro = Voice.None,
        files = emptyList()
    )

    private fun sentence(guide: AudioGuide) = GuideStep.entries.take(4).map { GuidePhrases.piece(guide, it) }

    @Test
    fun anEmptySentenceAsksForEachPiece() {
        assertEquals(
            listOf("che cosa?", "per chi?", "in che lingua?", "con quanti attivatori?"),
            sentence(AudioGuide())
        )
    }

    @Test
    fun aCompleteSentenceReadsLikeOne() {
        val guide = AudioGuide(
            exists = true,
            name = "Le Catacombe",
            narrations = listOf(adults, Narration("a", "non vedenti")),
            languages = listOf(italian, english, GuideLanguage("ar", "arabo"), GuideLanguage("es", "spagnolo")),
            activatorCount = 5
        )
        assertEquals(
            listOf(
                "le Catacombe",
                "per adulti e\u00A0non\u00A0vedenti",
                "in italiano, inglese e\u00A0altre\u00A02",
                "con 5 attivatori."
            ),
            sentence(guide)
        )
        assertEquals("con un attivatore.", GuidePhrases.piece(guide.copy(activatorCount = 1), GuideStep.Activators))
        assertEquals("a, b e\u00A0c", GuidePhrases.list(listOf("a", "b", "c")))
    }

    @Test
    fun onlyArticlesLoseTheCapital() {
        assertEquals("il Colosseo", GuidePhrases.inSentence("Il Colosseo"))
        assertEquals("l’Arco di Tito", GuidePhrases.inSentence("L’Arco di Tito"))
        assertEquals("l'Arco di Tito", GuidePhrases.inSentence("L'Arco di Tito"))
        assertEquals("Ilaria del Carretto", GuidePhrases.inSentence("Ilaria del Carretto"))
        assertEquals("Castel del Monte", GuidePhrases.inSentence(" Castel del Monte "))
    }

    @Test
    fun theNoticeSaysWhatIsLeftToDo() {
        val base = AudioGuide(
            exists = true, name = "Colosseo", narrations = listOf(adults), languages = listOf(italian), activatorCount = 2
        )
        assertEquals("Completa la frase, un pezzo alla volta.", GuidePhrases.notice(AudioGuide()))
        assertEquals(
            "Per aprire ai visitatori serve una versione completa.",
            GuidePhrases.notice(base.copy(versions = listOf(version(italian, true, false))))
        )
        assertEquals(
            "Pronta una versione su 2.",
            GuidePhrases.notice(base.copy(versions = listOf(version(italian, true, true), version(english, false, true))))
        )
        assertEquals(
            "Tutto pronto per i visitatori.",
            GuidePhrases.notice(base.copy(versions = listOf(version(italian, true, true))))
        )
        assertEquals("Manca un audio", GuidePhrases.missingAudio(1))
        assertEquals("Mancano 4 audio", GuidePhrases.missingAudio(4))
    }

    @Test
    fun numbersAreWrittenAsInItaly() {
        assertEquals(listOf("0%", "0,2%", "8%", "100%"), listOf(0f, 0.2f, 8f, 100f).map(GuidePhrases::percent))
        assertEquals(listOf("1 minuto", "5 minuti"), listOf(1, 5).map(GuidePhrases::minutes))
        assertEquals(listOf("0:00", "2:05", "61:01"), listOf(0L, 125_900L, 3_661_000L).map(GuidePhrases::clock))
        assertEquals("0:01", GuidePhrases.duration(300L))
        assertEquals(
            "Attivatori 1, 2 e\u00A03, Invito",
            GuidePhrases.uses(listOf(1, 2, 3).map { AudioUse.Activator(it) } + AudioUse.Invite)
        )
        assertEquals("Attivatore 4", GuidePhrases.uses(listOf(AudioUse.Activator(4))))
        assertEquals("", GuidePhrases.uses(emptyList()))
    }

    @Test
    fun percentagesTakeTheRightArticle() {
        assertEquals(
            listOf("allo 0%", "allo 0,5%", "all’1%", "all’1,5%", "al 2%", "al 7,5%", "all’8%", "al 10%", "all’11%"),
            listOf(0f, 0.5f, 1f, 1.5f, 2f, 7.5f, 8f, 10f, 11f).map(GuidePhrases::atPercent)
        )
        assertEquals(
            listOf("al 18%", "al 79%", "all’80%", "all’89%", "al 90%", "al 100%"),
            listOf(18f, 79f, 80f, 89f, 90f, 100f).map(GuidePhrases::atPercent)
        )
    }

    @Test
    fun slidersStopOnTheirValues() {
        assertEquals(0, LevelScale.Music.indexOf(0f))
        assertEquals(1, LevelScale.Music.indexOf(0.2f))
        assertEquals(8f, LevelScale.Music[LevelScale.Music.indexOf(7f)])
        assertEquals(100f, LevelScale.Music[LevelScale.Music.indexOf(140f)])
        assertEquals(6_500f, LevelScale.Threshold[LevelScale.Threshold.indexOf(6_500f)])
        assertEquals(1_100f, LevelScale.Threshold[0])
        assertEquals(19_900f, LevelScale.Threshold[LevelScale.Threshold.last])
        assertEquals(30f, LevelScale.ExplorationMinutes[99])
        assertEquals(120f, LevelScale.InviteMinutes[99])
        assertEquals(19, LevelScale.Voice.values.size)
    }

    @Test
    fun aValueBetweenTwoStepsKeepsItsPlace() {
        val minutes = LevelScale.InviteMinutes
        assertEquals(10f, minutes[minutes.below(12f)!!])
        assertEquals(15f, minutes[minutes.above(12f)!!])
        assertEquals(0f, minutes.positionOf(1f))
        assertEquals(9f / minutes.last, minutes.positionOf(10f), 0.0001f)
        assertEquals(9.4f / minutes.last, minutes.positionOf(12f), 0.0001f)
        assertEquals(1f, minutes.positionOf(500f))
        // Su un passo si va a quelli accanto; agli estremi non c'è più dove andare.
        assertEquals(8f, minutes[minutes.below(9f)!!])
        assertEquals(10f, minutes[minutes.above(9f)!!])
        assertEquals(null, minutes.below(1f))
        assertEquals(null, minutes.above(120f))
        assertEquals(120f, minutes[minutes.below(500f)!!])
    }
}
