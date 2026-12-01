package ir.hawraa.quran.ui.screens.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.data.local.DownloadBatch
import ir.hawraa.quran.data.local.EditionHolding
import ir.hawraa.quran.domain.download.DownloadRange
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.DownloadSizing
import ir.hawraa.quran.domain.download.EditionInfo
import ir.hawraa.quran.domain.download.RangeUnit
import ir.hawraa.quran.domain.download.ReciterInfo
import ir.hawraa.quran.domain.download.SizeUnit
import ir.hawraa.quran.domain.download.VerseCoverage
import ir.hawraa.quran.domain.download.VerseSpan
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import ir.hawraa.quran.domain.quran.ContentPackEntry
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.EmptyState
import ir.hawraa.quran.ui.components.GlassChip
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSegments
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.HeaderSearch
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.PaletteTile
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.components.SkeletonRows
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Downloads: the voices that exist, the span of the mushaf the reader wants, and everything already
 * on the device.
 *
 * This is an **asset manager**, not a download form (plan 07). Two tabs split the two jobs the old
 * single scroll mixed together: *کتابخانه* answers "what do I have and what does it cost me",
 * *قاری‌ها* answers "what else is there". A voice opens into a sheet where the reader picks a
 * rendition and a span; the span is expressed in the unit they think in — surahs, juzes, pages — and
 * is always fetched verse by verse, because every verified edition in the catalogue publishes one
 * file per ayah.
 *
 * Three things the screen refuses to do:
 *
 *  - **offer a rendition the reader cannot evaluate.** Three reciters publish the same style from two
 *    archives; the sheet shows *styles* and resolves the archive itself (AD19).
 *  - **pretend translation or commentary is an audio asset.** This is an audio Quran; guya is not a
 *    reciter and is not listed here (AD17).
 *  - **let a big download be a surprise.** The estimate is on the button, the already-held verse
 *    count is above it, and free space is on the storage card.
 */
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DownloadsContent(
        state = state,
        onBack = onBack,
        onTab = viewModel::onTab,
        onQuery = viewModel::onQuery,
        onRegion = viewModel::onRegion,
        onOpenVoice = viewModel::openVoice,
        onCloseVoice = viewModel::closeVoice,
        onOpenMedia = viewModel::openMedia,
        onStyle = viewModel::onStyle,
        onUnit = viewModel::onUnit,
        onSpanTap = viewModel::onSpanTap,
        onClearSpan = viewModel::clearSpan,
        onDownload = viewModel::download,
        onRetry = viewModel::retry,
        onDelete = viewModel::delete,
        onDeleteGroup = viewModel::deleteGroup,
        onInstallPack = viewModel::downloadPack,
        onRemovePack = viewModel::removePack,
    )
}

