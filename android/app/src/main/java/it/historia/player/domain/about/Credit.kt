package it.historia.player.domain.about

/** Le opere di cui è fatta l'app, e la licenza con cui ciascuna si può riusare. */
enum class Credit(
    val title: String,
    /** Che cosa fa nell'app. */
    val role: String,
    val license: String,
    /** Il testo della licenza, fra i [AboutTexts]. */
    val file: String,
    /** La lingua di quel testo: chi lo ascolta lo sente letto in questa. */
    val language: String = "en"
) {
    App("Hi-Storia Go", "L’app", "EUPL 1.2", "eupl-1.2.txt"),
    /** Questa licenza ammette il suo indirizzo al posto del testo: la pagina ha un riassunto e quello. */
    Music("Sant’Elena", "Musica di Stefano Colarelli", "CC BY-SA 4.0", "cc-by-sa-4.0.txt", language = "it"),
    Font("Inter", "Il carattere delle scritte", "OFL 1.1", "ofl-inter.txt"),
    ArabicFont("Noto Sans Arabic", "Il carattere delle scritte in arabo", "OFL 1.1", "ofl-noto-sans-arabic.txt"),
    UsbSerial(
        title = "usb-serial-for-android",
        role = "Il collegamento con la scheda elettronica",
        license = "MIT",
        file = "mit-usb-serial-for-android.txt"
    ),
    Libraries("AndroidX, Media3, Guava, Kotlin", "Le librerie di Google e JetBrains", "Apache 2.0", "apache-2.0.txt")
}
