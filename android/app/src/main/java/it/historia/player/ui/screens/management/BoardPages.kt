package it.historia.player.ui.screens.management

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.historia.player.domain.project.LevelScale
import it.historia.player.ui.Page
import it.historia.player.ui.components.ActivatorGrid
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.LevelBar
import it.historia.player.ui.components.LinkRow
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SectionTitle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.StatusLight
import it.historia.player.ui.components.contentEnd
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.components.rememberLevel
import it.historia.player.ui.components.rememberNumberSize
import it.historia.player.ui.player.Remedy
import it.historia.player.ui.player.RemedyState
import it.historia.player.ui.player.SensorReading
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import kotlinx.coroutines.flow.StateFlow

// ---------------------------------------------------------------------- scheda elettronica

/** Il collegamento con la scheda, quanto forte bisogna toccare, e gli attivatori dal vivo. */
@Composable
fun BoardPage(
    connected: Boolean,
    needsPermission: Boolean,
    onAskPermission: () -> Unit,
    threshold: Int,
    activatorCount: Int,
    sensors: StateFlow<SensorReading>,
    onThreshold: (Int) -> Unit,
    back: String,
    onBack: () -> Unit,
    onOpen: (Page) -> Unit
) {
    val reading by sensors.collectAsStateWithLifecycle()
    val level = rememberLevel("soglia", threshold.toFloat(), LevelScale.Threshold) { onThreshold(it.toInt()) }
    val limit = level.value.toInt()
    val tooLow = rememberTooLow(reading, limit)
    SettingsPage(back = back, onBack = onBack, title = "Scheda elettronica", titleSize = 36f) {
        Row(
            modifier = Modifier.padding(start = contentStart(), end = contentEnd(), bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusLight(if (connected) HiStoriaColors.LightOn else HiStoriaColors.LightOff)
            AppText(
                text = when {
                    connected -> "Collegata al telefono"
                    needsPermission -> "Android aspetta il tuo permesso"
                    else -> "Non collegata: controlla il cavo"
                },
                style = HiStoriaType.body(16f, 21f),
                color = HiStoriaColors.Muted
            )
        }
        if (needsPermission) {
            Pill(
                text = "Permetti di usare la scheda",
                style = PillStyle.Yellow,
                onClick = onAskPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = contentStart(), end = contentEnd(), bottom = 26.dp)
            )
        }
        SectionTitle("Soglia del tocco")
        LevelBar("Soglia del tocco", level, text = { it.toInt().toString() })
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = contentStart(), top = 5.dp, end = contentEnd() + 116.dp)
                .clearAndSetSemantics { },
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppText("basta sfiorare", HiStoriaType.body(15f, 21f), HiStoriaColors.Muted)
            AppText("premere", HiStoriaType.body(15f, 21f), HiStoriaColors.Muted)
        }
        val touched = reading.touched
        Box(Modifier.padding(start = contentStart(), top = 18.dp, end = contentEnd(), bottom = 10.dp)) {
            // Tiene il posto della frase: mentre si prova le colonne non devono spostarsi.
            AppText(TOUCH_HINT, HiStoriaType.body(16f, 21f), Color.Transparent, Modifier.clearAndSetSemantics { })
            AppText(
                text = when {
                    needsPermission -> "Con il permesso si provano i tocchi."
                    !connected -> "Collega la scheda per provare i tocchi."
                    tooLow -> "Troppo bassa: così gli attivatori partono da soli."
                    touched != null -> "Attivatore $touched: sentito."
                    else -> TOUCH_HINT
                },
                style = HiStoriaType.body(16f, 21f),
                color = if (connected && (tooLow || touched != null)) HiStoriaColors.Night else HiStoriaColors.Muted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        SensorColumns(reading, limit, count = if (activatorCount > 0) activatorCount else reading.levels.size)
        Sheet(Modifier.padding(top = 22.dp)) {
            LinkRow("Se non risponde", { onOpen(Page.Remedies) })
            LinkRow("Diagnostica", { onOpen(Page.Diagnostics(ofBoard = true)) })
            LinkRow("Monitor seriale", { onOpen(Page.SerialMonitor) })
        }
    }
}

/**
 * Vero se un attivatore resta sopra la soglia anche quando nessuno lo tocca: la soglia è più bassa
 * di quello che la scheda legge a riposo, cioè del valore più basso visto da quando si guarda.
 */
@Composable
private fun rememberTooLow(reading: SensorReading, threshold: Int): Boolean {
    val since = remember { SystemClock.elapsedRealtime() }
    var resting by remember { mutableStateOf<List<Int>>(emptyList()) }
    LaunchedEffect(reading.levels) {
        resting = when {
            reading.levels.isEmpty() -> emptyList()
            resting.size != reading.levels.size -> reading.levels
            else -> resting.zip(reading.levels, ::minOf)
        }
    }
    return resting.any { it >= threshold } && SystemClock.elapsedRealtime() - since > SETTLING_MS
}

