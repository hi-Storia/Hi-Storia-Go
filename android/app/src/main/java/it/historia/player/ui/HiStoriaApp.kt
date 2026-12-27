package it.historia.player.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.historia.player.data.project.ProjectArchiveFormat
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuideStep
import it.historia.player.domain.project.VersionKey
import it.historia.player.ui.components.LocalNotice
import it.historia.player.ui.components.Notice
import it.historia.player.ui.components.PageStage
import it.historia.player.ui.player.NowPlaying
import it.historia.player.ui.player.PlayerUiState
import it.historia.player.ui.player.PlayerViewModel
import it.historia.player.ui.screens.management.AboutPage
import it.historia.player.ui.screens.management.ActivatorPage
import it.historia.player.ui.screens.management.BoardPage
import it.historia.player.ui.screens.management.ContentsPage
import it.historia.player.ui.screens.management.CopyPage
import it.historia.player.ui.screens.management.DiagnosticsPage
import it.historia.player.ui.screens.management.FilesPage
import it.historia.player.ui.screens.management.HomePage
import it.historia.player.ui.screens.management.LicensePage
import it.historia.player.ui.screens.management.ManagementViewModel
import it.historia.player.ui.screens.management.MusicPage
import it.historia.player.ui.screens.management.PhonePage
import it.historia.player.ui.screens.management.PrivacyPage
import it.historia.player.ui.screens.management.RemediesPage
import it.historia.player.ui.screens.management.SerialMonitorPage
import it.historia.player.ui.screens.management.VersionPage
import it.historia.player.ui.screens.project.ProjectTransferViewModel
import it.historia.player.ui.screens.setup.ActivatorsPage
import it.historia.player.ui.screens.setup.EmptyPage
import it.historia.player.ui.screens.setup.LanguagesPage
import it.historia.player.ui.screens.setup.SentenceStep
import it.historia.player.ui.screens.setup.WhatPage
import it.historia.player.ui.screens.setup.WhoPage
import it.historia.player.ui.screens.visitor.VisitorActions
import it.historia.player.ui.screens.visitor.VisitorPage
import it.historia.player.ui.screens.visitor.VisitorScreen
import it.historia.player.ui.screens.visitor.VisitorStep
import it.historia.player.ui.screens.visitor.firstStep
import it.historia.player.ui.screens.visitor.previousStep
import it.historia.player.ui.screens.visitor.visitorPage
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaTheme
import it.historia.player.ui.theme.LocalScreen

@Composable
fun HiStoriaApp(player: PlayerViewModel, management: ManagementViewModel, transfer: ProjectTransferViewModel) {
    HiStoriaTheme {
        // L'app è scritta in italiano; le pagine di chi visita prendono il verso della loro lingua.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val state by player.uiState.collectAsStateWithLifecycle()
            if (state.loaded) {
                Pages(state, player, management, transfer)
            } else {
                Box(Modifier.fillMaxSize().background(HiStoriaColors.Petrol))
            }
        }
    }
}

