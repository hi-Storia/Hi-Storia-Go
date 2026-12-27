package it.historia.player.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * I colori di Hi-Storia (logo, pannelli e sito). Regola di tutta l'interfaccia: il giallo indica
 * sempre e solo il prossimo gesto.
 */
object HiStoriaColors {
    val Petrol = Color(0xFF1E6078)
    val Ice = Color(0xFFCEE2EA)
    val Sky = Color(0xFFA3BCC9)
    val Night = Color(0xFF0D3948)
    val Yellow = Color(0xFFF2D36B)

    /** Solo la modalità esplorazione. */
    val Steel = Color(0xFF6B8EA3)

    /** Fondo delle pagine di gestione. */
    val Paper = Color(0xFFF6F4FD)
    val White = Color(0xFFFFFFFF)

    /** Testo sulle pagine chiare. */
    val Ink = Color(0xFF142F38)

    /** Note e valori sulle pagine chiare. */
    val Muted = Color(0xFF48636D)

    /** Testo su [Steel] e [Sky], fondo del monitor seriale. */
    val DeepInk = Color(0xFF0B2630)

    /** Etichette su [Petrol]. */
    val Label = Color(0xFFB9E5F1)
    val LogoOnDark = Color(0xFFF0F0F0)
    val WedgeOnPetrol = Color(0xFF134254)
    val WedgeOnNight = Petrol
    val FocusRing = Color(0xFFF2BD4B)

    /** Spia della scheda elettronica: collegata, non collegata. Nel monitor seriale: telefono, errori. */
    val LightOn = Color(0xFF2FDF9B)
    val LightOff = Color(0xFFFFB08D)
}