/** Stateless body, so a screenshot test can render it without Hilt or a database. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DownloadsContent(
    state: DownloadsUiState,
    onBack: () -> Unit,
    onTab: (DownloadsTab) -> Unit = {},
    onQuery: (String) -> Unit = {},
    onRegion: (String?) -> Unit = {},
    onOpenVoice: (String) -> Unit = {},
    onCloseVoice: () -> Unit = {},
    onOpenMedia: (String) -> Unit = {},
    onStyle: (String) -> Unit = {},
    onUnit: (RangeUnit) -> Unit = {},
    onSpanTap: (Int) -> Unit = {},
    onClearSpan: () -> Unit = {},
    onDownload: () -> Unit = {},
    onRetry: (DownloadBatch) -> Unit = {},
    onDelete: (DownloadBatch) -> Unit = {},
    onDeleteGroup: (EditionGroup) -> Unit = {},
    onInstallPack: (String) -> Unit = {},
    onRemovePack: (String) -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val shellInsets = LocalShellInsets.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    val voices = state.visibleReciters()

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.downloads_title),
                overline = stringResource(R.string.downloads_overline),
                userTitle = true,
                leading = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("back"),
                        contentDescription = stringResource(R.string.back),
                        onClick = onBack,
                        size = geometry.controls.md,
                    )
                },
                search = if (state.tab == DownloadsTab.VOICES) {
                    HeaderSearch(
                        value = state.query,
                        onValueChange = onQuery,
                        placeholder = stringResource(R.string.downloads_search_hint),
                    )
                } else {
                    null
                },
            )
        },
    ) { topInset ->
        OceanCascade {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = geometry.screenPadding,
                        end = geometry.screenPadding,
                        top = topInset,
                        bottom = shellInsets.bottom,
                    ),
            ) {
                GlassSegments(
                    options = DownloadsTab.entries,
                    selected = state.tab,
                    onSelect = onTab,
                    label = { tab ->
                        stringResource(
                            when (tab) {
                                DownloadsTab.LIBRARY -> R.string.downloads_tab_library
                                DownloadsTab.VOICES -> R.string.downloads_tab_voices
                                DownloadsTab.MEDIA -> R.string.downloads_tab_media
                            },
                        )
                    },
                    testTagOf = { tab -> "download_tab_${tab.name.lowercase()}" },
                )

                when (state.tab) {
                    DownloadsTab.LIBRARY -> LibraryTab(
                        state = state,
                        persian = persian,
                        onRetry = onRetry,
                        onDelete = onDelete,
                        onDeleteGroup = onDeleteGroup,
                        onBrowseVoices = { onTab(DownloadsTab.VOICES) },
                    )

                    DownloadsTab.VOICES -> VoicesTab(
                        state = state,
                        voices = voices,
                        persian = persian,
                        onRegion = onRegion,
                        onOpenVoice = onOpenVoice,
                    )

                    DownloadsTab.MEDIA -> MediaTab(
                        state = state,
                        persian = persian,
                        onOpenMedia = onOpenMedia,
                        onInstallPack = onInstallPack,
                        onRemovePack = onRemovePack,
                    )
                }
            }
        }
    }

    val open = state.openReciter
    if (open != null) {
        GlassSheet(
            onDismiss = onCloseVoice,
            title = open.displayName(persian),
            subtitle = pluralStringResource(
                R.plurals.downloads_sheet_subtitle,
                open.styles.size,
                digits(open.styles.size, persian),
            ),
            icon = "person",
        ) {
            VoiceSheetContent(
                state = state,
                reciter = open,
                persian = persian,
                onStyle = onStyle,
                onUnit = onUnit,
                onSpanTap = onSpanTap,
                onClearSpan = onClearSpan,
                onDownload = onDownload,
            )
        }
    }

    val openMedia = state.openMedia
    if (openMedia != null) {
        GlassSheet(
            onDismiss = onCloseVoice,
            title = openMedia.displayLabel(persian),
            subtitle = stringResource(R.string.downloads_verse_by_verse),
            icon = if (openMedia.contentType == MediaContentType.TAFSIR) "book" else "translate",
        ) {
            MediaSheetContent(
                state = state,
                edition = openMedia,
                persian = persian,
                onUnit = onUnit,
                onSpanTap = onSpanTap,
                onClearSpan = onClearSpan,
                onDownload = onDownload,
            )
        }
    }
}

// ---- library ------------------------------------------------------------------------

@Composable
private fun LibraryTab(
    state: DownloadsUiState,
    persian: Boolean,
    onRetry: (DownloadBatch) -> Unit,
    onDelete: (DownloadBatch) -> Unit,
    onDeleteGroup: (EditionGroup) -> Unit,
    onBrowseVoices: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current

    Spacer(Modifier.height(geometry.spacing.xl))
    StorageCard(state = state, persian = persian, modifier = Modifier.oceanEntrance(0))

    // Directly under the storage card, not after the list: a catalogue of thirty voices puts the
    // confirmation of the last action hundreds of points below the fold, which is the same as not
    // showing it. The sheet repeats this line where the action was taken.
    val notice = state.notice
    if (notice != null) {
        Spacer(Modifier.height(geometry.spacing.sm))
        NoticeLine(notice = notice, persian = persian)
    }

    val groups = state.groups
    if (groups.isEmpty()) {
        Spacer(Modifier.height(geometry.spacing.xl))
        EmptyState(
            icon = "download",
            title = stringResource(R.string.downloads_empty),
            body = stringResource(R.string.downloads_empty_hint),
            modifier = Modifier.oceanEntrance(1),
        )
        Spacer(Modifier.height(geometry.spacing.md))
        // A filled action, not a chip: `DESIGN.md` §10.3 makes a chip a *filter*, and the one thing
        // an empty library must offer is a way out of itself.
        PrimaryAction(
            label = stringResource(R.string.downloads_empty_cta),
            enabled = true,
            busy = false,
            onClick = onBrowseVoices,
            tag = "download_empty_browse",
        )
        return
    }

    Spacer(Modifier.height(geometry.spacing.xl))
    SectionTitle(stringResource(R.string.downloads_saved))
    groups.forEachIndexed { index, group ->
        EditionGroupCard(
            group = group,
            state = state,
            persian = persian,
            onRetry = onRetry,
            onDelete = onDelete,
            onDeleteGroup = { onDeleteGroup(group) },
            modifier = Modifier.oceanEntrance(index + 1),
        )
        Spacer(Modifier.height(geometry.spacing.md))
    }
}

/**
 * What the library costs: real bytes on disk, what the device still has free, and whether a queue is
 * still draining.
 *
 * Free space belongs here because a whole mushaf is roughly 700 MB at 128 kbps — a disk decision
 * before it is a data decision (AD24). When the filesystem cannot answer, the line is simply absent
 * rather than showing a zero that reads as "full".
 */
@Composable
private fun StorageCard(
    state: DownloadsUiState,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val running = state.pendingFiles > 0

    GlassSurface(
        modifier = modifier.fillMaxWidth().testTag("download_storage"),
        shape = RoundedCornerShape(geometry.radius.card),
        strong = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.downloads_storage),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary,
                    )
                    Text(
                        text = sizeLabel(state.totalBytes, persian),
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.text,
                    )
                }
                if (state.freeBytes > 0L) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.downloads_free),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary,
                        )
                        Text(
                            text = sizeLabel(state.freeBytes, persian),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textSecondary,
                        )
                    }
                }
            }

            if (running) {
                Spacer(Modifier.height(geometry.spacing.md))
                // No bar here on purpose. A bar sitting under "Storage used" is read as "storage is
                // 90% full", and the only number available for it — files done over files asked
                // for — is *library completeness*, which the edition cards below already draw.
                // Claiming it as queue progress would be a second, differently-derived figure for
                // the same fact.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    Icon(
                        name = "sync",
                        contentDescription = null,
                        tint = glass.accentTeal,
                        size = geometry.icons.sm,
                    )
                    Text(
                        text = stringResource(
                            R.string.downloads_pending,
                            digits(state.pendingFiles, persian),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentTeal,
                    )
                }
            }
        }
    }
}

/**
 * One edition's holdings: how much, how far along, and every span under it.
 *
 * The header answers "how much of this voice do I have", the bar answers "is it finished", and the
 * rows below answer "which parts". Delete is offered twice on purpose — per span for surgical
 * removal, per edition for "free this space".
 */