/** Una colonna per attivatore, tutte in vista: quello che sente adesso, con la linea da superare. */
@Composable
private fun SensorColumns(reading: SensorReading, threshold: Int, count: Int) {
    ActivatorGrid(
        count = count,
        minWidth = 22.dp,
        gap = if (count > 8) 4.dp else 6.dp,
        modifier = Modifier.padding(start = contentStart(), end = contentEnd())
    ) { index, width ->
        val heard = reading.touched == index + 1
        // Una scheda che non scrive i valori fa comunque vedere i tocchi.
        val value = reading.levels.getOrNull(index) ?: if (heard) COLUMN_TOP else 0
        val over = heard || value >= threshold
        val filled by animateFloatAsState(
            targetValue = (value.toFloat() / COLUMN_TOP).coerceIn(0f, 1f),
            animationSpec = tween(if (LocalScreen.current.animated) 120 else 0),
            label = "sensore"
        )
        val numberSize = rememberNumberSize(count, width - 3.dp, max = 25f)
        Box(
            modifier = Modifier
                .width(width)
                .height(122.dp)
                .background(HiStoriaColors.Ice)
                .drawBehind {
                    drawRect(
                        color = if (over) HiStoriaColors.Yellow else HiStoriaColors.Steel,
                        topLeft = Offset(0f, size.height * (1f - filled)),
                        size = Size(size.width, size.height * filled)
                    )
                    val line = 3.dp.toPx()
                    val at = size.height * (1f - (threshold.toFloat() / COLUMN_TOP).coerceIn(0f, 1f))
                    drawRect(HiStoriaColors.Night, Offset(0f, at - line), Size(size.width, line))
                }
                .clearAndSetSemantics {
                    contentDescription = "Attivatore ${index + 1}" + if (over) ", sentito" else ""
                },
            contentAlignment = Alignment.TopCenter
        ) {
            AppText(
                text = (index + 1).toString(),
                style = HiStoriaType.black(numberSize, numberSize * 1.2f),
                color = HiStoriaColors.Night,
                modifier = Modifier.padding(top = 8.dp),
                align = TextAlign.Center
            )
        }
    }
}

private const val TOUCH_HINT = "Al tocco la colonna deve superare la linea."
private const val SETTLING_MS = 2_000L

/** In cima alle colonne: un po' più di quello che si legge sotto un dito. */
private const val COLUMN_TOP = 23_200

// ---------------------------------------------------------------------- se non risponde

private class RemedyText(val remedy: Remedy, val name: String, val case: String, val action: String)

private val REMEDIES = listOf(
    RemedyText(
        Remedy.FreeActivators,
        "Sblocca gli attivatori",
        "Se un racconto è finito e gli altri non partono.",
        "Sblocca"
    ),
    RemedyText(
        Remedy.RestartSensors,
        "Riavvia i sensori",
        "Se un attivatore non sente più le dita.",
        "Riavvia"
    ),
    RemedyText(
        Remedy.RestartLink,
        "Riavvia il collegamento",
        "Se la scheda risulta non collegata.",
        "Riavvia"
    ),
    RemedyText(Remedy.RestartBoard, "Riavvia la scheda", "Se non è bastato il resto.", "Riavvia")
)

/** Quattro rimedi, dal più leggero. "Fatto" compare solo se la scheda ha risposto. */
@Composable
fun RemediesPage(state: RemedyState?, back: String, onBack: () -> Unit, onTry: (Remedy) -> Unit) {
    SettingsPage(
        back = back,
        onBack = onBack,
        title = "Se non risponde",
        note = "Prova in quest’ordine, dal più leggero."
    ) {
        Sheet {
            REMEDIES.forEachIndexed { index, text ->
                val phase = state?.takeIf { it.remedy == text.remedy }?.phase
                RemedyRow(
                    number = index + 1,
                    text = text,
                    phase = phase,
                    enabled = state?.phase != RemedyState.Phase.Working,
                    last = index == REMEDIES.lastIndex,
                    onTry = { onTry(text.remedy) }
                )
            }
        }
    }
}

@Composable
private fun RemedyRow(
    number: Int,
    text: RemedyText,
    phase: RemedyState.Phase?,
    enabled: Boolean,
    last: Boolean,
    onTry: () -> Unit
) {
    Box(Modifier.fillMaxWidth().height(2.dp).background(HiStoriaColors.Ice))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 102.dp)
            .padding(start = contentStart(), top = 10.dp, end = contentEnd(), bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppText(
            text = number.toString(),
            style = HiStoriaType.black(32f, 36f),
            color = HiStoriaColors.Petrol,
            modifier = Modifier.widthIn(min = 22.dp)
        )
        Column(Modifier.weight(1f)) {
            AppText(text.name, HiStoriaType.strong(), HiStoriaColors.Night, Modifier.semantics { heading() })
            AppText(
                text = when {
                    phase != RemedyState.Phase.NoAnswer -> text.case
                    last -> "Nessuna risposta: controlla il cavo e stacca la corrente al modello."
                    else -> "Nessuna risposta: prova con il prossimo."
                },
                style = HiStoriaType.body(15f, 19f),
                color = HiStoriaColors.Muted,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        val label = when (phase) {
            RemedyState.Phase.Working -> "Un attimo"
            RemedyState.Phase.Done -> "Fatto"
            else -> text.action
        }
        Pill(
            text = label,
            style = if (phase == RemedyState.Phase.Working || phase == RemedyState.Phase.Done) {
                PillStyle.Petrol
            } else {
                PillStyle.Outline
            },
            onClick = onTry,
            modifier = Modifier.widthIn(min = 98.dp),
            size = 17f,
            line = 21f,
            minHeight = 48.dp,
            sidePadding = 12.dp,
            // "Un attimo" si legge bene: sbiadiscono solo gli altri, che aspettano il loro turno.
            enabled = enabled || phase == RemedyState.Phase.Working,
            description = if (label == text.action) text.name else "${text.name}: ${label.lowercase()}"
        )
    }
}
