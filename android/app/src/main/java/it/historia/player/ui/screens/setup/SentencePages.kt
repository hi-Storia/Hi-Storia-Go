package it.historia.player.ui.screens.setup

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.historia.player.data.project.ProjectEditor
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuideNames
import it.historia.player.domain.project.LanguageCatalog
import it.historia.player.domain.project.NarrationCatalog
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.AutoSave
import it.historia.player.ui.components.BackButton
import it.historia.player.ui.components.Glyph
import it.historia.player.ui.components.GlyphIcon
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.NoticeStrip
import it.historia.player.ui.components.PageFrame
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SideColumn
import it.historia.player.ui.components.WritingField
import it.historia.player.ui.components.keyboardLeavesLessThan
import it.historia.player.ui.components.pageInsets
import it.historia.player.ui.components.press
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import kotlinx.coroutines.delay

/** Una modifica all'audioguida, salvata subito. */
typealias Edit = (ProjectEditor.() -> Unit) -> Unit

/** Come si entra e si esce da un pezzo della frase: di seguito al primo avvio, uno alla volta dopo. */
class SentenceStep(
    val firstTime: Boolean,
    val onBack: () -> Unit,
    val onDone: () -> Unit
) {
    val back: String get() = if (firstTime) "Indietro" else "Gestione"
    val button: String get() = if (firstTime) "Avanti" else "Fatto"

    /** Lo stesso passo, che prima di andare avanti fa [action]. */
    fun doingFirst(action: () -> Unit) = SentenceStep(firstTime, onBack) {
        action()
        onDone()
    }
}

// ---------------------------------------------------------------------- che cosa?

@Composable
fun WhatPage(guide: AudioGuide, step: SentenceStep, edit: Edit) {
    var name by rememberSaveable { mutableStateOf(guide.name) }
    var school by rememberSaveable { mutableStateOf(guide.school) }
    val focus = LocalFocusManager.current
    val nameField = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Chi ha toccato "che cosa?" si trova già a scrivere.
        if (name.isEmpty()) {
            delay(PAGE_OPENING_MS)
            nameField.requestFocus()
        }
    }
    AutoSave(name) { text -> edit { setName(text) } }
    AutoSave(school) { text -> edit { setSchool(text) } }
    StepLayout(
        background = HiStoriaColors.Petrol,
        color = HiStoriaColors.White,
        step = step,
        ready = name.isNotBlank(),
        hint = "Per esempio: il ponte vecchio, la fontana della piazza.",
        hintColor = HiStoriaColors.Ice
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp + contentEdge(), end = 20.dp + LocalEdges.current.end, bottom = 12.dp)
        ) {
            FieldLabel("Questa audioguida racconta", top = 14.dp, bottom = 10.dp)
            val long = name.trim().length > 34
            WritingField(
                text = name,
                onTextChange = { name = it },
                label = "Questa audioguida racconta",
                placeholder = "il tuo bene culturale",
                style = if (long) HiStoriaType.black(34f, 35f) else HiStoriaType.black(48f, 47f),
                color = HiStoriaColors.White,
                maxLength = GuideNames.MAX_TITLE_LENGTH,
                imeAction = ImeAction.Next,
                capitalization = KeyboardCapitalization.Sentences,
                onImeAction = { focus.moveFocus(FocusDirection.Down) },
                modifier = Modifier.focusRequester(nameField).fillMaxWidth().heightIn(min = 158.dp)
            )
            Underline(HiStoriaColors.Yellow)
            FieldLabel("fatto da", top = 34.dp, bottom = 8.dp)
            val longSchool = school.trim().length > 46
            WritingField(
                text = school,
                onTextChange = { school = it },
                label = "fatto da",
                placeholder = "la tua scuola",
                style = if (longSchool) HiStoriaType.black(22f, 25f) else HiStoriaType.black(28f, 31f),
                color = HiStoriaColors.White,
                maxLength = GuideNames.MAX_TITLE_LENGTH,
                capitalization = KeyboardCapitalization.Sentences,
                onImeAction = { focus.clearFocus() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 82.dp)
            )
            Underline(HiStoriaColors.Steel)
        }
    }
}

/** Il tempo che la pagina ci mette ad aprirsi. */
private const val PAGE_OPENING_MS = 450L
private val ROW_GAP = 5.dp

@Composable
private fun FieldLabel(text: String, top: Dp, bottom: Dp) {
    AppText(
        text = text,
        style = HiStoriaType.black(26f, 28f),
        color = HiStoriaColors.Label,
        modifier = Modifier.padding(top = top, bottom = bottom)
    )
}

@Composable
private fun Underline(color: Color, width: Dp? = null) {
    Box((if (width == null) Modifier.fillMaxWidth() else Modifier.width(width)).height(4.dp).background(color))
}

