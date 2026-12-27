package it.historia.player.data.project

import it.historia.player.data.audio.AudioImport
import it.historia.player.data.preferences.IdleTrackSettings
import it.historia.player.domain.player.DefaultAudioAssets
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuideStep
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.project.Voice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectEditorTest {
    private lateinit var fixture: ProjectTestFixture
    private val editor get() = fixture.editor
    private val adultIt = VersionKey("adult", "it")

    @Before
    fun setUp() {
        fixture = ProjectTestFixture()
        fixture.wipeProject()
    }

    private fun AudioGuide.names() = versions.map { "${it.narration.name}/${it.language.name}" }

    /** Una guida da tre attivatori, per adulti, in italiano. */
    private fun smallGuide(count: Int = 3) {
        editor.setName("Il Colosseo")
        editor.addNarration("adulti")
        editor.addLanguage("italiano")
        editor.setActivatorCount(count)
    }

    // ------------------------------------------------------------------ primo avvio

    @Test
    fun aNewPhoneStartsEmpty() {
        val guide = editor.load()
        assertFalse(guide.exists)
        assertEquals(GuideStep.What, guide.nextStep)
        assertEquals(emptyList<String>(), guide.names())
    }

    @Test
    fun theSentenceIsBuiltOnePieceAtATime() {
        editor.setName("Il Colosseo")
        assertEquals(GuideStep.Who, editor.load().nextStep)
        assertEquals(emptyList<Any>(), editor.load().narrations)

        editor.addNarration("adulti")
        editor.addNarration("Per bambini")
        assertEquals(GuideStep.Languages, editor.load().nextStep)

        editor.addLanguage("italiano")
        editor.addLanguage("English")
        assertEquals(GuideStep.Activators, editor.load().nextStep)
        assertEquals(0, editor.load().activatorCount)

        editor.setActivatorCount(5)
        val guide = editor.load()
        assertEquals(GuideStep.Audio, guide.nextStep)
        assertTrue(guide.sentenceComplete)
        assertEquals(listOf("adulti/italiano", "adulti/inglese", "bambini/italiano", "bambini/inglese"), guide.names())
        assertTrue(guide.versions.all { it.enabled && it.missing == 5 })
        assertEquals(20, guide.missingAudio)
        assertEquals(emptyList<Any>(), guide.readyVersions)
    }

    @Test
    fun onlyWhatWasChosenBecomesAVersion() {
        editor.setName("Il Colosseo")
        editor.addNarration("bambini")
        editor.addLanguage("inglese")
        editor.setActivatorCount(1)

        assertEquals(listOf("bambini/inglese"), editor.load().names())
        // La serie predefinita dell'app resta nel formato del progetto, ma spenta.
        val settings = fixture.projectSettingsStore.load(fixture.device)
        assertEquals(setOf("custom_profile_1:en"), settings.enabledSeries)
    }

    @Test
    fun undoingEverythingLeavesThePhoneEmpty() {
        editor.setName("Prova")
        editor.addNarration("adulti")
        editor.removeNarration("adult")
        editor.setName("")
        assertFalse(editor.load().exists)
    }

    @Test
    fun theOrderIsTheOneInWhichThingsAreChosen() {
        smallGuide()
        editor.addLanguage("arabo")
        editor.addLanguage("inglese")
        editor.addNarration("bambini")
        assertEquals(listOf("italiano", "arabo", "inglese"), editor.load().languages.map { it.name })
        assertEquals(listOf("adulti", "bambini"), editor.load().narrations.map { it.name })
    }

    // ------------------------------------------------------------------ narrazioni e lingue

    @Test
    fun aNarrationWithAudioIsShelvedAndComesBack() {
        smallGuide(1)
        editor.addNarration("bambini")
        val kids = VersionKey("custom_profile_1", "it")
        editor.importFor(kids, AudioUse.Activator(1), fixture.received("fiaba.mp3"))

        editor.removeNarration("custom_profile_1")
        val without = editor.load()
        assertEquals(listOf("adulti/italiano"), without.names())
        assertEquals(listOf("bambini"), without.shelvedNarrations.map { it.name })
        assertTrue(fixture.audioFiles().containsKey("custom_profile_1/it/tracks/fiaba.mp3"))

        editor.addNarration("Bambini")
        val back = editor.load().version(kids)!!
        assertTrue(back.enabled)
        assertTrue(back.complete)
    }

    @Test
    fun aNewNarrationNeverInheritsOldContent() {
        smallGuide(1)
        editor.addNarration("esperti")
        editor.removeNarration("custom_profile_1")
        assertEquals(emptyList<Any>(), editor.load().shelvedNarrations)
        // Residuo di una narrazione tolta con una versione precedente dell'app.
        fixture.writeAudio("custom_profile_1/it/tracks/vecchio.mp3", "vecchio")

        editor.addNarration("curiosi")
        val curious = editor.load().narrations.first { it.name == "curiosi" }
        assertNotEquals("custom_profile_1", curious.id)
        assertEquals(1, editor.load().version(VersionKey(curious.id, "it"))!!.missing)
    }

    @Test
    fun renamingKeepsAudioAndRefusesDuplicates() {
        smallGuide(1)
        editor.addNarration("esperti")
        val key = VersionKey("custom_profile_1", "it")
        editor.importFor(key, AudioUse.Activator(1), fixture.received("a.mp3"))

        editor.renameNarration("custom_profile_1", "per appassionati")
        assertEquals("appassionati", editor.load().version(key)!!.narration.name)
        assertTrue(editor.load().version(key)!!.complete)

        editor.renameNarration("custom_profile_1", "Adulti")
        assertEquals("appassionati", editor.load().version(key)!!.narration.name)
    }

    @Test
    fun aDialectIsALanguageLikeTheOthers() {
        smallGuide(1)
        editor.addLanguage("in Napoletano")
        val guide = editor.load()
        assertEquals(listOf("italiano", "napoletano"), guide.languages.map { it.name })
        assertEquals("custom_lang_1", guide.languages.last().id)
        editor.renameLanguage("custom_lang_1", "partenopeo")
        assertEquals("partenopeo", editor.load().languages.last().name)
        editor.renameLanguage("it", "toscano")
        assertEquals("italiano", editor.load().languages.first().name)
    }

    @Test
    fun aLanguageWithAudioIsShelvedAndComesBack() {
        smallGuide(1)
        // Il tedesco non è tra le lingue proposte: senza metterlo da parte sembrerebbe perso.
        editor.addLanguage("tedesco")
        val german = VersionKey("adult", "de")
        editor.importFor(german, AudioUse.Activator(1), fixture.received("eingang.mp3"))
        editor.removeLanguage("de")
        assertEquals(listOf("tedesco"), editor.load().shelvedLanguages.map { it.name })
        editor.addLanguage("Deutsch")
        assertTrue(editor.load().version(german)!!.complete)
        assertEquals(emptyList<Any>(), editor.load().shelvedLanguages)
    }

    /** Con la versione di prima ogni lingua, anche "it", aveva un nome scritto a mano. */
    private fun oldLanguages(vararg labels: Pair<String, String>) {
        fixture.buildRichProject()
        val settings = fixture.projectSettingsStore.load(fixture.device)
        fixture.projectSettingsStore.save(
            fixture.deviceId,
            settings.copy(languageLabels = settings.languageLabels + labels)
        )
    }

    @Test
    fun aLanguageIsKnownByItsNameWhateverItsCode() {
        oldLanguages("custom_lang_1" to "Română")
        val kids = VersionKey("custom_profile_1", "custom_lang_1")
        assertEquals("rumeno", editor.load().version(kids)!!.language.name)
        val audio = editor.load().version(kids)!!.activator(1)!!.audio
        assertEquals("storia.ogg", audio?.fileName)

        // Tolta e scelta di nuovo, è la stessa di prima: non una nuova e vuota.
        editor.removeLanguage("custom_lang_1")
        assertTrue(editor.load().shelvedLanguages.any { it.name == "rumeno" })
        editor.addLanguage("rumeno")
        assertEquals(listOf("it", "custom_lang_1"), editor.load().languages.map { it.id })
        assertEquals(audio, editor.load().version(kids)!!.activator(1)!!.audio)
        assertFalse("ro" in fixture.projectSettingsStore.load(fixture.device).languageLabels)
    }

    @Test
    fun aNameGivenToALanguageIsRespected() {
        oldLanguages("it" to "Siciliano")
        assertEquals("siciliano", editor.load().languages.first().name)
        assertTrue(editor.load().languages.first().renamable)
        editor.renameLanguage("it", "catanese")
        assertEquals("catanese", editor.load().languages.first().name)

        // L'italiano vero si aggiunge accanto, con i suoi audio.
        editor.addLanguage("italiano")
        val italian = editor.load().languages.last()
        assertEquals("italiano", italian.name)
        assertNotEquals("it", italian.id)
        assertEquals(1, editor.load().languages.count { it.id == "it" })
        assertNull(editor.load().version(VersionKey("adult", italian.id))!!.activator(1)!!.audio)
        assertEquals("01-ingresso.mp3", editor.load().version(adultIt)!!.activator(1)!!.audio?.fileName)
    }

    @Test
    fun twoLanguagesWithTheSameNameAreNotMixedUp() {
        oldLanguages("it" to "English", "en" to "Inglese")
        editor.addLanguage("inglese")
        assertEquals(setOf("it", "en"), editor.load().languages.map { it.id }.toSet() - "custom_lang_1")
        assertEquals("english", editor.load().languages.first { it.id == "it" }.name)
        assertEquals("inglese", editor.load().languages.first { it.id == "en" }.name)
        // Un nome che c'è già non si può dare.
        editor.renameLanguage("it", "inglese")
        assertEquals("english", editor.load().languages.first { it.id == "it" }.name)
        editor.renameLanguage("it", "italiano")
        assertEquals("italiano", editor.load().languages.first { it.id == "it" }.name)
        assertFalse(editor.load().languages.first { it.id == "it" }.renamable)
    }

    @Test
    fun oneVersionAlwaysStaysOn() {
        smallGuide(1)
        editor.setVersionEnabled(adultIt, false)
        assertTrue(editor.load().version(adultIt)!!.enabled)

        editor.addLanguage("inglese")
        editor.setVersionEnabled(adultIt, false)
        assertFalse(editor.load().version(adultIt)!!.enabled)
        // Togliendo l'unica accesa si riaccende quella rimasta.
        editor.removeLanguage("en")
        assertTrue(editor.load().version(adultIt)!!.enabled)
    }

    // ------------------------------------------------------------------ progetti di prima

    @Test
    fun aProjectMadeWithTheOldAppIsReadAsItWas() {
        fixture.buildRichProject()
        val before = fixture.projectState()
        val guide = editor.load()

        assertEquals("Castello di Santa Severa", guide.name)
        assertEquals(listOf("adulti", "bambini"), guide.narrations.map { it.name })
        assertEquals(listOf("italiano", "napoletano"), guide.languages.map { it.name })
        assertEquals(listOf(true, false, true, true), guide.versions.map { it.enabled })
        assertEquals(6, guide.activatorCount)
        // Leggere non cambia niente.
        assertEquals(before, fixture.projectState())

        val adult = guide.version(adultIt)!!
        assertEquals("Ingresso", adult.activator(1)!!.name)
        assertEquals(35, adult.activator(2)!!.volumePercent)
        // La traccia di prova dell'app vuol dire che l'audio manca ancora.
        assertNull(adult.activator(3)!!.audio)
        assertEquals(4, adult.missing)
        assertEquals("attesa.mp3", (adult.invite as Voice.Own).fileName)
        assertEquals(Voice.Ready(DefaultAudioAssets.IDLE), guide.version(VersionKey("custom_profile_1", "it"))!!.invite)
        assertEquals("musica.mp3", (guide.music.track as Voice.Own).fileName)
    }

    @Test
    fun oldProjectsKeepEverythingWhenEdited() {
        fixture.buildRichProject()
        val files = fixture.audioFiles()
        editor.setName("Castello")
        val kidsNap = VersionKey("custom_profile_1", "custom_lang_1")

        val settings = fixture.projectSettingsStore.load(fixture.device)
        assertEquals(listOf("adult", "custom_profile_1"), settings.chosenProfiles)
        assertEquals(listOf("it", "custom_lang_1"), settings.chosenLanguages)
        assertEquals(setOf("adult:it", "custom_profile_1:it", "custom_profile_1:custom_lang_1"), settings.enabledSeries)
        assertEquals(files, fixture.audioFiles())
        assertEquals("Liceo Galilei", editor.load().school)
        // Un file raggiunto dalla cartella di un'altra versione continua a suonare.
        assertEquals("audio/default_project/adult/custom_lang_1/tracks/eco.mp3", editor.load().version(kidsNap)!!.activator(2)!!.audio!!.path)

        // L'inglese spento torna con i suoi contenuti quando lo si sceglie.
        editor.addLanguage("inglese")
        val english = editor.load().version(VersionKey("adult", "en"))!!
        assertEquals("Entrance", english.activator(1)!!.name)
        assertEquals("welcome.mp3", (english.presentation as Voice.Own).fileName)
    }

    @Test
    fun placeholdersOfTheOldAppAreNotChoices() {
        fixture.projectSettingsStore.save(
            fixture.deviceId,
            fixture.projectSettingsStore.load(fixture.device).copy(trackCountChosen = true)
        )
        val guide = editor.load()
        assertTrue(guide.exists)
        assertEquals("", guide.name)
        assertEquals("", guide.school)
        assertEquals(GuideStep.What, guide.nextStep)
    }

    // ------------------------------------------------------------------ attivatori e file

    @Test
    fun severalFilesGoToTheirActivators() {
        smallGuide(3)
        val results = editor.importMissing(
            adultIt,
            fixture.received(listOf("10_c.mp3", "2_b.mp3", "1_a.mp3", "3_d.mp3"))
        )
        assertEquals(4, results.count { it is AudioImport.Done })
        assertEquals(listOf(AudioImport.Done("10_c.mp3", spare = true)), results.filter { it is AudioImport.Done && it.spare })
        val version = editor.load().version(adultIt)!!
        assertEquals(listOf("1_a.mp3", "2_b.mp3", "3_d.mp3"), version.activators.map { it.audio?.fileName })
        assertEquals(listOf("10_c.mp3"), version.files.filter { it.unused }.map { it.name })
        assertEquals(listOf(adultIt), editor.load().readyVersions.map { it.key })
        assertNull(editor.load().nextStep)
    }

    @Test
    fun whatIsNotAudioTakesNobodysPlace() {
        smallGuide(2)
        val results = editor.importMissing(
            adultIt,
            listOf("arena.mp3" to "uno", "foto.jpg" to "non-audio", "uscita.mp3" to "due")
                .map { (name, content) -> fixture.document(name, content) }
                .let(fixture.userAudioStore::receive)
        )
        assertEquals(
            setOf(AudioImport.Done("arena.mp3"), AudioImport.Done("uscita.mp3"), AudioImport.NotAudio("foto.jpg")),
            results.toSet()
        )
        assertTrue(editor.load().version(adultIt)!!.complete)
    }

    @Test
    fun aFileThatArrivesTooLateLeavesNoTrace() {
        smallGuide(1)
        editor.addLanguage("inglese")
        val english = VersionKey("adult", "en")
        val slow = fixture.received("slow.mp3")
        editor.removeLanguage("en")
        assertEquals(slow, editor.importFor(english, AudioUse.Activator(1), slow))
        assertEquals(emptyList<AudioImport>(), editor.importMissing(english, listOf(slow)))
        assertEquals(emptyMap<String, String>(), fixture.audioFiles())
        val copy = (slow as AudioImport.Received).file
        assertTrue(copy.isFile)
        fixture.userAudioStore.clearReceived()
        assertFalse(copy.exists())
        assertEquals(emptyList<Any>(), editor.load().shelvedLanguages)
    }

    @Test
    fun whatIsNotAudioIsRefused() {
        smallGuide(1)
        val pdf = editor.importFor(adultIt, AudioUse.Activator(1), fixture.received("programma.pdf", "non-audio"))
        assertEquals(AudioImport.NotAudio("programma.pdf"), pdf)
        val voice = editor.importFor(adultIt, AudioUse.Activator(1), fixture.received("nota vocale.amr", "voce"))
        assertEquals(AudioImport.Done("nota vocale.mp3"), voice)
        assertEquals(setOf("adult/it/tracks/nota vocale.mp3"), fixture.audioFiles().keys)
    }

    @Test
    fun filesNeverHideEachOther() {
        smallGuide(2)
        // "00.mp3" è il nome della traccia di prova dell'app: il file prende un altro nome.
        editor.importFor(adultIt, AudioUse.Activator(1), fixture.received("00.mp3", "prima"))
        editor.importFor(adultIt, AudioUse.Activator(2), fixture.received("città.mp3", "uno"))
        editor.importFor(adultIt, AudioUse.Activator(2), fixture.received("citta.mp3", "due"))
        assertEquals(
            mapOf("00-2.mp3" to "prima", "citta.mp3" to "uno", "citta-2.mp3" to "due"),
            fixture.audioFiles().mapKeys { it.key.substringAfterLast('/') }
        )
        assertTrue(editor.load().version(adultIt)!!.complete)
    }

    @Test
    fun fewerActivatorsLoseNothing() {
        smallGuide(3)
        editor.importMissing(adultIt, fixture.received(listOf("1.mp3", "2.mp3", "3.mp3")))
        editor.nameActivator(adultIt, 3, "Epigrafe")
        editor.setActivatorVolume(adultIt, 3, 40)

        editor.setActivatorCount(1)
        editor.setActivatorVolume(adultIt, 1, 70)
        assertEquals(1, editor.load().version(adultIt)!!.activators.size)
        editor.setActivatorCount(3)
        val third = editor.load().version(adultIt)!!.activator(3)!!
        assertEquals(listOf("3.mp3", "Epigrafe", 40), listOf(third.audio?.fileName, third.name, third.volumePercent))
    }

    @Test
    fun namesAreSharedByTheNarrationsOfALanguage() {
        smallGuide(2)
        editor.addNarration("bambini")
        editor.addLanguage("inglese")
        val kidsIt = VersionKey("custom_profile_1", "it")
        editor.nameActivator(kidsIt, 2, "La tana")
        editor.nameActivator(adultIt, 1, "Ingresso")
        editor.nameActivator(adultIt, 2, "Sotterranei")

        val guide = editor.load()
        assertEquals(listOf("Ingresso", "Sotterranei"), guide.version(adultIt)!!.activators.map { it.name })
        // "La tana" era arrivato anche agli adulti, che poi hanno scelto altro: ai bambini resta.
        assertEquals(listOf("Ingresso", "Sotterranei"), guide.version(kidsIt)!!.activators.map { it.name })
        assertEquals(listOf("", ""), guide.version(VersionKey("adult", "en"))!!.activators.map { it.name })

        editor.nameActivator(kidsIt, 2, "La tana")
        editor.nameActivator(adultIt, 1, "Porta")
        assertEquals("Porta", editor.load().version(kidsIt)!!.activator(1)!!.name)
    }

    @Test
    fun oneFileCanDoMoreThanOneThing() {
        smallGuide(1)
        editor.importFor(adultIt, AudioUse.Activator(1), fixture.received("voce.mp3"))
        val file = editor.load().version(adultIt)!!.files.single()
        editor.assign(adultIt, AudioUse.Invite, file)
        editor.assign(adultIt, AudioUse.Presentation, file)

        val version = editor.load().version(adultIt)!!
        assertEquals(1, version.files.size)
        assertEquals(3, version.files.single().copies.size)
        assertEquals(
            listOf(AudioUse.Activator(1), AudioUse.Presentation, AudioUse.Invite),
            version.files.single().uses
        )

        editor.assign(adultIt, AudioUse.Invite, null)
        assertEquals(Voice.Ready(DefaultAudioAssets.IDLE), editor.load().version(adultIt)!!.invite)
        assertEquals(IdleTrackSettings(true, null), fixture.idleSettingsStore.loadTrackSettings(fixture.ctx("adult", "it")))

        editor.deleteFiles(adultIt, editor.load().version(adultIt)!!.files)
        val after = editor.load().version(adultIt)!!
        assertEquals(emptyList<Any>(), after.files)
        assertEquals(1, after.missing)
        assertEquals(Voice.None, after.presentation)
        assertEquals(emptyMap<String, String>(), fixture.audioFiles())
    }

    @Test
    fun aFileUsedByAnotherVersionIsNotCalledUnused() {
        fixture.buildRichProject()
        editor.setName("Castello")
        val adult = editor.load().version(adultIt)!!
        val shared = adult.files.first { it.name == "01-ingresso.mp3" }
        assertTrue(shared.usedElsewhere)
        assertEquals(listOf("non-associato.m4a"), adult.files.filter { it.unused }.map { it.name })

        // Tolta dai bambini, che la prendevano in prestito, agli adulti resta.
        val kids = VersionKey("custom_profile_1", "it")
        val borrowed = editor.load().version(kids)!!.files.first { it.name == "01-ingresso.mp3" }
        editor.deleteFiles(kids, listOf(borrowed))
        assertNull(editor.load().version(kids)!!.activator(4)!!.audio)
        assertEquals("01-ingresso.mp3", editor.load().version(adultIt)!!.activator(1)!!.audio?.fileName)
    }

    // ------------------------------------------------------------------ musica, archivio, da capo

    @Test
    fun musicCanBeYoursOrTheReadyOne() {
        assertEquals(AudioImport.Done("coro.mp3"), editor.importMusic(fixture.received("coro.mp3")))
        editor.updateMusic { it.copy(enabled = true, fullVolumePercent = 40f, duckedVolumePercent = 0.6f) }
        val music = editor.load().music
        assertEquals("coro.mp3", (music.track as Voice.Own).fileName)
        assertEquals(0.6f, music.underVoicesPercent)
        editor.chooseMusic(null)
        assertEquals(Voice.Ready(DefaultAudioAssets.BACKGROUND), editor.load().music.track)
        assertEquals(listOf("coro.mp3"), editor.load().music.files.map { it.name })
    }

    @Test
    fun theSentenceTravelsWithTheArchive() {
        smallGuide(1)
        editor.addNarration("curiosi")
        editor.addNarration("bambini")
        editor.addLanguage("dialetto")
        editor.addLanguage("inglese")
        editor.setVersionEnabled(VersionKey("custom_profile_1", "en"), false)
        editor.importMissing(adultIt, fixture.received(listOf("1.mp3")))
        val source = fixture.projectState()
        val guide = editor.load()
        val archive = fixture.exportBytes()

        fixture.buildOtherProject()
        val prepared = fixture.prepare(archive)
        assertEquals(3, prepared.summary.narrationCount)
        assertEquals(3, prepared.summary.languageCount)
        fixture.manager.applyImport(prepared)
        assertEquals(source.snapshot, fixture.projectState().snapshot)
        assertEquals(guide, editor.load())
    }

    @Test
    fun startingOverForgetsEverything() {
        fixture.buildRichProject()
        editor.clear()
        assertFalse(editor.load().exists)
        assertEquals(emptyMap<String, String>(), fixture.audioFiles())
        assertTrue(fixture.storage.preferenceSections(fixture.deviceId).all { it.entries().isEmpty() })
    }
}
