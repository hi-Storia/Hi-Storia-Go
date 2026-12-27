package it.historia.player.ui.components

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

/** Ricorda dove è stato premuto l'ultimo elemento: la pagina nuova si apre da lì. */
class PressOrigin(private val clock: () -> Long = SystemClock::uptimeMillis) {
    private var bounds: Rect? = null
    private var recordedAt = 0L

    fun record(rect: Rect) {
        bounds = rect
        recordedAt = clock()
    }

    /** L'elemento appena premuto, oppure `null` se la pagina cambia da sola (un tocco sul modello). */
    fun take(): Rect? {
        val recent = bounds?.takeIf { clock() - recordedAt <= VALID_FOR_MS }
        bounds = null
        return recent
    }

    private companion object {
        const val VALID_FOR_MS = 700L
    }
}

val LocalPressOrigin = staticCompositionLocalOf { PressOrigin() }

/** Come `clickable`, ma ricorda la posizione dell'elemento per aprire la pagina da quel punto. */
fun Modifier.press(
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClick: () -> Unit
): Modifier = composed {
    val origin = LocalPressOrigin.current
    val coordinates = remember { Ref<LayoutCoordinates>() }
    this
        .onGloballyPositioned { coordinates.value = it }
        .wholeKeyPress()
        .clickable(enabled = enabled, role = role) {
            coordinates.value?.takeIf { it.isAttached }?.let { origin.record(it.boundsInRoot()) }
            onClick()
        }
}

/**
 * Su una tastiera vera un elemento si preme solo se il tasto è sceso qui: altrimenti il rilascio
 * dell'Invio con cui si finisce di scrivere premerebbe quello che ha appena preso il fuoco.
 */
fun Modifier.wholeKeyPress(): Modifier = composed {
    val held = remember { mutableSetOf<Key>() }
    onPreviewKeyEvent { event ->
        when {
            event.key !in PRESS_KEYS -> false
            event.type == KeyEventType.KeyDown -> {
                if (event.nativeKeyEvent.repeatCount == 0) held += event.key
                event.key !in held
            }
            event.type == KeyEventType.KeyUp -> !held.remove(event.key)
            else -> false
        }
    }
}

private val PRESS_KEYS = setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter)

/** Un'opzione che si sceglie premendola: chi usa un lettore di schermo sente se è già scelta. */
fun Modifier.selectablePress(selected: Boolean, onClick: () -> Unit): Modifier {
    return this.press(role = Role.RadioButton, onClick = onClick).semantics { this.selected = selected }
}