// ---------------------------------------------------------------------- per chi?

@Composable
fun WhoPage(guide: AudioGuide, step: SentenceStep, edit: Edit) {
    val chosen = guide.narrations.map { it.name }
    val others = NarrationCatalog.suggested + guide.shelvedNarrations.map { it.name }
    var typed by rememberSaveable { mutableStateOf("") }
    val wanted = GuideNames.narration(typed)
    PickPage(
        title = "per chi?",
        titleSize = 72f,
        titleColor = HiStoriaColors.Petrol,
        note = "Scegli una o più narrazioni.",
        background = HiStoriaColors.Ice,
        rowHeight = 56.dp,
        rowSize = 34f,
        step = step,
        chosen = chosen,
        options = (others + chosen).distinctBy { it.lowercase() }.map { name ->
            val narration = guide.narrations.firstOrNull { GuideNames.same(it.name, name) }
            PickOption(
                text = narration?.name ?: name,
                chosen = narration != null,
                onPress = {
                    typed = ""
                    if (narration == null) edit { addNarration(name) } else edit { removeNarration(narration.id) }
                },
                onRename = narration
                    ?.takeIf { !step.firstTime }
                    ?.let { { text: String -> edit { renameNarration(it.id, text) } } }
            )
        },
        typed = typed,
        onTyped = { typed = it },
        fieldLabel = "Un’altra narrazione",
        onEnter = {
            typed = ""
            if (wanted.isNotEmpty()) edit { addNarration(wanted) }
        },
        isNew = wanted.isNotEmpty() && chosen.none { GuideNames.same(it, wanted) },
        searching = false
    )
}

// ---------------------------------------------------------------------- in che lingua?

@Composable
fun LanguagesPage(guide: AudioGuide, step: SentenceStep, edit: Edit) {
    var typed by rememberSaveable { mutableStateOf("") }
    val wanted = GuideNames.language(typed)
    val known = LanguageCatalog.match(wanted)
    val chosen = guide.languages.map { it.name }
    val suggested = LanguageCatalog.suggested.map { it.name } + guide.shelvedLanguages.map { it.name }
    val shown = if (wanted.isEmpty()) {
        (suggested + chosen).distinctBy { it.lowercase() }
    } else {
        // Mentre si scrive restano solo le lingue che corrispondono.
        LanguageCatalog.search(wanted).map { it.name } +
            (chosen + suggested).filter { LanguageCatalog.match(it) == null && it.startsWith(wanted, true) }.distinct()
    }
    val add = { text: String ->
        typed = ""
        edit { addLanguage(text) }
    }
    PickPage(
        title = "in che lingua?",
        titleSize = 51f,
        titleColor = HiStoriaColors.Night,
        note = "Scegli una o più lingue.",
        background = HiStoriaColors.Sky,
        rowHeight = 50.dp,
        rowSize = 32f,
        step = step,
        chosen = chosen,
        options = shown.map { name ->
            val language = guide.languages.firstOrNull { GuideNames.same(it.name, name) }
            PickOption(
                text = language?.name ?: name,
                chosen = language != null,
                onPress = {
                    if (language == null) {
                        add(name)
                    } else {
                        typed = ""
                        edit { removeLanguage(language.id) }
                    }
                },
                onRename = language
                    ?.takeIf { !step.firstTime && it.renamable }
                    ?.let { { text: String -> edit { renameLanguage(it.id, text) } } }
            )
        },
        typed = typed,
        onTyped = { typed = it },
        fieldLabel = "Cerca o scrivi un’altra lingua",
        onEnter = {
            val single = shown.singleOrNull()
            when {
                wanted.isEmpty() -> typed = ""
                known != null -> add(known.name)
                single != null -> add(single)
                shown.isEmpty() -> add(wanted)
            }
        },
        // Un dialetto, per esempio: si aggiunge così com'è scritto, anche se somiglia a una lingua conosciuta.
        onAdd = { add(wanted) },
        isNew = wanted.isNotEmpty() && known == null && (chosen + suggested).none { GuideNames.same(it, wanted) },
        searching = wanted.isNotEmpty()
    )
}

// ---------------------------------------------------------------------- scegliere da un elenco

