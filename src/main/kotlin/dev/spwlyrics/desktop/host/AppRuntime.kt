package dev.spwlyrics.desktop.host

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.gaboron.spwlyrics.application.BatchMetadataWriter
import dev.gaboron.spwlyrics.application.LyricsBatchProcessor
import dev.gaboron.spwlyrics.application.LyricsLoadCoordinator
import dev.gaboron.spwlyrics.application.LyricsLoadPhase
import dev.gaboron.spwlyrics.application.LyricsOutputRouter
import dev.gaboron.spwlyrics.application.LyricsPrecache
import dev.gaboron.spwlyrics.application.LyricsRefreshBridge
import dev.gaboron.spwlyrics.application.LyricsResolver
import dev.gaboron.spwlyrics.application.LyricsStartupRecovery
import dev.gaboron.spwlyrics.application.ManualLyricsSelection
import dev.gaboron.spwlyrics.application.ResolvedLyrics
import dev.gaboron.spwlyrics.application.TimingPlayback
import dev.gaboron.spwlyrics.application.TimingPlaybackSnapshot
import dev.gaboron.spwlyrics.codec.MetadataLyricsFormat
import dev.gaboron.spwlyrics.codec.lrcRedSourceUrl
import dev.gaboron.spwlyrics.diagnostics.PluginPerformance
import dev.gaboron.spwlyrics.domain.CandidateScore
import dev.gaboron.spwlyrics.domain.LyricsCandidate
import dev.gaboron.spwlyrics.codec.LrcCodec
import dev.gaboron.spwlyrics.domain.LyricsContentMode
import dev.gaboron.spwlyrics.domain.LyricsDocument
import dev.gaboron.spwlyrics.domain.LyricsPlaybackContent
import dev.gaboron.spwlyrics.domain.LyricsSource
import dev.gaboron.spwlyrics.domain.ProviderSearchStatus
import dev.gaboron.spwlyrics.domain.TrackQuery
import dev.gaboron.spwlyrics.integration.BundledFfmpeg
import dev.gaboron.spwlyrics.integration.LocalTtmlLyricsLoader
import dev.gaboron.spwlyrics.integration.metadataui.MetadataFilePicker
import dev.gaboron.spwlyrics.integration.SpwTimingAudioDecoder
import dev.gaboron.spwlyrics.integration.manualui.ManualSearchOperations
import dev.gaboron.spwlyrics.integration.metadataui.LyricsImportDefaults
import dev.gaboron.spwlyrics.integration.metadataui.MetadataEditorOperations
import dev.gaboron.spwlyrics.integration.tutorialui.TutorialKind
import dev.gaboron.spwlyrics.integration.tutorialui.TutorialPreferences
import dev.gaboron.spwlyrics.integration.workspace.LyricsWorkspace
import dev.gaboron.spwlyrics.integration.workspace.LyricsWorkspaceSession
import dev.gaboron.spwlyrics.integration.workspace.LyricsToolPage
import dev.gaboron.spwlyrics.provider.AmllProvider
import dev.gaboron.spwlyrics.provider.AppleMusicProvider
import dev.gaboron.spwlyrics.provider.KugouMusicProvider
import dev.gaboron.spwlyrics.provider.KuwoMusicProvider
import dev.gaboron.spwlyrics.provider.LocalLyricsProvider
import dev.gaboron.spwlyrics.provider.LrcShareProvider
import dev.gaboron.spwlyrics.provider.LrclibProvider
import dev.gaboron.spwlyrics.provider.LunaBeatProvider
import dev.gaboron.spwlyrics.provider.MusicBrainzProvider
import dev.gaboron.spwlyrics.provider.NeteaseMusicProvider
import dev.gaboron.spwlyrics.provider.PetitLyricsProvider
import dev.gaboron.spwlyrics.provider.ProviderHttpClient
import dev.gaboron.spwlyrics.provider.QqMusicProvider
import dev.gaboron.spwlyrics.provider.SodaMusicProvider
import dev.gaboron.spwlyrics.provider.UnisonProvider
import dev.gaboron.spwlyrics.storage.AudioMetadataSnapshot
import dev.gaboron.spwlyrics.storage.FileLyricsCache
import dev.gaboron.spwlyrics.storage.FileLyricsDelaySettings
import dev.gaboron.spwlyrics.storage.FileTimingCalibrationStore
import dev.gaboron.spwlyrics.storage.LyricsUiStateStore
import java.awt.Desktop
import java.awt.EventQueue
import java.awt.Frame
import java.awt.KeyboardFocusManager
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService

/**
 * Owns every library service and replaces the SPW host glue the plugin used to depend on.
 *
 * The original runtime talked to the host's media player, config store and UI surface through
 * reflection. Here the same library modules are driven by a local library,
 * scanner and this window, which keeps the domain/provider/UI packages untouched.
 */
private const val MAX_SIDECAR_BYTES = 2_000_000L
private const val APP_VERSION = "1.0.0"

internal class AppRuntime(val paths: AppPaths = AppPaths.default()) : AutoCloseable {

    private val ffmpeg: BundledFfmpeg = BundledFfmpeg(paths.decoderCache)
    private val performance = PluginPerformance()
    private val inspector = MediaInspector(ffmpeg)
    private val scanner = LibraryScanner(inspector)
    private val localLyrics = LocalTtmlLyricsLoader()

    private val cache = FileLyricsCache(paths.cache)
    private val delays = FileLyricsDelaySettings(paths.delays)
    private val uiState = LyricsUiStateStore(paths.uiState)
    private val calibration = FileTimingCalibrationStore(paths.calibration)

    val receiver = LocalLyricsReceiver()

    lateinit var settings: AppSettings
    private lateinit var resolver: LyricsResolver
    private lateinit var coordinator: LyricsLoadCoordinator
    private lateinit var precache: LyricsPrecache
    private lateinit var batchProcessor: LyricsBatchProcessor
    private lateinit var startupRecovery: LyricsStartupRecovery
    private lateinit var timingAudio: SpwTimingAudioDecoder
    private lateinit var tutorialPreferences: TutorialPreferences
    private lateinit var manualOperations: ManualSearchOperations
    private lateinit var metadataOperations: MetadataEditorOperations
    private lateinit var timingPlayback: TimingPlayback
    val workspace: LyricsWorkspace

    private val router: LyricsOutputRouter
    private val providers = mutableListOf<dev.gaboron.spwlyrics.provider.LyricsProvider>()
    private val http = ProviderHttpClient()
    private val amllHttp = ProviderHttpClient(Duration.ofSeconds(6))
    private val amllIndexHttp = ProviderHttpClient(Duration.ofSeconds(5), Duration.ofSeconds(30))
    private val lrcShareHttp = ProviderHttpClient(Duration.ofSeconds(5), Duration.ofSeconds(12))

