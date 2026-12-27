package it.historia.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import it.historia.player.ui.theme.HiStoriaType

/**
 * Una cella per attivatore, tutte larghe uguali e tutte in vista: si stringono fino a [minWidth] e,
 * se non basta, vanno a capo. Non scorre di lato: gli ultimi attivatori resterebbero nascosti.
 */
@Composable
fun ActivatorGrid(
    count: Int,
    minWidth: Dp,
    gap: Dp,
    modifier: Modifier = Modifier,
    cell: @Composable (index: Int, width: Dp) -> Unit
) {
    if (count < 1) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = evenColumns(count, fitting = ((maxWidth + gap) / (minWidth + gap)).toInt())
        val width = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            (0 until count).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { index -> cell(index, width) }
                }
            }
        }
    }
}

/** Quante celle per riga, al massimo [fitting], perché le righe siano poche e piene quasi uguali. */
internal fun evenColumns(count: Int, fitting: Int): Int {
    val most = fitting.coerceAtLeast(1)
    val rows = (count + most - 1) / most
    return (count + rows - 1) / rows
}

/** Il corpo con cui ogni numero fino a [count] sta in una cella larga [width]. */
@Composable
fun rememberNumberSize(count: Int, width: Dp, max: Float): Float {
    // L'8 è tra le cifre più larghe: se sta quello, stanno tutte.
    val widest = "8".repeat(count.toString().length)
    return rememberLineSize(listOf(widest), width, max, min = 10f) { HiStoriaType.black(it, it * 1.2f) }
}
