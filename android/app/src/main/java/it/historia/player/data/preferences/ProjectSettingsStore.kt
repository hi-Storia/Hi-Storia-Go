package it.historia.player.data.preferences

import android.content.Context
import it.historia.player.domain.player.DeviceCatalog
import it.historia.player.domain.player.DeviceDefinition
import it.historia.player.domain.project.GuideNames
import it.historia.player.domain.project.LanguageCatalog

data class ProjectSettings(
    val culturalAssetName: String,
    val schoolName: String,
    val trackCount: Int,
    val profileLabels: Map<String, String>,
    val languageLabels: Map<String, String>,
    val customProfiles: Set<String>,
    val customLanguagesByProfile: Map<String, Set<String>>,
    val enabledSeries: Set<String>,
    /** Falso finché nessuno ha scelto quanti attivatori ci sono: [trackCount] vale allora 1. */
    val trackCountChosen: Boolean = true,
    /**
     * Tipologie e lingue scelte per la frase del progetto, nell'ordine in cui compaiono. Sono `null`
     * nei progetti nati prima che la scelta fosse salvata: si ricavano allora dalle serie attive.
     */
    val chosenProfiles: List<String>? = null,
    val chosenLanguages: List<String>? = null
)

class ProjectSettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(device: DeviceDefinition): ProjectSettings {
        val defaults = defaultsFor(device)
        val prefix = keyPrefix(device.deviceId)
        val customProfiles = prefs.getStringSet("$prefix.custom_profiles", null)
            .orEmpty()
            .filter { it.isNotBlank() }
            .toSet()
        val profileIds = device.profiles.map { it.profileId } + customProfiles.sorted()
        val customLanguagesByProfile = profileIds.associateWith { profileId ->
            prefs.getStringSet("$prefix.profile_languages.$profileId", null)
                .orEmpty()
                .filter { it.isNotBlank() }
                .toSet()
        }.filterValues { it.isNotEmpty() }
        val chosenProfiles = loadList("$prefix.chosen_profiles")?.filter { it in profileIds }
        val chosenLanguages = loadList("$prefix.chosen_languages")
        val languageIds = device.profiles
            .flatMap { it.languages }
            .plus(customLanguagesByProfile.values.flatten())
            .plus(chosenLanguages.orEmpty())
            .distinct()

        val profileLabels = profileIds.associate { profileId ->
            val defaultLabel = defaults.profileLabels[profileId] ?: profileId
            val saved = prefs.getString("$prefix.profile.$profileId", null)
            profileId to (saved ?: defaultLabel)
        }
        val languageLabels = languageIds.associate { language ->
            val defaultLabel = defaults.languageLabels[language] ?: language
            val saved = prefs.getString("$prefix.language.$language", null)
            language to (saved ?: defaultLabel)
        }
        val validSeriesKeys = seriesKeysFor(device, customProfiles, customLanguagesByProfile)
        val enabledSeries = prefs.getStringSet("$prefix.enabled_series", null)
            ?.filter { key -> validSeriesKeys.contains(key) }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: (defaults.enabledSeries + customLanguagesByProfile.flatMap { (profileId, languages) ->
                languages.map { language -> seriesKey(profileId, language) }
            }
                .toSet())
                .filter { validSeriesKeys.contains(it) }
                .toSet()

