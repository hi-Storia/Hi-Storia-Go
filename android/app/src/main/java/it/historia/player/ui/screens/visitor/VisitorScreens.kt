package it.historia.player.ui.screens.visitor

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.Version
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.visitor.VisitorTexts
import it.historia.player.ui.components.ActivatorGrid
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.LocalTextLanguage
import it.historia.player.ui.components.PageFrame
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.WedgeField
import it.historia.player.ui.components.Wedges
import it.historia.player.ui.components.pageInsets
import it.historia.player.ui.components.press
import it.historia.player.ui.components.rememberFittedSize
import it.historia.player.ui.components.rememberLineSize
import it.historia.player.ui.components.rememberNumberSize
import it.historia.player.ui.player.PlaybackProgress
import it.historia.player.ui.player.PlayerUiState
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/** Quello che può fare chi visita. */
interface VisitorActions {
    fun chooseLanguage(languageId: String)
    fun chooseVersion(key: VersionKey)
    fun changeLanguage()
    fun changeNarration()
    fun chooseNumber(number: Int)
    fun playPresentation()
    fun startExploration()
    fun stop()
    fun openManagement()
}

/** Le pagine di chi visita, nella lingua scelta e nel suo verso. */
@Composable
fun VisitorScreen(
    page: VisitorPage,
    state: PlayerUiState,
    progress: StateFlow<PlaybackProgress>,
    movingWedges: Boolean,
    actions: VisitorActions
) {
    val language = state.version?.language ?: state.guide.languages.firstOrNull() ?: return
    val texts = remember(language) { VisitorTexts.forLanguage(language) }
    // La scelta della lingua viene prima di ogni lingua: è uguale per tutti.
    val rightToLeft = texts.rightToLeft && page != VisitorPage.Language
    CompositionLocalProvider(
        LocalLayoutDirection provides if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalTextLanguage provides texts.id
    ) {
        when (page) {
            VisitorPage.Language -> LanguagePage(state, actions)
            VisitorPage.Narration -> NarrationPage(state, texts, actions)
            VisitorPage.Waiting -> WaitingPage(state, texts, movingWedges, actions)
            is VisitorPage.Listening -> ListeningPage(
                title = page.number
                    ?.let { number -> texts.activator(number, state.version?.activator(number)?.name.orEmpty()) }
                    ?: texts.presentation,
                texts = texts,
                progress = progress,
                onStop = actions::stop
            )
            VisitorPage.Exploring -> ExploringPage(state.explorationEndsAtMs, texts, actions::stop)
        }
    }
}

// ---------------------------------------------------------------------- in che lingua?

@Composable
private fun LanguagePage(state: PlayerUiState, actions: VisitorActions) {
    val languages = state.guide.readyLanguages
    val names = languages.map { VisitorTexts.ownNameOf(it) }
    val strip = stripHeight(languages.size, above = 0.dp, tallest = 134.dp)
    val size = rememberLineSize(names, width = stripTextWidth(), max = minOf(strip.value * 0.66f, 84f)) {
        HiStoriaType.black(it, it * 1.1f)
    }
    val strips: @Composable ColumnScope.() -> Unit = {
        languages.forEachIndexed { index, language ->
            CompositionLocalProvider(LocalTextLanguage provides VisitorTexts.forLanguage(language).id) {
                ChoiceStrip(
                    text = names[index],
                    background = HiStoriaColors.Sky,
                    size = size,
                    minHeight = strip,
                    singleLine = true,
                    onClick = { actions.chooseLanguage(language.id) }
                )
            }
        }
    }
    PageFrame(HiStoriaColors.Petrol) {
        if (LocalScreen.current.landscape) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.leftColumn().pageInsets()) { VisitorHeader(state.guide, actions::openManagement) }
                StripList(centered = true, modifier = Modifier.weight(1f).fillMaxHeight(), content = strips)
            }
        } else {
            Column(Modifier.fillMaxSize().pageInsets()) {
                VisitorHeader(state.guide, actions::openManagement)
                StripList(centered = false, modifier = Modifier.weight(1f), content = strips)
            }
        }
    }
}

// ---------------------------------------------------------------------- per chi?