@Composable
private fun EditionGroupCard(
    group: EditionGroup,
    state: DownloadsUiState,
    persian: Boolean,
    onRetry: (DownloadBatch) -> Unit,
    onDelete: (DownloadBatch) -> Unit,
    onDeleteGroup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val reciter = state.reciters.firstOrNull { it.key == group.reciterKey }
    val edition = reciter?.editions?.firstOrNull { it.key == group.editionKey }
    // A spoken translation/tafsir batch is not a reciter: its rows carry `reciterKey = media.key`.
    // Without this lookup the library showed the raw edition key as the group's title (AD17).
    val media = state.mediaEditions.firstOrNull {
        it.key == group.reciterKey || it.key == group.editionKey
    }
    val reciterName = reciter?.displayName(persian)
        ?: media?.displayLabel(persian)
        ?: group.reciterKey
    val ordinal = when {
        reciter != null -> state.reciters.indexOfFirst { it.key == group.reciterKey } + 1
        media != null -> state.mediaEditions.indexOfFirst { it.key == media.key } + 1
        else -> 0
    }

    GlassSurface(
        modifier = modifier.fillMaxWidth().testTag("download_group_${group.editionKey}"),
        shape = RoundedCornerShape(geometry.radius.md),
        rimLight = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                PaletteTile(
                    seedKey = group.reciterKey,
                    number = digits(ordinal, persian),
                    size = geometry.tiles.md,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reciterName,
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.text,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            edition?.let { styleName(it.style, persian) },
                            edition?.let { bitrateLabel(it.bitrateKbps, persian) },
                            media?.let { stringResource(R.string.downloads_verse_by_verse) },
                            media?.takeIf { it.bitrateKbps > 0 }
                                ?.let { bitrateLabel(it.bitrateKbps, persian) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textTertiary,
                    )
                }
                if (group.isComplete) {
                    Text(
                        text = stringResource(R.string.downloads_complete),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentTeal,
                    )
                }
            }

            Spacer(Modifier.height(geometry.spacing.md))
            CoverageBar(
                fraction = group.fraction,
                color = if (group.failed > 0) glass.danger else glass.accent,
                thickness = geometry.bars.thin,
            )

            Spacer(Modifier.height(geometry.spacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = listOfNotNull(
                        sizeLabel(group.bytes, persian),
                        stringResource(
                            R.string.downloads_progress,
                            digits(group.done, persian),
                            digits(group.total, persian),
                        ),
                        if (group.failed > 0) {
                            stringResource(R.string.downloads_failed_count, digits(group.failed, persian))
                        } else {
                            null
                        },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (group.failed > 0) glass.danger else glass.textTertiary,
                )
                TextAction(
                    label = stringResource(R.string.downloads_delete_all),
                    onClick = onDeleteGroup,
                    tint = glass.danger,
                )
            }

            Spacer(Modifier.height(geometry.spacing.sm))
            group.batches.forEach { batch ->
                BatchRow(
                    batch = batch,
                    persian = persian,
                    onRetry = { onRetry(batch) },
                    onDelete = { onDelete(batch) },
                )
            }
        }
    }
}

@Composable
private fun BatchRow(
    batch: DownloadBatch,
    persian: Boolean,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = geometry.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = scopeLabel(DownloadScope.parse(batch.scopeKey), batch.scopeKey, persian),
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
            )
            Text(
                text = listOfNotNull(
                    stringResource(
                        R.string.downloads_progress,
                        digits(batch.done, persian),
                        digits(batch.total, persian),
                    ),
                    if (batch.failed > 0) {
                        stringResource(R.string.downloads_failed_count, digits(batch.failed, persian))
                    } else {
                        null
                    },
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = if (batch.failed > 0) glass.danger else glass.textTertiary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md)) {
            if (batch.failed > 0) {
                TextAction(
                    label = stringResource(R.string.downloads_retry),
                    onClick = onRetry,
                    tint = glass.accent,
                )
            }
            TextAction(
                label = stringResource(R.string.downloads_delete),
                onClick = onDelete,
                tint = glass.danger,
            )
        }
    }
}

// ---- voices -------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoicesTab(
    state: DownloadsUiState,
    voices: List<VoiceCard>,
    persian: Boolean,
    onRegion: (String?) -> Unit,
    onOpenVoice: (String) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val regions = state.regions
    val locale = LocalConfiguration.current.appLocale()

    Spacer(Modifier.height(geometry.spacing.xl))

    // A cold start has no cached catalogue, so an empty list here means "not yet", not "no match".
    // Without this the first frame told the reader that no reciter matched a search they never made.
    if (state.loading && state.reciters.isEmpty()) {
        SkeletonRows(
            count = 5,
            modifier = Modifier.oceanEntrance(0).testTag("download_loading"),
        )
        return
    }

    if (state.catalogueUnavailable) {
        CatalogueUnavailable(modifier = Modifier.oceanEntrance(0))
        Spacer(Modifier.height(geometry.spacing.lg))
    }

    if (regions.size > 1) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            // "All" is always present and selected by default. A filter row with no active chip and
            // no "All" reads as a set of three buttons, none of which is the current state — and a
            // reader who lands on a filtered list has no way back that is not a guess.
            GlassChip(
                label = stringResource(R.string.downloads_region_all),
                selected = state.region == null,
                onClick = { onRegion(null) },
                modifier = Modifier.testTag("download_region_all"),
            )
            regions.forEach { code ->
                GlassChip(
                    label = regionLabel(code, locale),
                    selected = state.region == code,
                    onClick = { onRegion(code) },
                    modifier = Modifier.testTag("download_region_$code"),
                )
            }
        }
        Spacer(Modifier.height(geometry.spacing.lg))
    }

    if (voices.isEmpty()) {
        // "No match" is only true when there is a catalogue to match against. With the catalogue
        // down and nothing cached, the banner above is the whole truth and a second empty state
        // would blame the reader's search for a network failure.
        if (!state.catalogueUnavailable) {
            EmptyState(
                icon = "search",
                title = stringResource(R.string.downloads_no_match),
                modifier = Modifier.oceanEntrance(1),
            )
        }
        return
    }

    voices.forEachIndexed { index, voice ->
        VoiceCardRow(
            voice = voice,
            // The ordinal is the reciter's place in the *whole* catalogue, not in the filtered
            // result: a number that changes when a search narrows the list is a lie about identity,
            // and the library tab numbers the same reciter from the same list.
            ordinal = state.reciters.indexOfFirst { it.key == voice.reciter.key } + 1,
            persian = persian,
            onClick = { onOpenVoice(voice.reciter.key) },
            modifier = Modifier.oceanEntrance(index + 2),
        )
        Spacer(Modifier.height(geometry.spacing.md))
    }

    Text(
        text = pluralStringResource(
            R.plurals.downloads_voices_count,
            voices.size,
            digits(voices.size, persian),
        ),
        style = MaterialTheme.typography.labelSmall,
        color = glass.textTertiary,
        modifier = Modifier.padding(top = geometry.spacing.xs),
    )
}

