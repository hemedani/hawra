package ir.hawraa.quran.ui.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.core.isRtlText
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.ChevronIcon
import ir.hawraa.quran.ui.components.FrostedSurface
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalBackdrop
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.components.backdropSource
import ir.hawraa.quran.ui.components.rememberBackdrop
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.boteh
import ir.hawraa.quran.ui.quran.hairline
import ir.hawraa.quran.ui.quran.khatam
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.screens.history.HistoryDetailSheet
import ir.hawraa.quran.ui.screens.home.livebackground.LiveSeaBackground
import ir.hawraa.quran.ui.screens.reader.QuickMoveSheet
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance

/**
 * The landing page — a front door rather than a dashboard (round 21, revised round 22).
 *
 * Reading order, top to bottom:
 *
 *  1. the shell's **plain header**: the page's name, its overline, and Settings;
 *  2. the **guide**, as a bubble of its own just under the header — it is a page-level action, and
 *     the header is already full;
 *  3. the **mark**: headpiece, «حوراء», tagline, with air around it and a parallax of its own;
 *  4. the **«ادامه» rule**, which opens the presets the way a layer's name opens its pane;
 *  5. one **card per recitation pattern**, each carrying the one or two verses the reader last
 *     reached with it — tapping one opens that sitting's record, and the record resumes it;
 *  6. **«آیهٔ روز»**, the same verse for the whole day;
 *  7. the **glossary**.
 *
 * The header is deliberately the ordinary [GlassHeader] and not a custom masthead: a header names a
 * destination, and the mark that used to live inside it now sits in the body where it can breathe.
 *
 * Every container here is a frosted pane, like the header and the dock. That is only possible
 * because the cards do **not** sample the screen body they live in: [rememberBackdrop] is a second,
 * screen-scoped source holding nothing but the scene, so a card frosts the water behind it instead
 * of compositing a copy of itself into a halo (DESIGN.md §3.3, D53).
 *
 * Scripture is never painted on glass: every verse sits on an opaque [ir.hawraa.quran.ui.theme.QuranColors.page]
 * slip, exactly as the old "continue reading" card did.
 */
@Composable
fun HomeScreen(
    onOpenVerse: (page: Int, surah: Int, ayah: Int, presetClientId: String?) -> Unit,
    onOpenSelectedVerse: (page: Int, surah: Int, ayah: Int) -> Unit = { _, _, _ -> },
    onGuide: () -> Unit,
    onGlossary: () -> Unit,
    onUser: () -> Unit = {},
    onSearch: () -> Unit = {},
    onOpenPresetStats: (presetClientId: String?) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HomeContent(
        state = state,
        onReading = { section, reading ->
            val row = reading.row
            if (row != null) {
                // A real sitting: open its record, the same sheet History shows.
                viewModel.openDetail(row)
            } else {
                // The first-run fallback is not history — it starts the pattern at the book's
                // first verse instead of pretending something was recited.
                onOpenVerse(reading.verse.pageIndex, reading.verse.surah, reading.verse.ayah, section.preset.clientId)
            }
        },
        // The daily verse opens with the verse selected and the preset box above it.
        onVerse = { verse -> onOpenSelectedVerse(verse.pageIndex, verse.surah, verse.ayah) },
        onOpenVerse = { page, surah, ayah -> onOpenVerse(page, surah, ayah, null) },
        onGuide = onGuide,
        onGlossary = onGlossary,
        onUser = onUser,
        onSearch = onSearch,
    )

    state.detail?.let { row ->
        HistoryDetailSheet(
            row = row,
            onDismiss = viewModel::dismissDetail,
            onResume = { fromStart -> viewModel.resume(row, fromStart, onOpenVerse) },
            onDelete = { viewModel.delete(row) },
            onOpenPresetStats = { presetClientId ->
                viewModel.dismissDetail()
                onOpenPresetStats(presetClientId)
            },
        )
    }
}

