package ir.hawraa.quran.ui.screens.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.download.DownloadManager
import ir.hawraa.quran.data.download.RecitationCatalogueRepository
import ir.hawraa.quran.data.local.DownloadBatch
import ir.hawraa.quran.data.local.EditionHolding
import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.data.quran.ContentPackRepository
import ir.hawraa.quran.data.quran.MushafIndexRepository
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.download.DoneVerse
import ir.hawraa.quran.domain.download.DownloadSizing
import ir.hawraa.quran.domain.download.DownloadRange
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.EditionInfo
import ir.hawraa.quran.domain.download.PageIndex
import ir.hawraa.quran.domain.download.RangeUnit
import ir.hawraa.quran.domain.download.ReciterInfo
import ir.hawraa.quran.domain.download.ResolvedRange
import ir.hawraa.quran.domain.download.VerseCoverage
import ir.hawraa.quran.domain.download.VerseSpan
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.ContentPackEntry
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.MushafIndex
import ir.hawraa.quran.domain.quran.QuranPage
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the screen is showing: the device's holdings, or the voices that exist to fetch. */
enum class DownloadsTab { LIBRARY, VOICES, MEDIA }

/**
 * One-shot feedback, as data rather than a formatted string: the ViewModel has no business choosing
 * Persian or English, and a message must not be re-shown on recomposition.
 */
sealed interface DownloadNotice {
    data class Queued(val files: Int, val alreadyHave: Int) : DownloadNotice
    data object CatalogueUnavailable : DownloadNotice
    data class Failed(val reason: String?) : DownloadNotice
}

/**
 * Everything on disk for one edition, rolled up from its batches.
 *
 * Batches are the storage unit (one per scope the reader ever asked for), but a list of thirty
 * "page 1 … page 30" rows is not a *picture* of what is downloaded. The screen groups them, so
 * "پرهیزگار · مرتل, 286 of 286 files, 12 MB" is one card and the individual spans are the detail.
 */
data class EditionGroup(
    val editionKey: String,
    val reciterKey: String,
    val batches: List<DownloadBatch>,
) {
    val total: Int get() = batches.sumOf { it.total }
    val done: Int get() = batches.sumOf { it.done }
    val failed: Int get() = batches.sumOf { it.failed }
    val bytes: Long get() = batches.sumOf { it.bytes }
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
    val isComplete: Boolean get() = total > 0 && done == total
}

/** What the MEDIA tab can do with one written pack right now (plan 09 task 5). */
enum class WrittenPackStatus { AVAILABLE, INSTALLING, REMOVING, INSTALLED }

/**
 * Where a **translation's written text** lives on this device (plan 10 MD6). The Downloads MEDIA tab
 * groups text and audio per translation, so a row needs to know whether the text is already in the
 * app, installed as a pack, or still to be fetched.
 */
enum class TranslationTextStatus { BUNDLED, INSTALLED, DOWNLOADABLE, NONE }

/**
 * One translation seen as the reader thinks about it: its **text** and its **audio**, separately
 * (plan 10 MD6). Built by joining the bundled/installed content layers, the downloadable pack
 * catalogue, and the verified spoken editions on the translation key.
 */
data class TranslationAsset(
    val key: String,
    val nameFa: String,
    val nameEn: String,
    val textStatus: TranslationTextStatus,
    /** The pack to install/remove, when the text is a downloadable pack; null when bundled. */
    val pack: ContentPackEntry? = null,
    /** The verified guya edition that narrates this text, when one exists. */
    val audio: MediaEdition? = null,
) {
    fun displayName(persian: Boolean): String =
        if (persian) nameFa.ifBlank { nameEn } else nameEn.ifBlank { nameFa }

    /** Whether the MEDIA row's text action can do anything (a bundled text has no action). */
    val hasTextAction: Boolean get() = textStatus != TranslationTextStatus.BUNDLED && pack != null
}

/** One reciter's row in the browse list, with what this device already holds from it. */
data class VoiceCard(
    val reciter: ReciterInfo,
    val styles: List<String>,
    val heldVerses: Int,
    val heldBytes: Long,
)