/**
 * One reciter in the browse list.
 *
 * The row is the tap target — a separate download bubble inside a clickable row would be two
 * targets for one gesture — so the trailing glyph is decoration that says "this downloads", not a
 * button.
 */
@Composable
private fun VoiceCardRow(
    voice: VoiceCard,
    ordinal: Int,
    persian: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val reciter = voice.reciter
    val heldVerses = voice.heldVerses
    val coverage = if (AyahNumbering.TOTAL_AYAHS > 0) {
        heldVerses.toFloat() / AyahNumbering.TOTAL_AYAHS
    } else {
        0f
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(geometry.radius.card))
            .clickable(onClick = onClick)
            .testTag("download_voice_${reciter.key}")
            .semantics { contentDescription = reciter.displayName(persian) },
        shape = RoundedCornerShape(geometry.radius.card),
        rimLight = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            PaletteTile(
                seedKey = reciter.key,
                number = digits(ordinal, persian),
                size = geometry.tiles.lg,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reciter.displayName(persian),
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.text,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        pluralStringResource(
                            R.plurals.downloads_styles_count,
                            voice.styles.size,
                            digits(voice.styles.size, persian),
                        ),
                        bestBitrate(reciter)?.let { bitrateLabel(it, persian) },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textTertiary,
                )
                if (heldVerses > 0) {
                    Spacer(Modifier.height(geometry.spacing.xs))
                    Text(
                        text = stringResource(
                            R.string.downloads_held,
                            digits(heldVerses, persian),
                            sizeLabel(voice.heldBytes, persian),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentTeal,
                    )
                    Spacer(Modifier.height(geometry.spacing.sm))
                    CoverageBar(fraction = coverage, color = glass.accentTeal)
                }
            }
            Icon(
                name = "download",
                contentDescription = null,
                tint = if (heldVerses > 0) glass.accentTeal else glass.textTertiary,
                size = geometry.icons.lg,
            )
        }
    }
}

/** The reciter's top bitrate — the number that decides what a download costs. */
private fun bestBitrate(reciter: ReciterInfo): Int? =
    reciter.downloadable.maxOfOrNull { it.bitrateKbps }

/**
 * A country name in the reader's own language, from the catalogue's ISO code.
 *
 * Not a string resource: the list of countries is data, and the platform already knows how to say
 * «ایران» and "Iran". Hardcoding one would mean a new string per future reciter's nationality.
 * [locale] is the app's chosen language, not `Locale.getDefault()` — a reader who switched the app
 * to English while the device is Persian must still get "Egypt", and `Locale.Builder` is used
 * rather than the deprecated `Locale(String, String)` constructor.
 */
private fun regionLabel(countryCode: String, locale: Locale): String {
    val region = Locale.Builder().setRegion(countryCode).build()
    return region.getDisplayCountry(locale).ifBlank { countryCode }
}

// ---- spoken media -------------------------------------------------------------------

/**
 * The spoken-media tab: verse-by-verse translations (ترجمه‌گویا) and tafsir (تفسیرگویا).
 *
 * They are a destination of their own rather than entries in the reciter list (plan 08 AD17): a reader
 * who wants Ansarian's narration is not scrolling 31 tilāwa voices, and the two are priced differently
 * anyway. Recitation still comes from the voices tab; this is the audio that *narrates the text*.
 */
@Composable
private fun MediaTab(
    state: DownloadsUiState,
    persian: Boolean,
    onOpenMedia: (String) -> Unit,
    onInstallPack: (String) -> Unit,
    onRemovePack: (String) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val translations = state.mediaEditions.filter { it.contentType == MediaContentType.TRANSLATION }
    val tafsirs = state.mediaEditions.filter { it.contentType == MediaContentType.TAFSIR }

    Spacer(Modifier.height(geometry.spacing.xl))

    if (state.loading && state.mediaEditions.isEmpty() && state.textPacks.isEmpty()) {
        SkeletonRows(
            count = 3,
            modifier = Modifier.oceanEntrance(0).testTag("download_media_loading"),
        )
        return
    }

    if (state.mediaEditions.isEmpty() && state.textPacks.isEmpty()) {
        EmptyState(
            icon = "translate",
            title = stringResource(R.string.downloads_media_empty),
            modifier = Modifier.oceanEntrance(0),
        )
        return
    }

    // Install/remove feedback is in place, not a snackbar (DESIGN.md §10.5). The library tab shows
    // this too, but a pack failure happens here and must not be silent.
    state.notice?.let { notice ->
        NoticeLine(notice = notice, persian = persian)
        Spacer(Modifier.height(geometry.spacing.md))
    }

    var ordinal = 0

    // Written text (plan 09 AD43) comes first: a reader who wants to *read* Fooladvand reaches the
    // section without scrolling past the spoken editions, and the two are labelled so nobody mistakes
    // a downloaded translation for a narration.
    if (state.textPacks.isNotEmpty()) {
        SectionTitle(stringResource(R.string.downloads_media_written))
        state.textPacks.forEachIndexed { index, entry ->
            WrittenPackRow(
                entry = entry,
                persian = persian,
                status = state.packStatus(entry.key),
                onInstall = { onInstallPack(entry.key) },
                onRemove = { onRemovePack(entry.key) },
                modifier = Modifier.oceanEntrance(index + 1),
            )
            Spacer(Modifier.height(geometry.spacing.md))
        }
        Spacer(Modifier.height(geometry.spacing.sm))
    }

    SectionTitle(stringResource(R.string.downloads_media_translation))
    if (translations.isEmpty()) {
        Text(
            text = stringResource(R.string.downloads_media_empty),
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
        )
    }
    translations.forEach { edition ->
        val index = ordinal++
        MediaCardRow(
            edition = edition,
            ordinal = index + 1,
            persian = persian,
            held = state.holdings.filter { it.reciterKey == edition.key },
            onClick = { onOpenMedia(edition.key) },
            modifier = Modifier.oceanEntrance(index + 2),
        )
        Spacer(Modifier.height(geometry.spacing.md))
    }

    Spacer(Modifier.height(geometry.spacing.sm))
    SectionTitle(stringResource(R.string.downloads_media_tafsir))
    if (tafsirs.isEmpty()) {
        // No verified verse-by-verse tafsir exists yet (plan 08 AD37). The section is shown, not
        // hidden, so the absence is an honest "not yet" instead of a missing feature the reader
        // cannot tell apart from a bug.
        GlassSurface(
            modifier = Modifier.fillMaxWidth().testTag("download_media_tafsir-group"),
            shape = RoundedCornerShape(geometry.radius.card),
            rimLight = false,
        ) {
            Text(
                text = stringResource(R.string.downloads_media_tafsir_hint),
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                modifier = Modifier.padding(geometry.spacing.lg),
            )
        }
    }
    tafsirs.forEach { edition ->
        val index = ordinal++
        MediaCardRow(
            edition = edition,
            ordinal = index + 1,
            persian = persian,
            held = state.holdings.filter { it.reciterKey == edition.key },
            onClick = { onOpenMedia(edition.key) },
            modifier = Modifier.oceanEntrance(index + 2),
        )
        Spacer(Modifier.height(geometry.spacing.md))
    }
}