    private val reloadWorker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "lyrics-editor-reload").apply { isDaemon = true }
    }
    private val libraryWorker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "lyrics-editor-library").apply { isDaemon = true }
    }
    private val maintenance: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "lyrics-editor-maintenance").apply { isDaemon = true }
    }
    private val durations = ConcurrentHashMap<String, Long>()

    // --- observable application state -------------------------------------------------------------

    var library by mutableStateOf<List<LibraryTrack>>(emptyList())
        private set
    var libraryLoading by mutableStateOf(false)
        private set
    var libraryProgress by mutableStateOf(0)
        private set
    var libraryFolder by mutableStateOf("")
        private set
    var currentTrack by mutableStateOf<LibraryTrack?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
        private set
    var automaticLyricsFailure by mutableStateOf<String?>(null)
        private set
    var darkTheme by mutableStateOf(false)
        private set
    var librarySortOrder by mutableStateOf(LibrarySortOrder.TITLE_ASCENDING)
        private set
    var settingsRequested by mutableStateOf(false)
    var lyricsLoading by mutableStateOf(false)
        private set

    init {
        runCatching { paths.prepare() }
        runCatching { cache.prepare() }

        settings = AppSettings.load(paths.settings, ::onSelectionChanged, ::onContentChanged)
        darkTheme = settings.darkTheme
        librarySortOrder = settings.librarySortOrder
        libraryFolder = settings.libraryFolder

        providers += AmllProvider(
            cacheDirectory = paths.amllIndex,
            http = amllHttp,
            legacyIndexPath = paths.legacyAmllIndex,
            indexHttp = amllIndexHttp,
        )
        providers += QqMusicProvider(http)
        providers += LrclibProvider(http, APP_VERSION)
        providers += LunaBeatProvider(paths.lunaBeatIndex, amllHttp, indexHttp = amllIndexHttp)
        providers += KugouMusicProvider(http)
        providers += UnisonProvider(http)
        providers += NeteaseMusicProvider(http)
        providers += SodaMusicProvider(http)
        providers += KuwoMusicProvider(http)
        providers += AppleMusicProvider(http)
        providers += PetitLyricsProvider(http)
        providers += LrcShareProvider(lrcShareHttp, paths.lrcShare)
        providers += MusicBrainzProvider(http, APP_VERSION)
        providers += LocalLyricsProvider()

        resolver = LyricsResolver(providers, preferences = { settings.lyricsPreferences() })

        val refreshBridge = object : LyricsRefreshBridge {
            override fun reloadCurrentLyrics(): Boolean {
                val track = currentTrack ?: return false
                loadLyrics(track)
                return true
            }
        }

        router = LyricsOutputRouter(
            receiver = receiver,
            isCurrent = { query -> isCurrent(query) },
            refresh = { query -> reloadWorker.execute { if (isCurrent(query)) refreshBridge.reloadCurrentLyrics() } },
        )

        coordinator = LyricsLoadCoordinator(
            cache = cache,
            resolver = resolver,
            refreshBridge = refreshBridge,
            notify = ::notify,
            onAutomaticFailure = { query, message ->
                EventQueue.invokeLater { if (isCurrent(query)) automaticLyricsFailure = message }
            },
            onLyricsAvailable = { query ->
                EventQueue.invokeLater { if (isCurrent(query)) automaticLyricsFailure = null }
            },
            executor = Executors.newFixedThreadPool(4) { task ->
                Thread(task, "lyrics-editor-worker").apply { isDaemon = true }
            },
            delays = delays,
            output = router,
            prepareQuery = { it },
            performance = performance,
            defaultContentMode = { settings.defaultLyricsContent() },
        )

        precache = LyricsPrecache(
            loadLibrary = { library.map(LibraryTrack::query) },
            prepare = { query -> coordinator.precache(query, hasLocalLyrics = localLyrics.load(query.path) != null) },
            enabled = { settings.automaticReplacementPolicy().allowsAutomaticLoad(LyricsLoadPhase.BEFORE_LOCAL) },
            performance = performance,
        )

        lateinit var processor: LyricsBatchProcessor
        batchProcessor = LyricsBatchProcessor(
            loadLibrary = { library.map(LibraryTrack::query) },
            cache = cache,
            resolver = resolver,
            metadataWriter = BatchMetadataWriter(
                resolver = resolver,
                afterLyricsSaved = { snapshot -> onMetadataSaved(snapshot, lyricsChanged = true) },
            ),
        ).also { processor = it }

        startupRecovery = LyricsStartupRecovery(
            worker = maintenance,
            currentTrack = { currentTrack?.query },
            bridge = refreshBridge,
            callbacksReady = { true },
        )

        timingAudio = SpwTimingAudioDecoder(ffmpeg, performance)
        timingPlayback = NoPlaybackTransport()

        tutorialPreferences = object : TutorialPreferences {
            override fun completed(kind: TutorialKind): Boolean = uiState.tutorialCompleted(kind.storageKey)
            override fun saveCompleted(kind: TutorialKind, value: Boolean): Boolean =
                uiState.rememberTutorialCompleted(kind.storageKey, value)
            override fun claimSponsorTutorial(kind: TutorialKind): Boolean =
                uiState.claimSponsorTutorial(kind.storageKey)
        }

        manualOperations = object : ManualSearchOperations {
            override fun currentQuery(): TrackQuery? = currentTrack?.query

            override fun candidateSort(): String = uiState.candidateSort()

            override fun saveCandidateSort(value: String): Boolean = uiState.rememberCandidateSort(value)

            override fun searchSource(): String? = uiState.searchSource().takeIf { it.isNotBlank() }

            override fun saveSearchSource(value: String?): Boolean = uiState.rememberSearchSource(value)

            override fun disabledSources(): Set<LyricsSource> = settings.sourceSelection().disabled

            override fun enabledSources(): Set<LyricsSource> = settings.lyricsPreferences().enabledSources

            override fun defaultContentMode(): LyricsContentMode = settings.defaultLyricsContent()

            override fun applied(query: TrackQuery): ManualLyricsSelection? = coordinator.manualSelection(query)

            override fun search(
                query: TrackQuery,
                keywords: String,
                source: LyricsSource?,
                onStatus: (ProviderSearchStatus) -> Unit,
            ): List<CandidateScore> = coordinator.searchManual(query, keywords, source, onStatus)

            override fun preview(candidate: LyricsCandidate): ResolvedLyrics? = coordinator.preview(candidate)

            override fun automatic(query: TrackQuery): ResolvedLyrics? = coordinator.previewAutomatic(query)

            override fun inspect(candidates: List<LyricsCandidate>, report: (LyricsCandidate) -> Unit) =
                resolver.inspectManual(candidates, report)

            override fun apply(query: TrackQuery, candidate: LyricsCandidate, content: LyricsPlaybackContent): Boolean =
                isCurrent(query) && coordinator.applyManual(query, candidate, content)

            override fun useLocal(query: TrackQuery): Boolean = isCurrent(query) && coordinator.useLocal(query)

            override fun useAutomatic(query: TrackQuery): Boolean = isCurrent(query) && coordinator.useAutomatic(query)

            override fun delay(query: TrackQuery): Int = delays.get(query)

            override fun setDelay(query: TrackQuery, delayMs: Int): Boolean {
                if (!isCurrent(query)) return false
                return runCatching { delays.set(query, delayMs) }.isSuccess
            }

            override fun metadata(candidate: LyricsCandidate): LyricsCandidate = resolver.metadata(candidate)

            override fun editMetadata(
                query: TrackQuery,
                candidate: LyricsCandidate,
                document: LyricsDocument?,
                preserveDraft: Boolean,
            ) {
                if (!Files.isRegularFile(Path.of(query.path))) {
                    notify("本地歌曲文件不存在，无法编辑元数据。")
                    return
                }
                EventQueue.invokeLater { workspace.importSearch(query, candidate, document, preserveDraft) }
            }
        }

        metadataOperations = object : MetadataEditorOperations {
            override fun lyricsFormat(): MetadataLyricsFormat = MetadataLyricsFormat.fromStorageValue(uiState.lyricsFormat())

            override fun saveLyricsFormat(format: MetadataLyricsFormat): Boolean =
                uiState.rememberLyricsFormat(format.storageValue)

            override fun currentAudioPath(): String? = currentTrack?.path?.toString()

            override fun chooseAudioFile(): Path? = MetadataFilePicker.audio()

            override fun chooseLyricsFile(): Path? = MetadataFilePicker.lyrics()

            override fun chooseCoverFile(): Path? = MetadataFilePicker.cover()

            override fun afterSave(snapshot: AudioMetadataSnapshot, lyricsChanged: Boolean) =
                onMetadataSaved(snapshot, lyricsChanged)

            override fun openSearch(query: TrackQuery) {
                EventQueue.invokeLater { workspace.searchMetadata(query) }
            }

            override fun importDefaults(): LyricsImportDefaults = settings.importDefaults()
        }

        workspace = LyricsWorkspace(
            createSession = ::createSession,
            onFailure = ::notify,
            currentLyricsSourceUrl = { receiver.delivery?.document?.lrcRedSourceUrl() },
        )
        workspace.available = true

        startupRecovery.start()
        restoreLastSession()
        if (!devAutoStart()) restoreSavedLibrary()
    }

    /**
     * Development hook so the UI can be checked without clicking through the app:
     * `SPWLYRICS_DEV_LIBRARY` scans a folder, `SPWLYRICS_DEV_TRACK` selects a track and
     * `SPWLYRICS_DEV_PAGE` (search|metadata|batch) opens that page.
     */
    private fun devAutoStart(): Boolean {
        val folder = System.getenv("SPWLYRICS_DEV_LIBRARY")?.trim().orEmpty()
        if (folder.isEmpty()) return false
        val root = runCatching { Path.of(folder) }.getOrNull() ?: return false
        val tracks = runCatching { scanner.scan(root) }.getOrNull().orEmpty()
        libraryFolder = root.toString()
        library = tracks
        val wanted = System.getenv("SPWLYRICS_DEV_TRACK")?.trim().orEmpty()
        if (wanted.isNotEmpty() && tracks.isNotEmpty()) {
            val index = wanted.toIntOrNull()
            val track = if (index != null) tracks.getOrNull(index) else tracks.firstOrNull { it.title.contains(wanted, ignoreCase = true) }
            if (track != null) select(track)
        }
        val page = System.getenv("SPWLYRICS_DEV_PAGE")?.trim()?.lowercase().orEmpty()
        if (page.isNotEmpty()) {
            val target = when (page) {
                "metadata" -> LyricsToolPage.METADATA
                "batch" -> LyricsToolPage.BATCH
                else -> LyricsToolPage.SEARCH
            }
            EventQueue.invokeLater { workspace.open(target) }
        }
        return true
    }

    // --- library ---------------------------------------------------------------------------------

    fun chooseLibraryFolder() {
        val folder = chooseDirectory("选择音乐文件夹") ?: return
        scanLibrary(folder)
    }

    /**
     * Native-style folder chooser. AWT [java.awt.FileDialog] can only pick files on Windows,
     * so the library entry uses a directory-only Swing chooser parented to the active window.
     */
    private fun chooseDirectory(title: String): Path? {
        val start = runCatching { Path.of(settings.libraryFolder) }.getOrNull()?.takeIf { Files.isDirectory(it) }
            ?: runCatching { Path.of(System.getProperty("user.home")) }.getOrNull()
        runCatching { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()) }
        val chooser = javax.swing.JFileChooser(start?.toFile()).apply {
            dialogTitle = title
            fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
            isAcceptAllFileFilterUsed = false
            isMultiSelectionEnabled = false
        }
        val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow as? Frame
        val result = chooser.showOpenDialog(owner)
        return if (result == javax.swing.JFileChooser.APPROVE_OPTION) chooser.selectedFile?.toPath() else null
    }

    fun chooseAudioFile() {
        val path = MetadataFilePicker.audio() ?: return
        openFile(path)
    }

    fun openFile(path: Path) {
        val absolute = path.toAbsolutePath()
        library.firstOrNull { it.path.toAbsolutePath() == absolute }?.let { known ->
            select(known)
            return
        }
        libraryWorker.execute {
            val info = runCatching { inspector.inspect(absolute) }.getOrNull()
            val query = if (info != null) {
                TrackQuery(
                    title = info.title,
                    artists = info.artists,
                    album = info.album,
                    albumArtists = info.albumArtists,
                    path = absolute.toString(),
                    durationMs = info.durationMs,
                )
            } else {
                TrackQuery(
                    title = absolute.fileName.toString().substringBeforeLast('.'),
                    artists = emptyList(),
                    album = "",
                    path = absolute.toString(),
                )
            }
            val track = LibraryTrack(
                path = absolute,
                query = query,
                fileName = absolute.fileName.toString(),
                folder = absolute.parent?.fileName?.toString().orEmpty(),
                trackIndex = info?.trackIndex,
            )
            EventQueue.invokeLater { select(track) }
        }
    }

    /** Re-scan the folder imported last time so the library survives application restarts. */
    private fun restoreSavedLibrary() {
        val saved = settings.libraryFolder
        if (saved.isBlank()) return
        val folder = runCatching { Path.of(saved) }.getOrNull() ?: return
        if (!Files.isDirectory(folder)) return
        scanLibrary(folder, remember = false)
    }

    fun scanLibrary(folder: Path, remember: Boolean = true) {
        if (libraryLoading) {
            notify("曲库正在扫描，请稍后重试。")
            return
        }
        if (remember) settings.libraryFolder = folder.toString()
        libraryFolder = folder.toString()
        libraryLoading = true
        libraryProgress = 0
        libraryWorker.execute {
            val scanned = runCatching { scanner.scan(folder, onProgress = { libraryProgress = it }) }
            libraryLoading = false
            scanned.onSuccess { tracks ->
                library = tracks
                if (tracks.isEmpty()) notify("该文件夹中没有找到受支持的音频文件。")
                restoreLastSession()
            }.onFailure { notify("扫描曲库失败：${it.message ?: it.javaClass.simpleName}") }
        }
    }

    private fun restoreLastSession() {
        val active = settings.activeTrackPath
        val tracks = library
        if (tracks.isEmpty()) return
        val track = tracks.firstOrNull { it.path.toString() == active }
            ?: tracks.firstOrNull { it.path.toString() == currentTrack?.path?.toString() }
        if (track == null) return
        if (currentTrack?.path == track.path) {
            requestReload()
            return
        }
        currentTrack = track
        automaticLyricsFailure = null
        requestReload()
    }

    fun select(track: LibraryTrack) {
        val previous = currentTrack
        currentTrack = track
        settings.activeTrackPath = track.path.toString()
        durations[track.path.toString()] = durationOf(track)
        if (previous?.query?.key != track.query.key) {
            automaticLyricsFailure = null
            requestReload()
            runCatching { precache.trackChanged(track.query, force = true) }
        }
    }
    fun toggleTheme() {
        applyDarkTheme(!darkTheme)
    }

    fun applyDarkTheme(value: Boolean) {
        if (darkTheme == value) return
        darkTheme = value
        settings.darkTheme = darkTheme
    }

    fun toggleLibrarySortOrder() {
        val next = librarySortOrder.toggled()
        librarySortOrder = next
        settings.librarySortOrder = next
    }

    // --- workspace -------------------------------------------------------------------------------

    fun openWorkspace(page: LyricsToolPage? = null) {
        workspace.open(page)
    }

    fun closeWorkspace() {
        workspace.dismiss()
    }

    fun requestLeaveWorkspace(action: () -> Unit) {
        if (!workspace.requestLeave(action)) action()
    }

    fun openCacheFolder() {
        val target = paths.cache.toAbsolutePath()
        runCatching {
            Files.createDirectories(target)
            Desktop.getDesktop().open(target.toFile())
        }.onFailure { notify("无法打开缓存文件夹：${it.message ?: it.javaClass.simpleName}") }
    }

    fun resetTutorials() {
        workspace.session?.resetTutorials()
        notify("已重置新手教程，下次进入对应页面时会再次显示。")
    }

    fun notify(message: String) {
        if (EventQueue.isDispatchThread()) toast = message
        else EventQueue.invokeLater { toast = message }
    }

    fun dismissToast() {
        toast = null
    }

    // --- lyrics plumbing -------------------------------------------------------------------------

    private fun createSession(): LyricsWorkspaceSession = LyricsWorkspaceSession(
        manualOperations = manualOperations,
        metadataOperations = metadataOperations,
        tutorialPreferences = tutorialPreferences,
        processor = batchProcessor,
        describeFailure = { error -> "批量处理失败：${error.message ?: error.javaClass.simpleName}" },
        timingPlayback = timingPlayback,
        calibrationStore = calibration,
        timingAudio = timingAudio,
    )

    private fun onSelectionChanged() {
        EventQueue.invokeLater { workspace.session?.manual?.reloadEnabledSources() }
        requestReload()
        runCatching { precache.trackChanged(currentTrack?.query ?: TrackQuery("", emptyList(), ""), force = true) }
    }

    private fun onContentChanged() {
        EventQueue.invokeLater {
            workspace.session?.manual?.reloadDefaultContent()
            requestReload()
        }
    }

    private fun requestReload() {
        val track = currentTrack ?: return
        reloadWorker.execute { runCatching { loadLyrics(track) } }
    }

    private fun loadLyrics(track: LibraryTrack) {
        EventQueue.invokeLater { lyricsLoading = true }
        try {
            coordinator.onLoad(
                query = track.query,
                phase = LyricsLoadPhase.BEFORE_LOCAL,
                replacementPolicy = settings.automaticReplacementPolicy(),
                localTtml = { localDocument(track.query.path) },
                localEmbedded = { localDocument(track.query.path, embeddedOnly = true) },
            )
        } finally {
            EventQueue.invokeLater { lyricsLoading = false }
        }
    }

    /**
     * The upstream loader deliberately ignores ordinary local .lrc files ("ordinary local LRC stays
     * with the host"), because SPW used to render them itself. In the standalone app nothing else reads
     * the sidecar, so parse it here, falling back to the upstream TTML/instrumental handling.
     */
    private fun localDocument(path: String, embeddedOnly: Boolean = false): LyricsDocument? {
        val loaded = if (embeddedOnly) localLyrics.loadEmbedded(path) else localLyrics.load(path)
        if (loaded != null && loaded.lines.isNotEmpty()) return loaded
        if (embeddedOnly) return loaded
        val audio = runCatching { Path.of(path) }.getOrNull() ?: return loaded
        val name = audio.fileName?.toString() ?: return loaded
        val stem = name.substringBeforeLast('.', name)
        val sidecar = runCatching {
            val lrc = audio.resolveSibling(stem + ".lrc")
            if (!Files.isRegularFile(lrc) || Files.size(lrc) > MAX_SIDECAR_BYTES) return@runCatching null
            val text = Files.readString(lrc).removePrefix("\uFEFF")
            LrcCodec.parse(text, LyricsSource.LOCAL).takeIf { it.lines.isNotEmpty() }
        }.getOrNull()
        return sidecar ?: loaded
    }

    private fun isCurrent(query: TrackQuery): Boolean {
        val track = currentTrack ?: return false
        return track.query.key == query.key
    }

    private fun onMetadataSaved(snapshot: AudioMetadataSnapshot, lyricsChanged: Boolean) {
        val path = snapshot.path.toString()
        localLyrics.invalidate(path)
        durations.remove(path)
        val current = currentTrack
        val isCurrent = current != null && current.path.toString() == path
        if (lyricsChanged) {
            val query = if (isCurrent && current != null) current.query else TrackQuery("", emptyList(), "", path = path)
            runCatching { coordinator.savedLyrics(query) }
        }
        if (isCurrent) {
            reloadWorker.execute {
                runCatching {
                    if (lyricsChanged) {
                        val track = currentTrack ?: return@runCatching
                        workspace.session?.manual?.localLyricsSaved(track.query.path)
                    } else {
                        coordinator.currentQuery()?.let { query ->
                            runCatching { coordinator.onLoad(query, LyricsLoadPhase.BEFORE_LOCAL, settings.automaticReplacementPolicy()) }
                        }
                    }
                }
            }
        }
    }

    private fun durationOf(track: LibraryTrack): Long {
        val key = track.path.toString()
        track.query.durationMs?.takeIf { it > 0 }?.let { durations[key] = it; return it }
        durations[key]?.let { return it }
        val measured = runCatching { inspector.durationMs(track.path) }.getOrNull() ?: 0L
        if (measured > 0) durations[key] = measured
        return measured
    }

    /**
     * This build ships no playback engine: the editor works on files, provider results and cached
     * lyrics only, and the timing tab is hidden from the metadata page. The transport exists only to
     * satisfy the workspace session wiring.
     */
    private inner class NoPlaybackTransport : TimingPlayback {
        override fun pauseForCalibration() = noPlayback()

        override fun read(expectedPath: Path): TimingPlaybackSnapshot = noPlayback()

        override fun play(expectedPath: Path) = noPlayback()

        override fun pause(expectedPath: Path) = noPlayback()

        override fun seek(expectedPath: Path, positionMs: Long) = noPlayback()

        override fun rate(expectedPath: Path, value: Float) = noPlayback()

        override fun restoreRate(value: Float) = Unit

        private fun noPlayback(): Nothing = error("当前版本不提供播放功能，暂不支持打轴。")
    }
    override fun close() {
        runCatching { startupRecovery.close() }
        runCatching { maintenance.shutdownNow() }
        runCatching { workspace.close() }
        runCatching { batchProcessor.close() }
        runCatching { precache.close() }
        runCatching { coordinator.close() }
        runCatching { router.close() }
        runCatching { timingAudio.close() }
        runCatching { resolver.close() }
        providers.forEach { provider -> runCatching { (provider as? AutoCloseable)?.close() } }
        runCatching { reloadWorker.shutdownNow() }
        runCatching { libraryWorker.shutdownNow() }
    }
}
