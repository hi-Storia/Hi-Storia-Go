package it.historia.player.data.project

import it.historia.player.data.audio.AudioImport
import it.historia.player.data.audio.StoredAudio
import it.historia.player.data.audio.UserAudioStore
import it.historia.player.data.preferences.BackgroundMusicSettings
import it.historia.player.data.preferences.BackgroundMusicSettingsStore
import it.historia.player.data.preferences.ExplorationSettings
import it.historia.player.data.preferences.ExplorationSettingsStore
import it.historia.player.data.preferences.ExplorationTrackSettings
import it.historia.player.data.preferences.IdleSettings
import it.historia.player.data.preferences.IdleSettingsStore
import it.historia.player.data.preferences.IdleTrackSettings
import it.historia.player.data.preferences.PresentationSettings
import it.historia.player.data.preferences.PresentationSettingsStore
import it.historia.player.data.preferences.ProjectSettings
import it.historia.player.data.preferences.ProjectSettingsStore
import it.historia.player.data.preferences.SignalMappingStore
import it.historia.player.domain.model.PlaybackContext
import it.historia.player.domain.player.DefaultAudioAssets
import it.historia.player.domain.player.DeviceDefinition
import it.historia.player.domain.player.TrackResolver
import it.historia.player.domain.project.Activator
import it.historia.player.domain.project.AudioFile
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.AudioPlacement
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuideLanguage
import it.historia.player.domain.project.GuideMusic
import it.historia.player.domain.project.GuideNames
import it.historia.player.domain.project.LanguageCatalog
import it.historia.player.domain.project.Narration
import it.historia.player.domain.project.NarrationCatalog
import it.historia.player.domain.project.NaturalOrder
import it.historia.player.domain.project.Version
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.project.Voice
import java.io.File
import java.io.IOException

/**
 * Legge e modifica l'audioguida di questo telefono. Ogni modifica è salvata subito, con le stesse
 * chiavi e cartelle di sempre: i progetti nati con le versioni precedenti e gli archivi restano validi.
 *
 * Le versioni sono tutte le coppie narrazione × lingua scelte. Ciò che non è scelto ma ha ancora
 * audio resta da parte nel progetto, spento, e torna se lo si sceglie di nuovo.
 *
 * I metodi leggono e scrivono su disco: vanno chiamati fuori dal thread principale.
 */