/** Stateless body, so the landing page can be screenshot-tested without Hilt. */
@Composable
internal fun HomeContent(
    state: HomeUiState,
    onReading: (PresetSection, RecentReading) -> Unit = { _, _ -> },
    onVerse: (HomeVerse) -> Unit = {},
    onOpenVerse: (page: Int, surah: Int, ayah: Int) -> Unit = { _, _, _ -> },
    onGuide: () -> Unit = {},
    onGlossary: () -> Unit = {},
    onUser: () -> Unit = {},
    onSearch: () -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    // The cards' own backdrop: the scene, and nothing that contains the cards.
    val sceneBackdrop = rememberBackdrop()
    var moveOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        ScreenFrame(
            header = { headerModifier ->
                GlassHeader(
                    modifier = headerModifier,
                    title = stringResource(R.string.home_title),
                    overline = stringResource(R.string.home_overline),
                    userTitle = true,
                    actions = {
                        // Search opens the dedicated search screen (plan 29) — the same door the
                        // reader's header carries, so it is reachable from both reading surfaces.
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("search"),
                            contentDescription = stringResource(R.string.search_action),
                            onClick = onSearch,
                        )
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("quickMove"),
                            contentDescription = stringResource(R.string.reader_move_action),
                            onClick = { moveOpen = true },
                        )
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("help"),
                            contentDescription = stringResource(R.string.home_guide),
                            onClick = onGuide,
                        )
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("person"),
                            contentDescription = stringResource(R.string.home_user),
                            onClick = onUser,
                        )
                    },
                )
            },
        ) { topInset ->
            Box(Modifier.fillMaxSize()) {
                // The live sea is recorded as the card backdrop's only source. It stays inside the
                // ScreenFrame body, so the shell's header and dock keep frosting the scrolling
                // content exactly as they do on every other destination.
                Box(
                    Modifier
                        .fillMaxSize()
                        .backdropSource(sceneBackdrop, zIndex = 0f),
                ) {
                    LiveSeaBackground(
                        modifier = Modifier.fillMaxSize(),
                        enabled = state.liveBackgroundEnabled,
                    )
                }
                // No opaque background: the shell paints the ambient canvas behind every screen, and
                // an opaque page colour here would hide it — which is exactly what makes the glass
                // stop reading as glass.
                CompositionLocalProvider(LocalBackdrop provides sceneBackdrop) {
                    OceanCascade {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    top = topInset + geometry.spacing.sm,
                                    bottom = shellInsets.bottom + geometry.spacing.xl,
                                ),
                        ) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = geometry.spacing.xl),
                            ) {
                                HomeLogo(modifier = Modifier.oceanEntrance(1))

                                // The presets are not a list of settings: they are the way back into
                                // the book, so they open on a rule that says so.
                                SectionRule(
                                    label = stringResource(R.string.home_continue),
                                    modifier = Modifier.oceanEntrance(2),
                                )
                                Spacer(Modifier.height(geometry.spacing.md))

                                state.sections.forEachIndexed { index, section ->
                                    PresetCard(
                                        section = section,
                                        onReading = { reading -> onReading(section, reading) },
                                        modifier = Modifier.oceanEntrance(index + 3),
                                    )
                                    Spacer(Modifier.height(geometry.spacing.md))
                                }
                                state.daily?.let { daily ->
                                    VerseOfDayCard(
                                        verse = daily,
                                        onClick = { onVerse(daily) },
                                        modifier = Modifier.oceanEntrance(state.sections.size + 3),
                                    )
                                    Spacer(Modifier.height(geometry.spacing.md))
                                }
                                GlossaryRow(
                                    onClick = onGlossary,
                                    modifier = Modifier.oceanEntrance(state.sections.size + 4),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Home's quick-move: the same atlas the reader opens, jumping straight into the reader
        // at the chosen verse (the reader lands the target below its own floating header).
        val atlas = state.atlas
        if (moveOpen && atlas != null) {
            val start = state.sections.firstOrNull()?.readings?.firstOrNull()?.verse
            QuickMoveSheet(
                atlas = atlas,
                surah = start?.surah ?: 1,
                ayah = start?.ayah ?: 1,
                persian = persian,
                onDismiss = { moveOpen = false },
                onGo = { surah, ayah ->
                    moveOpen = false
                    onOpenVerse(atlas.pageIndexOf(surah, ayah), surah, ayah)
                },
            )
        }
    }
}