private class PickOption(
    val text: String,
    val chosen: Boolean,
    val onPress: () -> Unit,
    /** `null` se il nome non si può cambiare. */
    val onRename: ((String) -> Unit)?
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PickPage(
    title: String,
    titleSize: Float,
    titleColor: Color,
    note: String,
    background: Color,
    rowHeight: Dp,
    rowSize: Float,
    step: SentenceStep,
    /** Quelle scelte, dalla prima all'ultima. */
    chosen: List<String>,
    options: List<PickOption>,
    typed: String,
    onTyped: (String) -> Unit,
    fieldLabel: String,
    /** Invio, o "Avanti": sceglie quello che è scritto nel campo, se si capisce che cos'è. */
    onEnter: () -> Unit,
    onAdd: () -> Unit = onEnter,
    /** Vero se quello che è scritto si può aggiungere all'elenco. */
    isNew: Boolean,
    searching: Boolean
) {
    val landscape = LocalScreen.current.landscape
    val style = HiStoriaType.black(rowSize, rowSize + 4f)
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val closeKeyboard = { if (writing) focus.clearFocus() }
    val scroll = rememberScrollState()
    val newest = remember { BringIntoViewRequester() }
    val countBefore = remember { intArrayOf(chosen.size) }
    LaunchedEffect(chosen.size) {
        // Quella appena scelta resta in vista, ovunque finisca nell'elenco.
        if (chosen.size > countBefore[0]) {
            withFrameNanos { }
            newest.bringIntoView()
        }
        countBefore[0] = chosen.size
    }
    LaunchedEffect(searching) { if (searching) scroll.scrollTo(0) }
    val field: @Composable () -> Unit = {
        Column(Modifier.padding(start = 20.dp + contentEdge(), top = 5.dp, end = 20.dp + LocalEdges.current.end)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WritingField(
                    text = typed,
                    onTextChange = {
                        renaming = null
                        onTyped(it)
                    },
                    label = fieldLabel,
                    placeholder = "un’altra",
                    style = style,
                    color = HiStoriaColors.Night,
                    maxLength = GuideNames.MAX_NAME_LENGTH,
                    singleLine = true,
                    onImeAction = {
                        closeKeyboard()
                        onEnter()
                    },
                    modifier = Modifier.weight(1f).height(rowHeight).onFocusChanged { writing = it.isFocused }
                )
                if (isNew) {
                    TextButton("Aggiungi", rowHeight) {
                        closeKeyboard()
                        onAdd()
                    }
                }
            }
            Underline(titleColor)
        }
    }
    StepLayout(
        background = background,
        color = HiStoriaColors.Night,
        step = step.doingFirst(onEnter),
        ready = chosen.isNotEmpty(),
        hint = "Scegline almeno una.",
        hintColor = HiStoriaColors.Ink,
        room = 390.dp,
        header = {
            AppText(
                text = title,
                style = HiStoriaType.black(titleSize, titleSize, tracking = -0.05f),
                color = titleColor,
                modifier = Modifier
                    .padding(start = 20.dp + LocalEdges.current.start, top = 6.dp, end = 12.dp)
                    .semantics { heading() }
            )
            AppText(
                text = note,
                style = HiStoriaType.body(18f, 24f),
                color = HiStoriaColors.Ink,
                modifier = Modifier.padding(
                    start = 20.dp + LocalEdges.current.start,
                    top = 10.dp,
                    end = 20.dp,
                    bottom = if (landscape) 0.dp else 15.dp
                )
            )
        }
    ) {
        FieldAndOptions(
            // Chi cerca vede subito i risultati sotto quello che scrive.
            fieldFirst = searching,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(top = if (landscape) 14.dp else 0.dp, bottom = 12.dp),
            field = field
        ) {
            options.forEach { option ->
                key(option.text) {
                    PickRow(
                        option = option,
                        style = style,
                        height = rowHeight,
                        renaming = renaming == option.text,
                        onPress = {
                            closeKeyboard()
                            renaming = null
                            option.onPress()
                        },
                        onRename = { renaming = option.text },
                        onRenamed = { renaming = null },
                        modifier = if (option.text == chosen.lastOrNull()) {
                            Modifier.bringIntoViewRequester(newest)
                        } else {
                            Modifier
                        }
                    )
                }
            }
        }
    }
}

/**
 * Le scelte, e il campo per scriverne un'altra prima o dopo. Cambia solo il posto a video: un campo
 * tolto e rimesso perderebbe il fuoco alla prima lettera, e la tastiera si chiuderebbe.
 */
@Composable
private fun FieldAndOptions(
    fieldFirst: Boolean,
    modifier: Modifier,
    field: @Composable () -> Unit,
    options: @Composable () -> Unit
) {
    Layout(
        content = {
            Box { field() }
            Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) { options() }
        },
        modifier = modifier
    ) { (fieldBox, optionsColumn), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val written = fieldBox.measure(loose)
        val list = optionsColumn.measure(loose)
        val gap = if (list.height == 0) 0 else ROW_GAP.roundToPx()
        layout(constraints.maxWidth, maxOf(constraints.minHeight, written.height + gap + list.height)) {
            written.place(0, if (fieldFirst) 0 else list.height + gap)
            list.place(0, if (fieldFirst) written.height + gap else 0)
        }
    }
}