/**
 * One written layer: a translation or a tafsir the reader can install as a single file (plan 09).
 *
 * The row carries its own action rather than opening a sheet: a pack is one whole-Quran file with
 * nothing to pick, so an install is one tap. The kind icon, verse count and licence make clear that
 * this is *text*, distinct from the spoken cards below it.
 */
@Composable
private fun WrittenPackRow(
    entry: ContentPackEntry,
    persian: Boolean,
    status: WrittenPackStatus,
    onInstall: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val isTafsir = entry.kind == LayerKind.TAFSIR
    val kindLabel = stringResource(
        if (isTafsir) R.string.downloads_pack_kind_tafsir else R.string.downloads_pack_kind_translation,
    )

    GlassSurface(
        modifier = modifier.fillMaxWidth().testTag("download_pack_${entry.key}"),
        shape = RoundedCornerShape(geometry.radius.card),
        rimLight = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(geometry.tiles.lg)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(glass.glassFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = if (isTafsir) "book" else "translate",
                    contentDescription = kindLabel,
                    tint = glass.accentTeal,
                    size = geometry.icons.lg,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.displayName(persian),
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.text,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        kindLabel,
                        sizeLabel(entry.bytes, persian),
                        stringResource(
                            R.string.downloads_pack_verses,
                            digits(entry.verseCount, persian),
                        ),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textTertiary,
                )
                if (entry.license.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.downloads_pack_license, entry.license),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textTertiary,
                    )
                }
            }
            when (status) {
                WrittenPackStatus.INSTALLED -> TextAction(
                    label = stringResource(R.string.downloads_pack_remove),
                    onClick = onRemove,
                    tint = glass.danger,
                    tag = "download_pack_remove_${entry.key}",
                )

                WrittenPackStatus.INSTALLING -> Text(
                    text = stringResource(R.string.downloads_pack_busy),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    modifier = Modifier.testTag("download_pack_busy_${entry.key}"),
                )

                WrittenPackStatus.REMOVING -> Text(
                    text = stringResource(R.string.downloads_pack_removing),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    modifier = Modifier.testTag("download_pack_removing_${entry.key}"),
                )

                WrittenPackStatus.AVAILABLE -> TextAction(
                    label = stringResource(R.string.downloads_pack_install),
                    onClick = onInstall,
                    tint = glass.accentTeal,
                    tag = "download_pack_install_${entry.key}",
                )
            }
        }
    }
}

/** One spoken edition in the browse list — the row is the tap target, as for a voice. */
@Composable
private fun MediaCardRow(
    edition: MediaEdition,
    ordinal: Int,
    persian: Boolean,
    held: List<EditionHolding>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val heldVerses = held.sumOf { it.verses }
    val heldBytes = held.sumOf { it.bytes }
    val coverage = if (AyahNumbering.TOTAL_AYAHS > 0) {
        heldVerses.toFloat() / AyahNumbering.TOTAL_AYAHS
    } else {
        0f
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(geometry.radius.card))
            .clickable(onClick = onClick)
            .testTag("download_media_${edition.key}")
            .semantics { contentDescription = edition.displayLabel(persian) },
        shape = RoundedCornerShape(geometry.radius.card),
        rimLight = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            PaletteTile(
                seedKey = edition.key,
                number = digits(ordinal, persian),
                size = geometry.tiles.lg,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = edition.displayLabel(persian),
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.text,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        stringResource(R.string.downloads_verse_by_verse),
                        edition.bitrateKbps.takeIf { it > 0 }?.let { bitrateLabel(it, persian) },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textTertiary,
                )
                if (heldVerses > 0) {
                    Spacer(Modifier.height(geometry.spacing.xs))
                    Text(
                        text = stringResource(
                            R.string.downloads_held,
                            digits(heldVerses, persian),
                            sizeLabel(heldBytes, persian),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentTeal,
                    )
                    Spacer(Modifier.height(geometry.spacing.sm))
                    CoverageBar(fraction = coverage, color = glass.accentTeal)
                }
            }
            Icon(
                name = "download",
                contentDescription = null,
                tint = if (heldVerses > 0) glass.accentTeal else glass.textTertiary,
                size = geometry.icons.lg,
            )
        }
    }
}

// ---- the voice sheet ----------------------------------------------------------------