@Composable
private fun Pages(
    state: PlayerUiState,
    player: PlayerViewModel,
    management: ManagementViewModel,
    transfer: ProjectTransferViewModel
) {
    val guide = state.guide
    val navigator = rememberSaveable(saver = AppNavigator.Saver) { AppNavigator.startingFrom(guide) }
    val page = navigator.page
    val pickers = rememberPickers(guide, management, transfer)
    val notice by management.notice.collectAsStateWithLifecycle()
    val visit = remember(player, navigator) { VisitorNavigation(player, navigator) }

    LaunchedEffect(page) {
        player.stopPreview()
        player.setMode(modeOf(page))
        management.dismissNotice()
        if (page != Page.Copy) transfer.forgetMessages()
        if (page == Page.Home || page == Page.Contents) management.forgetArrivals()
    }
    LaunchedEffect(page, guide) {
        if (isGone(page, guide)) navigator.open(Page.Home)
    }
    LaunchedEffect(transfer) {
        transfer.replaced.collect { arrived -> navigator.open(if (arrived.exists) Page.Home else Page.Empty) }
    }
    LaunchedEffect(management) {
        management.imported.collect { owner ->
            if (navigator.page == Page.Files(owner)) navigator.up(player.uiState.value.guide)
        }
    }
    // Dopo un racconto, o l'esplorazione, si torna ad aspettare il prossimo tocco.
    LaunchedEffect(state.nowPlaying, state.exploring) {
        val telling = state.exploring || state.nowPlaying is NowPlaying.Story
        if (telling && navigator.page is Page.Visit) navigator.open(Page.Visit(VisitorStep.Waiting))
    }

    val visitorPage = (page as? Page.Visit)?.let { visitorPage(state, it.step) }
    BackHandler(enabled = canGoBack(page, state, visitorPage)) {
        when {
            page is Page.Visit -> visit.back(state, visitorPage, page.step)
            page == Page.Home -> visit.open(guide)
            else -> navigator.up(guide)
        }
    }

    CompositionLocalProvider(
        LocalNotice provides notice?.let { Notice(it, management::dismissNotice) }
    ) {
        PageStage(visitorPage ?: page) {
            if (visitorPage != null) {
                val moving by management.movingWedges.collectAsStateWithLifecycle()
                VisitorScreen(
                    page = visitorPage,
                    state = state,
                    progress = player.progress,
                    movingWedges = moving && LocalScreen.current.animated,
                    actions = visit
                )
            } else {
                ManagementPage(page, state, navigator, player, management, transfer, pickers, onVisitors = { visit.open(guide) })
            }
        }
    }
}

private fun canGoBack(page: Page, state: PlayerUiState, visitorPage: VisitorPage?): Boolean = when (page) {
    is Page.Visit -> visitorPage is VisitorPage.Listening || visitorPage == VisitorPage.Exploring ||
        previousStep(state, page.step) != null
    Page.Home -> state.guide.readyVersions.isNotEmpty()
    Page.Empty -> false
    else -> true
}

