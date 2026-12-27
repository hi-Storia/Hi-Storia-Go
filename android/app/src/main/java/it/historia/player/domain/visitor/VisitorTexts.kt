package it.historia.player.domain.visitor

import it.historia.player.domain.project.GuideLanguage
import it.historia.player.domain.project.GuideNames
import it.historia.player.domain.project.LanguageCatalog
import it.historia.player.domain.project.NarrationCatalog

/** I testi dell'interfaccia di chi visita, in una lingua. */
data class VisitorTexts(
    /** Lingua in cui sono scritti questi testi. */
    val id: String,
    /** La lingua scelta, come si legge nel tasto che la cambia: "in italiano". */
    val inLanguage: String,
    val whoIsItFor: String,
    val touchTheModel: String,

    /** L'articolo resta attaccato al suo nome: da solo su una riga, così in grande, stona. */
    val connectTheModel: String,

    /** In piccolo sotto [connectTheModel], di cui è il seguito. */
    val orChooseNumber: String,
    val stop: String,
    val of: String,
    val point: String,
    val presentation: String,
    val exploration: String,
    val exploreWithHands: String,
    val explorationNote: String,
    val backToStories: String
) {
    val rightToLeft: Boolean get() = id == "ar"

    /** "per bambini", "for children". */
    fun narration(name: String): String = NarrationCatalog.phrase(name, id)

    /** Il nome di un attivatore: quello scelto da voi, o "Punto 3". */
    fun activator(number: Int, name: String): String = name.ifBlank { "$point $number" }

    companion object {
        /**
         * I testi per [language]. Per una lingua conosciuta ma non ancora tradotta parlano in
         * inglese; per una con un nome vostro (un dialetto) in italiano, a meno che non fosse
         * un'altra lingua a cui avete cambiato nome ("inglese semplice").
         */
        fun forLanguage(language: GuideLanguage): VisitorTexts {
            val known = LanguageCatalog.match(language.name)
            if (known != null) return ALL[known.id] ?: ENGLISH.copy(inLanguage = known.ownName)
            val renamed = LanguageCatalog.find(language.id)?.takeIf { it.id != ITALIAN.id }
                ?: return ITALIAN.copy(inLanguage = "in\u00A0${language.name}")
            return (ALL[renamed.id] ?: ENGLISH).copy(inLanguage = ownNameOf(language))
        }

        /** Come si chiama la lingua per chi la parla: "English", "Napoletano". */
        fun ownNameOf(language: GuideLanguage): String {
            return LanguageCatalog.match(language.name)?.ownName ?: GuideNames.capitalize(language.name)
        }

        private val ITALIAN = VisitorTexts(
            id = "it",
            inLanguage = "in italiano",
            whoIsItFor = "Per chi?",
            touchTheModel = "Tocca il modello",
            connectTheModel = "Collega il\u00A0modello",
            orChooseNumber = "oppure scegli un numero",
            stop = "Ferma",
            of = "di",
            point = "Punto",
            presentation = "Presentazione",
            exploration = "Esplorazione",
            exploreWithHands = "Esplora con le mani",
            explorationNote = "Ogni attivatore fa solo un bip. I\u00A0racconti tornano da soli tra",
            backToStories = "Torna ai racconti"
        )
        private val ENGLISH = VisitorTexts(
            id = "en",
            inLanguage = "in English",
            whoIsItFor = "Who is it for?",
            touchTheModel = "Touch the model",
            connectTheModel = "Connect the\u00A0model",
            orChooseNumber = "or choose a number",
            stop = "Stop",
            of = "of",
            point = "Point",
            presentation = "Introduction",
            exploration = "Exploration",
            exploreWithHands = "Explore with your hands",
            explorationNote = "Each touch point only beeps. The stories come back in",
            backToStories = "Back to the stories"
        )
        private val ARABIC = VisitorTexts(
            id = "ar",
            inLanguage = "بالعربية",
            whoIsItFor = "لمن؟",
            touchTheModel = "المس المجسّم",
            connectTheModel = "وصّل المجسّم",
            orChooseNumber = "أو اختر رقمًا",
            stop = "إيقاف",
            of = "من",
            point = "النقطة",
            presentation = "المقدّمة",
            exploration = "استكشاف",
            exploreWithHands = "استكشف بيديك",
            explorationNote = "تسمع عند كل نقطة صفيرًا فقط. تعود القصص بعد",
            backToStories = "العودة إلى القصص"
        )
        private val SPANISH = VisitorTexts(
            id = "es",
            inLanguage = "en español",
            whoIsItFor = "¿Para quién?",
            touchTheModel = "Toca la maqueta",
            connectTheModel = "Conecta la\u00A0maqueta",
            orChooseNumber = "o elige un número",
            stop = "Parar",
            of = "de",
            point = "Punto",
            presentation = "Presentación",
            exploration = "Exploración",
            exploreWithHands = "Explora con las manos",
            explorationNote = "Cada punto solo emite un pitido. Los relatos vuelven en",
            backToStories = "Volver a los relatos"
        )
        private val FRENCH = VisitorTexts(
            id = "fr",
            inLanguage = "en français",
            whoIsItFor = "Pour qui\u00A0?",
            touchTheModel = "Touchez la maquette",
            connectTheModel = "Branchez la\u00A0maquette",
            orChooseNumber = "ou choisissez un numéro",
            stop = "Arrêter",
            of = "sur",
            point = "Point",
            presentation = "Présentation",
            exploration = "Exploration",
            exploreWithHands = "Explorez avec les mains",
            explorationNote = "Chaque point émet seulement un bip. Les récits reviennent dans",
            backToStories = "Revenir aux récits"
        )
        private val GERMAN = VisitorTexts(
            id = "de",
            inLanguage = "auf Deutsch",
            whoIsItFor = "Für wen?",
            touchTheModel = "Berühre das Modell",
            connectTheModel = "Verbinde das\u00A0Modell",
            orChooseNumber = "oder wähle eine Nummer",
            stop = "Stopp",
            of = "von",
            point = "Punkt",
            presentation = "Einführung",
            exploration = "Erkundung",
            exploreWithHands = "Erkunde mit den Händen",
            explorationNote = "Jeder Punkt gibt nur einen Ton. Die Geschichten kommen zurück in",
            backToStories = "Zurück zu den Geschichten"
        )
        private val ALL = listOf(ITALIAN, ENGLISH, ARABIC, SPANISH, FRENCH, GERMAN).associateBy { it.id }
    }
}