/**
 * The body of one voice's sheet: rendition, span, cost, action.
 *
 * Extracted from [GlassSheet] so the screenshot gate can compose it (AD25) — nothing in this repo
 * renders a dialog window, and `captureToImage()` on the root would miss one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceSheetContent(
    state: DownloadsUiState,
    reciter: ReciterInfo,
    persian: Boolean,
    onStyle: (String) -> Unit = {},
    onUnit: (RangeUnit) -> Unit = {},
    onSpanTap: (Int) -> Unit = {},
    onClearSpan: () -> Unit = {},
    onDownload: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val edition = state.openEdition
    val styles = reciter.styles

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        if (styles.size > 1) {
            SectionTitle(stringResource(R.string.downloads_edition))
            GlassSegments(
                options = styles,
                selected = state.style ?: styles.first(),
                onSelect = onStyle,
                label = { style -> styleName(style, persian) },
                testTagOf = { style -> "download_style_$style" },
            )
        }

        if (edition != null) {
            Spacer(Modifier.height(geometry.spacing.sm))
            Text(
                text = editionDetail(edition, persian),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary,
                modifier = Modifier.testTag("download_edition_detail"),
            )
        }

        SheetSpanSection(
            state = state,
            persian = persian,
            onUnit = onUnit,
            onSpanTap = onSpanTap,
            onClearSpan = onClearSpan,
            onDownload = onDownload,
        )
    }
}

/**
 * The body of one spoken edition's sheet: text, span, cost, action.
 *
 * A translation/tafsir edition names its own text and ships one rendition, so there is no style
 * picker — the sheet opens straight onto the range grid shared with the voice sheet (AD17).
 */
@Composable
internal fun MediaSheetContent(
    state: DownloadsUiState,
    edition: MediaEdition,
    persian: Boolean,
    onUnit: (RangeUnit) -> Unit = {},
    onSpanTap: (Int) -> Unit = {},
    onClearSpan: () -> Unit = {},
    onDownload: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = listOfNotNull(
                stringResource(R.string.downloads_verse_by_verse),
                edition.bitrateKbps.takeIf { it > 0 }?.let { bitrateLabel(it, persian) },
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = glass.textTertiary,
            modifier = Modifier.testTag("download_edition_detail"),
        )
        SheetSpanSection(
            state = state,
            persian = persian,
            onUnit = onUnit,
            onSpanTap = onSpanTap,
            onClearSpan = onClearSpan,
            onDownload = onDownload,
        )
    }
}

/**
 * Range picker, estimate and the one download action — shared by the voice and spoken-media sheets.
 *
 * The grid is the only scrollable part of the sheet, and only up to `spanAreaMax`: everything below
 * it — the estimate and the one action — must stay on screen while a span is being picked. A 114-cell
 * grid that pushed the button off the sheet would make the reader scroll past the whole mushaf to say
 * yes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetSpanSection(
    state: DownloadsUiState,
    persian: Boolean,
    onUnit: (RangeUnit) -> Unit,
    onSpanTap: (Int) -> Unit,
    onClearSpan: () -> Unit,
    onDownload: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val gridScroll = rememberScrollState()
    val fadePx = with(LocalDensity.current) { geometry.spacing.xl.toPx() }

    Column {
        Spacer(Modifier.height(geometry.spacing.lg))
        SectionTitle(stringResource(R.string.downloads_scope))
        val units = if (state.pageCount > 0) RangeUnit.entries.toList() else {
            RangeUnit.entries.filter { it != RangeUnit.PAGE }
        }
        GlassSegments(
            options = units,
            selected = state.unit,
            onSelect = onUnit,
            label = { unit -> stringResource(unitLabel(unit)) },
            testTagOf = { unit -> "download_unit_${unit.name.lowercase()}" },
        )

        if (state.unit != RangeUnit.ALL) {
            Spacer(Modifier.height(geometry.spacing.md))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = geometry.downloads.spanAreaMax)
                    .verticalScroll(gridScroll)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        // A row sliced in half at the viewport edge reads as a clipping bug; a soft
                        // fade reads as "there is more below", which is the truth. The blend keeps
                        // the fade colour-agnostic, so it works over the frost in either theme.
                        if (gridScroll.canScrollForward) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black),
                                    startY = size.height - fadePx,
                                    endY = size.height,
                                ),
                                blendMode = BlendMode.DstOut,
                            )
                        }
                    },
            ) {
                SpanGrid(
                    unit = state.unit,
                    range = state.range,
                    last = state.unit.last(state.pageCount),
                    coverage = state.coverage,
                    pageCount = state.pageCount,
                    pageSpans = state.pageSpans,
                    persian = persian,
                    onTap = onSpanTap,
                )
            }
        }

        Spacer(Modifier.height(geometry.spacing.lg))
        val resolved = state.resolved
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = spanSummary(state, persian),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.text,
                modifier = Modifier.testTag("download_span_summary"),
            )
            if (state.anchor != null || state.range.start != state.range.end) {
                TextAction(
                    label = stringResource(R.string.downloads_span_clear),
                    onClick = onClearSpan,
                    tint = glass.textSecondary,
                )
            }
        }

        if (resolved != null) {
            Spacer(Modifier.height(geometry.spacing.xs))
            Text(
                text = stringResource(
                    R.string.downloads_ayah_count,
                    digits(resolved.ayahs, persian),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary,
            )
        }

        if (state.spanDone > 0) {
            Spacer(Modifier.height(geometry.spacing.xs))
            Text(
                text = stringResource(
                    R.string.downloads_span_already,
                    digits(state.spanDone, persian),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = glass.accentTeal,
                modifier = Modifier.testTag("download_span_already"),
            )
        }

        Spacer(Modifier.height(geometry.spacing.lg))
        PrimaryAction(
            label = stringResource(
                R.string.downloads_action,
                sizeLabel(state.estimatedBytes, persian),
            ),
            enabled = state.canDownload,
            busy = state.busy,
            onClick = onDownload,
        )

        val notice = state.notice
        if (notice != null) {
            Spacer(Modifier.height(geometry.spacing.sm))
            NoticeLine(notice = notice, persian = persian)
        }
    }
}

/**
 * The span grid: the whole unit laid out at once, tap to start, tap again to end.
 *
 * Two sliders over 1…114 were the old screen's worst corner — both thumbs parked at one edge with no
 * visible span. A grid shows the structure of the mushaf and its coverage together, so the reader can
 * see they already own al-Baqarah before asking for it again (AD22, AD23).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpanGrid(
    unit: RangeUnit,
    range: DownloadRange,
    last: Int,
    coverage: VerseCoverage,
    pageCount: Int,
    pageSpans: List<VerseSpan>,
    persian: Boolean,
    onTap: (Int) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    if (last <= 0) {
        Text(
            text = stringResource(R.string.downloads_pages_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = LocalGlassColors.current.textSecondary,
        )
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(
            geometry.spacing.xxs,
            Alignment.CenterHorizontally,
        ),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
        modifier = Modifier.fillMaxWidth().testTag("download_span_grid"),
    ) {
        for (index in 1..last) {
            val selected = unit != RangeUnit.ALL && index in range.start..range.end
            val fraction = coverageFraction(unit, index, coverage, pageCount, pageSpans)
            SpanChip(
                index = index,
                selected = selected,
                anchor = index == range.start && index == range.end,
                fraction = fraction,
                persian = persian,
                onClick = { onTap(index) },
                tag = "download_span_${unit.name.lowercase()}_$index",
            )
        }
    }
}

/** How much of one grid cell is already on disk. [RangeUnit.ALL] has no per-cell answer. */
private fun coverageFraction(
    unit: RangeUnit,
    index: Int,
    coverage: VerseCoverage,
    pageCount: Int,
    pageSpans: List<VerseSpan>,
): Float =
    when (unit) {
        RangeUnit.ALL -> if (coverage.doneVerses >= AyahNumbering.TOTAL_AYAHS) 1f else 0f
        RangeUnit.SURAH -> {
            val count = AyahNumbering.ayahCount(index)
            if (count <= 0) 0f else coverage.doneInSurah(index).toFloat() / count
        }

        RangeUnit.JUZ -> {
            val size = coverage.sizeOfJuz(index)
            if (size <= 0) 0f else coverage.doneInJuz(index).toFloat() / size
        }

        RangeUnit.HIZB -> {
            val size = coverage.sizeOfHizb(index)
            if (size <= 0) 0f else coverage.doneInHizb(index).toFloat() / size
        }

        RangeUnit.PAGE -> {
            // A page is a real verse span from the 604-page index, so its fill is that span's
            // coverage — not the whole-mushaf fraction, which would paint every page identically.
            val span = pageSpans.getOrNull(index - 1)
            if (span == null || index > pageCount) {
                0f
            } else {
                val from = AyahNumbering.globalAyah(span.fromSurah, span.fromAyah) ?: 0
                val to = AyahNumbering.globalAyah(span.toSurah, span.toAyah) ?: 0
                val size = to - from + 1
                if (from <= 0 || size <= 0) 0f else coverage.doneIn(span).toFloat() / size
            }
        }
    }