@Composable
private fun ManagementPage(
    page: Page,
    state: PlayerUiState,
    navigator: AppNavigator,
    player: PlayerViewModel,
    management: ManagementViewModel,
    transfer: ProjectTransferViewModel,
    pickers: Pickers,
    onVisitors: () -> Unit
) {
    val guide = state.guide
    val setup = navigator.setup
    val edit = management::edit
    val importing by management.importing.collectAsStateWithLifecycle()
    val onBack: () -> Unit = { navigator.up(guide) }
    val back = when {
        setup && page is Page.OneVersion -> "Più tardi"
        else -> parentOf(page, guide, setup)?.let { titleOf(it, guide) }.orEmpty()
    }
    fun step(done: GuideStep) = SentenceStep(
        firstTime = setup,
        onBack = onBack,
        onDone = { if (setup) navigator.open(pageAfter(done, guide)) else onBack() }
    )
    when (page) {
        Page.Empty -> {
            val moving by transfer.uiState.collectAsStateWithLifecycle()
            EmptyPage(
                note = moving.openProblem ?: "È ancora vuota. Comincia dal giallo.",
                receiving = moving.work != null,
                onWhat = { navigator.open(Page.What) },
                onWho = { navigator.open(Page.Who) },
                onLanguages = { navigator.open(Page.Languages) },
                onReceive = pickers.receive
            )
        }
        Page.What -> WhatPage(guide, step(GuideStep.What), edit)
        Page.Who -> WhoPage(guide, step(GuideStep.Who), edit)
        Page.Languages -> LanguagesPage(guide, step(GuideStep.Languages), edit)
        Page.Activators -> {
            val moving by management.movingWedges.collectAsStateWithLifecycle()
            ActivatorsPage(
                guide = guide,
                touches = player.touches,
                movingWedges = moving && LocalScreen.current.animated,
                step = step(GuideStep.Activators),
                edit = edit
            )
        }
        Page.Home -> HomePage(guide, state.connected, state.needsPermission, navigator::open, onVisitors)
        Page.Contents -> ContentsPage(guide, back, onBack, navigator::open, edit)
        is Page.OneVersion -> {
            val version = guide.version(page.key) ?: return
            val durations by management.durations.collectAsStateWithLifecycle()
            val arrivals by management.arrivals.collectAsStateWithLifecycle()
            VersionPage(
                guide = guide,
                version = version,
                durations = durations,
                setup = setup,
                justLoaded = arrivals,
                importing = importing,
                back = back,
                onBack = onBack,
                onOpen = navigator::open,
                onPickMissing = { pickers.missingAudio(version.key) },
                onRemove = {
                    management.edit { setVersionEnabled(version.key, false) }
                    val next = guide.incompleteVersions.firstOrNull { it.key != version.key }
                    navigator.open(next?.let { Page.OneVersion(it.key) } ?: Page.Home)
                }
            )
        }
        is Page.OneActivator -> {
            val version = guide.version(page.key) ?: return
            val activator = version.activator(page.number) ?: return
            val durations by management.durations.collectAsStateWithLifecycle()
            ActivatorPage(
                version = version,
                activator = activator,
                durations = durations,
                playing = state.nowPlaying == NowPlaying.Preview(page.key, page.number),
                progress = player.progress,
                importing = importing,
                back = back,
                onBack = onBack,
                onOpen = navigator::open,
                onTry = { player.togglePreview(page.key, page.number) },
                edit = edit
            )
        }
        is Page.Files -> {
            val durations by management.durations.collectAsStateWithLifecycle()
            FilesPage(
                guide = guide,
                owner = page.owner,
                durations = durations,
                importing = importing,
                back = back,
                onBack = onBack,
                onPick = { pickers.audio(page.owner) },
                edit = edit
            )
        }
        Page.Music -> MusicPage(
            guide = guide,
            nowPlaying = state.nowPlaying,
            progress = player.progress,
            back = back,
            onBack = onBack,
            onOpen = navigator::open,
            onTry = player::togglePreview,
            onStopTry = player::stopPreview,
            edit = edit
        )
        Page.Phone -> {
            val moving by management.movingWedges.collectAsStateWithLifecycle()
            PhonePage(guide, moving, management::setMovingWedges, back, onBack, navigator::open, edit)
        }
        Page.Board -> BoardPage(
            connected = state.connected,
            needsPermission = state.needsPermission,
            onAskPermission = player::askPermission,
            threshold = state.threshold,
            activatorCount = guide.activatorCount,
            sensors = player.sensors,
            onThreshold = player::setThreshold,
            back = back,
            onBack = onBack,
            onOpen = navigator::open
        )
        Page.Remedies -> {
            val remedy by player.remedy.collectAsStateWithLifecycle()
            RemediesPage(remedy, back, onBack, player::tryRemedy)
        }
        is Page.Diagnostics -> DiagnosticsPage(page.ofBoard, state, player.diagnostics, back, onBack)
        Page.SerialMonitor -> SerialMonitorPage(player.serialLog, back, onBack)
        Page.Copy -> {
            val moving by transfer.uiState.collectAsStateWithLifecycle()
            CopyPage(
                guide = guide,
                state = moving,
                importing = importing,
                back = back,
                onBack = onBack,
                onSave = { pickers.saveCopy(ProjectArchiveFormat.suggestedFileName(guide.name)) },
                onPick = pickers.receive,
                onReplace = transfer::onImportConfirmed,
                onCancel = transfer::onImportCancelled,
                onStartOver = transfer::startOver
            )
        }
        Page.About -> AboutPage(back, onBack, navigator::open)
        Page.Privacy -> PrivacyPage(back, onBack)
        is Page.License -> LicensePage(page.of, back, onBack)
        is Page.Visit -> Unit
    }
}