/**
 * The presets' opening rule: **khatam · hairline · «ادامه» · boteh**.
 *
 * This is the reader's layer rule (`VerseDivider`) spoken in the page's own scale. Above every
 * layer of the mushaf a rule runs from a khatam at its start to a boteh at its end and carries that
 * layer's name at the end of the line; the front door's sections deserve the same treatment, so
 * «ادامه» is not a label floating over a divider but the line's own caption, closed by the boteh
 * that closes every other rule in the app.
 *
 * The ornament is gold and the label is `textSecondary`: gold is the printer's hand, never the
 * accent, and this rule is not interactive. The whole row is pinned to the layout's direction, so
 * it mirrors by itself in an LTR app.
 */
@Composable
private fun SectionRule(
    label: String,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val home = geometry.home
    val ink = LocalQuranColors.current.mark
    val line = ink.copy(alpha = 0.45f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(home.ruleHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Start: the khatam that opens every rule in this app.
        Canvas(Modifier.size(home.ruleMotif)) {
            khatam(size.width / 2f, size.height / 2f, size.width * 0.44f, ink)
        }
        Canvas(
            Modifier
                .weight(1f)
                .height(home.ruleMotif),
        ) {
            hairline(0f, size.width, size.height / 2f, line, 1.dp.toPx())
        }
        Spacer(Modifier.width(home.ruleLabelGap))
        val base = MaterialTheme.typography.labelSmall.copy(
            fontSize = home.ruleLabelSp.sp,
            letterSpacing = 0.sp,
        )
        Text(
            text = label,
            // The caption follows the text, not the locale: Estedad for a Persian or Arabic
            // label, the app's own label face for a Latin one.
            style = if (isRtlText(label)) base.copy(fontFamily = Estedad) else base,
            color = tokens.textSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.width(home.ruleLabelGap))
        // End: the boteh, the same one that closes a layer's rule on the page.
        Canvas(Modifier.size(home.ruleMotif)) {
            boteh(size.width / 2f, size.height / 2f, size.width * 0.34f, ink)
        }
    }
}

/**
 * One pattern and the verses it was last used on.
 *
 * The card leads with the pattern's **mode mark** — the same `presetAuto` / `recite` glyph the
 * reader saw when they chose it — because "which of these plays by itself" is the first thing a
 * reader needs to know and the last thing a name tells them.
 */
@Composable
private fun PresetCard(
    section: PresetSection,
    onReading: (RecentReading) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val preset = section.preset
    val shape = RoundedCornerShape(geometry.radius.card)

    FrostedSurface(modifier = modifier.fillMaxWidth(), shape = shape) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.sm)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = if (preset.mode.isManual) "recite" else "presetAuto",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.sm,
                    )
                }
                PresetName(preset = preset, modifier = Modifier.weight(1f))
            }

            section.readings.forEachIndexed { index, reading ->
                if (index > 0) {
                    Spacer(Modifier.height(geometry.spacing.sm))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(geometry.glass.hairline)
                            .background(tokens.glassBorder.copy(alpha = 0.6f)),
                    )
                    Spacer(Modifier.height(geometry.spacing.sm))
                } else {
                    Spacer(Modifier.height(geometry.spacing.md))
                }
                ReadingRow(
                    reading = reading,
                    onClick = { onReading(reading) },
                )
            }
        }
    }
}

/**
 * The pattern's name, in the face it was written in.
 *
 * A preset's name is **user data**, and the shipped ones are Persian — so the type follows the
 * text (Estedad) even in an English app. The *direction* deliberately stays the row's: forcing an
 * RTL paragraph inside an LTR card pushed the name to the far edge and left a hole where the tile
 * was, and bidi already shapes the Arabic script and its parentheses correctly on its own.
 */