@Composable
private fun PickRow(
    option: PickOption,
    style: TextStyle,
    height: Dp,
    renaming: Boolean,
    onPress: () -> Unit,
    onRename: () -> Unit,
    onRenamed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val start = 20.dp + contentEdge()
    val rename = option.onRename
    if (renaming && rename != null) {
        var text by rememberSaveable { mutableStateOf(option.text) }
        val written by rememberUpdatedState(text)
        val field = remember { FocusRequester() }
        // Vale comunque si finisca: con "Fatto", con Invio o lasciando la pagina.
        DisposableEffect(Unit) {
            field.requestFocus()
            onDispose { if (written != option.text) rename(written) }
        }
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(262.dp + contentEdge())
                    .background(HiStoriaColors.Petrol)
                    .padding(start = start, end = 10.dp, bottom = 4.dp)
            ) {
                WritingField(
                    text = text,
                    onTextChange = { text = it },
                    label = "Cambia nome a ${option.text}",
                    style = style,
                    color = HiStoriaColors.White,
                    maxLength = GuideNames.MAX_NAME_LENGTH,
                    singleLine = true,
                    onImeAction = onRenamed,
                    modifier = Modifier.focusRequester(field).fillMaxWidth().height(height - 4.dp)
                )
            }
            TextButton("Fatto", height, onRenamed)
        }
        return
    }
    val color = if (option.chosen) HiStoriaColors.White else HiStoriaColors.Night
    Row(modifier.padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .background(if (option.chosen) HiStoriaColors.Petrol else Color.Transparent)
                .press(role = Role.Checkbox, onClick = onPress)
                .semantics { toggleableState = if (option.chosen) ToggleableState.On else ToggleableState.Off }
                .heightIn(min = height)
                .padding(start = start, end = 18.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            AppText(option.text, style, color, Modifier.weight(1f, fill = false))
            if (option.chosen) GlyphIcon(Glyph.Check, color) else GlyphIcon(Glyph.Plus, color, size = 20.dp)
        }
        if (rename != null) {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .heightIn(min = height)
                    .press(onClick = onRename)
                    .semantics { contentDescription = "Cambia nome a ${option.text}" },
                contentAlignment = Alignment.Center
            ) {
                GlyphIcon(Glyph.Pencil, HiStoriaColors.Night)
            }
        }
    }
}

@Composable
private fun TextButton(text: String, height: Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .press(onClick = onClick)
            .heightIn(min = height)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(text, HiStoriaType.strong(19f, 24f, weight = 800, tracking = -0.03f), HiStoriaColors.Night)
    }
}

// ---------------------------------------------------------------------- la cornice comune

/** In orizzontale il contenuto sta a destra, lontano dal bordo dove comincia lo schermo. */
@Composable
internal fun contentEdge(): Dp = if (LocalScreen.current.landscape) 0.dp else LocalEdges.current.start

@Composable
internal fun StepLayout(
    background: Color,
    color: Color,
    step: SentenceStep,
    ready: Boolean,
    hint: String,
    hintColor: Color,
    header: @Composable ColumnScope.() -> Unit = {},
    behind: @Composable BoxScope.() -> Unit = {},
    /** Quanto spazio serve in verticale, sopra la tastiera, perché il tasto non tolga posto al campo. */
    room: Dp = 260.dp,
    body: @Composable BoxScope.() -> Unit
) {
    val footer: @Composable (Modifier) -> Unit = { modifier ->
        if (ready) {
            Pill(step.button, PillStyle.Yellow, step.onDone, modifier.fillMaxWidth())
        } else {
            AppText(
                text = hint,
                style = HiStoriaType.body(),
                color = hintColor,
                modifier = modifier.heightIn(min = 48.dp).widthIn(max = 420.dp)
            )
        }
    }
    PageFrame(background) {
        behind()
        if (LocalScreen.current.landscape) {
            Row(Modifier.fillMaxSize().pageInsets()) {
                SideColumn(
                    footer = {
                        footer(Modifier.padding(start = 20.dp + LocalEdges.current.start, top = 8.dp, end = 8.dp, bottom = 20.dp))
                    }
                ) {
                    BackButton(step.back, color, step.onBack)
                    header()
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), content = body)
                    NoticeStrip()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().pageInsets()) {
                BackButton(step.back, color, step.onBack)
                header()
                Box(Modifier.weight(1f).fillMaxWidth(), content = body)
                NoticeStrip()
                if (!keyboardLeavesLessThan(room)) {
                    footer(
                        Modifier.padding(
                            start = 20.dp + LocalEdges.current.start,
                            top = 12.dp,
                            end = 20.dp + LocalEdges.current.end,
                            bottom = 20.dp
                        )
                    )
                }
            }
        }
    }
}
