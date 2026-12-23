package ir.hawraa.quran.ui.screens.reader

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.hawraa.quran.core.AudioNotice
import ir.hawraa.quran.core.AudioNotices
import ir.hawraa.quran.core.AudioTrace
import ir.hawraa.quran.data.audio.AudioEffectsController
import ir.hawraa.quran.data.audio.AudioEffectsRepository
import ir.hawraa.quran.data.download.AudioAutoCache
import ir.hawraa.quran.data.download.MediaAutoCache
import ir.hawraa.quran.data.preset.PresetPlaybackListener
import ir.hawraa.quran.data.preset.PresetPlaybackState
import ir.hawraa.quran.data.preset.PresetPlayer
import ir.hawraa.quran.data.quran.MushafIndexRepository
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.quran.RecitationCatalog
import ir.hawraa.quran.data.quran.RecitationRepository
import ir.hawraa.quran.data.recitation.PlaybackState
import ir.hawraa.quran.data.recitation.RecitationEngine
import ir.hawraa.quran.data.repository.PresetProgressRepository
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.data.repository.ReadingSessionRepository
import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.di.ApplicationScope
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.AudioEffectsState
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.download.VerseAudioProvisioner
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.preset.PageLayer
import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetCue
import ir.hawraa.quran.domain.preset.PresetEventKind
import ir.hawraa.quran.domain.preset.PresetSequence
import ir.hawraa.quran.domain.preset.PageLayout
import ir.hawraa.quran.domain.preset.PresetSequenceBuilder
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.PlayUntilScope
import ir.hawraa.quran.domain.quran.QuranPage
import ir.hawraa.quran.domain.quran.SurahInfo
import ir.hawraa.quran.domain.quran.TranslationKeys
import ir.hawraa.quran.domain.quran.VerseElement
import ir.hawraa.quran.domain.quran.VerseItem
import ir.hawraa.quran.domain.quran.VerseLayer
import ir.hawraa.quran.domain.quran.orNullWhenEnded
import ir.hawraa.quran.domain.quran.playUntilBoundary
import ir.hawraa.quran.domain.quran.toRef
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.domain.recitation.AudioOrigin
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.recitation.RecitationQueue
import ir.hawraa.quran.domain.recitation.RecitationTrack
import ir.hawraa.quran.domain.recitation.Reciter
import ir.hawraa.quran.domain.session.SessionMode
import ir.hawraa.quran.domain.session.VerseRef
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.domain.settings.RecitationSettings
import ir.hawraa.quran.ui.recitation.NowPlayingStore
import ir.hawraa.quran.ui.recitation.PlayerPreset
import ir.hawraa.quran.ui.recitation.RecitationTransport
import ir.hawraa.quran.ui.recitation.PlayerReciter
import ir.hawraa.quran.ui.recitation.PlayerUi
import ir.hawraa.quran.ui.recitation.PlayerVerse
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the recitation bar and the follow-along highlight need. */
data class RecitationUiState(
    /** False until the bundled catalogue is loaded (or if it is empty). */
    val available: Boolean = false,
    /** Both scripts, because the name follows the app language, not the VM's locale. */
    val reciterNameFa: String = "",
    val reciterNameEn: String = "",
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val failed: Boolean = false,
    val speed: PlaybackSpeed = PlaybackSpeed.NORMAL,
    val repeatAyah: Boolean = false,
    /** `surah to ayah` currently sounding, or null when nothing is queued. */
    val playingVerse: Pair<Int, Int>? = null,
    /**
     * The exact element the reader started, kept while it is paused so its seal can resume it.
     *
     * A verse run publishes the verse; a layer seal publishes the translation or tafsir cue
     * instead, which is what lets the page show a pause seal on the one row that is sounding
     * rather than on the whole verse.
     */
    val playingElement: VerseElement? = null,
    /**
     * The juz currently sounding, when the reciter publishes juz files.
     *
     * Separate from [playingVerse] rather than a second meaning for it: a whole-juz file has no
     * position, so there is no verse to highlight. Keeping them apart is what lets the page stop
     * claiming a verse is playing when the file it is hearing began at the top of a juz.
     */
    val playingJuz: Int? = null,
    val hasQueue: Boolean = false,
    /** The division the current run will stop at ("play until"), or null for an open run. */
    val stopScope: PlayUntilScope? = null,
    /** Presets the reader can start from the sheet. Empty until the list loads. */
    val presets: List<PresetOption> = emptyList(),
    /** Set while a preset is running; null in plain recitation. */
    val activePresetName: String? = null,
    /** What the running preset is doing right now, for the mini-player subtitle. */
    val activeStep: PresetStepKind? = null,
    /**
     * The text key the running preset is speaking right now, or null in plain recitation.
     *
     * The full-screen player shows the verse's translation; this is what keeps that translation
     * the same one the reader is *hearing* — a preset that narrates Fooladvand shows Fooladvand,
     * and a plain recitation (or a recitation cue) falls back to the bundled default, Ansarian.
     */
    val activeTextKey: String? = null,
    /**
     * Text keys the running preset asked for that the bundle does not carry. Surfaced rather
     * than swallowed: a preset that sounds shorter than it was built to must say why.
     */
    val missingTextKeys: Set<String> = emptySet(),
    /**
     * Where the sounding audio is being fetched from, or `null` when nothing is playing.
     *
     * Carried through to the dock, which names the archive only when [AudioOrigin.isFallback] is true.
     * Plan 06: a verse served from a backup source must stay audible *and* be honestly labelled — the
     * alternative is a reader who believes their own server delivered audio it never saw.
     */
    val origin: AudioOrigin? = null,
    /**
     * A **manual** pattern is open (D112): the run is loaded but not playing, and the reader's
     * seal is offered on the page's edge. False for automatic presets and plain recitation.
     */
    val manualPresetActive: Boolean = false,
    /**
     * Counts the reader's seals. The screen flashes its confirmation when this changes, so the
     * feedback needs no timer or extra state in the view model.
     */
    val markCount: Int = 0,
) {
    fun reciterName(persian: Boolean): String =
        if (persian) reciterNameFa.ifBlank { reciterNameEn } else reciterNameEn.ifBlank { reciterNameFa }

    val presetActive: Boolean get() = activePresetName != null
}

/** A preset as the reader's picker needs it: identity plus a readable shape. */
data class PresetOption(
    val clientId: String,
    val nameFa: String,
    val isDefault: Boolean,
    /** Number of steps, shown as a badge so an empty preset is visible before it is played. */
    val stepCount: Int,
    /** Which mark the picker draws and what a tap means (D118). */
    val mode: PresetMode = PresetMode.AUTOMATIC,
    /**
     * Panes this pattern puts under the verse (round 15, D124): an automatic pattern's text steps,
     * or a manual pattern's arrangement. Zero means the pattern arranges nothing — the layout
     * picker leaves those out, because choosing one would blank the page's translations.
     */
    val layerCount: Int = 0,
)

/** A reciter the full-screen player can switch to: identity plus both scripts. */
data class ReciterChoice(
    val key: String,
    val nameFa: String,
    val nameEn: String,
    /** Whether this voice has per-ayah audio (a juz-only voice cannot drive verse-by-verse play). */
    val perAyah: Boolean,
)