@Composable
private fun NarrationPage(state: PlayerUiState, texts: VisitorTexts, actions: VisitorActions) {
    val screen = LocalScreen.current
    val versions = state.guide.readyVersionsIn(state.selected?.language.orEmpty())
    val names = versions.map { texts.narration(it.narration.name) }
    val strip = stripHeight(versions.size, above = if (screen.landscape) 0.dp else 146.dp, tallest = 112.dp)
    val size = rememberLineSize(names, width = stripTextWidth(), max = minOf(strip.value * 0.6f, 58f)) {
        HiStoriaType.black(it, it * 1.05f)
    }
    val question: @Composable (Modifier) -> Unit = { modifier ->
        AppText(
            text = texts.whoIsItFor,
            style = HiStoriaType.black(40f, 44f),
            color = HiStoriaColors.Yellow,
            modifier = modifier
                .padding(start = 20.dp + LocalEdges.current.start, end = 20.dp)
                .semantics { heading() }
        )
    }
    val strips: @Composable ColumnScope.() -> Unit = {
        versions.forEachIndexed { index, version ->
            ChoiceStrip(
                text = names[index],
                background = HiStoriaColors.Ice,
                size = size,
                minHeight = strip,
                onClick = { actions.chooseVersion(version.key) }
            )
        }
    }
    val severalLanguages = state.guide.readyLanguages.size > 1
    PageFrame(HiStoriaColors.Petrol) {
        if (screen.landscape) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.leftColumn().pageInsets()) {
                    VisitorHeader(state.guide, actions::openManagement)
                    if (severalLanguages) {
                        Spacer(Modifier.height(18.dp))
                        Chip(texts.inLanguage, HiStoriaColors.Sky, actions::changeLanguage)
                    }
                    Spacer(Modifier.weight(1f))
                    question(Modifier.padding(bottom = 24.dp))
                }
                StripList(centered = true, modifier = Modifier.weight(1f).fillMaxHeight(), content = strips)
            }
        } else {
            Column(Modifier.fillMaxSize().pageInsets()) {
                VisitorHeader(state.guide, actions::openManagement)
                if (severalLanguages) {
                    Spacer(Modifier.height(14.dp))
                    Chip(texts.inLanguage, HiStoriaColors.Sky, actions::changeLanguage)
                }
                StripList(centered = false, modifier = Modifier.weight(1f)) {
                    question(Modifier.padding(bottom = 6.dp))
                    strips()
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- tocca il modello

@Composable
private fun WaitingPage(state: PlayerUiState, texts: VisitorTexts, movingWedges: Boolean, actions: VisitorActions) {
    val landscape = LocalScreen.current.landscape
    val version = state.version ?: return
    var wedges by remember { mutableStateOf<WedgeField?>(null) }
    val invite: @Composable (Modifier) -> Unit = { modifier ->
        Invite(
            text = if (state.modelMissing) texts.connectTheModel else texts.touchTheModel,
            rightToLeft = texts.rightToLeft,
            modifier = modifier,
            onPlaced = { wedges = it }
        )
    }
    PageFrame(HiStoriaColors.Petrol) {
        wedges?.let { field ->
            Wedges(field, HiStoriaColors.WedgeOnPetrol, movingWedges, mirrored = texts.rightToLeft)
        }
        if (landscape) {
            Row(Modifier.fillMaxSize().pageInsets()) {
                Column(Modifier.leftColumn().fillMaxHeight()) {
                    VisitorHeader(state.guide, actions::openManagement)
                    Spacer(Modifier.height(18.dp))
                    ChosenVersion(state, version, texts, actions)
                    Spacer(Modifier.weight(1f))
                    PresentationAndExploration(
                        version = version,
                        texts = texts,
                        actions = actions,
                        modifier = Modifier.padding(start = 20.dp + LocalEdges.current.start, end = 8.dp, bottom = 20.dp),
                        size = 16f
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 16.dp, top = 14.dp, end = 20.dp + LocalEdges.current.end, bottom = 20.dp)
                ) {
                    invite(Modifier.weight(1f))
                    if (state.modelMissing) {
                        Numbers(
                            version = version,
                            texts = texts,
                            height = 52.dp,
                            onChoose = actions::chooseNumber,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().pageInsets()) {
                VisitorHeader(state.guide, actions::openManagement)
                Spacer(Modifier.height(14.dp))
                ChosenVersion(state, version, texts, actions)
                invite(Modifier.weight(1f).padding(horizontal = 17.dp))
                if (state.modelMissing) {
                    Numbers(
                        version = version,
                        texts = texts,
                        height = 56.dp,
                        onChoose = actions::chooseNumber,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                PresentationAndExploration(
                    version = version,
                    texts = texts,
                    actions = actions,
                    modifier = Modifier.padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 22.dp),
                    size = 17f
                )
            }
        }
    }
}

/** Narrazione e lingua scelte: si vedono, e si cambiano, solo se ce n'è più d'una. */
@Composable
private fun ChosenVersion(state: PlayerUiState, version: Version, texts: VisitorTexts, actions: VisitorActions) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (state.guide.readyVersionsIn(version.language.id).size > 1) {
            Chip(texts.narration(version.narration.name), HiStoriaColors.Ice, actions::changeNarration)
        }
        if (state.guide.readyLanguages.size > 1) {
            Chip(texts.inLanguage, HiStoriaColors.Sky, actions::changeLanguage)
        }
    }
}

/** L'invito, grande quanto può; dice agli spicchi dove lasciare spazio. */
@Composable
private fun Invite(text: String, rightToLeft: Boolean, modifier: Modifier, onPlaced: (WedgeField) -> Unit) {
    val landscape = LocalScreen.current.landscape
    val density = LocalDensity.current
    val line = if (rightToLeft) 1.12f else 0.9f
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInRoot()
                val root = coordinates.findRootCoordinates().size
                val centerX = if (rightToLeft) root.width - bounds.center.x else bounds.center.x
                with(density) {
                    onPlaced(
                        WedgeField(
                            centerX = centerX.toDp().value,
                            centerY = bounds.center.y.toDp().value,
                            width = root.width.toDp().value,
                            height = root.height.toDp().value,
                            clearX = if (landscape) 208f else 150f,
                            clearY = if (landscape) 116f else 126f,
                            count = if (landscape) 96 else 84,
                            seed = if (landscape) 33 else 21
                        )
                    )
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val size = rememberFittedSize(
            text = text,
            width = maxWidth,
            height = maxHeight * if (landscape) 0.94f else 0.72f,
            max = if (landscape) 100f else 116f
        ) { HiStoriaType.black(it, it * line, tracking = -0.05f) }
        AppText(
            text = text,
            style = HiStoriaType.black(size, size * line, tracking = -0.05f),
            color = HiStoriaColors.Yellow,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            }
        )
    }
}

/**
 * I numeri degli attivatori, solo per quando il modello non è collegato: con il modello si ascolta
 * quello che si tocca, e un numero premuto per sbaglio farebbe partire un altro racconto.
 */
@Composable
private fun Numbers(
    version: Version,
    texts: VisitorTexts,
    height: Dp,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = version.activators.size
    Column(modifier) {
        AppText(
            text = texts.orChooseNumber,
            style = HiStoriaType.body(18f, 23f, weight = 600),
            color = HiStoriaColors.Ice,
            modifier = Modifier.padding(bottom = 9.dp)
        )
        ActivatorGrid(count, minWidth = 44.dp, gap = 6.dp) { index, width ->
            val activator = version.activators[index]
            val size = rememberNumberSize(count, width - 8.dp, max = 25f)
            Box(
                modifier = Modifier
                    .width(width)
                    .height(height)
                    .background(HiStoriaColors.Night)
                    .press { onChoose(activator.number) }
                    .clearAndSetSemantics {
                        contentDescription =
                            "${activator.number}, ${texts.activator(activator.number, activator.name)}"
                    },
                contentAlignment = Alignment.Center
            ) {
                AppText(
                    text = activator.number.toString(),
                    style = HiStoriaType.black(size, size * 1.2f),
                    color = HiStoriaColors.White,
                    align = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PresentationAndExploration(
    version: Version,
    texts: VisitorTexts,
    actions: VisitorActions,
    modifier: Modifier,
    size: Float
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (version.presentation.path != null) {
            Pill(
                text = texts.presentation,
                style = PillStyle.White,
                onClick = actions::playPresentation,
                modifier = Modifier.weight(1f),
                size = size,
                line = size + 4f,
                minHeight = 52.dp,
                sidePadding = 6.dp
            )
        }
        Pill(
            text = texts.exploration,
            style = PillStyle.OutlineLight,
            onClick = actions::startExploration,
            modifier = Modifier.weight(1f),
            size = size,
            line = size + 4f,
            minHeight = 52.dp,
            sidePadding = 6.dp
        )
    }
}

// ---------------------------------------------------------------------- il racconto

@Composable
private fun ListeningPage(
    title: String,
    texts: VisitorTexts,
    progress: StateFlow<PlaybackProgress>,
    onStop: () -> Unit
) {
    val landscape = LocalScreen.current.landscape
    val now by progress.collectAsStateWithLifecycle()
    val told = animateFloatAsState(now.fraction, tween(PROGRESS_STEP_MS, easing = LinearEasing), label = "racconto")
    val time = if (now.durationMs <= 0L) {
        GuidePhrases.clock(now.positionMs)
    } else {
        "${GuidePhrases.clock(now.positionMs)} ${texts.of} ${GuidePhrases.duration(now.durationMs)}"
    }
    val rightToLeft = texts.rightToLeft
    PageFrame(
        background = HiStoriaColors.Petrol,
        behindNext = if (now.fraction > 0.5f) HiStoriaColors.Yellow else HiStoriaColors.Petrol
    ) {
        ListeningLayer(title, time, rightToLeft, HiStoriaColors.White)
        // Lo stesso testo in notte sul giallo, scoperto fino a dove è arrivato il racconto.
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    val edge = size.width * told.value
                    val left = if (rightToLeft) size.width - edge else 0f
                    clipRect(left = left, right = left + edge) { this@drawWithContent.drawContent() }
                }
                .background(HiStoriaColors.Yellow)
                .clearAndSetSemantics { }
        ) {
            ListeningLayer(title, time, rightToLeft, HiStoriaColors.Night)
        }
        Box(Modifier.fillMaxSize().pageInsets()) {
            if (landscape) {
                Pill(
                    text = texts.stop,
                    style = PillStyle.White,
                    onClick = onStop,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp + LocalEdges.current.end, bottom = 20.dp)
                        .width(260.dp),
                    size = 27f,
                    line = 32f,
                    minHeight = 68.dp
                )
            } else {
                Pill(
                    text = texts.stop,
                    style = PillStyle.White,
                    onClick = onStop,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 20.dp, end = 20.dp, bottom = 22.dp)
                        .fillMaxWidth(),
                    size = 32f,
                    line = 38f,
                    minHeight = 92.dp
                )
            }
        }
    }
}

@Composable
private fun ListeningLayer(title: String, time: String, rightToLeft: Boolean, color: Color) {
    val screen = LocalScreen.current
    val edges = LocalEdges.current
    val line = if (rightToLeft) 1.2f else 0.92f
    val size = rememberFittedSize(
        text = title,
        width = if (screen.landscape) screen.width - 44.dp else screen.width - 36.dp,
        height = if (screen.landscape) screen.height - 124.dp else screen.height - 340.dp,
        max = if (screen.landscape) 176f else 150f
    ) { HiStoriaType.black(it, it * line) }
    Box(Modifier.fillMaxSize().pageInsets()) {
        AppText(
            text = title,
            style = HiStoriaType.black(size, size * line),
            color = color,
            modifier = (
                if (screen.landscape) {
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp + edges.start, end = 20.dp + edges.end, bottom = 98.dp)
                } else {
                    Modifier.padding(start = 17.dp, top = 34.dp, end = 17.dp)
                }
                ).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            }
        )
        AppText(
            text = time,
            style = HiStoriaType.black(33f, 38f),
            color = color,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = (if (screen.landscape) 22.dp else 20.dp) + edges.start,
                    bottom = if (screen.landscape) 34.dp else 134.dp
                )
        )
    }
}

// ---------------------------------------------------------------------- l'esplorazione

@Composable
private fun ExploringPage(endsAtMs: Long, texts: VisitorTexts, onStop: () -> Unit) {
    val screen = LocalScreen.current
    val left by produceState(initialValue = endsAtMs - SystemClock.elapsedRealtime(), endsAtMs) {
        while (true) {
            value = endsAtMs - SystemClock.elapsedRealtime()
            delay(PROGRESS_STEP_MS.toLong())
        }
    }
    val line = if (texts.rightToLeft) 1.2f else 0.9f
    val width = if (screen.landscape) 382.dp else screen.width - 36.dp
    val size = rememberFittedSize(
        text = texts.exploreWithHands,
        width = width,
        height = if (screen.landscape) 300.dp else screen.height - 420.dp,
        max = if (screen.landscape) 100f else 116f
    ) { HiStoriaType.black(it, it * line, tracking = -0.05f) }
    val title: @Composable (Modifier) -> Unit = { modifier ->
        AppText(
            text = texts.exploreWithHands,
            style = HiStoriaType.black(size, size * line, tracking = -0.05f),
            color = HiStoriaColors.White,
            modifier = modifier.semantics { heading() }
        )
    }
    val countdown = GuidePhrases.clock(left + 999L)
    PageFrame(HiStoriaColors.Steel) {
        if (screen.landscape) {
            Row(Modifier.fillMaxSize().pageInsets()) {
                title(
                    Modifier
                        .padding(start = 18.dp + LocalEdges.current.start, top = 22.dp)
                        .width(width)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 20.dp, end = 20.dp + LocalEdges.current.end, bottom = 20.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    AppText(
                        text = texts.explorationNote,
                        style = HiStoriaType.body(19f, 25f, weight = 600),
                        color = HiStoriaColors.DeepInk,
                        balanced = true
                    )
                    AppText(
                        text = countdown,
                        style = HiStoriaType.black(56f, 58f),
                        color = HiStoriaColors.DeepInk,
                        modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                    )
                    Pill(
                        text = texts.backToStories,
                        style = PillStyle.Yellow,
                        onClick = onStop,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 68.dp
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxSize().pageInsets().padding(bottom = 22.dp)) {
                title(Modifier.padding(start = 17.dp, top = 30.dp, end = 17.dp))
                Spacer(Modifier.weight(1f))
                AppText(
                    text = texts.explorationNote,
                    style = HiStoriaType.body(20f, 27f, weight = 600),
                    color = HiStoriaColors.DeepInk,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                AppText(
                    text = countdown,
                    style = HiStoriaType.black(60f, 62f),
                    color = HiStoriaColors.DeepInk,
                    modifier = Modifier.padding(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 22.dp)
                )
                Pill(
                    text = texts.backToStories,
                    style = PillStyle.Yellow,
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    size = 25f,
                    line = 30f,
                    minHeight = 92.dp
                )
            }
        }
    }
}

// ---------------------------------------------------------------------- pezzi comuni

/** Una scelta già fatta, in piccolo: premendola si cambia. */
@Composable
private fun Chip(text: String, background: Color, onClick: () -> Unit) {
    val size = if (LocalScreen.current.landscape) 25f else 27f
    Box(
        modifier = Modifier
            .background(background)
            .press(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 20.dp + LocalEdges.current.start, end = 16.dp, bottom = 3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        AppText(text, HiStoriaType.black(size, size * 1.15f), HiStoriaColors.Night)
    }
}

/** Una scelta da fare: una striscia che parte dal bordo. */
@Composable
private fun ChoiceStrip(
    text: String,
    background: Color,
    size: Float,
    minHeight: Dp,
    onClick: () -> Unit,
    singleLine: Boolean = false
) {
    val landscape = LocalScreen.current.landscape
    Box(
        modifier = Modifier
            .then(if (landscape) Modifier.fillMaxWidth() else Modifier)
            .background(background)
            .press(onClick = onClick)
            .heightIn(min = minHeight)
            .padding(start = 20.dp, end = if (landscape) 20.dp + LocalEdges.current.end else 24.dp, bottom = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        AppText(
            text = text,
            style = HiStoriaType.black(size, size * if (singleLine) 1.1f else 1.05f),
            color = HiStoriaColors.Night,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE
        )
    }
}

/** Le strisce tra cui scegliere: in fondo alla pagina in verticale, al centro in orizzontale. */
@Composable
private fun StripList(centered: Boolean, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val landscape = LocalScreen.current.landscape
    BoxWithConstraints(modifier.fillMaxWidth().then(if (landscape) Modifier.pageInsets() else Modifier)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(
                    start = if (landscape) 16.dp else 0.dp,
                    top = 14.dp,
                    bottom = if (landscape) 14.dp else 28.dp
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp, if (centered) Alignment.CenterVertically else Alignment.Bottom),
            content = content
        )
    }
}

/** In orizzontale la pagina è divisa in due: a sinistra chi sei e che cosa hai scelto. */
@Composable
private fun Modifier.leftColumn(): Modifier = width(302.dp + LocalEdges.current.start)

@Composable
private fun stripHeight(count: Int, above: Dp, tallest: Dp): Dp {
    val screen = LocalScreen.current
    val room = screen.height - (if (screen.landscape) 40.dp else 164.dp) - above - 6.dp * count
    return (room / count.coerceAtLeast(1)).coerceIn(50.dp, tallest)
}

@Composable
private fun stripTextWidth(): Dp {
    val screen = LocalScreen.current
    return if (screen.landscape) screen.width - 370.dp else screen.width - 48.dp
}

private const val PROGRESS_STEP_MS = 250