@Composable
private fun PresetName(preset: Preset, modifier: Modifier = Modifier) {
    val tokens = LocalHawraaTokens.current
    val base = MaterialTheme.typography.titleMedium
    Text(
        text = preset.name,
        style = if (isRtlText(preset.name)) base.copy(fontFamily = Estedad) else base,
        fontWeight = FontWeight.SemiBold,
        color = tokens.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * One verse a pattern stopped on: where it is, the verse itself, and a way in.
 *
 * The verse is a **quotation**, not the page — two lines at reading size on an opaque slip, so a
 * card never pretends to be the mushaf. Tapping opens the sitting's record, which is where the
 * resume lives; a card is for recognising where you were, not for restarting a recitation by
 * accident.
 */
@Composable
private fun ReadingRow(
    reading: RecentReading,
    onClick: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val quran = LocalQuranColors.current
    val home = geometry.home
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val language = LocalConfiguration.current.appLocale().language
    val surahName = if (language == "fa") reading.verse.surahNameFa else reading.verse.surahNameEn
    val shape = RoundedCornerShape(geometry.radius.md)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_reading_${reading.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = listOf(
                    surahName,
                    stringResource(R.string.history_ayah_span, digits(reading.verse.ayah, language)),
                    stringResource(R.string.home_page, digits(reading.verse.page, language)),
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = geometry.spacing.sm),
            )
            Spacer(Modifier.height(geometry.spacing.xs))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(geometry.radius.sm))
                    .background(quran.page)
                    .padding(
                        horizontal = geometry.spacing.md,
                        vertical = geometry.spacing.sm,
                    ),
            ) {
                QuranText(
                    text = reading.verse.textUthmani,
                    letterColor = quran.letter,
                    diacriticColor = quran.diacritic,
                    fontSize = home.recentVerseSizeSp.sp,
                    lineHeight = quranLineHeight(home.recentVerseSizeSp.toInt()),
                    textAlign = TextAlign.Start,
                    maxLines = home.recentVerseLines,
                )
            }
        }
        ChevronIcon(
            pointsLeft = rtl,
            tint = tokens.textTertiary,
            size = geometry.icons.md,
            strokeWidth = geometry.glass.borderWidth,
        )
    }
}

/**
 * «آیهٔ روز» — the day's verse, and a way into it.
 *
 * The pick is deterministic per calendar day ([ir.hawraa.quran.domain.quran.VerseOfDay]), so the
 * card is stable through recomposition and rotation; a prostration verse is never chosen.
 */
@Composable
private fun VerseOfDayCard(
    verse: HomeVerse,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val quran = LocalQuranColors.current
    val home = geometry.home
    val language = LocalConfiguration.current.appLocale().language
    val surahName = if (language == "fa") verse.surahNameFa else verse.surahNameEn
    val shape = RoundedCornerShape(geometry.radius.card)

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_verse_of_day"),
        shape = shape,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.sm)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = "book",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.sm,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_verse_of_day),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.text,
                    )
                    Text(
                        text = stringResource(R.string.home_verse_of_day_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                    )
                }
            }

            Spacer(Modifier.height(geometry.spacing.md))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(geometry.radius.sm))
                    .background(quran.page)
                    .padding(
                        horizontal = geometry.spacing.md,
                        vertical = geometry.spacing.sm,
                    ),
            ) {
                QuranText(
                    text = verse.textUthmani,
                    letterColor = quran.letter,
                    diacriticColor = quran.diacritic,
                    fontSize = home.dailyVerseSizeSp.sp,
                    lineHeight = quranLineHeight(home.dailyVerseSizeSp.toInt()),
                    textAlign = TextAlign.Start,
                    maxLines = home.dailyVerseLines,
                )
            }
            Spacer(Modifier.height(geometry.spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = listOf(
                        surahName,
                        stringResource(R.string.history_ayah_span, digits(verse.ayah, language)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.home_open),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accent,
                )
            }
        }
    }
}

/**
 * The glossary's door — a row, not a card, because it is one destination and says so by shape.
 *
 * The page behind it does not exist yet and says so («به‌زودی»); a button that promises content
 * and then apologises is worse than one that never existed, so the row is honest about being a
 * placeholder for a thing that is coming.
 */
@Composable
private fun GlossaryRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(geometry.radius.lg)

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_glossary"),
        shape = shape,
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
                    .size(geometry.tiles.sm)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(glass.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = "glossary",
                    contentDescription = null,
                    tint = tokens.accent,
                    size = geometry.icons.sm,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_glossary),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.text,
                )
                Text(
                    text = stringResource(R.string.home_glossary_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ChevronIcon(
                pointsLeft = rtl,
                tint = tokens.textTertiary,
                size = geometry.icons.md,
                strokeWidth = geometry.glass.borderWidth,
            )
        }
    }
}

/**
 * A number in the language's own digits.
 *
 * The Persian UI writes ۱۲, the Arabic one ١٢ and the English one 12: sharing a table prints the
 * wrong shapes in two of the three, which is the giveaway of a string table checked in one
 * language only.
 */
private fun digits(value: Int, language: String): String = when (language) {
    "fa" -> value.toPersianDigits()
    "ar" -> value.toArabicDigits()
    else -> value.toString()
}
