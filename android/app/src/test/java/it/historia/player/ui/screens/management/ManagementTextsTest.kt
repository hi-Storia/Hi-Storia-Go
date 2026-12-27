package it.historia.player.ui.screens.management

import it.historia.player.data.project.ProjectImportSummary
import it.historia.player.domain.project.AudioFile
import it.historia.player.domain.project.AudioUse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class ManagementTextsTest {
    private val second = 1_000L
    private val minute = 60 * second
    private val hour = 60 * minute

    @Test
    fun sizesAreShort() {
        assertEquals("840 byte", PhoneStatus.size(840))
        assertEquals("1 kB", PhoneStatus.size(1L shl 10))
        assertEquals("1,2 MB", PhoneStatus.size(1_258_291))
        assertEquals("10 GB", PhoneStatus.size((9.96 * (1L shl 30)).toLong()))
        assertEquals("21 GB", PhoneStatus.size(21L shl 30))
    }

    @Test
    fun timesReadLikeSpeech() {
        val now = 100 * hour
        fun ago(elapsed: Long) = PhoneStatus.ago(now, now - elapsed).replace('\u00A0', ' ')
        assertEquals("mai", PhoneStatus.ago(now, null))
        assertEquals("mai", PhoneStatus.ago(now, 0L))
        assertEquals("adesso", ago(second))
        assertEquals("20 secondi fa", ago(20 * second))
        assertEquals("1 minuto fa", ago(minute))
        assertEquals("1 ora fa", ago(hour))
        assertEquals("3 ore e 12 minuti fa", ago(3 * hour + 12 * minute))
        assertEquals("0 secondi", PhoneStatus.span(-5))
        assertEquals("2 ore e 1 minuto", PhoneStatus.span(2 * hour + minute))
    }

    @Test
    fun aMomentOfAnotherDayHasItsDate() {
        val wallClock = GregorianCalendar(2026, Calendar.DECEMBER, 27, 9, 30).timeInMillis
        val now = 500 * hour
        assertEquals("oggi alle 9:05", PhoneStatus.moment(now - 25 * minute, now, wallClock))
        assertEquals("il 26/12 alle 18:30", PhoneStatus.moment(now - 15 * hour, now, wallClock))
    }

    @Test
    fun theProcessorNeedsTwoReadings() {
        val first = PhoneReading(0, 0, 0, 0, 0, 0, cpuTimeMs = 1_000, takenAtMs = 10_000)
        assertNull(PhoneStatus.cpuPercent(first, first))
        val cores = Runtime.getRuntime().availableProcessors()
        val half = first.copy(cpuTimeMs = 1_000 + 1_000L * cores, takenAtMs = 12_000)
        assertEquals(50, PhoneStatus.cpuPercent(first, half))
        assertEquals(100, PhoneStatus.cpuPercent(first, half.copy(cpuTimeMs = 9_000_000)))
    }

    /** Chi cancella un file deve sapere a chi lo toglie. */
    @Test
    fun everyFileSaysWhoPlaysIt() {
        val file = AudioFile("voce.mp3", 1_000, listOf("audio/voce.mp3"))
        assertEquals("Non usato", useOf(file))
        assertEquals("Usato in un’altra versione", useOf(file.copy(usedElsewhere = true)))
        val used = file.copy(uses = listOf(AudioUse.Activator(1), AudioUse.Activator(3), AudioUse.Invite))
        assertEquals("Attivatori 1 e\u00A03, Invito", useOf(used))
        assertEquals("Attivatori 1 e\u00A03, Invito, anche in un’altra versione", useOf(used.copy(usedElsewhere = true)))
    }

    @Test
    fun whatArrivesIsToldBeforeItReplaces() {
        val received = ProjectImportSummary(
            projectName = "il mulino",
            schoolName = "Liceo Galilei",
            trackCount = 5,
            profiles = emptyList(),
            seriesCount = 2,
            enabledSeriesCount = 2,
            narrationCount = 1,
            languageCount = 2,
            audioFileCount = 10,
            totalAudioBytes = 1_000,
            createdAt = "",
            sourceAppVersion = "",
            schemaVersion = 1,
            warnings = emptyList()
        )
        assertEquals(
            "Il mulino: 1 narrazione, 2 lingue, 5 attivatori. " +
                "Sostituisce tutto quello che c’è ora, audio compresi.",
            describe(received)
        )
        assertEquals(
            "Il mulino: 1 narrazione, 2 lingue, 5 attivatori. " +
                "Sostituisce tutto quello che c’è ora, audio compresi. Attenzione, manca un file.",
            describe(received.copy(warnings = listOf("Manca un file.")))
        )
    }
}
