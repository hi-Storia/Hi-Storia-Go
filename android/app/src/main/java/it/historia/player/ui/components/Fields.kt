package it.historia.player.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.styledText
import kotlinx.coroutines.delay

/** Un campo in cui si scrive con i caratteri dei titoli: sembra già parte della pagina. */
@Composable
fun WritingField(
    text: String,
    onTextChange: (String) -> Unit,
    label: String,
    style: TextStyle,
    color: Color,
    maxLength: Int,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    onImeAction: () -> Unit = {},
    centeredVertically: Boolean = singleLine
) {
    val language = LocalTextLanguage.current
    val lines = remember { Ref<TextLayoutResult>() }
    // Chi arriva su un testo già scritto lo continua: il cursore parte dalla fine.
    var field by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    // Due lettere possono arrivare insieme, prima che la pagina si ridisegni.
    val latest = remember(text) { arrayOf(text) }
    val rendering = remember(style, language) {
        VisualTransformation { TransformedText(styledText(it.text, style, language = language), OffsetMapping.Identity) }
    }
    CompositionLocalProvider(
        LocalTextSelectionColors provides TextSelectionColors(
            handleColor = HiStoriaColors.Yellow,
            backgroundColor = HiStoriaColors.Yellow.copy(alpha = 0.45f)
        )
    ) {
        BasicTextField(
            value = field.copy(text = text),
            onValueChange = { typed ->
                field = typed
                // Un nome sta su una riga sola, anche quando a schermo va a capo.
                val clean = typed.text.replace('\n', ' ').take(maxLength)
                if (clean != latest[0]) {
                    latest[0] = clean
                    onTextChange(clean)
                }
                if (typed.text.endsWith('\n')) onImeAction()
            },
            modifier = modifier
                .semantics { contentDescription = label }
                .onEnterKey(onImeAction),
            textStyle = style.copy(color = color, textAlign = startAlign()),
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = imeAction),
            keyboardActions = KeyboardActions(onAny = { onImeAction() }),
            onTextLayout = { lines.value = it },
            cursorBrush = SolidColor(HiStoriaColors.Yellow),
            visualTransformation = rendering,
            decorationBox = { writing ->
                Box(contentAlignment = if (centeredVertically) Alignment.CenterStart else Alignment.TopStart) {
                    if (text.isEmpty() && placeholder.isNotEmpty()) {
                        AppText(
                            text = placeholder,
                            style = style,
                            color = color,
                            // Sbiadito tutto insieme: lettere così strette altrimenti si vedono l'una sull'altra.
                            modifier = Modifier.alpha(0.6f).clearAndSetSemantics { },
                            maxLines = if (singleLine) 1 else Int.MAX_VALUE
                        )
                    }
                    Box(Modifier.tightLines(style.lineHeight, lines)) { writing() }
                }
            }
        )
    }
}

/**
 * Invio su una tastiera vera. Vale appena il tasto scende: il rilascio può non arrivare, se la tastiera
 * a schermo sta ancora elaborando la parola, oppure arrivare a chi ha preso il fuoco (vedi [wholeKeyPress]).
 */
private fun Modifier.onEnterKey(action: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
    if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) action()
    true
}

/** Salva da solo quello che si scrive: poco dopo l'ultima lettera, e comunque lasciando la pagina. */
@Composable
fun AutoSave(text: String, onSave: (String) -> Unit) {
    val current by rememberUpdatedState(text)
    val save by rememberUpdatedState(onSave)
    val saved = remember { arrayOf(text) }
    fun flush() {
        if (current != saved[0]) {
            saved[0] = current
            save(current)
        }
    }
    LaunchedEffect(text) {
        delay(SAVE_DELAY_MS)
        flush()
    }
    DisposableEffect(Unit) { onDispose { flush() } }
}

private const val SAVE_DELAY_MS = 400L
