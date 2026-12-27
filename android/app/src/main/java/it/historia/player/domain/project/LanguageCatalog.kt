package it.historia.player.domain.project

import java.text.Normalizer
import java.util.Locale

/** Una lingua che l'app riconosce già. */
data class KnownLanguage(
    val id: String,
    /** Nome italiano, in minuscolo come nella frase del progetto. */
    val name: String,
    /** Nome nella lingua stessa: è quello che legge chi visita. */
    val ownName: String,
    /** Altri modi di scriverla: sigle e nomi inglesi. */
    val aliases: List<String>
)

/** Le lingue conosciute dall'app. Le altre si aggiungono scrivendone il nome. */
object LanguageCatalog {
    // Prima dell'elenco: servono già mentre lo si prepara.
    private val MARKS = Regex("[\\u0300-\\u036f]+")
    private val SEPARATORS = Regex("[\\s_-]+")

    val all: List<KnownLanguage> = listOf(
        language("it", "italiano", "Italiano", "ita italiana italian"),
        language("en", "inglese", "English", "eng"),
        language("ar", "arabo", "العربية", "ara arabic"),
        language("es", "spagnolo", "Español", "esp spanish"),
        language("fr", "francese", "Français", "fra fre frances french"),
        language("ro", "rumeno", "Română", "ron rum romeno romanian"),
        language("de", "tedesco", "Deutsch", "deu ger german"),
        language("pt", "portoghese", "Português", "por portuguese"),
        language("nl", "olandese", "Nederlands", "nld dut neerlandese dutch"),
        language("ru", "russo", "Русский", "rus russian"),
        language("uk", "ucraino", "Українська", "ukr ukrainian"),
        language("pl", "polacco", "Polski", "pol polish"),
        language("el", "greco", "Ελληνικά", "ell gre greek"),
        language("tr", "turco", "Türkçe", "tur turkish"),
        language("zh", "cinese", "中文", "zho chi chinese"),
        language("ja", "giapponese", "日本語", "jpn japanese"),
        language("ko", "coreano", "한국어", "kor korean"),
        language("hi", "hindi", "हिन्दी", "hin"),
        language("bn", "bengalese", "বাংলা", "ben bengali bangla"),
        language("ur", "urdu", "اردو", "urd"),
        language("pa", "punjabi", "ਪੰਜਾਬੀ", "pan pangabi"),
        language("ps", "pashto", "پښتو", "pus pashtu"),
        language("sd", "sindhi", "سنڌي", "snd"),
        language("ta", "tamil", "தமிழ்", "tam"),
        language("te", "telugu", "తెలుగు", "tel"),
        language("ml", "malayalam", "മലയാളം", "mal"),
        language("gu", "gujarati", "ગુજરાતી", "guj"),
        language("mr", "marathi", "मराठी", "mar"),
        language("fa", "persiano", "فارسی", "fas per persian farsi dari hazaragi hazara"),
        language("uz", "uzbeco", "Oʻzbekcha", "uzb uzbeko uzbek"),
        language("tk", "turkmeno", "Türkmençe", "tuk turkmen"),
        language("he", "ebraico", "עברית", "heb hebrew"),
        language("sv", "svedese", "Svenska", "swe swedish"),
        language("no", "norvegese", "Norsk", "nor norwegian"),
        language("da", "danese", "Dansk", "dan danish"),
        language("fi", "finlandese", "Suomi", "fin finnish"),
        language("cs", "ceco", "Čeština", "ces cze czech"),
        language("sk", "slovacco", "Slovenčina", "slk slo slovak"),
        language("sl", "sloveno", "Slovenščina", "slv slovenian"),
        language("hr", "croato", "Hrvatski", "hrv croatian"),
        language("sr", "serbo", "Српски", "srp serbian"),
        language("bg", "bulgaro", "Български", "bul bulgarian"),
        language("hu", "ungherese", "Magyar", "hun hungarian"),
        language("ca", "catalano", "Català", "cat catalan"),
        language("eu", "basco", "Euskara", "eus baq basque"),
        language("gl", "galiziano", "Galego", "glg galician"),
        language("ga", "irlandese", "Gaeilge", "gle irish"),
        language("mt", "maltese", "Malti", "mlt"),
        language("et", "estone", "Eesti", "est estonian"),
        language("lv", "lettone", "Latviešu", "lav latvian"),
        language("lt", "lituano", "Lietuvių", "lit lithuanian"),
        language("sq", "albanese", "Shqip", "sqi alb albanian"),
        language("mk", "macedone", "Македонски", "mkd macedonian"),
        language("hy", "armeno", "Հայերեն", "hye arm armenian"),
        language("ka", "georgiano", "ქართული", "kat geo georgian"),
        language("vi", "vietnamita", "Tiếng Việt", "vie vietnamese"),
        language("th", "thailandese", "ไทย", "tha thai"),
        language("id", "indonesiano", "Bahasa Indonesia", "ind indonesian"),
        language("ms", "malese", "Bahasa Melayu", "msa may malay"),
        language("sw", "swahili", "Kiswahili", "swa"),
        language("af", "afrikaans", "Afrikaans", "afr")
    )

    /** Quelle proposte subito; per le altre si scrive il nome. */
    val suggested: List<KnownLanguage> = all.take(6)

    private val byId = all.associateBy { it.id }
    private val byKey: Map<String, KnownLanguage> = buildMap {
        all.forEach { language ->
            (listOf(language.id, language.name, language.ownName) + language.aliases).forEach { text ->
                putIfAbsent(key(text), language)
            }
        }
    }

    fun find(id: String): KnownLanguage? = byId[id]

    /** La lingua scritta da qualcuno, comunque l'abbia scritta: "Inglese", "english", "EN". */
    fun match(text: String): KnownLanguage? = byKey[key(text)]

    /** Le lingue che corrispondono a quanto si sta scrivendo, le più vicine per prime. */
    fun search(query: String, limit: Int = 5): List<KnownLanguage> {
        val wanted = key(query)
        if (wanted.isEmpty()) return emptyList()
        val byName = all.filter { key(it.name).startsWith(wanted) }
        val byOtherNames = all.filter { language ->
            key(language.ownName).startsWith(wanted) || language.aliases.any { it.startsWith(wanted) }
        }
        val inside = all.filter { key(it.name).contains(wanted) }
        return (byName + byOtherNames + inside).distinct().take(limit)
    }

    private fun key(text: String): String {
        return Normalizer.normalize(text.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace(SEPARATORS, "")
    }

    private fun language(id: String, name: String, ownName: String, aliases: String = "") = KnownLanguage(
        id = id,
        name = name,
        ownName = ownName,
        aliases = aliases.split(' ').filter { it.isNotEmpty() }
    )
}