        return ProjectSettings(
            culturalAssetName = prefs.getString("$prefix.name", null)
                ?: defaults.culturalAssetName,
            schoolName = prefs.getString("$prefix.school", null)
                ?: defaults.schoolName,
            trackCount = prefs.getInt("$prefix.track_count", defaults.trackCount)
                .coerceIn(MIN_TRACK_COUNT, MAX_TRACK_COUNT),
            profileLabels = profileLabels,
            languageLabels = languageLabels,
            customProfiles = customProfiles,
            customLanguagesByProfile = customLanguagesByProfile,
            enabledSeries = enabledSeries,
            trackCountChosen = prefs.contains("$prefix.track_count"),
            chosenProfiles = chosenProfiles,
            chosenLanguages = chosenLanguages
        )
    }

    fun save(deviceId: String, settings: ProjectSettings) {
        val editor = prefs.edit()
        entriesFor(deviceId, settings).forEach { (key, value) -> editor.putTyped(key, value) }
        editor.commit()
    }

    /** Chiavi di questo store che appartengono al progetto [deviceId]. */
    fun projectSection(deviceId: String): ProjectPreferenceSection {
        val prefix = "${keyPrefix(deviceId)}."
        return ProjectPreferenceSection(PREFS_NAME, prefs) { key -> key.startsWith(prefix) }
    }

    /** Sostituisce integralmente le impostazioni del progetto, eliminando eventuali residui. */
    fun replaceProject(deviceId: String, settings: ProjectSettings): Boolean {
        return projectSection(deviceId).replaceAll(entriesFor(deviceId, settings))
    }

    private fun entriesFor(deviceId: String, settings: ProjectSettings): Map<String, Any?> {
        val prefix = keyPrefix(deviceId)
        val entries = linkedMapOf<String, Any?>(
            "$prefix.name" to settings.culturalAssetName,
            "$prefix.school" to settings.schoolName,
            "$prefix.track_count" to settings.trackCount
                .coerceIn(MIN_TRACK_COUNT, MAX_TRACK_COUNT)
                .takeIf { settings.trackCountChosen },
            "$prefix.custom_profiles" to settings.customProfiles,
            "$prefix.enabled_series" to settings.enabledSeries,
            "$prefix.chosen_profiles" to settings.chosenProfiles?.joinToString(LIST_SEPARATOR),
            "$prefix.chosen_languages" to settings.chosenLanguages?.joinToString(LIST_SEPARATOR)
        )
        val profileIds = settings.profileLabels.keys + settings.customLanguagesByProfile.keys
        profileIds.forEach { profileId ->
            entries["$prefix.profile_languages.$profileId"] =
                settings.customLanguagesByProfile[profileId].orEmpty()
        }
        settings.profileLabels.forEach { (profileId, label) ->
            entries["$prefix.profile.$profileId"] = label
        }
        settings.languageLabels.forEach { (language, label) ->
            entries["$prefix.language.$language"] = label
        }
        return entries
    }

    private fun loadList(key: String): List<String>? {
        return prefs.getString(key, null)
            ?.split(LIST_SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?.distinct()
    }

    companion object {
        private const val PREFS_NAME = "historia_project_settings_prefs"
        private const val LIST_SEPARATOR = ","
        const val MIN_TRACK_COUNT = 1
        const val MAX_TRACK_COUNT = 99

        fun seriesKey(profileId: String, language: String): String {
            return "$profileId:$language"
        }

        /**
         * Tutte le serie (tipologia, lingua) del progetto, attive o meno, nell'ordine dell'app:
         * prima le tipologie predefinite con le loro lingue, poi quelle personalizzate.
         */
        fun projectSeries(device: DeviceDefinition, settings: ProjectSettings): List<Pair<String, String>> {
            val builtIn = device.profiles.flatMap { profile ->
                (profile.languages + settings.customLanguagesByProfile[profile.profileId].orEmpty().sorted())
                    .distinct()
                    .map { language -> profile.profileId to language }
            }
            val custom = settings.customProfiles
                .filter { profileId -> device.profiles.none { it.profileId == profileId } }
                .sorted()
                .flatMap { profileId ->
                    settings.customLanguagesByProfile[profileId].orEmpty().sorted().map { language ->
                        profileId to language
                    }
                }
            return builtIn + custom
        }

        fun defaultProfileLabel(profileId: String): String {
            return when (profileId) {
                DeviceCatalog.PROFILE_ADULT -> "Adulti"
                else -> profileId
            }
        }

        /** Il testo che sta al posto della scuola finché nessuno la scrive. */
        fun placeholderSchool(device: DeviceDefinition): String = defaultSchoolName(device.credit)

        fun defaultLanguageLabel(language: String): String {
            return LanguageCatalog.find(language)?.let { GuideNames.label(it.name) } ?: language.uppercase()
        }

        private fun defaultsFor(device: DeviceDefinition): ProjectSettings {
            return ProjectSettings(
                culturalAssetName = device.displayName,
                schoolName = defaultSchoolName(device.credit),
                trackCount = device.profiles
                    .maxOfOrNull { it.trackCount }
                    ?.coerceIn(MIN_TRACK_COUNT, MAX_TRACK_COUNT)
                    ?: 1,
                profileLabels = device.profiles.associate { profile ->
                    profile.profileId to defaultProfileLabel(profile.profileId)
                },
                languageLabels = device.profiles
                    .flatMap { it.languages }
                    .distinct()
                    .associateWith { language -> defaultLanguageLabel(language) },
                customProfiles = emptySet(),
                customLanguagesByProfile = emptyMap(),
                enabledSeries = defaultSeriesKeys(device)
            )
        }

        private fun defaultSchoolName(credit: String): String {
            return credit
                .removePrefix("Realizzato dal ")
                .removePrefix("Realizzato dalla ")
                .removePrefix("Realizzato da ")
        }

        private fun defaultSeriesKeys(device: DeviceDefinition): Set<String> {
            return device.profiles
                .flatMap { profile ->
                    profile.languages.map { language ->
                        seriesKey(profile.profileId, language)
                    }
                }
                .toSet()
        }

        private fun seriesKeysFor(
            device: DeviceDefinition,
            customProfiles: Set<String>,
            customLanguagesByProfile: Map<String, Set<String>>
        ): Set<String> {
            val defaultKeys = device.profiles.flatMap { profile ->
                val languages = profile.languages + customLanguagesByProfile[profile.profileId].orEmpty()
                languages.map { language -> seriesKey(profile.profileId, language) }
            }
            val customKeys = customProfiles.flatMap { profileId ->
                customLanguagesByProfile[profileId].orEmpty().map { language ->
                    seriesKey(profileId, language)
                }
            }
            return (defaultKeys + customKeys).toSet()
        }

        private fun keyPrefix(deviceId: String): String {
            return "device.$deviceId"
        }
    }
}