/**
 * The screen's state: the catalogue, the span being picked, and what the device holds.
 *
 * [resolved] is stored rather than derived because a page span needs the bundled mushaf table, which
 * lives behind the content repository — the state must not carry 604 pages so a getter can walk them
 * on every recomposition.
 */
data class DownloadsUiState(
    val loading: Boolean = true,
    val catalogueUnavailable: Boolean = false,
    val tab: DownloadsTab = DownloadsTab.VOICES,
    val tabChosen: Boolean = false,
    /** Voice search, held here so collapsing the header field keeps the results. */
    val query: String = "",
    /** A country code narrowing the list, or null for all. */
    val region: String? = null,
    val reciters: List<ReciterInfo> = emptyList(),
    val openReciterKey: String? = null,
    /** Verified spoken translations and tafsirs (plan 08 AD31); empty until loaded. */
    val mediaEditions: List<MediaEdition> = emptyList(),
    /** Written translations/tafsirs the bundled catalogue offers (plan 09 AD40); empty until loaded. */
    val textPacks: List<ContentPackEntry> = emptyList(),
    /** Keys of the written packs installed on this device (plan 09 AD41). */
    val installedPacks: Set<String> = emptySet(),
    /** The content's translation layers (bundled + installed), in registry order (plan 10 MD6). */
    val translationLayers: List<ContentLayer> = emptyList(),
    /** The content's tafsir layers (bundled + installed), in registry order. */
    val tafsirLayers: List<ContentLayer> = emptyList(),
    /** The written pack being installed or removed right now, or null. */
    val busyPack: String? = null,
    /** Whether [busyPack] is being removed rather than installed, so the row can say which. */
    val busyPackRemoving: Boolean = false,
    /** The spoken edition whose sheet is open, or null. Mutually exclusive with [openReciterKey]. */
    val openMediaKey: String? = null,
    val style: String? = null,
    val unit: RangeUnit = RangeUnit.SURAH,
    /** The span in [unit]'s indices, 1-based and inclusive. */
    val range: DownloadRange = DownloadRange(RangeUnit.SURAH),
    /** The first tap of a two-tap span; a second tap closes the range around it. */
    val anchor: Int? = null,
    val resolved: ResolvedRange? = null,
    /** Coverage of the edition the sheet is showing, verse by verse. */
    val coverage: VerseCoverage = VerseCoverage.EMPTY,
    val pageCount: Int = 0,
    /**
     * The verses each bundled page holds, in page order.
     *
     * Carried into the state rather than reached through [PageIndex] because the page grid needs a
     * span per cell on every recomposition, and the content repository is not reachable from a
     * composable. 604 small values, set once when the mushaf loads.
     */
    val pageSpans: List<VerseSpan> = emptyList(),
    val batches: List<DownloadBatch> = emptyList(),
    val holdings: List<EditionHolding> = emptyList(),
    val totalBytes: Long = 0,
    val pendingFiles: Int = 0,
    val freeBytes: Long = 0L,
    val busy: Boolean = false,
    val notice: DownloadNotice? = null,
) {
    val openReciter: ReciterInfo? get() = reciters.firstOrNull { it.key == openReciterKey }

    /** The action a written pack's row should offer; busy wins so a removal reads as in flight. */
    fun packStatus(key: String): WrittenPackStatus = when {
        busyPack == key -> if (busyPackRemoving) WrittenPackStatus.REMOVING else WrittenPackStatus.INSTALLING
        key in installedPacks -> WrittenPackStatus.INSTALLED
        else -> WrittenPackStatus.AVAILABLE
    }

    /**
     * The translations grouped for the MEDIA tab (plan 10 MD6): bundled/installed layers first (in
     * registry order), then the catalogue packs the device has not installed, each carrying its
     * separate **text** status and **audio** edition. A spoken edition whose text is neither bundled
     * nor a pack still gets a row (audio only), so nothing the reader can download disappears.
     */
    fun translationAssets(): List<TranslationAsset> =
        assetsFor(LayerKind.TRANSLATION, MediaContentType.TRANSLATION, translationLayers)

    /** The same grouping for commentaries/tafsirs. */
    fun tafsirAssets(): List<TranslationAsset> =
        assetsFor(LayerKind.TAFSIR, MediaContentType.TAFSIR, tafsirLayers)

    private fun assetsFor(
        kind: LayerKind,
        contentType: MediaContentType,
        layers: List<ContentLayer>,
    ): List<TranslationAsset> {
        val byKey = LinkedHashMap<String, TranslationAsset>()
        for (layer in layers.filter { it.kind == kind }) {
            val status = if (layer.key in installedPacks) {
                TranslationTextStatus.INSTALLED
            } else {
                TranslationTextStatus.BUNDLED
            }
            byKey[layer.key] = TranslationAsset(layer.key, layer.nameFa, layer.nameEn, status)
        }
        for (pack in textPacks.filter { it.kind == kind }) {
            val existing = byKey[pack.key]
            byKey[pack.key] = if (existing != null) {
                existing.copy(textStatus = TranslationTextStatus.INSTALLED, pack = pack)
            } else {
                TranslationAsset(pack.key, pack.nameFa, pack.nameEn, TranslationTextStatus.DOWNLOADABLE, pack = pack)
            }
        }
        for (edition in mediaEditions.filter { it.contentType == contentType }) {
            val key = edition.textKey?.takeIf { it.isNotBlank() } ?: continue
            val existing = byKey[key]
            byKey[key] = (existing ?: TranslationAsset(key, edition.labelFa, edition.labelEn, TranslationTextStatus.NONE))
                .copy(audio = edition)
        }
        return byKey.values.toList()
    }

    /** The spoken edition the sheet is showing, or null. */
    val openMedia: MediaEdition? get() = mediaEditions.firstOrNull { it.key == openMediaKey }

    /** The edition the sheet will actually fetch: the chosen style, best rendition first. */
    val openEdition: EditionInfo? get() = openReciter?.editionForStyle(style.orEmpty())

    /** Country codes present in the catalogue, most voices first. */
    val regions: List<String>
        get() = reciters.mapNotNull { it.countryCode?.takeIf(String::isNotBlank) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }

    /** The browse list, after search and region. */
    fun visibleReciters(): List<VoiceCard> {
        val needle = query.trim()
        return reciters
            .asSequence()
            .filter { region == null || it.countryCode == region }
            .filter {
                needle.isBlank() ||
                    it.nameFa.contains(needle, ignoreCase = true) ||
                    it.nameEn.contains(needle, ignoreCase = true)
            }
            .map { reciter ->
                val held = holdings.filter { it.reciterKey == reciter.key }
                VoiceCard(
                    reciter = reciter,
                    styles = reciter.styles,
                    heldVerses = held.sumOf { it.verses },
                    heldBytes = held.sumOf { it.bytes },
                )
            }
            .toList()
    }

    /** What is on disk, grouped by edition, biggest first. */
    val groups: List<EditionGroup>
        get() = batches
            .groupBy { it.editionKey to it.reciterKey }
            .map { (key, list) -> EditionGroup(key.first, key.second, list) }
            .sortedWith(compareByDescending<EditionGroup> { it.bytes }.thenBy { it.editionKey })

    /** Rough size of the pick, shown before anything is fetched. */
    val estimatedBytes: Long
        get() {
            val ayahs = resolved?.ayahs ?: return 0L
            val bitrate = openMedia?.bitrateKbps ?: openEdition?.bitrateKbps ?: return 0L
            return DownloadSizing.estimateBytes(bitrate, ayahs)
        }

    /** Verses of the pick that are already on the device, so a no-op can be admitted up front. */
    val spanDone: Int get() = resolved?.let { coverage.doneIn(it.span) } ?: 0

    /** The new verses this tap would actually fetch. */
    val spanRemaining: Int get() = ((resolved?.ayahs ?: 0) - spanDone).coerceAtLeast(0)

    val canDownload: Boolean
        get() = (openEdition != null || openMedia != null) && resolved != null && !busy

    /** Editions of this reciter the device holds something from — the sheet's honesty line. */
    fun heldEditions(reciterKey: String): List<EditionHolding> =
        holdings.filter { it.reciterKey == reciterKey }
}