/**
 * One cell of the span grid.
 *
 * The visible disc is deliberately smaller than the touch target: eleven columns of 44 dp discs would
 * push the mushaf map off the sheet, and `DESIGN.md` §11 asks for a 44 dp *target*, not a 44 dp mark.
 */
@Composable
private fun SpanChip(
    index: Int,
    selected: Boolean,
    anchor: Boolean,
    fraction: Float,
    persian: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val fill = when {
        selected -> glass.accent
        fraction >= 1f -> glass.accentSoft
        else -> glass.glassFill
    }
    val edge = when {
        selected -> glass.accent
        fraction >= 1f -> glass.accentTeal
        fraction > 0f -> glass.accentTeal.copy(alpha = 0.45f)
        else -> glass.glassBorder
    }
    val ink = when {
        selected -> glass.onAccent
        fraction >= 1f -> glass.accentTeal
        else -> glass.textSecondary
    }

    Box(
        modifier = Modifier
            .size(geometry.downloads.spanCell)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(
                    if (anchor) geometry.downloads.spanDiscAnchor else geometry.downloads.spanDisc,
                )
                .clip(CircleShape)
                .background(fill)
                .border(BorderStroke(geometry.glass.borderWidth, edge), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = digits(index, persian),
                style = MaterialTheme.typography.labelMedium,
                color = ink,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ---- shared parts -------------------------------------------------------------------

@Composable
private fun CatalogueUnavailable(modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.sm)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.danger.copy(alpha = if (glass.dark) 0.18f else 0.09f))
            .border(
                BorderStroke(geometry.glass.borderWidth, glass.danger.copy(alpha = 0.32f)),
                shape,
            )
            .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Icon(
            name = "warning",
            contentDescription = null,
            tint = glass.danger,
            size = geometry.icons.sm,
        )
        Text(
            text = stringResource(R.string.downloads_catalogue_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = glass.danger,
        )
    }
}

/**
 * A thin progress bar drawn from the glass tokens and filling from the layout's start edge.
 *
 * `LinearProgressIndicator` fills from the *left* in every layout direction, so on a Persian screen
 * a voice with 5% on disk showed its fill at the end of the track — reading as a divider with a
 * stray tick rather than as progress. `fillMaxWidth(fraction)` inside a `Box` starts at the current
 * direction's start edge, which is the rule the rest of the app follows.
 */
@Composable
private fun CoverageBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    thickness: Dp = LocalHawraaGeometry.current.bars.thin,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.pill)
    val fill = fraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .clip(shape)
            .background(glass.track),
    ) {
        if (fill > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fill)
                    .fillMaxHeight()
                    .background(color),
            )
        }
    }
}

@Composable
private fun NoticeLine(notice: DownloadNotice, persian: Boolean) {
    val glass = LocalGlassColors.current
    Text(
        text = when (notice) {
            is DownloadNotice.Queued -> stringResource(
                R.string.downloads_notice_queued,
                digits(notice.files, persian),
                digits(notice.alreadyHave, persian),
            )

            DownloadNotice.CatalogueUnavailable ->
                stringResource(R.string.downloads_catalogue_unavailable)

            // A generic, localized line: the raw exception text is English (io/HTTP), and it must never
            // leak into a Persian UI. The detail belongs in logs, not in the reader's face.
            is DownloadNotice.Failed -> stringResource(R.string.downloads_notice_failed)
        },
        style = MaterialTheme.typography.labelSmall,
        color = if (notice is DownloadNotice.Failed) glass.danger else glass.textSecondary,
        modifier = Modifier.testTag("download_notice"),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = LocalGlassColors.current.textSecondary,
        modifier = Modifier.padding(bottom = LocalHawraaGeometry.current.spacing.sm),
    )
}

