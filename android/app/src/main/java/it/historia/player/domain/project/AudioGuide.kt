package it.historia.player.domain.project

import java.io.Serializable

/** Una narrazione scelta: chi ascolta, o perché ("adulti", "approfondire"). */
data class Narration(val id: String, val name: String)

/** Una lingua scelta, con il nome che ha nella frase ("italiano"). */
data class GuideLanguage(val id: String, val name: String) {
    /** Una lingua conosciuta ha già il suo nome; un dialetto, o una che è stata ribattezzata, no. */
    val renamable: Boolean get() = LanguageCatalog.match(name)?.id != id
}

/** Una versione dell'audioguida: una narrazione in una lingua. */
data class VersionKey(val narration: String, val language: String) : Serializable

/** A che cosa serve un file audio dentro una versione. */
sealed interface AudioUse : Serializable {
    data class Activator(val number: Int) : AudioUse
    data object Presentation : AudioUse
    data object Invite : AudioUse
    data object ExplorationIntro : AudioUse
}

/** Un file caricato. Lo stesso audio può stare in più cartelle ([copies]): per chi gestisce è uno. */
data class AudioFile(
    val name: String,
    val sizeBytes: Long,
    val copies: List<String>,
    val uses: List<AudioUse> = emptyList(),
    /** Lo fa ascoltare anche un'altra versione. */
    val usedElsewhere: Boolean = false
) {
    val path: String get() = copies.first()
    val unused: Boolean get() = uses.isEmpty() && !usedElsewhere
}

/** Una voce che può essere quella pronta dell'app, una vostra, oppure mancare. */
sealed interface Voice {
    val path: String?

    data class Ready(override val path: String) : Voice
    data class Own(override val path: String, val fileName: String) : Voice
    data object None : Voice {
        override val path: String? = null
    }
}

data class Activator(
    val number: Int,
    /** Nome scelto da voi, vuoto se non c'è. */
    val name: String,
    /** Audio associato; `null` se manca ancora. */
    val audio: Voice.Own?,
    val volumePercent: Int
)

data class Version(
    val narration: Narration,
    val language: GuideLanguage,
    val enabled: Boolean,
    val activators: List<Activator>,
    val presentation: Voice,
    val invite: Voice,
    val explorationIntro: Voice,
    val files: List<AudioFile>
) {
    val key: VersionKey get() = VersionKey(narration.id, language.id)
    val missing: Int get() = activators.count { it.audio == null }
    val complete: Boolean get() = activators.isNotEmpty() && missing == 0

    fun activator(number: Int): Activator? = activators.firstOrNull { it.number == number }
}

data class GuideMusic(
    val enabled: Boolean = false,
    val track: Voice = Voice.None,
    val files: List<AudioFile> = emptyList(),
    /** Vero se suona solo sotto le voci, falso se accompagna anche l'attesa. */
    val onlyUnderVoices: Boolean = false,
    val waitingPercent: Float = 100f,
    val underVoicesPercent: Float = 8f
)

/** I pezzi della frase, nell'ordine in cui si completano. */
enum class GuideStep { What, Who, Languages, Activators, Audio }

/** L'audioguida di questo telefono, come la vede chi la gestisce e chi la visita. */
data class AudioGuide(
    /** Falso finché non c'è niente: l'app parte vuota. */
    val exists: Boolean = false,
    val name: String = "",
    val school: String = "",
    val narrations: List<Narration> = emptyList(),
    val languages: List<GuideLanguage> = emptyList(),
    /** Narrazioni e lingue non scelte che hanno ancora audio da parte. */
    val shelvedNarrations: List<Narration> = emptyList(),
    val shelvedLanguages: List<GuideLanguage> = emptyList(),
    /** Zero finché non è stato scelto. */
    val activatorCount: Int = 0,
    /** Ogni narrazione in ogni lingua, comprese le versioni spente. */
    val versions: List<Version> = emptyList(),
    val music: GuideMusic = GuideMusic(),
    val inviteMinutes: Int = 5,
    val explorationMinutes: Int = 3
) {
    val activeVersions: List<Version> get() = versions.filter { it.enabled }
    val incompleteVersions: List<Version> get() = activeVersions.filterNot { it.complete }

    /** Le sole versioni che chi visita può scegliere: accese e con tutti gli audio. */
    val readyVersions: List<Version> get() = activeVersions.filter { it.complete }

    /** Quanti audio mancano in tutto. */
    val missingAudio: Int get() = activeVersions.sumOf { it.missing }

    /** La prima cosa che manca: è quella in giallo. */
    val nextStep: GuideStep?
        get() = when {
            name.isBlank() -> GuideStep.What
            narrations.isEmpty() -> GuideStep.Who
            languages.isEmpty() -> GuideStep.Languages
            activatorCount == 0 -> GuideStep.Activators
            missingAudio > 0 -> GuideStep.Audio
            else -> null
        }

    /** Vero se la frase è finita, anche se mancano degli audio. */
    val sentenceComplete: Boolean get() = nextStep == null || nextStep == GuideStep.Audio

    fun version(key: VersionKey?): Version? = versions.firstOrNull { it.key == key }

    /** Le lingue pronte per chi visita, nell'ordine della frase. */
    val readyLanguages: List<GuideLanguage> get() = readyVersions.map { it.language }.distinct()

    fun readyVersionsIn(languageId: String): List<Version> = readyVersions.filter { it.language.id == languageId }
}