/** Che cosa succede quando chi visita tocca qualcosa. */
private class VisitorNavigation(
    private val player: PlayerViewModel,
    private val navigator: AppNavigator
) : VisitorActions {
    fun open(guide: AudioGuide) = go(firstStep(guide))

    fun back(state: PlayerUiState, page: VisitorPage?, step: VisitorStep) {
        when {
            page is VisitorPage.Listening || page == VisitorPage.Exploring -> player.stop()
            else -> previousStep(state, step)?.let(::go)
        }
    }

    override fun chooseLanguage(languageId: String) {
        val versions = player.uiState.value.guide.readyVersionsIn(languageId)
        player.select(versions.firstOrNull()?.key ?: return)
        go(if (versions.size > 1) VisitorStep.Narration else VisitorStep.Waiting)
    }

    override fun chooseVersion(key: VersionKey) {
        player.select(key)
        go(VisitorStep.Waiting)
    }

    override fun changeLanguage() = go(VisitorStep.Language)
    override fun changeNarration() = go(VisitorStep.Narration)
    override fun chooseNumber(number: Int) = player.chooseNumber(number)
    override fun playPresentation() = player.playPresentation()
    override fun startExploration() = player.startExploration()
    override fun stop() = player.stop()
    override fun openManagement() = navigator.open(Page.Home)

    private fun go(step: VisitorStep) {
        player.onVisitorActivity()
        navigator.open(Page.Visit(step))
    }
}

/** Le finestre di Android per scegliere o salvare un file. */
private class Pickers(
    val audio: (FileOwner) -> Unit,
    /** Gli audio che mancano a una versione, anche tutti insieme. */
    val missingAudio: (VersionKey) -> Unit,
    val saveCopy: (fileName: String) -> Unit,
    val receive: () -> Unit
)

@Composable
private fun rememberPickers(
    guide: AudioGuide,
    management: ManagementViewModel,
    transfer: ProjectTransferViewModel
): Pickers {
    // Mentre si sceglie il file Android può chiudere l'app: per chi era si ricorda qui.
    var owner by rememberSaveable { mutableStateOf<FileOwner?>(null) }
    var version by rememberSaveable { mutableStateOf<VersionKey?>(null) }
    val audio = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        val target = owner
        if (uri != null && target != null) management.importFile(target, uri)
    }
    val severalAudio = rememberLauncherForActivityResult(OpenMultipleDocuments()) { uris ->
        version?.let { if (uris.isNotEmpty()) management.importMissing(it, uris) }
    }
    val save = rememberLauncherForActivityResult(CreateDocument(ProjectArchiveFormat.MIME_TYPE)) { uri ->
        transfer.onExportDestinationSelected(uri)
    }
    val receive = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        transfer.onImportArchiveSelected(uri, askFirst = guide.exists)
    }
    return remember(management, transfer, audio, severalAudio, save, receive) {
        Pickers(
            audio = { target ->
                owner = target
                audio.tryLaunch(AUDIO_TYPES) { management.showNotice(NO_PICKER) }
            },
            missingAudio = { key ->
                version = key
                severalAudio.tryLaunch(AUDIO_TYPES) { management.showNotice(NO_PICKER) }
            },
            saveCopy = { name -> save.tryLaunch(name) { transfer.onDocumentPickerUnavailable(saving = true) } },
            receive = {
                receive.tryLaunch(ProjectArchiveFormat.OPEN_MIME_TYPES) {
                    transfer.onDocumentPickerUnavailable(saving = false)
                }
            }
        )
    }
}

private fun <I> ManagedActivityResultLauncher<I, *>.tryLaunch(input: I, onUnavailable: () -> Unit) {
    runCatching { launch(input) }.onFailure { onUnavailable() }
}

private val AUDIO_TYPES = arrayOf("audio/*", "application/ogg", "application/octet-stream")
private const val NO_PICKER = "Su questo telefono non c’è un’app per scegliere i file."