class ProjectEditor(
    private val device: DeviceDefinition,
    private val audio: UserAudioStore,
    private val settings: ProjectSettingsStore,
    private val signals: SignalMappingStore,
    private val idle: IdleSettingsStore,
    private val exploration: ExplorationSettingsStore,
    private val presentation: PresentationSettingsStore,
    private val music: BackgroundMusicSettingsStore,
    private val storage: ProjectStorage,
    private val trashDir: File,
    assetExists: (String) -> Boolean
) {
    private val deviceId = device.deviceId
    private val builtInLanguages = device.profiles.associate { it.profileId to it.languages }
    private val knownAssets = mutableMapOf<String, Boolean>()
    private val isAsset: (String) -> Boolean = { path -> knownAssets.getOrPut(path) { assetExists(path) } }

    // ------------------------------------------------------------------ lettura

    fun load(): AudioGuide {
        val inviteMinutes = idle.load(deviceId).timeoutMinutes
        val explorationMinutes = exploration.load(deviceId).timeoutMinutes
        if (!exists()) {
            return AudioGuide(
                music = loadMusic(),
                inviteMinutes = inviteMinutes,
                explorationMinutes = explorationMinutes
            )
        }
        val stored = settings.load(device)
        val choices = choicesOf(stored)
        val model = modelOf(stored)
        val count = if (stored.trackCountChosen) stored.trackCount else 0
        val listeners = listenersByPath(model + choices.grid, count)
        return AudioGuide(
            exists = true,
            name = stored.culturalAssetName.takeUnless { it == device.displayName }.orEmpty().trim(),
            school = stored.schoolName.takeUnless { it == ProjectSettingsStore.placeholderSchool(device) }
                .orEmpty()
                .trim(),
            narrations = choices.narrations.map { narration(stored, it) },
            languages = choices.languages.map { language(stored, it) },
            shelvedNarrations = model.map { it.narration }
                .distinct()
                .filter { id -> id !in choices.narrations && model.any { it.narration == id && hasContent(it) } }
                .map { narration(stored, it) },
            shelvedLanguages = model.map { it.language }
                .distinct()
                .filter { id -> id !in choices.languages && model.any { it.language == id && hasContent(it) } }
                .map { language(stored, it) },
            activatorCount = count,
            versions = choices.grid.map { key -> loadVersion(stored, key, count, listeners) },
            music = loadMusic(),
            inviteMinutes = inviteMinutes,
            explorationMinutes = explorationMinutes
        )
    }

    /** Falso su un telefono in cui non è mai stato scritto né caricato niente. */
    fun exists(): Boolean {
        return storage.preferenceSections(deviceId).any { it.entries().isNotEmpty() } ||
            storage.projectAudioDir(deviceId).walkTopDown().any { it.isFile }
    }

    private fun loadVersion(
        stored: ProjectSettings,
        key: VersionKey,
        count: Int,
        listeners: Map<String, Set<VersionKey>>
    ): Version {
        val context = contextOf(key)
        val mappings = signals.loadStoredMappings(context)
        val labels = signals.loadLabels(context, SignalMappingStore.MAX_SIGNAL)
        val volumes = signals.loadVolumes(context, SignalMappingStore.MAX_SIGNAL)
        val activators = (1..count).map { number ->
            Activator(
                number = number,
                name = labels[number].orEmpty(),
                audio = mappings[number]?.let { resolveTrack(it, context) },
                volumePercent = volumes[number] ?: 100
            )
        }
        val idleTrack = idle.loadTrackSettings(context)
        val explorationTrack = exploration.loadTrackSettings(context)
        val version = Version(
            narration = narration(stored, key.narration),
            language = language(stored, key.language),
            enabled = stored.isEnabled(key),
            activators = activators,
            presentation = ownVoice(context, ProjectAudioKind.PRESENTATION, presentation.load(context).customTrackKey),
            invite = if (idleTrack.useDefaultTrack) {
                Voice.Ready(DefaultAudioAssets.IDLE)
            } else {
                ownVoice(context, ProjectAudioKind.IDLE, idleTrack.customTrackKey)
            },
            explorationIntro = if (explorationTrack.useDefaultTrack) {
                Voice.Ready(DefaultAudioAssets.EXPLORATION_INTRO)
            } else {
                ownVoice(context, ProjectAudioKind.EXPLORATION, explorationTrack.customTrackKey)
            },
            files = emptyList()
        )
        return version.copy(files = filesOf(version, listeners))
    }

    /** I file della versione, qualunque sia la cartella: chi gestisce ne vede uno per audio. */
    private fun filesOf(version: Version, listeners: Map<String, Set<VersionKey>>): List<AudioFile> {
        val own = storedAudio(version.key)
        val ownPaths = own.map { it.relativePath }.toSet()
        // Associazioni di progetti vecchi che pescano dalle cartelle di un'altra versione.
        val borrowed = version.activators
            .mapNotNull { it.audio }
            .filter { it.path !in ownPaths }
            .distinct()
            .map { StoredAudio(it.fileName, it.path, audio.fileFor(it.path).length()) }
        return (own + borrowed)
            .groupBy { it.name to it.sizeBytes }
            .map { (identity, copies) ->
                val paths = copies.map { it.relativePath }
                AudioFile(
                    name = identity.first,
                    sizeBytes = identity.second,
                    copies = paths,
                    uses = usesOf(version, paths),
                    usedElsewhere = paths.any { path -> listeners[path].orEmpty().any { it != version.key } }
                )
            }
            .sortedWith(compareBy(NaturalOrder) { it.name })
    }

    private fun usesOf(version: Version, paths: List<String>): List<AudioUse> = buildList {
        version.activators.filter { it.audio?.path in paths }.forEach { add(AudioUse.Activator(it.number)) }
        if (version.presentation.path in paths) add(AudioUse.Presentation)
        if (version.invite.path in paths) add(AudioUse.Invite)
        if (version.explorationIntro.path in paths) add(AudioUse.ExplorationIntro)
    }

    /** Quali versioni fanno ascoltare ciascun file dagli attivatori: alcune pescano da cartelle altrui. */
    private fun listenersByPath(keys: List<VersionKey>, count: Int): Map<String, Set<VersionKey>> {
        val listeners = mutableMapOf<String, MutableSet<VersionKey>>()
        keys.distinct().forEach { key ->
            val context = contextOf(key)
            signals.loadStoredMappings(context)
                .filterKeys { it <= count }
                .values
                .mapNotNull { resolveTrack(it, context)?.path }
                .forEach { path -> listeners.getOrPut(path) { mutableSetOf() } += key }
        }
        return listeners
    }

    private fun loadMusic(): GuideMusic {
        val stored = music.load(deviceId)
        val files = audio.audioIn(audio.backgroundDirectoryFor(deviceId))
        val track = when {
            stored.useDefaultTrack -> Voice.Ready(DefaultAudioAssets.BACKGROUND)
            else -> files.firstOrNull { it.name == stored.customTrackKey }
                ?.let { Voice.Own(it.relativePath, it.name) }
                ?: Voice.None
        }
        return GuideMusic(
            enabled = stored.enabled,
            track = track,
            files = files
                .map { AudioFile(name = it.name, sizeBytes = it.sizeBytes, copies = listOf(it.relativePath)) }
                .sortedWith(compareBy(NaturalOrder) { it.name }),
            onlyUnderVoices = stored.onlyDuringTracks,
            waitingPercent = stored.fullVolumePercent,
            underVoicesPercent = stored.duckedVolumePercent
        )
    }

    // ------------------------------------------------------------------ la frase

    fun setName(text: String) = update { it.copy(culturalAssetName = oneLine(text, GuideNames.MAX_TITLE_LENGTH)) }

    fun setSchool(text: String) = update { it.copy(schoolName = oneLine(text, GuideNames.MAX_TITLE_LENGTH)) }

    /** Zero vuol dire "non ancora scelto". */
    fun setActivatorCount(count: Int) = update {
        it.copy(
            trackCount = count.coerceIn(ProjectSettingsStore.MIN_TRACK_COUNT, ProjectSettingsStore.MAX_TRACK_COUNT),
            trackCountChosen = count > 0
        )
    }

    fun addNarration(text: String) {
        val name = GuideNames.narration(text)
        if (name.isEmpty()) return
        choose { stored, choices ->
            val known = knownNarrations(stored).firstOrNull { GuideNames.same(it.name, name) }?.id
            val id = known ?: newNarrationId(stored, choices, name)
            if (id in choices.narrations) return
            stored.copy(profileLabels = stored.profileLabels + (id to GuideNames.label(name))) to
                choices.copy(narrations = choices.narrations + id)
        }
    }

    fun removeNarration(id: String) = choose { stored, choices ->
        stored to choices.copy(narrations = choices.narrations - id)
    }

    /** Cambia nome a una narrazione senza toccare i suoi audio. */
    fun renameNarration(id: String, text: String) {
        val name = GuideNames.narration(text)
        choose { stored, choices ->
            if (name.isEmpty() || knownNarrations(stored).any { it.id != id && GuideNames.same(it.name, name) }) return
            stored.copy(profileLabels = stored.profileLabels + (id to GuideNames.label(name))) to choices
        }
    }

    /** [text] è una lingua conosciuta, comunque scritta, o il nome di una nuova (un dialetto). */
    fun addLanguage(text: String) {
        val name = GuideNames.language(text)
        if (name.isEmpty()) return
        val known = LanguageCatalog.match(name)
        choose { stored, choices ->
            // Prima quelle che ci sono già, qualunque codice abbiano: possono avere degli audio.
            val id = languageNamed(stored, name)
                ?: known?.let { languageNamed(stored, it.name) }
                ?: known?.id?.takeIf { it !in stored.languageLabels }
                ?: "$CUSTOM_LANGUAGE${nextNumber(CUSTOM_LANGUAGE, stored)}"
            if (id in choices.languages) return
            val label = stored.languageLabels[id] ?: GuideNames.label(known?.name ?: name)
            stored.copy(languageLabels = stored.languageLabels + (id to label)) to
                choices.copy(languages = choices.languages + id)
        }
    }

    fun removeLanguage(id: String) = choose { stored, choices ->
        stored to choices.copy(languages = choices.languages - id)
    }

    /** Solo per quelle con un nome dato da voi, vedi [GuideLanguage.renamable]. */
    fun renameLanguage(id: String, text: String) {
        val name = GuideNames.language(text)
        val known = LanguageCatalog.match(name)
        choose { stored, choices ->
            val sameName = listOfNotNull(languageNamed(stored, name), known?.let { languageNamed(stored, it.name) })
            if (name.isEmpty() || !language(stored, id).renamable || sameName.any { it != id }) return
            stored.copy(languageLabels = stored.languageLabels + (id to GuideNames.label(name))) to choices
        }
    }

    /** Accende o spegne una versione; almeno una resta accesa. */
    fun setVersionEnabled(key: VersionKey, enabled: Boolean) = update { stored ->
        val seriesKey = seriesKeyOf(key)
        val series = if (enabled) stored.enabledSeries + seriesKey else stored.enabledSeries - seriesKey
        val grid = choicesOf(stored).grid
        if (grid.none { seriesKeyOf(it) in series }) return
        stored.copy(enabledSeries = series)
    }

    // ------------------------------------------------------------------ gli attivatori

    /** Il nome vale per la lingua: le altre narrazioni lo prendono se non ne avevano uno proprio. */
    fun nameActivator(key: VersionKey, number: Int, text: String) {
        val name = oneLine(text, GuideNames.MAX_NAME_LENGTH)
        val before = signals.loadLabels(contextOf(key), SignalMappingStore.MAX_SIGNAL)[number].orEmpty()
        val sameLanguage = modelOf(settings.load(device)).filter { it.language == key.language && it != key }
        signals.saveLabel(contextOf(key), number, name, SignalMappingStore.MAX_SIGNAL)
        sameLanguage.map(::contextOf).forEach { context ->
            val other = signals.loadLabels(context, SignalMappingStore.MAX_SIGNAL)[number].orEmpty()
            if (other.isEmpty() || other == before) {
                signals.saveLabel(context, number, name, SignalMappingStore.MAX_SIGNAL)
            }
        }
    }

    fun setActivatorVolume(key: VersionKey, number: Int, percent: Int) {
        signals.saveVolume(contextOf(key), number, percent, SignalMappingStore.MAX_SIGNAL)
    }

    // ------------------------------------------------------------------ i file

    /** Mette al suo posto un file appena arrivato, a meno che intanto la versione non sia stata tolta. */
    fun importFor(key: VersionKey, use: AudioUse, arrived: AudioImport): AudioImport {
        if (key !in choicesOf(settings.load(device)).grid) return arrived
        val result = audio.place(audio.directoryFor(contextOf(key), kindOf(use)), arrived)
        if (result is AudioImport.Done) setUse(key, use, result.fileName)
        return result
    }

    /** Dà i file appena arrivati agli attivatori che ne sono ancora senza. */
    fun importMissing(key: VersionKey, arrived: List<AudioImport>): List<AudioImport> {
        val version = load().version(key) ?: return emptyList()
        val missing = version.activators.filter { it.audio == null }.map { it.number }
        // Quello che non è un audio non occupa il posto degli altri.
        val (others, voices) = arrived.partition { it is AudioImport.NotAudio }
        val sorted = voices.sortedWith(compareBy(NaturalOrder) { it.displayName })
        val targets = AudioPlacement.targets(sorted.map { it.displayName }, missing, version.activators.size)
        val directory = audio.directoryFor(contextOf(key), ProjectAudioKind.TRACKS)
        return others + sorted.zip(targets) { voice, number ->
            val result = audio.place(directory, voice)
            when {
                result !is AudioImport.Done -> result
                number == null -> result.copy(spare = true)
                else -> result.also { setUse(key, AudioUse.Activator(number), it.fileName) }
            }
        }
    }

    /** Mette al suo posto un file già caricato. Senza file il posto si svuota, o torna alla voce pronta. */
    fun assign(key: VersionKey, use: AudioUse, file: AudioFile?) {
        if (file == null) return setUse(key, use, null)
        val directory = audio.directoryFor(contextOf(key), kindOf(use))
        val name = file.copies.firstOrNull { it.startsWith("$directory/") }?.substringAfterLast('/')
            ?: audio.copyInto(directory, file.path)
            ?: throw IOException("Copia di ${file.name} non riuscita")
        setUse(key, use, name)
    }

    /** Elimina dei file e ogni loro uso in questa versione. */
    fun deleteFiles(key: VersionKey, files: List<AudioFile>) {
        val own = "audio/$deviceId/${key.narration}/${key.language}/"
        files.forEach { file ->
            file.uses.forEach { setUse(key, it, null) }
            file.copies.filter { it.startsWith(own) }.forEach(audio::delete)
        }
    }

    private fun setUse(key: VersionKey, use: AudioUse, fileName: String?) {
        val context = contextOf(key)
        when (use) {
            is AudioUse.Activator -> {
                val stored = signals.loadStoredMappings(context)
                val updated = if (fileName == null) stored - use.number else stored + (use.number to fileName)
                signals.save(context, updated, SignalMappingStore.MAX_SIGNAL)
            }
            AudioUse.Presentation -> presentation.save(context, PresentationSettings(fileName))
            AudioUse.Invite -> idle.saveTrackSettings(context, IdleTrackSettings(fileName == null, fileName))
            AudioUse.ExplorationIntro ->
                exploration.saveTrackSettings(context, ExplorationTrackSettings(fileName == null, fileName))
        }
    }

    // ------------------------------------------------------------------ musica e tempi

    fun updateMusic(change: (BackgroundMusicSettings) -> BackgroundMusicSettings) {
        music.save(deviceId, change(music.load(deviceId)))
    }

    /** Senza file si torna alla musica pronta. */
    fun chooseMusic(file: AudioFile?) = updateMusic {
        it.copy(useDefaultTrack = file == null, customTrackKey = file?.name)
    }

    fun importMusic(arrived: AudioImport): AudioImport {
        val result = audio.place(audio.backgroundDirectoryFor(deviceId), arrived)
        if (result is AudioImport.Done) {
            updateMusic { it.copy(useDefaultTrack = false, customTrackKey = result.fileName) }
        }
        return result
    }

    fun setInviteMinutes(minutes: Int) = idle.save(deviceId, IdleSettings(minutes))

    fun setExplorationMinutes(minutes: Int) = exploration.save(deviceId, ExplorationSettings(minutes))

    // ------------------------------------------------------------------ da capo

    /** Cancella frase, audio e impostazioni. */
    fun clear() {
        // Gli audio cambiano posto in un colpo solo: un'interruzione non ne lascia metà.
        trashDir.deleteRecursively()
        val audioDir = storage.projectAudioDir(deviceId)
        if (audioDir.exists() && !audioDir.renameTo(trashDir)) audioDir.deleteRecursively()
        storage.preferenceSections(deviceId).forEach { it.clear() }
        trashDir.deleteRecursively()
    }

    // ------------------------------------------------------------------ scelte e versioni

    private data class Choices(val narrations: List<String>, val languages: List<String>) {
        val grid: List<VersionKey>
            get() = narrations.flatMap { narration -> languages.map { VersionKey(narration, it) } }
    }

    private fun choicesOf(stored: ProjectSettings): Choices {
        val narrations = stored.chosenProfiles
        val languages = stored.chosenLanguages
        if (narrations != null || languages != null) return Choices(narrations.orEmpty(), languages.orEmpty())
        if (!exists()) return Choices(emptyList(), emptyList())
        val active = modelOf(stored).filter { stored.isEnabled(it) }
        return Choices(
            narrations = active.map { it.narration }.distinct(),
            languages = active.map { it.language }.distinct().sortedBy { id ->
                LanguageCatalog.all.indexOfFirst { it.id == id }.let { if (it < 0) Int.MAX_VALUE else it }
            }
        )
    }

    private inline fun update(change: (ProjectSettings) -> ProjectSettings) {
        val stored = settings.load(device)
        val choices = choicesOf(stored)
        save(change(arrange(stored, choices, choices)))
    }

    private inline fun choose(change: (ProjectSettings, Choices) -> Pair<ProjectSettings, Choices>) {
        val stored = settings.load(device)
        val before = choicesOf(stored)
        val (changed, after) = change(stored, before)
        save(arrange(changed, before, after))
    }

    private fun save(updated: ProjectSettings) {
        val empty = !updated.trackCountChosen &&
            updated.culturalAssetName.isBlankOr(device.displayName) &&
            updated.schoolName.isBlankOr(ProjectSettingsStore.placeholderSchool(device)) &&
            updated.chosenProfiles.isNullOrEmpty() &&
            updated.chosenLanguages.isNullOrEmpty() &&
            updated.customProfiles.isEmpty() &&
            updated.customLanguagesByProfile.isEmpty()
        if (empty) settings.projectSection(deviceId).clear() else settings.replaceProject(deviceId, updated)
    }

    /**
     * Porta nel formato del progetto le scelte [after]: ogni coppia scelta esiste, le nuove sono
     * accese, quelle non più scelte restano, spente, solo se hanno ancora del contenuto.
     */
    private fun arrange(stored: ProjectSettings, before: Choices, after: Choices): ProjectSettings {
        val gridBefore = before.grid.toSet()
        val grid = after.grid
        val enabled = grid.filter { it !in gridBefore || stored.isEnabled(it) }.ifEmpty { grid }
        val shelved = modelOf(stored).filter { it !in grid && hasContent(it) }
        val pairs = grid + shelved
        val customProfiles = (after.narrations + shelved.map { it.narration })
            .filter { it !in builtInLanguages }
            .toSet()
        val customLanguages = (builtInLanguages.keys + customProfiles)
            .associateWith { profile ->
                pairs.filter { it.narration == profile }
                    .map { it.language }
                    .filter { it !in builtInLanguages[profile].orEmpty() }
                    .toSet()
            }
            .filterValues { it.isNotEmpty() }
        val languageIds = builtInLanguages.values.flatten() + customLanguages.values.flatten() + after.languages
        return stored.copy(
            profileLabels = stored.profileLabels.filterKeys { it in builtInLanguages || it in customProfiles },
            languageLabels = languageIds.distinct().associateWith { id ->
                stored.languageLabels[id] ?: ProjectSettingsStore.defaultLanguageLabel(id)
            },
            customProfiles = customProfiles,
            customLanguagesByProfile = customLanguages,
            enabledSeries = enabled.map(::seriesKeyOf).toSet(),
            chosenProfiles = after.narrations,
            chosenLanguages = after.languages
        )
    }

    private fun modelOf(stored: ProjectSettings): List<VersionKey> {
        return ProjectSettingsStore.projectSeries(device, stored).map { (profile, language) ->
            VersionKey(profile, language)
        }
    }

    private fun hasContent(key: VersionKey): Boolean {
        return storedAudio(key).isNotEmpty() ||
            signals.loadLabels(contextOf(key), SignalMappingStore.MAX_SIGNAL).isNotEmpty()
    }

    private fun knownNarrations(stored: ProjectSettings): List<Narration> {
        return stored.profileLabels.keys
            .filter { id -> id in stored.customProfiles || modelOf(stored).any { it.narration == id } }
            .map { narration(stored, it) }
    }

    /** "adulti" è la narrazione che l'app ha già; le altre prendono un codice mai usato prima. */
    private fun newNarrationId(stored: ProjectSettings, choices: Choices, name: String): String {
        val free = device.profiles.firstOrNull { profile ->
            GuideNames.same(name, NarrationCatalog.ADULTS) &&
                profile.profileId !in choices.narrations &&
                modelOf(stored).none { it.narration == profile.profileId && hasContent(it) }
        }
        return free?.profileId ?: "$CUSTOM_NARRATION${nextNumber(CUSTOM_NARRATION, stored)}"
    }

    /** Il primo numero libero anche nelle cartelle e nelle impostazioni rimaste: niente vecchi contenuti. */
    private fun nextNumber(prefix: String, stored: ProjectSettings): Int {
        val used = Regex(Regex.escape(prefix) + "(\\d+)")
        val places = storage.preferenceSections(deviceId).flatMap { it.entries().keys } +
            storage.projectAudioDir(deviceId).walkTopDown().filter { it.isDirectory }.map { it.name } +
            stored.customProfiles +
            stored.languageLabels.keys
        return (places.flatMap { place -> used.findAll(place).map { it.groupValues[1].toIntOrNull() ?: 0 } }
            .maxOrNull() ?: 0) + 1
    }

    private fun narration(stored: ProjectSettings, id: String): Narration {
        val label = stored.profileLabels[id]?.takeIf { it.isNotBlank() } ?: ProjectSettingsStore.defaultProfileLabel(id)
        return Narration(id, GuideNames.narration(label))
    }

    /**
     * Conta il nome, non il codice: nei progetti di prima "it" può essere stato ribattezzato, e il
     * rumeno può essere una lingua aggiunta a mano come "Română". Se due sono la stessa lingua,
     * ognuna tiene il nome che le è stato dato.
     */
    private fun language(stored: ProjectSettings, id: String): GuideLanguage {
        val written = GuideNames.language(stored.languageLabels[id]?.takeIf { it.isNotBlank() } ?: id)
        val known = LanguageCatalog.match(written) ?: return GuideLanguage(id, written)
        val twice = stored.languageLabels.values
            .count { LanguageCatalog.match(GuideNames.language(it))?.id == known.id } > 1
        return GuideLanguage(id, if (twice) written else known.name)
    }

    /** La lingua del progetto che si chiama così, scelta o messa da parte. */
    private fun languageNamed(stored: ProjectSettings, name: String): String? {
        return stored.languageLabels.keys.firstOrNull { GuideNames.same(language(stored, it).name, name) }
    }

    // ------------------------------------------------------------------ percorsi

    private fun contextOf(key: VersionKey) = PlaybackContext(deviceId, key.narration, key.language)

    private fun seriesKeyOf(key: VersionKey) = ProjectSettingsStore.seriesKey(key.narration, key.language)

    private fun ProjectSettings.isEnabled(key: VersionKey) = seriesKeyOf(key) in enabledSeries

    private fun storedAudio(key: VersionKey): List<StoredAudio> {
        val context = contextOf(key)
        return ProjectAudioKind.SERIES_KINDS.flatMap { kind -> audio.audioIn(audio.directoryFor(context, kind)) }
    }

    private fun ownVoice(context: PlaybackContext, kind: ProjectAudioKind, fileName: String?): Voice {
        if (fileName.isNullOrBlank()) return Voice.None
        val path = "${audio.directoryFor(context, kind)}/$fileName"
        return if (audio.exists(path)) Voice.Own(path, fileName) else Voice.None
    }

    /** L'audio di un attivatore; la traccia di prova dell'app non conta: vuol dire che manca ancora. */
    private fun resolveTrack(trackKey: String, context: PlaybackContext): Voice.Own? {
        val path = TrackResolver.candidates(trackKey, context)
            .firstOrNull { audio.exists(it) || isAsset(it) }
            ?.takeIf { audio.exists(it) }
        return path?.let { Voice.Own(it, trackKey) }
    }

    private fun kindOf(use: AudioUse): ProjectAudioKind = when (use) {
        is AudioUse.Activator -> ProjectAudioKind.TRACKS
        AudioUse.Presentation -> ProjectAudioKind.PRESENTATION
        AudioUse.Invite -> ProjectAudioKind.IDLE
        AudioUse.ExplorationIntro -> ProjectAudioKind.EXPLORATION
    }

    private fun oneLine(text: String, maxLength: Int): String {
        return text.replace(LINE_BREAKS, " ").trim().take(maxLength).trim()
    }

    private fun String.isBlankOr(placeholder: String) = isBlank() || this == placeholder

    private companion object {
        const val CUSTOM_NARRATION = "custom_profile_"
        const val CUSTOM_LANGUAGE = "custom_lang_"
        val LINE_BREAKS = Regex("[\\r\\n]+")
    }
}