data class ReaderUiState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val pages: List<QuranPage> = emptyList(),
    val surahs: Map<Int, SurahInfo> = emptyMap(),
    val basmalaUthmani: String = "",
    val settings: ReadingSettings = ReadingSettings(),
    val recitation: RecitationUiState = RecitationUiState(),
    /** 0-based page index to open on (set by "continue reading"). */
    val startPageIndex: Int = 0,
    /**
     * The verse to scroll to once the content is ready, as `surah to ayah` (round 11, D117).
     *
     * A history resume knows the verse, not just the page, so opening on the page alone would
     * leave the reader hunting for the line the row is about. Null for a plain open.
     */
    val focusVerse: Pair<Int, Int>? = null,
    /**
     * Open with [focusVerse] **already selected**, so the floating preset box appears above it
     * (the daily verse's one-tap path from Home). False for a plain open.
     */
    val selectVerse: Boolean = false,
    /** The reciters the player offers to switch between, catalogue order. Empty until loaded. */
    val reciters: List<ReciterChoice> = emptyList(),
    /** The reader's standing reciter key (null = the catalogue default). */
    val selectedReciterKey: String? = null,
    /**
     * The arranged page (plan 03 D36): the display projection of the active layout preset.
     * Empty means the default arrangement — verse + the default/first translation.
     */
    val layoutLayers: List<PageLayer> = emptyList(),
    /** The preset arranging the page (null = default). Its id is what play starts from. */
    val layoutPresetId: String? = null,
    val layoutPresetName: String? = null,
    /**
     * The layer the *default* arrangement shows (round 3): the first bundled translation, so even
     * an unarranged page names what its translation is — the name rides the rule above its pane
     * (round 4, D49). Null when the registry is empty.
     */
    val defaultLayer: PageLayer? = null,
    /** Device-only audio treatments: recitation volume, ambient bed and tone curve. */
    val audio: AudioEffectsState = AudioEffectsState(),
    /** Whether this device will let the tone curve attach, and why not when it won't. */
    val enhancerAvailable: Boolean = false,
    val enhancerReason: String? = null,
) {
    fun surahOf(page: QuranPage?): SurahInfo? =
        page?.verses?.firstOrNull()?.let { surahs[it.surah] }

    /** The verse currently sounding, resolved from the bundled content, or null. */
    fun currentVerse(): VerseItem? {
        val playing = recitation.playingVerse ?: return null
        for (page in pages) {
            val verse = page.verses.firstOrNull { it.surah == playing.first && it.ayah == playing.second }
            if (verse != null) return VerseItem(page.page, verse)
        }
        return null
    }
}

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val contentRepository: QuranContentRepository,
    private val settingsRepository: SettingsRepository,
    private val sessions: ReadingSessionRepository,
    private val recitationRepository: RecitationRepository,
    private val engine: RecitationEngine,
    private val nowPlaying: NowPlayingStore,
    private val transport: RecitationTransport,
    private val presetPlayer: PresetPlayer,
    private val presetRepository: PresetRepository,
    private val presetSittings: PresetSittingRepository,
    private val presetProgress: PresetProgressRepository,
    private val audio: LocalAudioSource,
    private val provisioner: VerseAudioProvisioner,
    private val autoCache: AudioAutoCache,
    private val mediaAutoCache: MediaAutoCache,
    private val mediaCatalogue: MediaCatalogueRepository,
    private val mushafIndex: MushafIndexRepository,
    private val audioEffects: AudioEffectsRepository,
    private val effectsController: AudioEffectsController,
    private val notices: AudioNotices,
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    /**
     * One-line messages from the audio layer ("this verse could not be saved").
     *
     * Events, not state: the screen shows each as it arrives and forgets it. Kept here rather than
     * in [ReaderUiState] so a rotation or a recomposition cannot replay a message about something
     * that happened a minute ago.
     */
    val audioNotices: SharedFlow<AudioNotice> get() = notices.messages

    /**
     * Whether the full-screen player is open.
     *
     * State, not a one-shot event: the player is a surface the reader draws, and it must survive
     * recomposition while it is up. Opening it also tells the app-wide store to hide the dock, so
     * the player covers the whole screen.
     */
    private val _playerOpen = MutableStateFlow(false)
    val playerOpen: StateFlow<Boolean> = _playerOpen.asStateFlow()

    /**
     * The app-wide player store, exposed so the reader can draw the full-screen player with the
     * commands it has already bound. The store still owns no playback: the reader does.
     */
    val playerStore: NowPlayingStore get() = nowPlaying

    private var themeMode = ThemeMode.DEFAULT
    private var recitationSettings = RecitationSettings()

    private var catalog: RecitationCatalog? = null

    /** Resolved reciter; null until the catalogue has loaded. */
    private var reciter: Reciter? = null

    /**
     * The queue the engine is holding (D31/D32).
     *
     * [queueSurah] is the surah a plain queue runs to the end of, or null for an exact (seal)
     * queue — which is also how the resume logic tells the two apart, so a paused one-verse listen
     * is resumed as exactly that and not quietly widened into a surah.
     */
    private var queue: List<RecitationTrack> = emptyList()
    private var queueSurah: Int? = null
    private var queueIsExact: Boolean = false

    /** True while the preset player runs an ad-hoc seal recipe: no sittings, no coverage. */
    private var adHocRun = false

    /**
     * True while an ad-hoc seal listen owns the engine.
     *
     * It is a one-shot listen, not a preset run, so the dock's now-playing half stays out of the
     * way: the reader hears the element and the seal is its only transport. A preset (including
     * one started from the selection box) or a normal surah queue clears this and the mini-player
     * returns.
     */
    private var suppressMini = false

    /** Page whose audio was last handed to the auto-cache, so a transition caches each page once. */
    private var lastCachedPage: Int? = null

    /**
     * The job arming the current run, and the job filling the verses ahead of it.
     *
     * Both are cancellable on purpose: pressing play twice, or moving to another verse, must replace
     * the previous attempt rather than let two coroutines arm the engine in an order nobody controls.
     */
    private var armJob: Job? = null
    private var speakArmJob: Job? = null
    private var prefetchJob: Job? = null

    /**
     * Synchronous tap-claim guards: `true` from the tap frame until `engine.setQueue` or
     * `presetPlayer.load` takes over. Monotonic tokens prevent a cancelled older job's `finally`
     * from clearing a newer tap's guard.
     */
    private var armingPending: Boolean = false
    private var armToken: Long = 0L
    private var speakArmPending: Boolean = false
    private var speakArmTts: Boolean = false
    private var speakToken: Long = 0L

    /** The queue index the prefetcher was last started for, so a re-emitted state is not a re-fetch. */
    private var lastPrefetchedIndex: Int = -1

    /** Last spoken cue handed to [mediaAutoCache.ensure], so buffering/playing ticks don't re-ask. */
    private var lastEnsuredMediaToken: String? = null

    /** Pre-indexed verse & page lookup tables built once when content loads (O(1) on play taps). */
    private var pageByNumber: Map<Int, QuranPage> = emptyMap()
    private var verseByKey: Map<Int, VerseItem> = emptyMap()
    private var versesBySurah: Map<Int, List<VerseItem>> = emptyMap()
    private var allVerseItems: List<VerseItem> = emptyList()

    /** The inputs of the page-layout projection; any change recomputes [refreshLayout]. */
    private var allPresets: List<Preset> = emptyList()
    private var layoutPresetIdRaw: String? = null
    private var contentLayers: List<ContentLayer> = emptyList()
    private var guyaAudioKeys: Set<String> = emptySet()
    /** The reader's chosen translation for the plain (unarranged) page. */
    private var defaultTranslationKey: String? = null

    /** The preset run currently loaded, if any. Plain recitation when null. */
    private var activePreset: Preset? = null
    private var activeSequence: PresetSequence? = null

    /**
     * The **manual** pattern the reader is reciting with, if any (D120).
     *
     * Deliberately not [activePreset]: a manual pattern owns no run. It owns a *sitting* and a
     * place on the page, so the reader is free to play a verse, a translation, or nothing at all
     * while it stays open — which is exactly what the previous design got wrong, because a manual
     * session was modelled as a loaded run and any play tap tore it down.
     */
    private var manualPreset: Preset? = null

    /**
     * Bumped whenever a manual session opens or closes.
     *
     * A mark closes the session immediately but keeps the bar on screen for [MARK_HOLD_MS] so its
     * stamp can be read; the delayed hide compares this token, so a session the reader opened in the
     * meantime is not torn down by the previous one's timer.
     */
    private var manualToken: Int = 0

    /**
     * The rows the reader currently owns, so a close can name what it closes.
     *
     * Every teardown is asynchronous: a translation one-shot finishing, a stop, a pattern change.
     * A close that names no row reaches "whatever is open" at the moment it *runs*, not at the
     * moment it was decided, and can therefore erase the row that replaced it — which is how a
     * manual session could vanish without a mark (D122). `finish` now requires the name, and these
     * two fields are the only source of one: exactly one of them is set while a pattern is open.
     */
    private var runSittingId: String? = null
    private var manualSittingId: String? = null

    /**
     * Whether the open automatic run has presented at least one full ayah recipe (D134).
     *
     * Set on the same callback that records the AYAH event, so a pause immediately after the verse
     * sees it without waiting for the fire-and-forget repository write. Its value at teardown is
     * the *only* thing that decides whether the row is filed or deleted (D135).
     */
    @Volatile private var automaticCycleDone: Boolean = false

    /**
     * A run was closed by a pause, so the next play is a new segment and needs its own row.
     */
    @Volatile private var runResumesNeedNewSitting: Boolean = false

    /**
     * Captures the name and the completed verdict of the open automatic row before an async close.
     * Never leave the name behind: D122's stale teardown defect starts with an unnamed close.
     */
    private fun takeRunTeardown(): Pair<String, Boolean>? {
        val id = runSittingId ?: return null
        runSittingId = null
        val completed = automaticCycleDone
        automaticCycleDone = false
        runResumesNeedNewSitting = true
        return id to completed
    }

    /**
     * The page at the top of the screen, as last reported by the scroll.
     *
     * The dock's play button has no verse context — it is chrome, not a tap on a pane — so it
     * needs to know which page the reader is looking at without asking the UI.
     */
    private var lastVisiblePage: Int = 0

    private val requestedStartPage: Int =
        savedStateHandle.get<Int>("page")?.coerceAtLeast(0) ?: 0

    /**
     * The verse a history resume asked for, or null for a plain open (D117).
     *
     * Both halves must be real verse coordinates: the route defaults them to `-1` so "absent"
     * and "the first verse" stay distinguishable.
     */
    private val requestedFocusVerse: Pair<Int, Int>? =
        savedStateHandle.get<Int>("surah")
            ?.takeIf { it > 0 }
            ?.let { surah ->
                savedStateHandle.get<Int>("ayah")?.takeIf { it > 0 }?.let { ayah -> surah to ayah }
            }

    /**
     * The pattern a history row asked to resume, or null for a plain open (D121).
     *
     * "Continue from here" is a *recitation* again, not a page open: the route names the preset and
     * the reader starts it — playing, for an automatic recipe; as a session, for a manual one.
     */
    private val requestedPreset: String? =
        savedStateHandle.get<String>("preset")?.takeIf { it.isNotBlank() }

    /** Whether the route asked for the landing verse to open selected (daily verse). */
    private val requestedSelect: Boolean =
        savedStateHandle.get<Int>("select") == 1

    init {
        // Seed the built-in presets before anything reads the list (plan 10 MD2). The layout flow
        // defaults to the automatic layout, so a fresh reader opens on both translations as soon as the row lands.
        viewModelScope.launch { presetRepository.ensureBuiltins() }
        viewModelScope.launch {
            try {
                val content = contentRepository.content()
                val indexed = withContext(Dispatchers.Default) { indexPages(content.pages) }
                pageByNumber = indexed.pageByNumber
                verseByKey = indexed.verseByKey
                versesBySurah = indexed.versesBySurah
                allVerseItems = indexed.allVerseItems
                _state.update {
                    it.copy(
                        isLoading = false,
                        failed = content.pages.isEmpty(),
                        pages = content.pages,
                        surahs = content.surahs,
                        basmalaUthmani = content.basmalaUthmani,
                        // Clamped here: the requested index came from storage and may be
                        // stale if the bundled page set ever shrinks.
                        startPageIndex = requestedStartPage
                            .coerceIn(0, (content.pages.size - 1).coerceAtLeast(0)),
                        focusVerse = requestedFocusVerse,
                        selectVerse = requestedSelect && requestedFocusVerse != null,
                    )
                }
                contentLayers = content.layers
                refreshLayout()
                // A history resume starts the pattern it came from (D121). Done here, after the
                // index is built, because both paths need the verse list to compile a sequence.
                requestedPreset?.let { id -> resumePattern(id, requestedFocusVerse) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, failed = true) }
            }
        }
        viewModelScope.launch {
            settingsRepository.readingSettings.collect { settings ->
                defaultTranslationKey = settings.defaultTranslationKey
                refreshLayout()
                _state.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            settingsRepository.themeMode.collect { themeMode = it }
        }
        viewModelScope.launch {
            val loaded = recitationRepository.catalog()
            catalog = loaded
            applyReciter(loaded.reciter(recitationSettings.reciterKey))
            _state.update {
                it.copy(
                    reciters = loaded.reciters.map { r ->
                        ReciterChoice(r.key, r.nameFa, r.nameEn, r.servesPerAyahPlayback)
                    },
                    selectedReciterKey = loaded.reciter(recitationSettings.reciterKey)?.key,
                )
            }
        }
        // The dock lives in the app shell, so the player half is fed through the store rather
        // than by the reader reaching up into the chrome. One collector keeps it honest: every
        // change the reader already computes is mirrored, with no second source of truth.
        viewModelScope.launch {
            _state.collect { publishNowPlaying(it) }
        }
        // The dock's play button is chrome: it has no verse context, so it resumes from the page
        // the reader is looking at. Bound here and withdrawn in `onCleared`, because this screen
        // owns the engine. The same binding serves the full-screen player: every command routes to
        // the implementation that already existed for the reader.
        nowPlaying.bindCommands(
            onToggle = { onPlayPause(focused = null, visiblePage = lastVisiblePage) },
            onNext = { onNextAyah() },
            onPrevious = { onPreviousAyah() },
            onSeek = { positionMs -> seekTo(positionMs) },
            onCycleSpeed = { onCycleSpeed() },
            onToggleRepeat = { onToggleRepeat() },
            onSelectReciter = { key -> selectReciter(key) },
            onDownload = { downloadCurrentPage() },
            onPlayPreset = { clientId -> onPlayPreset(clientId) },
            onExitPreset = { onExitPreset() },
            onOpenControls = { openPlayer() },
            onClose = { closePlayer() },
            onStop = { stopPlayback() },
            onPlayUntil = { scope -> playUntil(scope) },
            onSetVolume = { percent -> effectsController.setVolume(percent) },
            onSetAmbientLevel = { level -> effectsController.setToneLevel(level) },
            onSetAmbientTone = { id -> effectsController.setTone(id) },
            onSetEnhancer = { enabled, boost, bass, treble ->
                effectsController.setEnhancer(enabled, boost, bass, treble)
            },
            onProbeEnhancer = { effectsController.probe() },
        )
        nowPlaying.bindPositionProvider {
            if (armingPending || speakArmPending) {
                0 to 0
            } else {
                currentPositionMs().toPositionInt() to currentDurationMs().toPositionInt()
            }
        }
        viewModelScope.launch {
            settingsRepository.recitationSettings.collect { settings ->
                val previousKey = reciter?.key
                recitationSettings = settings
                // Restore the reader's last speed/repeat onto the engine, so a recreated
                // screen never silently drops back to 1×.
                engine.setSpeed(settings.speed)
                engine.setRepeatAyah(settings.repeatAyah)
                val next = catalog?.reciter(settings.reciterKey) ?: return@collect
                applyReciter(next)
                _state.update { it.copy(selectedReciterKey = next.key) }
                // A different voice: rebuild the queue for the same run in the new voice, so the
                // next ayah is already the new reciter's instead of finishing in the old one.
                // Speed/repeat are untouched — they are not the voice. An exact (seal) queue
                // keeps its own verse; a plain run keeps its surah-to-end scope (D31).
                if (next.key == previousKey || queue.isEmpty()) return@collect
                val playback = engine.state.value
                val at = queue.getOrNull(playback.index) ?: queue.firstOrNull() ?: return@collect
                if (queueIsExact) {
                    startExactQueue(queue.map { it.surah to it.ayah }, play = playback.isPlaying)
                } else {
                    startSurahQueue(at.surah, at.ayah, play = playback.isPlaying)
                }
            }
        }
        viewModelScope.launch {
            engine.state.collect(::onPlaybackChanged)
        }
        // The preset list feeds the sheet's picker. Kept as a flow rather than a one-shot read
        // so creating a preset on the presets screen shows up here without reopening the reader.
        viewModelScope.launch {
            presetRepository.observePresets().collect { presets ->
                allPresets = presets
                refreshLayout()
                _state.update {
                    it.copy(
                        recitation = it.recitation.copy(
                            presets = presets.map { preset ->
                                PresetOption(
                                    clientId = preset.clientId,
                                    nameFa = preset.name,
                                    isDefault = preset.isDefault,
                                    stepCount = preset.playableSteps.size,
                                    mode = preset.mode,
                                    layerCount = preset.layerCount,
                                )
                            },
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            presetPlayer.state.collect(::onPresetPlaybackChanged)
        }
        // The arranged page persists across sessions: the chosen layout preset id.
        viewModelScope.launch {
            settingsRepository.layoutPresetId.collect { id ->
                layoutPresetIdRaw = id
                refreshLayout()
            }
        }
        // Which layers have narrated audio (guya): the rail's audio/text icon (plan 03 D40).
        // A cold-cache miss triggers one background refresh so cached/server guya editions are
        // known on the Reader without needing a detour to Downloads first.
        viewModelScope.launch {
            val cached = mediaCatalogue.cached().ifEmpty {
                mediaCatalogue.refresh().getOrNull().orEmpty()
            }
            guyaAudioKeys = cached
                .filter { it.isVerified && it.contentType != MediaContentType.RECITATION }
                .mapNotNull { it.textKey }
                .toSet()
            refreshLayout()
        }
        // The audio treatments live outside the reader (they describe the phone's output), so
        // their state is mirrored in rather than owned here; the player reads one snapshot.
        viewModelScope.launch {
            audioEffects.state.collect { audio ->
                _state.update { it.copy(audio = audio) }
            }
        }
        viewModelScope.launch {
            effectsController.enhancerStatus.collect { status ->
                _state.update {
                    it.copy(enhancerAvailable = status.available, enhancerReason = status.reason)
                }
            }
        }
    }

    /**
     * Recomputes the arranged page from its inputs. A layout id whose preset no longer exists
     * (deleted on this device or another) degrades to the default arrangement rather than
     * keeping a ghost layout — the stored id is left alone so restoring the preset restores
     * the arrangement.
     */
    private fun refreshLayout() {
        val preset = layoutPresetIdRaw?.let { id -> allPresets.firstOrNull { it.clientId == id } }
        val translations = contentLayers.filter {
            it.kind == ir.hawraa.quran.domain.quran.LayerKind.TRANSLATION
        }
        val firstTranslation = translations.firstOrNull { it.key == defaultTranslationKey }
            ?: translations.firstOrNull()
        _state.update {
            it.copy(
                layoutPresetId = preset?.clientId,
                layoutPresetName = preset?.name,
                layoutLayers = PageLayout.fromPreset(preset, contentLayers, guyaAudioKeys),
                defaultLayer = firstTranslation?.let { layer ->
                    PageLayer(
                        kind = PageLayerKind.TRANSLATION,
                        key = layer.key,
                        nameFa = layer.nameFa,
                        nameEn = layer.nameEn,
                        hasAudio = layer.key in guyaAudioKeys,
                    )
                },
            )
        }
    }

    /** Chooses the preset arranging the page (plan 03 D36). */
    fun setLayoutPreset(clientId: String) {
        viewModelScope.launch { settingsRepository.setLayoutPreset(clientId) }
    }

    // ---- reading ----------------------------------------------------------------

    /**
     * [page] is now the one at the top of the screen.
     *
     * A **visit** is one session, not one page (D121). Page turns used to close a session and open
     * the next, which wrote a row per page — that is what filled the history list with items for
     * merely turning pages. The session now stays open across the whole visit and widens its range
     * as the reader scrolls; it closes when they leave the reader or the app goes to the
     * background. The ledger it feeds is a *statistics* record (today's minutes, the streak,
     * "continue reading"), never a history item — history is patterns only.
     *
     * This is the only place sessions are opened: no timer ever starts one. With continuous
     * scrolling the caller is the lazy list reporting its first visible item, so the trigger is a
     * real scroll, exactly as the pager settle used to be.
     */
    fun onPageVisible(page: Int) {
        val quranPage = pageByNumber[page] ?: _state.value.pages.firstOrNull { it.page == page } ?: return
        val first = quranPage.verses.firstOrNull() ?: return
        val last = quranPage.verses.lastOrNull() ?: return
        lastVisiblePage = page

        viewModelScope.launch {
            val listening = engine.state.value.isPlaying
            // D31: a scroll no longer re-queues the audio. The running queue is a *run* — to the
            // end of the surah, or a single sealed verse — and following the page would cut it
            // short at every boundary. Follow-along scrolling keeps the reciting ayah in view.
            if (sessions.activePage == null) {
                sessions.open(
                    start = first.toRef(quranPage.page),
                    intendedEnd = last.toRef(quranPage.page),
                    settings = _state.value.settings,
                    themeMode = themeMode,
                    languageCode = languageCode(),
                    mode = if (listening) SessionMode.LISTEN else SessionMode.READ,
                )
                if (listening) markListening()
            }
            sessions.progress(first.toRef(quranPage.page), last.toRef(quranPage.page))
        }
    }

    /**
     * The reader is moving through the current page (scroll, page turn). A real UI event,
     * so it is what keeps the reading clock alive — there is no ticking timer anywhere.
     */
    fun onReadingActivity(page: Int) {
        val quranPage = pageByNumber[page] ?: _state.value.pages.firstOrNull { it.page == page } ?: return
        val first = quranPage.verses.firstOrNull() ?: return
        val last = quranPage.verses.lastOrNull() ?: return
        viewModelScope.launch {
            // Any page of the visit belongs to the one open session, so activity on a page other
            // than the one it opened on still keeps the clock running (D121).
            if (sessions.activePage == null) return@launch
            sessions.progress(first.toRef(quranPage.page), last.toRef(quranPage.page))
        }
    }

    /**
     * The app went to the background: stop billing reading time, but keep the audio.
     *
     * Locking the screen sends `ON_STOP` to the Activity; pausing here is exactly why an auto
     * preset died in the reader's pocket (plan 22). Reading time and recitation are two different
     * clocks — the foreground service owns the second one now.
     */
    fun onReaderStopped() {
        viewModelScope.launch { sessions.finish(completed = false) }
    }

    /**
     * The reader left composition without the app stopping — navigating to Settings, say.
     * The session ends because the page is no longer on screen, but playback keeps
     * running: the settings screen exists to change the recitation, and silencing it the
     * moment you open it would make the speed and reciter controls useless.
     */
    fun onScreenLeft() {
        viewModelScope.launch { sessions.finish(completed = false) }
    }

    // ---- recitation -------------------------------------------------------------

    /**
     * Play/pause. With a verse focused (the reader tapped a pane) playback starts there;
     * otherwise from the top of the page at the top of the screen.
     *
     * While a preset is running this drives the preset instead of the plain queue, so the dock
     * button, the sheet and the action box all keep working without knowing which mode is on.
     */
    fun onPlayPause(focused: Pair<Int, Int>?, visiblePage: Int) {
        if (activePreset != null) {
            val wasPlaying = presetPlayer.state.value.isPlaying
            if (!wasPlaying && runSittingId == null && runResumesNeedNewSitting) {
                // The pause closed the previous segment. A new one opens here, but `play()` —
                // not `load()` — resumes the ayah where it stopped, so the voice is not restarted.
                val cue = presetPlayer.state.value.cue
                viewModelScope.launch {
                    reopenRunSitting()
                    transport.start()
                    presetPlayer.play()
                    recordPresetEvent(PresetEventKind.PLAY, cue)
                }
                return
            }
            presetPlayer.toggle()
            if (!wasPlaying) transport.start()
            recordPresetEvent(
                if (wasPlaying) PresetEventKind.PAUSE else PresetEventKind.PLAY,
                presetPlayer.state.value.cue,
            )
            return
        }
        if (armingPending || speakArmPending) {
            armToken++
            speakToken++
            armJob?.cancel()
            speakArmJob?.cancel()
            armingPending = false
            speakArmPending = false
            speakArmTts = false
            withdrawLoading()
            return
        }
        val playback = engine.state.value
        if (playback.isPlaying) {
            engine.pause()
            return
        }
        // Play follows the arranged page (plan 03 D41): with a layout preset active, tapping a
        // verse and pressing play runs *that layout's recipe* from the tapped verse — repeats,
        // per-step voices and verse-sized pauses included. The plain queue is only the fallback
        // for a reader who has not arranged anything.
        _state.value.layoutPresetId?.let { layoutId ->
            if (focused != null) {
                onPlayPreset(layoutId, focused)
                return
            }
        }
        // The surah the play belongs to: a focused verse names it; the dock starts from the page
        // on screen. A queue of the same surah is *resumed* rather than rebuilt, so a pause keeps
        // the reader's place to the verse (D31). A paused exact (seal) queue is resumed as that
        // one-verse listen — only a fresh verse tap replaces it.
        val visibleFirst = (pageByNumber[visiblePage] ?: _state.value.pages.firstOrNull { it.page == visiblePage })
            ?.verses?.firstOrNull()
            ?: _state.value.pages.firstOrNull()?.verses?.firstOrNull()
        val targetSurah = focused?.first ?: visibleFirst?.surah
        // The plain queue only resumes when the engine is actually holding it: after a preset
        // run the engine's last cue is still armed, and treating it as the plain queue made the
        // play button replay a preset cue instead of starting the reader's own recitation.
        val plainQueueLive = queue.isNotEmpty() && playback.queueSize == queue.size
        if (plainQueueLive && (
                (!queueIsExact && queueSurah == targetSurah) ||
                    (queueIsExact && focused == null)
                )
        ) {
            transport.start()
            engine.play()
            viewModelScope.launch { markListening() }
            return
        }
        val start = focused ?: visibleFirst?.let { it.surah to it.ayah } ?: return
        transport.start()
        startSurahQueue(start.first, start.second, play = true)
        viewModelScope.launch { markListening() }
    }

    fun onNextAyah() {
        if (activePreset != null) {
            presetPlayer.next()
            recordPresetEvent(PresetEventKind.SEEK, presetPlayer.state.value.cue)
            return
        }
        val playback = engine.state.value
        // Moving between verses keeps the transport state: next/previous while paused must not
        // start the sound, and while playing must not stop it.
        RecitationQueue.next(queue, playback.index)?.let {
            engine.seekToIndex(it, play = playback.sounding)
        }
    }

    fun onPreviousAyah() {
        if (activePreset != null) {
            presetPlayer.previous()
            recordPresetEvent(PresetEventKind.SEEK, presetPlayer.state.value.cue)
            return
        }
        val playback = engine.state.value
        RecitationQueue.previous(queue, playback.index)?.let {
            engine.seekToIndex(it, play = playback.sounding)
        }
    }

    /** One tap cycles the presets; the choice is remembered for the next session. */
    fun onCycleSpeed() {
        // Read the standing speed from the UI state, not the engine: during a preset run the
        // engine carries the cue's own speed, so cycling from it jumped between recipe speeds
        // and the chip never reflected the reader's choice.
        val next = _state.value.recitation.speed.next()
        engine.setSpeed(next)
        presetPlayer.updateSpeed(next)
        _state.update { it.copy(recitation = it.recitation.copy(speed = next)) }
        viewModelScope.launch { settingsRepository.setPlaybackSpeed(next) }
    }

    fun onToggleRepeat() {
        val repeat = !_state.value.recitation.repeatAyah
        engine.setRepeatAyah(repeat)
        _state.update { it.copy(recitation = it.recitation.copy(repeatAyah = repeat)) }
        viewModelScope.launch { settingsRepository.setRepeatAyah(repeat) }
    }

    // ---- full-screen player ------------------------------------------------------

    /** Opens the player and tells the shell to hide the dock so it covers the screen. */
    fun openPlayer() {
        _playerOpen.value = true
        nowPlaying.setExpanded(true)
    }

    fun closePlayer() {
        _playerOpen.value = false
        nowPlaying.setExpanded(false)
    }

    /**
     * The mini-player's close button: stop the sound and dismiss the player.
     *
     * Distinct from [closePlayer], which only collapses the full-screen sheet and keeps playing.
     * A preset run is ended through its own path so the sitting is closed and the reader's speed is
     * restored; a plain run clears the queue. Either way the store publishes nothing, which hides
     * the mini-player.
     */
    fun stopPlayback() {
        // A run that is still fetching its first verse must not arm the engine after the reader
        // stopped: that would be a stop button that starts the audio a second later.
        armToken++
        speakToken++
        armJob?.cancel()
        speakArmJob?.cancel()
        armingPending = false
        speakArmPending = false
        speakArmTts = false
        prefetchJob?.cancel()
        lastPrefetchedIndex = -1
        lastEnsuredMediaToken = null
        if (activePreset != null) {
            presetPlayer.stop()
            val wasAdHoc = adHocRun
            activePreset = null
            activeSequence = null
            adHocRun = false
            queue = emptyList()
            queueSurah = null
            queueIsExact = false
            _state.update {
                it.copy(
                    recitation = it.recitation.copy(
                        activePresetName = null,
                        activeStep = null,
                        playingElement = null,
                        playingVerse = null,
                        playingJuz = null,
                        isPlaying = false,
                        buffering = false,
                        failed = false,
                        hasQueue = false,
                        stopScope = null,
                        activeTextKey = null,
                        missingTextKeys = emptySet(),
                        reciterNameFa = reciter?.nameFa.orEmpty(),
                        reciterNameEn = reciter?.nameEn.orEmpty(),
                    ),
                )
            }
            if (!wasAdHoc) {
                // Name the row: a stop is decided now and runs later, and by then the reader may
                // have opened another pattern. See D122. A completed cycle makes it history.
                val teardown = takeRunTeardown()
                if (teardown != null) {
                    viewModelScope.launch {
                        presetSittings.finish(completed = teardown.second, clientId = teardown.first)
                    }
                }
            }
        } else {
            engine.clear()
            queue = emptyList()
            queueSurah = null
            queueIsExact = false
            _state.update { it.copy(recitation = it.recitation.copy(stopScope = null)) }
        }
        // The bed is its own track, so only an actual stop ends it. A pause, a verse
        // change or a TTS step clears the engine without reaching this call.
        effectsController.stopAmbient()
        transport.stop()
        nowPlaying.publish(null)
        closePlayer()
        viewModelScope.launch { sessions.finish(completed = false) }
    }

    /**
     * Stops the current run at the end of the chosen division (page/surah/rub'/hizb/juz).
     *
     * A plain queue is trimmed to the boundary verse and keeps its place, so the sounding verse is
     * not restarted. A preset interleaves cues and has no single queue, so the boundary is handed to
     * [PresetPlayer], which ends the run before the first later-verse cue. A boundary in a later
     * surah than the plain run cannot be honoured by this app's surah-scoped queue (D31); the run
     * already stops at the surah end, so there is nothing to trim.
     */
    fun playUntil(scope: PlayUntilScope) {
        val current = if (activePreset != null) {
            presetPlayer.state.value.currentAyah
        } else {
            queue.getOrNull(engine.state.value.index)?.let { it.surah to it.ayah }
        } ?: return
        viewModelScope.launch {
            val boundary = mushafIndex.index()
                .playUntilBoundary(scope, current.first, current.second)
                ?: return@launch
            if (activePreset != null) {
                presetPlayer.setStopAt(boundary.global)
                _state.update { it.copy(recitation = it.recitation.copy(stopScope = scope)) }
                return@launch
            }
            val boundaryIndex = queue.indexOfFirst {
                it.surah == boundary.surah && it.ayah == boundary.ayah
            }
            val playback = engine.state.value
            if (boundaryIndex < 0 || boundaryIndex < playback.index) return@launch
            val trimmed = queue.subList(0, boundaryIndex + 1).toList()
            _state.update { it.copy(recitation = it.recitation.copy(stopScope = scope)) }
            // The queue already ends on the boundary verse: the stop is set, nothing to re-arm.
            if (trimmed.size == queue.size) return@launch
            val position = engine.currentPositionMs()
            val playing = playback.sounding
            queue = trimmed
            queueSurah = current.first
            queueIsExact = false
            engine.setQueue(
                tracks = trimmed,
                startIndex = playback.index.coerceIn(0, trimmed.lastIndex),
                playWhenReady = playing,
            )
            if (position > 0) engine.seekToPosition(position)
            // The stop point moved but the run did not: keep filling the verses it will reach.
            prefetchAhead(playback.index.coerceIn(0, trimmed.lastIndex))
        }
    }

    /** Position/duration for the player's progress bar, read straight from the engine. */
    fun currentPositionMs(): Long = engine.currentPositionMs()

    fun currentDurationMs(): Long = engine.currentDurationMs()

    /**
     * The sounding element's position as 0…1, or **-1** when the source has no duration (TTS).
     *
     * The page's wave border reads this while it plays; -1 means "sweep, do not claim a fraction".
     */
    fun progressFraction(): Float {
        // While a newly tapped verse or spoken cue is being armed, the engine still holds the
        // previous item's position/duration; return a clean reset (0f for disk-backed local audio,
        // -1f sweep for network loading or TTS).
        if (armingPending || speakArmPending) {
            return if (speakArmTts || _state.value.recitation.buffering) -1f else 0f
        }
        if (activePreset != null) {
            val preset = presetPlayer.state.value
            if (preset.waiting || preset.speakingTts) return -1f
            if (!preset.audioPrepared) {
                return if (preset.buffering || _state.value.recitation.buffering) -1f else 0f
            }
            val duration = currentDurationMs()
            if (duration <= 0L) {
                return if (preset.buffering || _state.value.recitation.buffering) -1f else 0f
            }
            return (currentPositionMs().toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        }
        val duration = currentDurationMs()
        if (duration <= 0L) {
            // A local file opens in a couple frames without showing a loading sweep; only network
            // buffering returns -1f so the loading animation only runs when genuinely waiting.
            return if (_state.value.recitation.buffering) -1f else 0f
        }
        return (currentPositionMs().toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Seeks within the sounding track. A preset run interleaves recitation with spoken cues, so a
     * raw millisecond seek has no single meaning there; it is ignored until plain recitation is
     * back in charge. The sheet's scrubber reads the same position source either way.
     */
    fun seekTo(positionMs: Long) {
        if (activePreset != null) {
            // A preset interleaves recitation, speech and gaps, so the scrubber belongs to the
            // sounding audio cue only: seek inside it while it is the thing playing, and leave a
            // spoken cue or a gap alone rather than pretending to move it.
            val preset = presetPlayer.state.value
            if (preset.audioPrepared && !preset.speakingTts && !preset.waiting) {
                engine.seekToPosition(positionMs)
            }
            return
        }
        engine.seekToPosition(positionMs)
    }

    /**
     * A preset step's pinned reciter (plan 03 D37), resolved against the loaded catalogue.
     * Only per-ayah voices qualify — a whole-juz file cannot answer a per-verse step, so the
     * step falls back to the run's default voice rather than sounding the wrong thing (D22).
     */
    private suspend fun resolvePinnedVoice(reciterKey: String?): Reciter? {
        if (reciterKey.isNullOrBlank()) return null
        return catalog?.reciter(reciterKey)?.takeIf { it.servesPerAyahPlayback }
    }

    /** Switches the standing reciter; the settings collector rebuilds the queue on the new voice. */
    fun selectReciter(key: String) {
        viewModelScope.launch { settingsRepository.setReciter(key) }
    }

    /**
     * Downloads the page currently on screen for the current reciter — the explicit half of
     * "download easily from any page". It reuses the same scope logic the silent auto-cache fires
     * on, so the two can never disagree about what "this page" means for this voice.
     */
    fun downloadCurrentPage() {
        // The player's "download this page" means the page of the verse it is showing — the
        // playing verse when there is one — not whichever page the reader last scrolled to.
        val playingPage = _state.value.recitation.playingVerse
            ?.let { (surah, ayah) -> verseItemFor(surah, ayah)?.page }
        val target = playingPage ?: lastVisiblePage.takeIf { it > 0 }
        val page = target?.let { pageByNumber[it] ?: _state.value.pages.firstOrNull { p -> p.page == it } }
            ?: _state.value.pages.firstOrNull { it.page == lastVisiblePage }
            ?: _state.value.pages.firstOrNull()
            ?: return
        lastCachedPage = null // an explicit request must not be swallowed by the once-per-page rule
        cachePage(page.page)
    }

    /**
     * Starts the plain run: [ayah] through the **end of its surah** (D31), across pages.
     *
     * The scope is the bundled text's end, which today is the end of the mushaf pages that ship;
     * when the full text lands the same code runs to the real surah end with no change.
     */
    private fun startSurahQueue(surah: Int, ayah: Int, play: Boolean) {
        val current = reciter ?: return
        suppressMini = false
        startRun(current, surahVerseItems(surah), startAyah = surah to ayah, surah = surah, play = play)
    }

    /**
     * Plays exactly [verses] and stops (round 8: a verse seal's one-verse listen).
     *
     * The same path rebuilds a running one-verse queue when the voice changes. A juz voice cannot
     * honour a single verse faithfully — its unit is the whole juz — so it gets the juz containing
     * it, which is the most honest narrowing available.
     */
    private fun startExactQueue(verses: List<Pair<Int, Int>>, play: Boolean) {
        // No voice, nothing to arm. The tap has already claimed the seal (that is what makes it
        // answer on the frame), so the claim has to be taken back here or the reader is left
        // watching a spinner for a run that was never going to start.
        val current = reciter
        if (current == null) {
            withdrawLoading()
            return
        }
        val items = verses.mapNotNull(::verseItemFor)
        startRun(
            current,
            items,
            startAyah = items.firstOrNull()?.verse?.let { it.surah to it.ayah },
            surah = null,
            play = play,
        )
    }

    /**
     * The one way a run reaches the engine: **fetch what it starts on, then arm it.**
     *
     * This is the promise the reader was given, and it is why arming is asynchronous. Checking the
     * disk and, when the verse is not there, downloading it (our own mirror first, then the
     * archives) *before* the queue is handed over is what turns "every play is a stream" into
     * "every play is a file".
     *
     * The wait for that file is **bounded by [VerseAudioProvisioner.DEFAULT_BUDGET_MS]**, and that
     * bound is the whole difference between "download then play" and "nothing happens". A verse on
     * disk answers in the same frame; a verse that is not there gets a second and a half to arrive
     * and is streamed if it does not — while the download keeps running behind the queue, so the
     * next listen of it is local. Waiting longer than that does not make the first listen a file,
     * it only makes it silence.
     *
     * Everything after the starting verse is not waited for at all: the rest of the run is prefetched
     * in the background ([prefetchAhead]) and the engine re-checks the disk as it reaches each item,
     * so the run settles onto local files without a single stall.
     */
    private fun startRun(
        current: Reciter,
        items: List<VerseItem>,
        startAyah: Pair<Int, Int>?,
        surah: Int?,
        play: Boolean,
    ) {
        if (items.isEmpty()) {
            // The gesture already claimed the seal; an empty run has to give it back.
            armToken++
            armingPending = false
            withdrawLoading()
            return
        }
        // **The first thing a play gesture does, before any check.** Stop the previous verse
        // synchronously (D75), publish the claim with disk-aware buffering (D76), and guard the UI
        // until the new queue lands in the engine.
        if (play) {
            transport.start()
            speakToken++
            speakArmJob?.cancel()
            speakArmPending = false
            speakArmTts = false
            armingPending = true
            if (engine.state.value.sounding) engine.pause()
            showLoading(startAyah?.first, startAyah?.second)
        }
        val token = ++armToken
        // A second press of play while the first is still fetching must replace it, not race it.
        armJob?.cancel()
        armJob = viewModelScope.launch {
            try {
                if (startAyah != null) {
                    provisioner.provision(
                        reciterKey = current.key,
                        style = current.style,
                        surah = startAyah.first,
                        ayah = startAyah.second,
                        budgetMs = VerseAudioProvisioner.DEFAULT_BUDGET_MS,
                    )
                }
                val tracks = if (items.size <= INLINE_TRACK_LIMIT) {
                    buildTracks(current, items)
                } else {
                    withContext(Dispatchers.Default) { buildTracks(current, items) }
                }
                if (armToken != token) return@launch
                if (tracks.isEmpty()) {
                    // Nothing to play: withdraw the claim `showLoading` made, or the dock would sit on a
                    // verse that will never sound.
                    armingPending = false
                    withdrawLoading()
                    return@launch
                }
                val start = RecitationQueue.startIndex(tracks, startAyah)
                queue = tracks
                queueSurah = surah
                queueIsExact = surah == null
                // Claim the index before arming: the engine's state emission for this very queue would
                // otherwise start the same prefetch a second time, one manifest call per verse.
                lastPrefetchedIndex = start
                AudioTrace.event(
                    "run ${current.key} ${startAyah?.let { "${it.first}:${it.second}" } ?: "first"} " +
                        "queue=${tracks.size} start=$start local=${tracks.count { it.url.startsWith("file://") }}",
                )
                armingPending = false
                _state.update { it.copy(recitation = it.recitation.copy(stopScope = null)) }
                engine.setQueue(tracks, start, play)
                prefetchAhead(start)
            } finally {
                if (armToken == token) armingPending = false
            }
        }
    }

    private fun isVerseOnDisk(current: Reciter?, surah: Int, ayah: Int): Boolean {
        if (current == null) return false
        val index = audio.current()
        return if (current.servesPerAyahPlayback) {
            index.find(current.key, current.style, surah, ayah) != null
        } else {
            val juz = AyahNumbering.juzOf(surah, ayah) ?: return false
            index.findJuz(current.key, current.style, juz) != null
        }
    }

    private fun showLoading(surah: Int? = null, ayah: Int? = null) {
        val verse = surah?.let { s -> ayah?.let { a -> s to a } }
        // Audio already coming out of the speaker keeps the floor when the gesture names **no**
        // verse (a voice change, a page run): a spinner dropped over a sounding verse would hide
        // it. Naming a verse is a new request, and a new request has to answer on its own frame
        // even mid-recitation — otherwise the reader taps a second verse into what looks like a
        // dead seal and waits for the queue to arm before anything moves.
        if (verse == null && engine.state.value.sounding) return
        // A juz voice has no verse position: claim the juz, or the dock would name a verse the
        // file cannot start at and then switch to «جزء» when the queue arms.
        val juz = verse
            ?.takeIf { reciter?.servesPerAyahPlayback == false }
            ?.let { AyahNumbering.juzOf(it.first, it.second) }
        val claimed = verse?.takeIf { juz == null }
        // D76: a verse/juz already on disk is never claimed with `buffering = true`.
        val onDisk = verse != null && isVerseOnDisk(reciter, verse.first, verse.second)
        _state.update { state ->
            state.copy(
                recitation = state.recitation.copy(
                    buffering = !onDisk,
                    failed = false,
                    hasQueue = claimed != null || state.recitation.hasQueue,
                    isPlaying = claimed != null || state.recitation.isPlaying,
                    playingVerse = claimed ?: state.recitation.playingVerse,
                    playingElement = claimed?.let { VerseElement.verse(it.first, it.second) }
                        ?: state.recitation.playingElement,
                    playingJuz = juz ?: state.recitation.playingJuz,
                    stopScope = if (claimed != null) null else state.recitation.stopScope,
                ),
            )
        }
    }

    /**
     * Takes back a claim [showLoading] made, when the run turns out to have nothing to play.
     *
     * The claim exists so the tap answers on its own frame; that makes it the *caller's* job to
     * cancel it whenever the run is abandoned. Without this, a verse with no voice or no queue
     * would leave the seal spinning forever over audio that is never coming.
     */
    private fun withdrawLoading() {
        _state.update { state ->
            state.copy(
                recitation = state.recitation.copy(
                    buffering = false,
                    isPlaying = false,
                    hasQueue = false,
                    playingVerse = null,
                    playingElement = null,
                    playingJuz = null,
                ),
            )
        }
    }

    /**
     * Fetches the verses the run is about to reach, so the next cue is already on disk.
     *
     * The engine re-checks the disk for the items ahead of the one sounding
     * (`Media3RecitationEngine.adoptLocalFiles`), which is only worth anything if something is
     * filling that gap. This is the something: [PREFETCH_AHEAD] verses, one at a time, cancelling
     * the previous batch as playback moves. A verse is ~200 KB, so this stays well inside the
     * time one verse takes to sound — and it is what makes a run gapless after the first ayah
     * instead of one fresh stream per verse.
     *
     * Deliberately *not* a whole-surah download: "keep what you play" must not quietly turn one
     * press of play into 286 files on a phone with 2 GB free.
     *
     * **No budget at all** — `budgetMs = 0` writes the request and returns. Nobody is listening to
     * these verses yet, so waiting for them would only delay the one that *is* sounding; the worker
     * fetches them while it plays, and the engine adopts each file as it lands.
     */
    private fun prefetchAhead(from: Int) {
        val current = reciter ?: return
        val tracks = queue
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            for (offset in 0..PREFETCH_AHEAD) {
                val track = tracks.getOrNull(from + offset) ?: break
                // A whole-juz file has no verse to provision — its own scope is the juz, and the
                // provisioner refuses it by design (it cannot start at verse N). Queue it directly,
                // or a juz voice would never keep what it plays.
                val juz = track.juz
                if (juz != null) {
                    autoCache.ensure(current.key, current.style, DownloadScope.Juz(juz))
                    continue
                }
                provisioner.provision(
                    reciterKey = current.key,
                    style = current.style,
                    surah = track.surah,
                    ayah = track.ayah,
                    budgetMs = 0L,
                )
            }
        }
    }

    /**
     * A play seal asked to hear **exactly that element** and nothing else (round 8, D68).
     *
     * A verse seal recites that one ayah (a one-verse queue, not the surah). A translation or
     * tafsir seal speaks that one layer through the preset player, because that is the machinery
     * that already interleaves recitation with spoken text. The run is deliberately *not* a saved
     * preset: nothing is persisted, no sitting is opened and no coverage is billed — it is a
     * one-shot listening.
     *
     * The floating selection box does **not** route through here: selecting a verse and choosing
     * a preset calls [onPlayPreset] with that verse as the start (round 8 follow-up).
     */
    fun onPlayElement(element: VerseElement) {
        // A seal tap leaves a running preset: the reader asked for something else. The preset
        // must not keep the engine, or the one-shot's state would never be mirrored.
        //
        // **Teardown first, claim second** — and both are synchronous, so the seal still answers on
        // the tap's own frame. The other order looks right and is a trap: `onExitPreset` clears
        // `playingElement`, so a claim made before it is erased by it in the same frame, and the
        // reader gets exactly the dead-button pause the claim exists to prevent.
        if (activePreset != null) onExitPreset()
        // The tap's first visible effect, before the queue is built or the player is opened.
        if (element.layer == VerseLayer.VERSE) showLoading(element.surah, element.ayah)
        // A seal tap is a one-shot listen, not a preset: keep the dock's mini-player out of it
        // (D71-rev).
        suppressMini = true
        val verse = element.surah to element.ayah
        if (element.layer == VerseLayer.VERSE) {
            startExactQueue(listOf(verse), play = true)
            viewModelScope.launch { markListening() }
            return
        }
        // A layer with no key has nothing to speak; a dead seal is better than the wrong audio.
        if (element.key.isBlank()) return
        armToken++
        armJob?.cancel()
        armingPending = false
        if (engine.state.value.sounding) engine.pause()
        val contentType = if (element.layer == VerseLayer.COMMENTARY) {
            MediaContentType.TAFSIR
        } else {
            MediaContentType.TRANSLATION
        }
        val edition = mediaCatalogue.cachedEditionFor(contentType, element.key)
        val onDisk = edition != null &&
            edition.granularity == EditionGranularity.AYAH &&
            audio.current().find(edition.key, "", verse.first, verse.second) != null
        val willUseTts = element.key !in guyaAudioKeys
        val token = ++speakToken
        speakArmPending = true
        speakArmTts = willUseTts
        _state.update { state ->
            state.copy(
                recitation = state.recitation.copy(
                    buffering = !onDisk && !willUseTts,
                    failed = false,
                    hasQueue = true,
                    isPlaying = true,
                    playingVerse = verse,
                    playingElement = element,
                    playingJuz = null,
                ),
            )
        }
        speakArmJob?.cancel()
        speakArmJob = viewModelScope.launch {
            try {
                val item = verseItemFor(element.surah, element.ayah)
                if (item == null) {
                    if (speakToken == token) {
                        speakArmPending = false
                        speakArmTts = false
                        withdrawLoading()
                    }
                    return@launch
                }
                val step = when (element.layer) {
                    VerseLayer.TRANSLATION -> PresetStep.translation(element.key)
                    VerseLayer.COMMENTARY -> PresetStep.tafsir(element.key)
                    VerseLayer.VERSE -> return@launch
                }
                val recipe = Preset(clientId = AD_HOC_CLIENT_ID, name = "", steps = listOf(step))
                val speed = engine.state.value.speed
                val sequence = PresetSequenceBuilder.build(recipe, listOf(item), speed.value)
                if (sequence.isEmpty) {
                    if (speakToken == token) {
                        speakArmPending = false
                        speakArmTts = false
                        withdrawLoading()
                    }
                    return@launch
                }

                // The voice: the reader's current one if it can recite verse-by-verse, else the
                // catalogue's per-ayah default — the same rule `presetVoice` applies to saved
                // recipes, because a whole-juz file cannot be a per-verse step.
                val voice = reciter?.takeIf { it.servesPerAyahPlayback }
                    ?: catalog?.reciters?.firstOrNull { it.servesPerAyahPlayback }
                if (speakToken != token) return@launch
                activePreset = recipe
                activeSequence = sequence
                adHocRun = true
                presetPlayer.load(
                    sequence = sequence,
                    presetName = recipe.name,
                    reciter = voice,
                    speed = speed,
                    startIndex = 0,
                    listener = presetListener,
                    voiceResolver = ::resolvePinnedVoice,
                )
                transport.start()
                presetPlayer.play()
                speakArmPending = false
                speakArmTts = false
                markListening()
            } finally {
                if (speakToken == token) {
                    speakArmPending = false
                    speakArmTts = false
                }
            }
        }
    }

    /** Tracks for [items] in the current voice, resolving downloaded files first. */
    private fun buildTracks(current: Reciter, items: List<VerseItem>): List<RecitationTrack> {
        val index = audio.current()
        return if (current.servesPerAyahPlayback) {
            RecitationQueue.build(items, current) { surah, ayah, remote ->
                // Prefer a downloaded file: the reader chose to keep this reciter offline, and
                // streaming the same verse again would spend data they already paid for.
                index.urlFor(current.key, current.style, surah, ayah, remote)
            }
        } else {
            RecitationQueue.buildJuz(items, current) { juz, remote ->
                index.urlForJuz(current.key, current.style, juz, remote)
            }
        }
    }

    /** Every bundled verse of [surah], in mushaf order, with the page each one sits on. */
    private fun surahVerseItems(surah: Int): List<VerseItem> =
        versesBySurah[surah]
            ?: _state.value.pages.sortedBy { it.page }.flatMap { page ->
                page.verses.filter { it.surah == surah }.map { VerseItem(page.page, it) }
            }

    private fun verseItemFor(surah: Int, ayah: Int): VerseItem? {
        verseByKey[verseKey(surah, ayah)]?.let { return it }
        for (page in _state.value.pages) {
            val verse = page.verses.firstOrNull { it.surah == surah && it.ayah == ayah }
            if (verse != null) return VerseItem(page.page, verse)
        }
        return null
    }

    /**
     * The verse immediately before [surah]:[ayah] in mushaf order, or null at the very start.
     *
     * The manual bar's rule is a *boundary*: it sits on the next verse, so the previous one is the
     * last verse read (D121). Indexing the flat list is what makes the answer cross surah and page
     * boundaries correctly — a `ayah - 1` would be wrong at 1:7, 2:1 and every page edge.
     */
    private fun previousVerseItem(surah: Int, ayah: Int): VerseItem? {
        val list = allVerseItems
        if (list.isEmpty()) return null
        val index = list.indexOfFirst { it.verse.surah == surah && it.verse.ayah == ayah }
        return if (index > 0) list[index - 1] else null
    }

    private fun verseItemFor(surahAyah: Pair<Int, Int>): VerseItem? =
        verseItemFor(surahAyah.first, surahAyah.second)

    /**
     * Queues one whole page for the current reciter — the explicit "download this page" action.
     *
     * Playback keeps the verse it reaches ([prefetchAhead]); this wider scope is for the deliberate
     * gesture, where "the page I am reading" is the unit the reader meant.
     * Fire-and-forget: the outcome never changes what is heard, because the queue streams too. A
     * juz-granular reciter's scope is the whole juz — one large file, the only thing such a source
     * publishes — so the page's juz is the smallest thing worth fetching.
     */
    private fun cachePage(page: Int?) {
        val current = reciter ?: return
        if (page == null || page == lastCachedPage) return
        lastCachedPage = page
        val quranPage = pageByNumber[page] ?: _state.value.pages.firstOrNull { it.page == page } ?: return
        val first = quranPage.verses.firstOrNull() ?: return
        val last = quranPage.verses.lastOrNull() ?: return
        val scopes = if (current.servesPerAyahPlayback) {
            listOf(DownloadScope.Range(first.surah, first.ayah, last.surah, last.ayah))
        } else {
            quranPage.verses
                .mapNotNull { AyahNumbering.juzOf(it.surah, it.ayah) }
                .distinct()
                .map { DownloadScope.Juz(it) }
        }
        if (scopes.isEmpty()) return
        viewModelScope.launch {
            scopes.forEach { scope -> autoCache.ensure(current.key, current.style, scope) }
        }
    }

    // ---- presets -----------------------------------------------------------------

    /**
     * Starts a preset run from [from] (a `surah to ayah` pair), or from the page on screen.
     *
     * The preset is read from the repository rather than from the UI's list: the list is a
     * projection, and a resume that arrives with a route argument must work even before the list
     * has been collected.
     */
    fun onPlayPreset(clientId: String, from: Pair<Int, Int>? = null) {
        suppressMini = false
        viewModelScope.launch { resumePattern(clientId, from) }
    }

    /**
     * Starts [clientId] at [from] — the one path shared by the selection box, the dock and a
     * history resume (D121).
     *
     * A manual pattern is a session, not a run: it opens paused and offers the bar. An automatic
     * one starts playing, which is what "continue from here" means for it.
     */
    private suspend fun resumePattern(clientId: String, from: Pair<Int, Int>?) {
        val full = presetRepository.preset(clientId) ?: return
        if (full.mode.isManual) openManualPreset(full, from) else startAutomaticPreset(full, from)
    }

    private suspend fun startAutomaticPreset(full: Preset, from: Pair<Int, Int>?) {
        // A plain run or seal tap still arming would otherwise hand its queue to the engine after
        // the preset took it — two owners of one player, and the loser is whatever the reader asked for last.
        armToken++
        speakToken++
        armJob?.cancel()
        speakArmJob?.cancel()
        armingPending = false
        speakArmPending = false
        speakArmTts = false

        val pages = _state.value.pages
        if (pages.isEmpty()) return

        val verses = allVerseItems.ifEmpty {
            pages.flatMap { page -> page.verses.map { VerseItem(page.page, it) } }
        }
        val start = from ?: verses.firstOrNull()?.let { it.verse.surah to it.verse.ayah } ?: return
        val speed = engine.state.value.speed

        val sequence = PresetSequenceBuilder.build(full, verses, speed.value)
        if (sequence.isEmpty) return

        // The voice is the preset's, not the reader's current selection: "which reciter's
        // version is to be played" must be explicit, and a verse-by-verse preset can only be
        // driven by a per-ayah edition.
        val voice = presetVoice(full.reciterKey, catalog, reciter)

        // Plain recitation and a preset run must not both hold the engine.
        engine.pause()
        // A manual session is replaced by the run the reader just chose: its sitting closes
        // before the new one opens, so one recitation never straddles two rows (D120). The session
        // is forgotten *without* closing the sitting here — the single `finish` below does it, and a
        // launched second one could outlive the `start` and delete the row it just opened.
        if (manualPreset != null) forgetManualSession()
        // The previous pattern's row is closed before a new one opens, so no sitting is left
        // open behind a run the reader has already replaced. Both are closed **by name** (D122):
        // an unnamed close here would be the one call that could delete the row the `start`
        // below is about to open, if another teardown ran in between.
        closeOpenSittings()
        automaticCycleDone = false
        runResumesNeedNewSitting = false
        activePreset = full
        activeSequence = sequence
        adHocRun = false

        val startIndex = sequence.indexOfAyah(start.first, start.second) ?: 0
        val page = verseItemFor(start.first, start.second)?.page

        presetSittings.start(
            preset = full,
            surah = start.first,
            ayah = start.second,
            page = page,
            reciterKey = voice?.key,
            speed = speed.value,
            reciterName = voice?.nameFa,
            conditions = PlaybackConditions.capture(audioEffects.state.value),
        ).let { runSittingId = it.clientId }
        presetPlayer.load(
            sequence = sequence,
            presetName = full.name,
            reciter = voice,
            speed = speed,
            startIndex = startIndex,
            listener = presetListener,
            voiceResolver = ::resolvePinnedVoice,
        )
        // `load()` cleared the engine, so the plain queue that was in it is gone: forgetting it
        // here keeps a later play tap from believing that queue is still live.
        queue = emptyList()
        queueSurah = null
        queueIsExact = false
        transport.start()
        presetPlayer.play()
        recordPresetEvent(PresetEventKind.PLAY, sequence.cueAt(startIndex))
        markListening()
        _state.update {
            it.copy(
                recitation = it.recitation.copy(
                    missingTextKeys = sequence.missingTextKeys,
                    activePresetName = full.name,
                    manualPresetActive = false,
                    // A preset's cues are verses; a juz claimed by an earlier plain run must not
                    // keep publishing "juz N" over the preset's verse.
                    playingJuz = null,
                    stopScope = null,
                    // The dock and sheet name the voice that is actually sounding, which is
                    // the preset's, not necessarily the reader's standing selection.
                    reciterNameFa = voice?.nameFa.orEmpty(),
                    reciterNameEn = voice?.nameEn.orEmpty(),
                ),
            )
        }
    }

    /**
     * Opens a fresh sitting for the segment after a pause (D136).
     *
     * The run itself is still loaded and positioned mid-ayah, so this opens only the row; calling
     * `load()` here would tear the run down and restart the verse the reader was hearing.
     */
    private suspend fun reopenRunSitting() {
        val preset = activePreset ?: return
        val cue = presetPlayer.state.value.cue
        val start = cue?.let { it.surah to it.ayah }
            ?: allVerseItems.firstOrNull()?.let { it.verse.surah to it.verse.ayah }
            ?: return
        val voice = presetVoice(preset.reciterKey, catalog, reciter)
        runResumesNeedNewSitting = false
        automaticCycleDone = false
        presetSittings.start(
            preset = preset,
            surah = start.first,
            ayah = start.second,
            page = cue?.page ?: verseItemFor(start.first, start.second)?.page,
            reciterKey = voice?.key,
            speed = engine.state.value.speed.value,
            reciterName = voice?.nameFa,
            conditions = PlaybackConditions.capture(audioEffects.state.value),
        ).let { runSittingId = it.clientId }
    }

    /**
     * Opens a **manual** pattern at [from] (D112).
     *
     * Nothing is loaded and nothing is played: a manual pattern is a *sitting* plus a place on the
     * page, not a run. The reader may then play a verse, a translation, or nothing at all, and the
     * bar stays where it is. The sitting opens immediately — selecting the pattern is the
     * deliberate act, unlike an automatic run where pressing play is.
     */
    fun onStartManualPreset(clientId: String, from: Pair<Int, Int>? = null) {
        viewModelScope.launch {
            val preset = presetRepository.preset(clientId) ?: return@launch
            if (!preset.mode.isManual) return@launch
            openManualPreset(preset, from)
        }
    }

    /**
     * "I recited up to here" (D113/D120, tightened by D121).
     *
     * [surah]:[ayah] is the verse **the rule is crossing**, which the screen computes from the
     * scroll position — not the sounding verse. The rule marks a *boundary*, so the verse that was
     * actually read is the one **before** it: the reader moves the line onto the next verse and the
     * one above it is what they finished. That is also the "at least one full verse" gate — with
     * the line still on the verse the session opened at, there is nothing behind it, the mark is
     * refused and the bar stays.
     *
     * A successful mark **ends the session**. The bar lingers just long enough for its stamp to be
     * read, then leaves: a declared end is a conclusion, not a checkpoint, and a control that stays
     * after the recitation is over invites a second, meaningless mark.
     */
    fun onMarkReadUpTo(surah: Int, ayah: Int) {
        val preset = manualPreset ?: return
        val lastRead = previousVerseItem(surah, ayah) ?: return
        val token = manualToken
        viewModelScope.launch {
            presetSittings.markReadUpTo(
                surah = lastRead.verse.surah,
                ayah = lastRead.verse.ayah,
                page = lastRead.page,
            ) ?: return@launch
            // The repository closed the row at the marked verse; this screen no longer owns it.
            manualSittingId = null
            _state.update {
                it.copy(recitation = it.recitation.copy(markCount = it.recitation.markCount + 1))
            }
            markListening()
            delay(MARK_HOLD_MS)
            // Only if this is still the session that was marked: the reader may have closed it or
            // chosen another pattern while the stamp was on screen.
            if (manualToken == token && manualPreset === preset) {
                manualPreset = null
                manualToken++
                _state.update {
                    it.copy(recitation = it.recitation.copy(manualPresetActive = false))
                }
            }
        }
    }

    /**
     * Ends the manual session — the bar's close button, and the dock's "plain" chip.
     *
     * This is the *only* way a manual session ends early: play, pause, stop, a verse tap and the
     * end of a run all leave it alone (D120). The sitting closes uncompleted, and the repository
     * deletes it rather than archiving a row for a recitation that never finished (D121).
     */
    fun onCloseManualPreset() {
        if (manualPreset == null) return
        manualPreset = null
        manualToken++
        _state.update {
            it.copy(recitation = it.recitation.copy(manualPresetActive = false))
        }
        // Named, so a close decided here can never reach a row the reader opened in between.
        val id = manualSittingId
        manualSittingId = null
        if (id != null) viewModelScope.launch { presetSittings.finish(completed = false, clientId = id) }
    }

    /**
     * Clears the manual session **without** touching the sitting.
     *
     * The caller is about to close that sitting itself, in the same suspend sequence as the `start`
     * that replaces it, and it does so **by name** — which is why the name is left in
     * [manualSittingId] here: [closeOpenSittings] reads it. Clearing it first would leave the row
     * unnamed, and an unnamed close is exactly what could delete the row the new `start` opens.
     */
    private fun forgetManualSession() {
        manualPreset = null
        manualToken++
        _state.update {
            it.copy(recitation = it.recitation.copy(manualPresetActive = false))
        }
    }

    /**
     * Closes the rows this screen opened, **by name**, before a new pattern opens its own (D122).
     *
     * Called only inside the suspend sequence that is about to `start` a new sitting, so "the row
     * this screen owns" is precisely the row to replace. Both names are cleared: whatever `start`
     * opens next is a different row, and a later teardown must not name a dead one.
     */
    private suspend fun closeOpenSittings() {
        val manual = manualSittingId
        manualSittingId = null
        val run = takeRunTeardown()
        if (manual != null) presetSittings.finish(completed = false, clientId = manual)
        // A replaced pattern is a teardown too: if its recipe already played through one verse,
        // that is a recitation the reader actually heard (D135).
        if (run != null) presetSittings.finish(completed = run.second, clientId = run.first)
    }

    private suspend fun openManualPreset(preset: Preset, from: Pair<Int, Int>?) {
        suppressMini = false
        // A plain run or seal tap still arming would otherwise hand its queue to the engine after
        // this pattern took it — two owners of one player, and the loser is what the reader chose.
        armToken++
        speakToken++
        armJob?.cancel()
        speakArmJob?.cancel()
        armingPending = false
        speakArmPending = false
        speakArmTts = false

        val pages = _state.value.pages
        val verses = allVerseItems.ifEmpty {
            pages.flatMap { page -> page.verses.map { VerseItem(page.page, it) } }
        }
        val start = from
            // A manual pattern can also be picked from the dock, which names no verse. The page
            // on screen is where the reader is, so that is where the session opens — not 1:1.
            ?: pageByNumber[lastVisiblePage]?.verses?.firstOrNull()?.let { it.surah to it.ayah }
            ?: verses.firstOrNull()?.let { it.verse.surah to it.verse.ayah }
            ?: return
        val speed = engine.state.value.speed

        // An automatic run and a manual session cannot both be open: the reader has just chosen a
        // different pattern, and two open sittings would split one recitation across two rows. The
        // run is torn down **without** closing its sitting here — the single `finish` below does
        // that, so no second coroutine can delete the sitting this method is about to open.
        if (activePreset != null) onExitPreset(closeSitting = false)
        if (manualPreset != null) forgetManualSession()
        closeOpenSittings()

        // Note what is *not* done here: the plain engine is not paused. A manual pattern owns no
        // audio, so opening one must not silence a verse the reader is already listening to — that
        // was only necessary when the pattern had a run of its own (D120).
        manualPreset = preset
        manualToken++
        val page = verseItemFor(start.first, start.second)?.page

        // A manual pattern controls two things beyond its name (round 15, D124), and neither can
        // be handed to a player, because this mode plays nothing of its own:
        //
        //  - the **voice** becomes the reader's standing one. The reader's next play tap is what
        //    sounds in this session, so the pattern's voice has to *be* the selected voice — which
        //    also means the dock says whose voice it is. `presetVoice` is the same rule an
        //    automatic run uses (a juz-only voice cannot start at an arbitrary verse, so it is
        //    never pinned here).
        //  - the **arrangement** becomes the page layout, the same way an automatic pattern's is
        //    applied. A pattern that arranges nothing is skipped: setting it would blank the page.
        val voice = presetVoice(preset.reciterKey, catalog, reciter)
        if (preset.reciterKey != null && voice != null) settingsRepository.setReciter(voice.key)
        if (preset.hasArrangement) settingsRepository.setLayoutPreset(preset.clientId)

        presetSittings.start(
            preset = preset,
            surah = start.first,
            ayah = start.second,
            page = page,
            // The voice is claimed now: the row must say which voice this recitation was heard
            // in, because that is what "continue from here" will restore (D115).
            reciterKey = voice?.key,
            reciterName = voice?.nameFa,
            speed = speed.value,
            conditions = PlaybackConditions.capture(audioEffects.state.value),
        ).let { manualSittingId = it.clientId }
        _state.update {
            it.copy(
                recitation = it.recitation.copy(
                    // The dock stays about audio: a manual session has no run of its own, so it
                    // names no preset there. The bar is its chrome.
                    manualPresetActive = true,
                ),
            )
        }
        markListening()
    }

    /**
     * Leaves **pattern playback** — an automatic run or an ad-hoc one-shot — and closes its sitting.
     * Plain recitation resumes on the next play.
     *
     * **A manual session is not touched** (D122). It owns no run and no audio, so leaving a run
     * says nothing about it: the reader may have been listening to a translation while reciting by
     * hand, and that must not end the session they are marking. Only the bar's close button, a
     * mark, or choosing another pattern ends it.
     *
     * [closeSitting] is false when the caller is about to close the sitting itself as part of a
     * single suspend sequence (see [forgetManualSession]): a launched `finish` there could outlive
     * the `start` that follows it and delete the new row.
     */
    fun onExitPreset(closeSitting: Boolean = true) {
        speakToken++
        speakArmJob?.cancel()
        speakArmPending = false
        speakArmTts = false
        if (activePreset == null) return
        // Keep the verse that was sounding so the player stays on it, paused and in plain mode,
        // instead of vanishing or keeping the preset's "playing" state after its audio is gone.
        val lastCue = presetPlayer.state.value.currentAyah
        presetPlayer.stop()
        activePreset = null
        activeSequence = null
        lastEnsuredMediaToken = null
        queue = emptyList()
        queueSurah = null
        queueIsExact = false
        val wasAdHocRun = adHocRun
        adHocRun = false
        // A close deferred to the caller keeps its name: the caller is about to replace this row
        // in one suspend sequence and needs to be able to say *which* row it is closing (D122).
        val teardown = if (closeSitting) takeRunTeardown() else null
        _state.update {
            it.copy(
                recitation = it.recitation.copy(
                    activePresetName = null,
                    activeStep = null,
                    playingElement = null,
                    playingVerse = lastCue ?: it.recitation.playingVerse,
                    playingJuz = null,
                    isPlaying = false,
                    buffering = false,
                    failed = false,
                    hasQueue = false,
                    stopScope = null,
                    activeTextKey = null,
                    missingTextKeys = emptySet(),
                    // Back to the reader's standing voice now that the preset's is no longer sounding.
                    reciterNameFa = reciter?.nameFa.orEmpty(),
                    reciterNameEn = reciter?.nameEn.orEmpty(),
                ),
            )
        }
        // An ad-hoc seal run never opened a sitting, so there is nothing to close. Leaving a pattern
        // after a completed cycle is a teardown that files history (D135).
        if (!wasAdHocRun && teardown != null) {
            viewModelScope.launch {
                presetSittings.finish(completed = teardown.second, clientId = teardown.first)
            }
        }
    }

    /**
     * Bills each finished cue: a counter event for the sitting, and coverage for a completed
     * recitation. Coverage is only recorded for the ayah itself, never for a translation —
     * "I have heard this ayah with this preset" is the question the ledger answers.
     */
    private val presetListener = object : PresetPlaybackListener {
        override fun onCueFinished(cue: PresetCue, elapsedMs: Long) {
            // An ad-hoc seal run is a one-shot listening: no sitting events, no coverage — the
            // ledger answers "how much of this *preset* have I covered", and a sealed element is
            // not a preset.
            if (adHocRun) return
            val sequence = activeSequence ?: return
            val index = sequence.cues.indexOf(cue)
            val next = sequence.cues.getOrNull(index + 1)
            // "Last cue of this ayah" is the only honest definition of a completed ayah: the
            // recipe may end on a translation, not on a recitation.
            val isLastOfAyah = next == null || next.surah != cue.surah || next.ayah != cue.ayah
            val kind = if (isLastOfAyah) PresetEventKind.AYAH else PresetEventKind.STEP
            // The "one full cycle" verdict is set here, synchronously with the cue that completes
            // it, so a pause in the next frame already knows this sitting is history (D134).
            if (isLastOfAyah) automaticCycleDone = true
            recordPresetEvent(kind, cue)

            if (cue is PresetCue.Recite) {
                val preset = activePreset ?: return
                viewModelScope.launch {
                    presetProgress.recordPlaythrough(
                        presetClientId = preset.clientId,
                        surah = cue.surah,
                        ayah = cue.ayah,
                        globalAyah = cue.globalAyah,
                        page = cue.page,
                        listenedSec = (elapsedMs / 1000L).toInt(),
                    )
                }
            }
        }

        override fun onPaused() {
            // Manual pause, headset unplug, a permanent focus loss or a lock-screen media button:
            // all of them end this segment. A brief focus duck never reaches here (D136).
            if (adHocRun) return
            val teardown = takeRunTeardown() ?: return
            appScope.launch {
                presetSittings.finish(completed = teardown.second, clientId = teardown.first)
            }
        }

        override fun onFinished() {
            // Only an automatic run reaches here (a manual pattern owns no run), and an automatic
            // run that plays to its last cue *is* a completed recitation — the row closes completed,
            // which is the "a full cycle was completed" rule the automatic mode was built on. The id
            // is named so a late callback cannot close a row that replaced this run (D122).
            transport.stop()
            if (!adHocRun) {
                val teardown = takeRunTeardown()
                viewModelScope.launch {
                    if (teardown != null) {
                        presetSittings.finish(completed = true, clientId = teardown.first)
                    }
                }
            }
            // The engine still holds the last cue (it just reached its end). The plain queue is
            // not what is armed there, so drop it; a later play starts a fresh plain run.
            queue = emptyList()
            queueSurah = null
            queueIsExact = false
            _state.update {
                it.copy(
                    recitation = it.recitation.copy(
                        activePresetName = null,
                        activeStep = null,
                        playingElement = null,
                        playingJuz = null,
                        isPlaying = false,
                        buffering = false,
                        failed = false,
                        hasQueue = false,
                        stopScope = null,
                        activeTextKey = null,
                        missingTextKeys = emptySet(),
                        reciterNameFa = reciter?.nameFa.orEmpty(),
                        reciterNameEn = reciter?.nameEn.orEmpty(),
                    ),
                )
            }
            activePreset = null
            activeSequence = null
            adHocRun = false
        }
    }

    /** Records one event on the open sitting. Never opens a row — that is `start`'s job. */
    private fun recordPresetEvent(kind: PresetEventKind, cue: PresetCue?) {
        if (activePreset == null) return
        val surah = cue?.surah ?: return
        val ayah = cue.ayah
        val stepIndex = cue.stepIndex
        val page = cue.page
        viewModelScope.launch {
            presetSittings.record(kind, surah, ayah, stepIndex, page)
        }
    }

    /** Mirrors the preset player into the UI, which is what the highlight and dock read. */
    private fun onPresetPlaybackChanged(playback: PresetPlaybackState) {
        if (activePreset == null) return
        val element = playback.cue?.let { cue ->
            when (cue) {
                is PresetCue.Recite -> VerseElement.verse(cue.surah, cue.ayah)
                is PresetCue.Speak -> VerseElement(
                    surah = cue.surah,
                    ayah = cue.ayah,
                    layer = if (cue.tafsir) VerseLayer.COMMENTARY else VerseLayer.TRANSLATION,
                    key = cue.textKey,
                )
            }
        }
        _state.update {
            it.copy(
                recitation = it.recitation.copy(
                    isPlaying = playback.isPlaying,
                    failed = playback.failed,
                    buffering = playback.waiting || playback.buffering,
                    // A loaded-but-not-started run (a manual pattern waiting for the reader) has a
                    // cue but nothing sounding; claiming it would put a pause seal on a silent verse.
                    playingVerse = if (playback.isPlaying || playback.audioPrepared) playback.currentAyah else null,
                    playingElement = if (playback.isPlaying || playback.audioPrepared) element else null,
                    playingJuz = null,
                    hasQueue = playback.size > 0,
                    activeStep = playback.cue?.kind,
                    activeTextKey = (playback.cue as? PresetCue.Speak)?.textKey,
                ),
            )
        }
        // A spoken cue is a guya verse: queue its narration so the next listen plays from disk
        // (plan 10 MD7). Fire-and-forget and deduped per cue so buffering/playing ticks don't re-ask.
        val cue = playback.cue
        if (playback.isPlaying && cue is PresetCue.Speak) {
            val contentType = if (cue.tafsir) MediaContentType.TAFSIR else MediaContentType.TRANSLATION
            val mediaToken = "$contentType|${cue.textKey}|${cue.audioEditionKey}|${cue.surah}:${cue.ayah}"
            if (mediaToken != lastEnsuredMediaToken) {
                lastEnsuredMediaToken = mediaToken
                viewModelScope.launch {
                    mediaAutoCache.ensure(
                        contentType,
                        cue.textKey,
                        cue.audioEditionKey,
                        DownloadScope.Ayah(cue.surah, cue.ayah),
                    )
                }
            }
        }
        // Listening is activity: each ayah the preset reaches feeds the open reading session
        // exactly as a plain recitation does, so both modes bill time the same way.
        val verse = playback.currentAyah ?: return
        val page = playback.cue?.page ?: return
        if (!playback.isPlaying) return
        viewModelScope.launch {
            // The visit's session covers every page it touches, so the preset's own ayah only has
            // to find an open session — not one that opened on this very page (D121).
            if (sessions.activePage == null) return@launch
            val ref = VerseRef(verse.first, verse.second, page)
            sessions.progress(ref, ref)
        }
    }

    /** Mirrors engine state into the UI and bills listening time to the open session. */
    private fun onPlaybackChanged(playback: PlaybackState) {
        // While a preset is running, or while a new verse/spoken tap is provisioning/arming, the
        // tap claim owns the UI. Mirroring the paused previous verse's engine emissions during that
        // window would clobber the claim and re-expose the old verse's progress/element (D75).
        if (activePreset != null || armingPending || speakArmPending) return
        val verse = queue.getOrNull(playback.index)
        // Every verse the run reaches is kept, and the ones just behind it are kept too, so the next
        // cue is already a file. Guarded by the index so a buffering/playing flicker does not restart
        // the prefetch of a verse that is already being fetched.
        if (playback.index >= 0 && playback.index != lastPrefetchedIndex) {
            lastPrefetchedIndex = playback.index
            prefetchAhead(playback.index)
        }
        _state.update {
            it.copy(
                recitation = it.recitation.copy(
                    isPlaying = playback.isPlaying,
                    buffering = playback.buffering,
                    failed = playback.failed,
                    speed = playback.speed,
                    repeatAyah = playback.repeatAyah,
                    hasQueue = playback.hasQueue,
                    // A finished run is no longer "playing until" anything.
                    stopScope = if (playback.ended) null else it.recitation.stopScope,
                    // A juz track has no verse position, so it publishes the juz and leaves the
                    // verse empty rather than pointing the highlight at the juz's first ayah.
                    playingVerse = verse?.takeIf { track -> track.servesOneVerse }
                        ?.let { track -> track.surah to track.ayah },
                    // A finished run is not a pause: release the seal so its next tap starts a
                    // fresh queue instead of asking the ended player to resume (D86).
                    playingElement = verse?.takeIf { track -> track.servesOneVerse }
                        ?.let { VerseElement.verse(it.surah, it.ayah) }
                        .orNullWhenEnded(playback.ended),
                    playingJuz = verse?.juz,
                    origin = playback.origin,
                    activeTextKey = null,
                ),
            )
        }
        if (playback.ended) transport.stop()
        // Listening is activity: each ayah the audio moves to is a real event, so the
        // session's clock advances without any polling (same rule as page scrolls).
        // Skipped for a juz track: recording "progress at 1:1" while a whole juz plays would
        // rewind the session to a verse the reader is not on.
        if (verse != null && verse.servesOneVerse && playback.isPlaying) {
            viewModelScope.launch {
                if (sessions.activePage != verse.page) return@launch
                val ref = VerseRef(verse.surah, verse.ayah, verse.page)
                sessions.progress(ref, ref)
            }
        }
    }

    private suspend fun markListening() {
        sessions.markListening(
            speed = engine.state.value.speed.value,
            reciterKey = reciter?.key,
        )
    }

    private fun applyReciter(next: Reciter?) {
        reciter = next
        _state.update {
            it.copy(
                recitation = it.recitation.copy(
                    available = next != null,
                    reciterNameFa = next?.nameFa.orEmpty(),
                    reciterNameEn = next?.nameEn.orEmpty(),
                ),
            )
        }
    }

    /**
     * Mirrors the reader's playback state into the app-wide store the dock and the full-screen
     * player read.
     *
     * One snapshot, not one model per consumer: the dock takes its [PlayerUi.mini] fraction and the
     * sheet takes the rest, so the two can never disagree about what is sounding. Raw data is
     * carried (script pairs, numbers, the verse) and the view chooses a language.
     */
    private fun publishNowPlaying(state: ReaderUiState) {
        // Ad-hoc single-element playback keeps the dock quiet (see [suppressMini]).
        if (suppressMini) {
            nowPlaying.publish(null)
            return
        }
        val recitation = state.recitation
        val juz = recitation.playingJuz
        val verse = recitation.playingVerse

        // A juz-granularity reciter has no verse to show, but it does have something playing:
        // the dock shows the juz instead of hiding the player entirely.
        val surahNumber = if (juz != null) {
            AyahNumbering.juzStart(juz)?.first
        } else {
            verse?.first
        }
        val surah = surahNumber?.let { state.surahs[it] }
        if (surah == null) {
            nowPlaying.publish(null)
            return
        }

        val featured = verse?.let { verseItemFor(it.first, it.second) } ?: state.currentVerse()
        val ayah = if (juz != null) {
            AyahNumbering.juzStart(juz)?.second ?: 0
        } else {
            verse?.second ?: 0
        }

        nowPlaying.publish(
            PlayerUi(
                surahNumber = surah.number,
                surahNameFa = surah.nameFa,
                surahNameEn = surah.nameEn,
                ayah = ayah,
                juzNumber = juz,
                reciterNameFa = recitation.reciterNameFa,
                reciterNameEn = recitation.reciterNameEn,
                presetNameFa = recitation.activePresetName,
                activePresetId = activePreset?.clientId,
                stepKind = recitation.activeStep,
                isPlaying = recitation.isPlaying,
                busy = recitation.buffering,
                failed = recitation.failed,
                speed = recitation.speed,
                repeatAyah = recitation.repeatAyah,
                reciters = state.reciters.map {
                    PlayerReciter(
                        key = it.key,
                        nameFa = it.nameFa,
                        nameEn = it.nameEn,
                        perAyah = it.perAyah,
                    )
                },
                selectedReciterKey = state.selectedReciterKey,
                presets = recitation.presets.map {
                    PlayerPreset(
                        clientId = it.clientId,
                        nameFa = it.nameFa,
                        isDefault = it.isDefault,
                        stepCount = it.stepCount,
                    )
                },
                featuredVerse = featured?.let { item ->
                    // Show the translation the reader is *hearing*: a spoken preset names its text
                    // key; plain recitation (and a recitation cue) falls back to Ansarian, then to
                    // whatever the bundle actually carries.
                    val translationKey = recitation.activeTextKey ?: TranslationKeys.ANSARIAN
                    val layer = contentLayers.firstOrNull { it.key == translationKey }
                    PlayerVerse(
                        surah = item.verse.surah,
                        ayah = item.verse.ayah,
                        page = item.page,
                        arabic = item.verse.textUthmani,
                        translationNameFa = layer?.shortName(true),
                        translationNameEn = layer?.shortName(false),
                        translation = item.verse.layerText(translationKey)
                            ?: item.verse.layerText(TranslationKeys.ANSARIAN)
                            ?: item.verse.translations.firstOrNull()?.text,
                        // The page the reader is looking at answers this, not a second partition
                        // (plan 18 D96; `MushafIndexTest` pins the two against each other).
                        pageEnd = pageByNumber[item.page]?.verses?.lastOrNull()
                            ?.let { it.surah == item.verse.surah && it.ayah == item.verse.ayah }
                            ?: false,
                    )
                },
                // The page the player's download chip offers: the page of the verse it is showing,
                // falling back to the reader's page when the sounding track has no verse (a juz).
                downloadablePage = verse?.let { verseItemFor(it.first, it.second)?.page }
                    ?: lastVisiblePage.takeIf { it > 0 }
                    ?: featured?.page,
                fontSizeSp = state.settings.fontSizeSp,
                origin = recitation.origin,
                volume = state.audio.volume,
                ambientToneId = state.audio.toneId,
                ambientLevel = state.audio.toneLevel,
                enhancer = state.audio.enhancer,
                enhancerAvailable = state.enhancerAvailable,
                enhancerReason = state.enhancerReason,
                playUntilScope = recitation.stopScope,
            ),
        )
    }

    /**
     * The reader screen is being popped. The ViewModel scope is already cancelled here, so
     * finalization runs on the application scope — otherwise the session would stay open
     * and be attributed to the next reading burst.
     */
    override fun onCleared() {
        super.onCleared()
        // The player half of the dock belongs to this screen's playback; leaving must clear it.
        nowPlaying.unbind()
        nowPlaying.publish(null)
        // The player is this screen's overlay; if it was open, the shell must get its dock back.
        nowPlaying.setExpanded(false)
        // A preset run outlives the ViewModel scope, so it is stopped here explicitly and its
        // sitting closed on the application scope — the same treatment a reading session gets,
        // for the same reason: a popped screen must not leave an open row behind.
        presetPlayer.stop()
        // The foreground service owns the player's lifetime now; popping the screen must not
        // release a player a service might still be using (plan 22, D131).
        transport.stop()
        // Named teardowns, captured here because the fields are gone once the scope is cancelled
        // and a *new* reader screen may already be opening its own row (D122).
        val run = takeRunTeardown()
        val manual = manualSittingId
        manualSittingId = null
        appScope.launch {
            sessions.finish(completed = false)
            if (manual != null) presetSittings.finish(completed = false, clientId = manual)
            if (run != null) presetSittings.finish(completed = run.second, clientId = run.first)
        }
    }

    /** The language the UI is actually showing, for the session's settings snapshot. */
    private fun languageCode(): String {
        val tag = context.resources.configuration.locales[0]?.language
        return tag?.takeIf { it.isNotBlank() } ?: Locale.getDefault().language
    }

    private companion object {
        /** Identity for a seal's ad-hoc recipe (round 8). It is never persisted. */
        const val AD_HOC_CLIENT_ID = "seal"

        /** Small runs (1–4 verses) build tracks inline to skip thread-hop latency on tap. */
        const val INLINE_TRACK_LIMIT = 4

        /**
         * How many verses past the one sounding are fetched ahead.
         *
         * Three is a page's worth of slack: one verse takes longer to recite than a ~200 KB file
         * takes to fetch, so the queue ahead is almost always already local by the time the engine
         * reaches it. Larger would start downloading a surah the reader may abandon.
         */
        const val PREFETCH_AHEAD = 3
    }
}

private class ReaderContentIndex(
    val pageByNumber: Map<Int, QuranPage>,
    val verseByKey: Map<Int, VerseItem>,
    val versesBySurah: Map<Int, List<VerseItem>>,
    val allVerseItems: List<VerseItem>,
)

private fun verseKey(surah: Int, ayah: Int): Int = (surah shl 16) or ayah

/**
 * How long the manual bar stays after a mark, so its "saved" stamp can be read before the session
 * leaves with it (D121). Shorter than the screen's own stamp timer, so the tab is still showing
 * the confirmation as it animates out rather than flipping back to the action label.
 */
private const val MARK_HOLD_MS = 1_600L

private fun indexPages(pages: List<QuranPage>): ReaderContentIndex {
    val sorted = pages.sortedBy { it.page }
    val pageByNumber = HashMap<Int, QuranPage>(sorted.size)
    val verseByKey = HashMap<Int, VerseItem>(6240)
    val versesBySurah = HashMap<Int, MutableList<VerseItem>>(114)
    val allItems = ArrayList<VerseItem>(6240)
    for (page in sorted) {
        pageByNumber[page.page] = page
        for (verse in page.verses) {
            val item = VerseItem(page.page, verse)
            allItems += item
            verseByKey[verseKey(verse.surah, verse.ayah)] = item
            versesBySurah.getOrPut(verse.surah) { mutableListOf() }.add(item)
        }
    }
    return ReaderContentIndex(pageByNumber, verseByKey, versesBySurah, allItems)
}

/**
 * The voice a preset run should recite with.
 *
 * A preset is a **verse-by-verse** recipe, so it can only be driven by a per-ayah edition. The
 * resolution order encodes the owner's rule that "which reciter's version is to be played" is
 * explicit:
 *
 *  1. the reciter the preset **pins** (`reciterKey`), when it has per-ayah audio;
 *  2. else the reader's **current selection**, when that is per-ayah;
 *  3. else the catalogue's **per-ayah default**, else any per-ayah reciter.
 *
 * A pinned **juz-only** voice is deliberately *not* used: a whole-juz MP3 cannot start at verse 17,
 * so handing it to a per-ayah preset would play juz 1 from the top and make the follow-along lie.
 * Degrading to a per-ayah voice is the honest choice; surfacing "this reciter has no
 * verse-by-verse audio" is a later UI nicety, not a reason to play the wrong thing.
 *
 * The app's own default voice is not such a case: Shakernejad is published **verse by verse**, so a
 * preset may pin him and expect him to be honoured.
 */
internal fun presetVoice(
    pinnedKey: String?,
    catalog: RecitationCatalog?,
    selected: Reciter?,
): Reciter? {
    pinnedKey?.let { key ->
        catalog?.reciter(key)?.takeIf { it.servesPerAyahPlayback }?.let { return it }
    }
    selected?.takeIf { it.servesPerAyahPlayback }?.let { return it }
    val perAyah = catalog?.reciters?.filter { it.servesPerAyahPlayback }.orEmpty()
    return perAyah.firstOrNull { it.key == catalog?.defaultReciterKey }
        ?: perAyah.firstOrNull()
        ?: selected
}

/** The store carries positions as `Int`; a track shorter than ~24 days always fits. */
private fun Long.toPositionInt(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