/**
 * The downloads screen's state: the voices, the span being picked, and what is already on disk.
 *
 * Four decisions shape it:
 *
 *  - **Recitation and spoken media are separate offerings.** Reciters come from the recitation
 *    catalogue; verified spoken translations/tafsirs from the media catalogue, on their own tab
 *    (plan 08 AD31). A spoken edition is never mixed into the 31-voice list.
 *  - **A style is chosen, not an edition row.** Three reciters publish the same style from two
 *    archives; the reader cannot arbitrate that and plan 06's fallback chain already does
 *    (AD19). [ReciterInfo.editionForStyle] resolves it.
 *  - **Every download is verse by verse.** The unit is how the span is *described*; the files are
 *    always one per ayah (AD20), so a page range or a juz range resolves to verses and the wire
 *    never learns about pages.
 *  - **Coverage is derived, never stored.** [VerseCoverage] comes from `done` rows, so the chip grid
 *    cannot disagree with the queue (AD23) and the schema stays at v3.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val manager: DownloadManager,
    private val catalogue: RecitationCatalogueRepository,
    private val content: QuranContentRepository,
    private val mushafIndex: MushafIndexRepository,
    private val media: MediaCatalogueRepository,
    private val packs: ContentPackRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(DownloadsUiState())
    val state: StateFlow<DownloadsUiState> = _state.asStateFlow()

    /**
     * The bundled 604-page index when it loaded, else empty. It is the picker's authority on pages;
     * [pages] is only the five-page text bundle, kept as a fallback so an unreadable index does not
     * leave the page unit dead.
     */
    private var index: MushafIndex = MushafIndex.EMPTY

    /** The bundled mushaf text, used only as a page-span fallback. Not part of the UI state. */
    private var pages: List<QuranPage> = emptyList()

    /** Which edition's on-disk verses the sheet is watching; null when no sheet is open. */
    private val coverageEdition = MutableStateFlow<String?>(null)

    private val pageIndex = object : PageIndex {
        override val pageCount: Int get() = if (index.pageCount > 0) index.pageCount else pages.size

        override fun span(page: Int): VerseSpan? {
            index.pageSpan(page)?.let {
                return VerseSpan(it.fromSurah, it.fromAyah, it.toSurah, it.toAyah)
            }
            val verse = pages.firstOrNull { it.page == page }?.verses ?: return null
            val first = verse.firstOrNull() ?: return null
            val last = verse.lastOrNull() ?: return null
            return VerseSpan(first.surah, first.ayah, last.surah, last.ayah)
        }
    }

    init {
        viewModelScope.launch {
            manager.observeBatches().collect { list ->
                _state.update { current ->
                    // An empty library opens on the voices, because that is the only useful thing to
                    // do; a populated one opens on the library, because that is the question the
                    // reader arrived to answer. Only until they pick a tab themselves.
                    val tab = if (current.tabChosen) current.tab else {
                        if (list.isEmpty()) DownloadsTab.VOICES else DownloadsTab.LIBRARY
                    }
                    current.copy(batches = list, tab = tab)
                }
            }
        }
        viewModelScope.launch {
            manager.observeTotalBytes().collect { bytes -> _state.update { it.copy(totalBytes = bytes) } }
        }
        viewModelScope.launch {
            manager.observePending().collect { pending -> _state.update { it.copy(pendingFiles = pending) } }
        }
        viewModelScope.launch {
            manager.observeHoldings().collect { list -> _state.update { it.copy(holdings = list) } }
        }
        viewModelScope.launch {
            coverageEdition
                .flatMapLatest { key ->
                    if (key == null) {
                        flowOf(VerseCoverage.EMPTY)
                    } else {
                        manager.observeDoneVerses(key).map { rows ->
                            VerseCoverage.of(rows.map { DoneVerse(it.surah, it.ayah, it.bytes) })
                        }
                    }
                }
                .collect { coverage -> _state.update { it.copy(coverage = coverage) } }
        }
        _state.update { it.copy(freeBytes = manager.freeBytes()) }
        loadMushaf()
        loadCatalogue()
        loadMedia()
        loadPacks()
        loadLayers()
    }

    /**
     * The content's translation/tafsir layers, for the per-translation grouping (plan 10 MD6).
     * Re-read after an install/remove so a newly installed pack moves from "downloadable" to
     * "installed" and a bundled layer (Ansarian, Maleki) is named from the registry, not the pack.
     */
    private fun loadLayers() {
        viewModelScope.launch {
            val layers = runCatching { content.content().layers }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    translationLayers = layers.filter { l -> l.kind == LayerKind.TRANSLATION },
                    tafsirLayers = layers.filter { l -> l.kind == LayerKind.TAFSIR },
                )
            }
        }
    }

    /** The bundled written-pack catalogue, plus the live set the device has installed. */
    private fun loadPacks() {
        viewModelScope.launch {
            val list = packs.catalogue()
            _state.update { it.copy(textPacks = list) }
            // One-time check on entry: drop a file tampered with/deleted out-of-band and prune a pack
            // the current catalogue no longer offers, so a stale row never says "Installed" forever.
            packs.verifyInstalled(list.mapTo(mutableSetOf()) { it.key })
        }
        viewModelScope.launch {
            packs.installed().collect { installed -> _state.update { it.copy(installedPacks = installed) } }
        }
    }

    /**
     * Loads the mushaf partition the page/hizb units point at.
     *
     * The 604-page index is preferred; the five-page text bundle is only a fallback when the index
     * cannot be read. Failure is not surfaced: without spans the page unit resolves to nothing and
     * the action stays disabled, while surah, juz and hizb keep working. A downloads screen that
     * refused to open because the *reader's* content failed would be a worse trade.
     */
    private fun loadMushaf() {
        viewModelScope.launch {
            val loadedIndex = mushafIndex.index()
            index = loadedIndex
            if (loadedIndex.pageCount > 0) {
                _state.update {
                    it.copy(
                        pageCount = loadedIndex.pageCount,
                        pageSpans = loadedIndex.pages.map { span ->
                            VerseSpan(span.fromSurah, span.fromAyah, span.toSurah, span.toAyah)
                        },
                    )
                }
                recomputeRange()
                return@launch
            }
            runCatching { content.content().pages }.onSuccess { loaded ->
                pages = loaded
                _state.update {
                    it.copy(
                        pageCount = loaded.size,
                        pageSpans = loaded.map { page ->
                            val first = page.verses.firstOrNull()
                            val last = page.verses.lastOrNull()
                            if (first == null || last == null) {
                                null
                            } else {
                                VerseSpan(first.surah, first.ayah, last.surah, last.ayah)
                            }
                        }.filterNotNull(),
                    )
                }
                recomputeRange()
            }
        }
    }

    private fun loadCatalogue() {
        viewModelScope.launch {
            // Show the cached copy first so the screen is usable offline…
            val cached = catalogue.cached()
            if (cached.isNotEmpty()) {
                _state.update { it.withCatalogue(cached, loading = false) }
                recomputeRange()
            }
            // …then refresh, which also repairs a stale cache.
            val refreshed = catalogue.refresh()
            val list = refreshed.getOrNull()
            if (list.isNullOrEmpty()) {
                _state.update {
                    it.copy(loading = false, catalogueUnavailable = it.reciters.isEmpty())
                }
            } else {
                _state.update { it.withCatalogue(list, loading = false) }
                recomputeRange()
            }
        }
    }

    /**
     * Loads the verified spoken catalogue, cache first (plan 08 AD33).
     *
     * The download picker must list what the reader holds in airplane mode, so the persisted copy is
     * shown before the refresh is attempted; a failed refresh simply leaves it in place.
     */
    private fun loadMedia() {
        viewModelScope.launch {
            val cached = media.verifiedMedia()
            if (cached.isNotEmpty()) {
                _state.update { it.copy(mediaEditions = cached) }
            }
            media.refresh()
            val refreshed = media.verifiedMedia()
            if (refreshed.isNotEmpty()) {
                _state.update { current ->
                    current.copy(
                        mediaEditions = refreshed,
                        // Drop a selection the refresh no longer offers.
                        openMediaKey = current.openMediaKey?.takeIf { key -> refreshed.any { it.key == key } },
                    )
                }
            }
        }
    }

    // ---- library / browse ----------------------------------------------------------

    fun onTab(tab: DownloadsTab) {
        _state.update { it.copy(tab = tab, tabChosen = true, notice = null) }
    }

    fun onQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun onRegion(code: String?) {
        _state.update { it.copy(region = if (it.region == code) null else code) }
    }

    // ---- the voice sheet -----------------------------------------------------------

    /** Opens one reciter: its best style, and a span narrowed to what that unit allows. */
    fun openVoice(reciterKey: String) {
        val current = _state.value
        val reciter = current.reciters.firstOrNull { it.key == reciterKey } ?: return
        val style = reciter.styles.firstOrNull()
        val unit = if (current.unit == RangeUnit.PAGE && current.pageCount <= 0) {
            RangeUnit.SURAH
        } else {
            current.unit
        }
        coverageEdition.value = reciter.editionForStyle(style.orEmpty())?.key
        _state.update {
            it.copy(
                openReciterKey = reciterKey,
                openMediaKey = null,
                style = style,
                unit = unit,
                range = DownloadRange(unit),
                anchor = null,
                resolved = null,
                notice = null,
                coverage = VerseCoverage.EMPTY,
            )
        }
        recomputeRange()
    }

    /**
     * Opens a spoken translation/tafsir edition (plan 08 AD31).
     *
     * Mutually exclusive with a reciter sheet, so it clears [DownloadsUiState.openReciterKey]; the
     * span picker is shared, so the reader keeps whatever unit they were using.
     */
    fun openMedia(key: String) {
        val current = _state.value
        val edition = current.mediaEditions.firstOrNull { it.key == key } ?: return
        val unit = if (current.unit == RangeUnit.PAGE && current.pageCount <= 0) {
            RangeUnit.SURAH
        } else {
            current.unit
        }
        coverageEdition.value = edition.key
        _state.update {
            it.copy(
                openReciterKey = null,
                openMediaKey = key,
                unit = unit,
                range = DownloadRange(unit),
                anchor = null,
                resolved = null,
                notice = null,
                coverage = VerseCoverage.EMPTY,
            )
        }
        recomputeRange()
    }

    fun closeVoice() {
        coverageEdition.value = null
        _state.update {
            it.copy(openReciterKey = null, openMediaKey = null, anchor = null, coverage = VerseCoverage.EMPTY)
        }
    }

    /** The spoken edition a library group belongs to, if it is not a recitation. */
    fun mediaEditionFor(editionKey: String): MediaEdition? =
        _state.value.mediaEditions.firstOrNull { it.key == editionKey }

    fun onStyle(style: String) {
        val edition = _state.value.openReciter?.editionForStyle(style)
        coverageEdition.value = edition?.key
        _state.update { it.copy(style = style, coverage = VerseCoverage.EMPTY) }
        recomputeRange()
    }

    fun onUnit(unit: RangeUnit) {
        _state.update { it.copy(unit = unit, range = DownloadRange(unit), anchor = null) }
        recomputeRange()
    }

    /**
     * A tap on the span grid: the first tap sets a one-item span, the second closes a range.
     *
     * Two taps to say "surahs 2 through 5" is what the date-range idiom buys, and it means a single
     * surah needs only one. A tap *before* the anchor flips it rather than inverting the span.
     */
    fun onSpanTap(index: Int) {
        _state.update { current ->
            val anchor = current.anchor
            if (anchor == null) {
                current.copy(range = DownloadRange(current.unit, index, index), anchor = index)
            } else {
                current.copy(
                    range = DownloadRange(current.unit, minOf(anchor, index), maxOf(anchor, index)),
                    anchor = null,
                )
            }
        }
        recomputeRange()
    }

    fun clearSpan() {
        _state.update { it.copy(range = DownloadRange(it.unit), anchor = null) }
        recomputeRange()
    }

    // ---- the queue -----------------------------------------------------------------

    fun download() {
        val current = _state.value
        val scope = current.resolved?.scope ?: return
        if (current.busy) return
        val media = current.openMedia
        val edition = current.openEdition
        if (media == null && edition == null) return
        _state.update { it.copy(busy = true) }

        viewModelScope.launch {
            val result = if (media != null) {
                manager.requestMedia(media, scope)
            } else {
                manager.request(requireNotNull(edition), scope)
            }
            _state.update { it.copy(busy = false, freeBytes = manager.freeBytes()) }
            result.onSuccess { request ->
                _state.update {
                    it.copy(
                        notice = DownloadNotice.Queued(
                            files = request.queued,
                            alreadyHave = request.alreadyDone,
                        ),
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(notice = DownloadNotice.Failed(error.message)) }
            }
        }
    }

    /** Installs one written pack; the installed flow then flips the row to "installed". */
    fun downloadPack(key: String) {
        val entry = _state.value.textPacks.firstOrNull { it.key == key } ?: return
        if (_state.value.busyPack != null) return
        _state.update { it.copy(busyPack = key, busyPackRemoving = false, notice = null) }
        viewModelScope.launch {
            val result = packs.download(entry)
            _state.update { it.copy(busyPack = null, busyPackRemoving = false) }
            result.onSuccess { loadLayers() }.onFailure { error ->
                _state.update { it.copy(notice = DownloadNotice.Failed(error.message)) }
            }
        }
    }

    /** Removes one installed written pack; the reader's pages simply lose that layer again. */
    fun removePack(key: String) {
        if (_state.value.busyPack != null) return
        _state.update { it.copy(busyPack = key, busyPackRemoving = true, notice = null) }
        viewModelScope.launch {
            packs.remove(key)
            _state.update { it.copy(busyPack = null, busyPackRemoving = false) }
            loadLayers()
        }
    }

    fun retry(batch: DownloadBatch) {
        viewModelScope.launch { manager.retry(batch) }
    }

    fun delete(batch: DownloadBatch) {
        viewModelScope.launch {
            manager.delete(batch)
            _state.update { it.copy(freeBytes = manager.freeBytes()) }
            recomputeRange()
        }
    }

    /** Deletes every batch of one edition — the "free this space" gesture on a group card. */
    fun deleteGroup(group: EditionGroup) {
        viewModelScope.launch {
            group.batches.forEach { manager.delete(it) }
            _state.update { it.copy(freeBytes = manager.freeBytes()) }
            recomputeRange()
        }
    }

    // ---- internals -----------------------------------------------------------------

    /** Re-resolves the picked span into a wire scope and an ayah count. */
    private fun recomputeRange() {
        _state.update { current ->
            val range = current.range.copy(unit = current.unit)
            current.copy(range = range, resolved = range.resolve(pageIndex))
        }
    }

    private fun DownloadsUiState.withCatalogue(list: List<ReciterInfo>, loading: Boolean): DownloadsUiState {
        // Verse-by-verse only: an edition that publishes whole juzes cannot answer a per-verse
        // request, so it is not an asset this screen can honestly offer (plan 07 AD20).
        val verseOnly = list.map { reciter ->
            reciter.copy(
                editions = reciter.editions.filter { it.granularity == EditionGranularity.AYAH },
            )
        }.filter { it.editions.any { edition -> edition.isDownloadable } }

        // Keep the reader's choice across a refresh.
        val open = openReciterKey?.let { key -> verseOnly.firstOrNull { it.key == key } }
        val style = open?.styles?.firstOrNull { it == this.style } ?: open?.styles?.firstOrNull()
        return copy(
            loading = loading,
            catalogueUnavailable = false,
            reciters = verseOnly,
            openReciterKey = open?.key,
            style = style,
        )
    }
}