@Composable
private fun TextAction(
    label: String,
    onClick: () -> Unit,
    tint: Color,
    tag: String? = null,
) {
    val geometry = LocalHawraaGeometry.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = tint,
        modifier = Modifier
            .clip(RoundedCornerShape(geometry.radius.pill))
            .clickable(onClick = onClick)
            .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.xs)
            .semantics { contentDescription = label }
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    )
}

/** The one filled action on a surface: accent fill, centred label, the estimate in the text. */
@Composable
private fun PrimaryAction(
    label: String,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    tag: String = "download_action",
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.pill)
    val active = enabled && !busy

    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (active) glass.onAccent else glass.textTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) glass.accent else glass.glassFill)
            .border(
                BorderStroke(
                    geometry.glass.borderWidth,
                    if (active) glass.accent else glass.glassBorder,
                ),
                shape,
            )
            .clickable(enabled = active, onClick = onClick)
            .padding(vertical = geometry.spacing.md)
            .testTag(tag),
    )
}

// ---- labels ------------------------------------------------------------------------

/**
 * The span in the reader's own words and digits: "سورۀ ۲ تا ۵", "جزء ۱ تا ۳", "صفحهٔ ۱ تا ۵".
 *
 * A single pick reads without the "تا" half, because "surah 2" is what they asked for and repeating
 * the number would read like a mistake.
 */
@Composable
private fun spanSummary(state: DownloadsUiState, persian: Boolean): String {
    val range = state.range
    if (state.unit == RangeUnit.ALL) return stringResource(R.string.downloads_unit_all)
    val label = stringResource(unitLabel(state.unit))
    return if (range.start == range.end) {
        stringResource(R.string.downloads_span_one, label, digits(range.start, persian))
    } else {
        stringResource(
            R.string.downloads_span_from_to,
            label,
            digits(range.start, persian),
            digits(range.end, persian),
        )
    }
}

@Composable
private fun unitLabel(unit: RangeUnit): Int = when (unit) {
    RangeUnit.ALL -> R.string.downloads_unit_all
    RangeUnit.SURAH -> R.string.downloads_unit_surah
    RangeUnit.JUZ -> R.string.downloads_unit_juz
    RangeUnit.HIZB -> R.string.downloads_unit_hizb
    RangeUnit.PAGE -> R.string.downloads_unit_page
}

/**
 * The style as the reader names it.
 *
 * `labelFa` cannot be used here: the backend writes both `murattal` and `tartil` as «ترتیل», so two
 * audibly different recordings would arrive as one identical chip (AD26). The style string is the
 * fact; an unknown style falls back to the server's own label rather than disappearing.
 */
@Composable
private fun styleName(style: String, persian: Boolean): String {
    val known = when (style) {
        "murattal" -> R.string.style_murattal
        "mujawwad" -> R.string.style_mujawwad
        "tartil" -> R.string.style_tartil
        "tahqig" -> R.string.style_tahqig
        "tahdir" -> R.string.style_tahdir
        "muallim" -> R.string.style_muallim
        else -> null
    }
    return if (known != null) stringResource(known) else style
}

/** The resolved edition, in the fewest words that still distinguish it. */
@Composable
private fun editionDetail(edition: EditionInfo, persian: Boolean): String = listOfNotNull(
    bitrateLabel(edition.bitrateKbps, persian),
    stringResource(R.string.downloads_verse_by_verse),
).joinToString(" · ")

/** `۱۲۸ کیلوبیت` — the number is the reader's digits, the unit is the locale's word. */
@Composable
private fun bitrateLabel(kbps: Int, persian: Boolean): String =
    stringResource(R.string.downloads_kbps, digits(kbps, persian))

/**
 * `surah 2` / `juz 1` / `2:6 – 2:16` in the reader's language and digits. An unrecognised scope key
 * is shown verbatim rather than guessed at, so a batch from a newer build is still identifiable.
 */
@Composable
private fun scopeLabel(scope: DownloadScope?, raw: String, persian: Boolean): String = when (scope) {
    is DownloadScope.Surah -> stringResource(R.string.downloads_surah_label, digits(scope.surah, persian))
    is DownloadScope.Juz -> stringResource(R.string.downloads_juz_label, digits(scope.number, persian))
    is DownloadScope.Ayah -> stringResource(
        R.string.downloads_ayah_label,
        digits(scope.surah, persian),
        digits(scope.ayah, persian),
    )

    is DownloadScope.Range -> stringResource(
        R.string.downloads_range_label,
        digits(scope.fromSurah, persian),
        digits(scope.fromAyah, persian),
        digits(scope.toSurah, persian),
        digits(scope.toAyah, persian),
    )

    null -> raw
}

/** Persian digits when the UI is Persian; plain otherwise. */
private fun digits(value: Int, persian: Boolean): String =
    if (persian) value.toString().toPersianDigits() else value.toString()

/**
 * A byte count in the reader's digits and language. The unit is a resource, the number is not:
 * a Persian reader must see `۱۲٫۴ مگابایت`, not `12.4 MB` and not `۱۲٫۴ MB`.
 */
@Composable
private fun sizeLabel(bytes: Long, persian: Boolean): String {
    val size = DownloadSizing.human(bytes)
    val raw = when {
        // Nothing on disk is "0 KB", never "0.0 KB": a decimal promises a measurement.
        size.value <= 0.0 -> "0"
        size.value < 10.0 -> String.format(Locale.ROOT, "%.1f", size.rounded())
        else -> size.rounded().toInt().toString()
    }
    val number = if (persian) raw.replace(".", "\u066B").toPersianDigits() else raw
    val unit = when (size.unit) {
        SizeUnit.KB -> stringResource(R.string.size_kb)
        SizeUnit.MB -> stringResource(R.string.size_mb)
        SizeUnit.GB -> stringResource(R.string.size_gb)
    }
    return "$number $unit"
}
