package it.historia.player.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import it.historia.player.ui.theme.HiStoriaType

/**
 * Un pezzo della frase, evidenziato come con un pennarello: il colore segue ogni riga di testo e
 * parte sempre dal bordo dello schermo.
 */
@Composable
fun SentenceStrip(text: String, textSize: Float, background: Color, color: Color, onClick: () -> Unit) {
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    Box(
        Modifier
            .fillMaxWidth()
            .press(onClick = onClick)
            .padding(end = 8.dp, bottom = 8.dp)
    ) {
        val start = contentStart()
        AppText(
            text = text,
            style = HiStoriaType.black(textSize, 40f),
            color = color,
            modifier = Modifier
                .drawBehind {
                    val layout = lines ?: return@drawBehind
                    val drop = 1.5.dp.toPx()
                    val height = size.height / layout.lineCount
                    repeat(layout.lineCount) { line ->
                        drawRect(
                            color = background,
                            topLeft = Offset(0f, line * height + drop),
                            size = Size(start.toPx() + layout.getLineRight(line) + 13.dp.toPx(), height)
                        )
                    }
                }
                .padding(start = start, end = 13.dp),
            onTextLayout = { lines = it }
        )
    }
}
