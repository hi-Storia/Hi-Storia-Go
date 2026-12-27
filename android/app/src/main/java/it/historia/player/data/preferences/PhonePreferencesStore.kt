package it.historia.player.data.preferences

import android.content.Context

/** Preferenze di questo telefono: non fanno parte del progetto e non viaggiano con le copie. */
class PhonePreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Gli spicchi che si muovono mentre lo schermo aspetta un tocco. */
    var movingWedges: Boolean
        get() = prefs.getBoolean(KEY_MOVING_WEDGES, true)
        set(value) = prefs.edit().putBoolean(KEY_MOVING_WEDGES, value).apply()

    /**
     * L'ultima soglia detta dalla scheda, `null` se non l'ha mai detta. La scheda la scrive solo
     * quando si accende: se era già accesa, senza ricordarla si mostrerebbe un valore sbagliato.
     */
    var threshold: Int?
        get() = prefs.getInt(KEY_THRESHOLD, 0).takeIf { it > 0 }
        set(value) = prefs.edit().putInt(KEY_THRESHOLD, value ?: 0).apply()

    private companion object {
        const val PREFS_NAME = "historia_phone_prefs"
        const val KEY_MOVING_WEDGES = "moving_wedges"
        const val KEY_THRESHOLD = "board_threshold"
    }
}
