package ir.hawraa.quran.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.ChevronIcon
import ir.hawraa.quran.ui.components.DiamondBullet
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.PaletteTile
import ir.hawraa.quran.ui.components.player.WavyProgress
import ir.hawraa.quran.ui.quran.AyahOrnament
import ir.hawraa.quran.ui.quran.BoundarySeparator
import ir.hawraa.quran.ui.quran.BoundaryText
import ir.hawraa.quran.ui.quran.MushafBanner
import ir.hawraa.quran.ui.quran.PageFrame
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.screens.history.CoverageRing
import ir.hawraa.quran.ui.screens.history.smoothCurve
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.QuranColors
import kotlin.math.roundToInt

/**
 * The tutorial's seven illustrations, drawn in Compose from the app's own tokens, faces and
 * scripture renderer — never shipped as bitmaps.
 *
 * That is a deliberate rule (DESIGN.md §10.13): a picture of the light/dark page has to be the
 * real page palette and the real `QuranText` ink layers (letters, diacritics, waqf signs) to make
 * its point, and a PNG would freeze one theme, one density and one language. Drawn, each plate
 * re-themes with the app, speaks the tutorial's language, and stays sharp on any screen. The
 * miniatures reuse the real components wherever a piece of the real UI is the subject —
 * `MushafBanner`, `BoundarySeparator`, `PageFrame`, `AyahOrnament`, `PaletteTile`, `WavyProgress`
 * — so the tour and the app cannot drift apart.
 */
@Composable
internal fun OnboardingPlateView(
    plate: OnboardingPlate,
    index: Int,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val shape = RoundedCornerShape(geometry.radius.card)
    GlassSurface(
        modifier = modifier.fillMaxWidth().testTag("onboarding-plate-$index"),
        shape = shape,
        strong = true,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = geometry.onboarding.plateMinHeight)
                .padding(geometry.onboarding.platePadding),
            contentAlignment = Alignment.Center,
        ) {
            when (plate) {
                OnboardingPlate.SCRIPT -> ScriptPlate()
                OnboardingPlate.PRESETS -> PresetsPlate()
                OnboardingPlate.PAGE -> ReaderPagePlate()
                OnboardingPlate.MOVE -> MovePlate()
                OnboardingPlate.HISTORY -> HistoryPlate()
                OnboardingPlate.PLAYER -> PlayerPlate()
                OnboardingPlate.SETTINGS -> SettingsPlate()
            }
        }
    }
}

// ---- shared miniature helpers -------------------------------------------------------------

@Composable
private fun localeLanguage(): String = LocalConfiguration.current.appLocale().language

private fun digits(value: Int, language: String): String = when (language) {
    "fa" -> value.toPersianDigits()
    "ar" -> value.toArabicDigits()
    else -> value.toString()
}

/** A non-interactive bubble: the tour points at playback, it does not start it. */
@Composable
private fun MiniPlaySeal(
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    icon: String = "play",
    size: Dp = LocalHawraaGeometry.current.onboarding.miniSeal,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) tokens.accent else tokens.glassFill)
            .border(
                BorderStroke(geometry.glass.borderWidth, if (filled) tokens.accent else tokens.glassBorder),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            name = icon,
            contentDescription = null,
            tint = if (filled) tokens.onAccent else tokens.text,
            size = geometry.icons.sm,
        )
    }
}

/**
 * A slip of mushaf paper: always the **light** page palette, even in a dark app theme, because
 * the point of a parchment slip is that scripture sits on paper, not on glass.
 */
@Composable
private fun ParchmentSlip(
    modifier: Modifier = Modifier,
    variant: Boolean = false,
    content: @Composable ColumnScope.(QuranColors) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    HawraaTheme(themeMode = ThemeMode.LIGHT) {
        val quran = LocalQuranColors.current
        val shape = RoundedCornerShape(geometry.radius.sm)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (variant) quran.pageVariant else quran.page)
                .border(geometry.glass.borderWidth, quran.frameEdge, shape)
                .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.sm),
            content = { content(quran) },
        )
    }
}

// ---- page 1: the script -------------------------------------------------------------------

@Composable
private fun ScriptPlate() {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val language = localeLanguage()
    val verse = stringResource(R.string.onboarding_verse_text)
    val reference = stringResource(R.string.onboarding_verse_ref, digits(28, language))
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(onboarding.miniGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            MiniMushafPage(
                mode = ThemeMode.LIGHT,
                verse = verse,
                reference = reference,
                label = stringResource(R.string.onboarding_light),
                modifier = Modifier.weight(1f),
            )
            MiniMushafPage(
                mode = ThemeMode.DARK,
                verse = verse,
                reference = reference,
                label = stringResource(R.string.onboarding_dark),
                modifier = Modifier.weight(1f),
            )
        }
        InkLegend()
    }
}

/** One miniature mushaf page, rendered inside its own theme so light and dark sit side by side. */
@Composable
private fun MiniMushafPage(
    mode: ThemeMode,
    verse: String,
    reference: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val outerTokens = LocalHawraaTokens.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        HawraaTheme(themeMode = mode) {
            val quran = LocalQuranColors.current
            val shape = RoundedCornerShape(geometry.radius.md)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(quran.page)
                    .border(geometry.glass.borderWidth, quran.frameEdge, shape)
                    .padding(onboarding.miniPagePadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = reference,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
                    color = quran.mark,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(geometry.spacing.xs))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(geometry.glass.hairline)
                        .background(quran.hairline),
                )
                Spacer(Modifier.height(geometry.spacing.sm))
                QuranText(
                    text = verse,
                    letterColor = quran.letter,
                    diacriticColor = quran.diacritic,
                    fontSize = onboarding.miniVerseSp.sp,
                    lineHeight = quranLineHeight(onboarding.miniVerseSp.roundToInt()),
                    textAlign = TextAlign.Center,
                    maxLines = 8,
                )
                Spacer(Modifier.height(geometry.spacing.xs))
                AyahOrnament(size = onboarding.miniSeal, number = 28)
            }
        }
        Spacer(Modifier.height(geometry.spacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = outerTokens.textSecondary,
        )
    }
}

/**
 * The ink legend: letters, diacritics and the three waqf meanings in the colours they actually
 * print in. It sits on a parchment strip so the inks are shown on the surface they were chosen
 * for, in either app theme.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InkLegend() {
    val geometry = LocalHawraaGeometry.current
    HawraaTheme(themeMode = ThemeMode.LIGHT) {
        val quran = LocalQuranColors.current
        val shape = RoundedCornerShape(geometry.radius.md)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(quran.pageVariant)
                .border(geometry.glass.borderWidth, quran.frameEdge, shape)
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            LegendItem(
                label = stringResource(R.string.onboarding_legend_letters),
                ink = quran.letter,
                textColor = quran.translation,
            )
            LegendItem(
                label = stringResource(R.string.onboarding_legend_marks),
                ink = quran.diacritic,
                textColor = quran.translation,
            )
            LegendItem(
                label = stringResource(R.string.onboarding_legend_stop),
                ink = quran.waqfStop,
                textColor = quran.translation,
            )
            LegendItem(
                label = stringResource(R.string.onboarding_legend_continue),
                ink = quran.waqfContinue,
                textColor = quran.translation,
            )
            LegendItem(
                label = stringResource(R.string.onboarding_legend_open),
                ink = quran.waqfOpen,
                textColor = quran.translation,
            )
        }
    }
}

@Composable
private fun LegendItem(label: String, ink: Color, textColor: Color) {
    val geometry = LocalHawraaGeometry.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(geometry.onboarding.dot)
                .clip(CircleShape)
                .background(ink),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
        )
    }
}

// ---- page 2: presets & arrangement --------------------------------------------------------

@Composable
private fun PresetsPlate() {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val language = localeLanguage()
    val shape = RoundedCornerShape(geometry.radius.lg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape)
            .padding(geometry.spacing.md),
        verticalArrangement = Arrangement.spacedBy(onboarding.miniGap),
    ) {
        // The pattern's own header: its mode mark, its name and the one filled play bubble.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(onboarding.miniTile)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(glass.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = "presetAuto",
                    contentDescription = null,
                    tint = tokens.accent,
                    size = geometry.icons.sm,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.onboarding_plate_preset_name),
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.onboarding_plate_preset_auto),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                )
            }
            MiniPlaySeal(filled = true)
        }

        // Step 1 — the verse.
        PresetStep(
            number = digits(1, language),
            stepLabel = stringResource(R.string.onboarding_plate_preset_step_verse),
        ) {
            ParchmentSlip { quran ->
                QuranText(
                    text = stringResource(R.string.onboarding_plate_preset_verse),
                    letterColor = quran.letter,
                    diacriticColor = quran.diacritic,
                    fontSize = 15.sp,
                    lineHeight = quranLineHeight(15),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }

        // Step 2 — the first translation.
        PresetStep(
            number = digits(2, language),
            stepLabel = stringResource(R.string.onboarding_plate_preset_step_translation) +
                " · " + stringResource(R.string.onboarding_plate_preset_layer_1),
        ) {
            ParchmentSlip(variant = true) { quran ->
                Text(
                    text = stringResource(R.string.onboarding_plate_preset_translation_1),
                    style = MaterialTheme.typography.bodySmall,
                    color = quran.translation,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Step 3 — the second translation, in its own layer.
        PresetStep(
            number = digits(3, language),
            stepLabel = stringResource(R.string.onboarding_plate_preset_step_translation) +
                " · " + stringResource(R.string.onboarding_plate_preset_layer_2),
        ) {
            ParchmentSlip(variant = true) { quran ->
                Text(
                    text = stringResource(R.string.onboarding_plate_preset_translation_2),
                    style = MaterialTheme.typography.bodySmall,
                    color = quran.translation,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // The promise the page body makes, stated once inside the plate.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            Icon(
                name = "queue",
                contentDescription = null,
                tint = tokens.accentTeal,
                size = geometry.icons.sm,
            )
            Text(
                text = stringResource(R.string.onboarding_plate_preset_caption),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
            )
        }
    }
}

@Composable
private fun PresetStep(
    number: String,
    stepLabel: String,
    content: @Composable () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(geometry.onboarding.miniSeal)
                .clip(CircleShape)
                .background(tokens.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = tokens.onAccent,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
        ) {
            Text(
                text = stepLabel,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            content()
        }
        MiniPlaySeal()
    }
}

// ---- page 3: the reading page -------------------------------------------------------------

@Composable
private fun ReaderPagePlate() {
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val onboarding = geometry.onboarding
    val quran = LocalQuranColors.current
    val language = localeLanguage()
    val pageShape = RoundedCornerShape(geometry.radius.lg)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(pageShape)
            .background(quran.page)
            .border(geometry.glass.borderWidth, quran.frameEdge, pageShape),
    ) {
        PageFrame(Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.md),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            // Surah division: the real tazhib cartouche.
            MushafBanner(
                surahNumber = 1,
                surahName = stringResource(R.string.onboarding_plate_reader_surah_name),
                juz = 1,
            )
            // Juz/hizb division: the real page-boundary rule, carrying its juz and hizb context.
            BoundarySeparator(
                text = BoundaryText(
                    from = stringResource(R.string.marker_page, digits(1, language)),
                    to = stringResource(R.string.marker_page, digits(2, language)),
                    context = stringResource(R.string.banner_juz, digits(1, language)) +
                        " · " + stringResource(R.string.label_hizb, digits(1, language)),
                ),
            )
            // One verse unit: the Arabic frame with its ayah rosette and play seal, then the
            // translation pane under its own layer rule.
            val verseShape = RoundedCornerShape(geometry.radius.lg)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(verseShape)
                    .border(reader.frameStroke, quran.frameEdge, verseShape)
                    .padding(
                        horizontal = reader.verseFramePaddingH,
                        vertical = reader.verseFramePaddingV,
                    ),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    QuranText(
                        text = stringResource(R.string.onboarding_plate_reader_verse),
                        letterColor = quran.letter,
                        diacriticColor = quran.diacritic,
                        fontSize = 18.sp,
                        lineHeight = quranLineHeight(18),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
                    ) {
                        AyahOrnament(size = onboarding.miniSeal, number = 1)
                        MiniPlaySeal()
                    }
                }
                LayerRule(label = stringResource(R.string.onboarding_plate_reader_layer))
                val paneShape = RoundedCornerShape(geometry.radius.md)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(paneShape)
                        .background(quran.pageVariant)
                        .border(reader.frameStroke, quran.frameEdge, paneShape)
                        .padding(
                            horizontal = reader.panePaddingH,
                            vertical = reader.panePaddingV,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_plate_reader_translation),
                        style = MaterialTheme.typography.bodySmall,
                        color = quran.translation,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MiniPlaySeal()
                }
            }
        }
    }
}

/** The layer rule above a pane: hairline, a gold diamond, the layer's name, hairline. */
@Composable
private fun LayerRule(label: String) {
    val geometry = LocalHawraaGeometry.current
    val quran = LocalQuranColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(geometry.glass.hairline)
                .background(quran.hairline),
        )
        DiamondBullet(tint = quran.mark, size = geometry.onboarding.bulletDot)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
            color = quran.mark,
            maxLines = 1,
        )
        Box(
            Modifier
                .weight(1f)
                .height(geometry.glass.hairline)
                .background(quran.hairline),
        )
    }
}

// ---- page 4: quick move -------------------------------------------------------------------

@Composable
private fun MovePlate() {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val language = localeLanguage()
    val shape = RoundedCornerShape(geometry.radius.lg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape)
            .padding(geometry.spacing.md),
        verticalArrangement = Arrangement.spacedBy(onboarding.miniGap),
    ) {
        // Header: glyph, title, close.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Icon(
                name = "quickMove",
                contentDescription = null,
                tint = tokens.accent,
                size = geometry.icons.md,
            )
            Text(
                text = stringResource(R.string.reader_move_title),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.text,
                modifier = Modifier.weight(1f),
            )
            Icon(
                name = "close",
                contentDescription = null,
                tint = tokens.textTertiary,
                size = geometry.icons.sm,
            )
        }

        // The command line with a query already understood, its accent border saying "focused".
        val fieldShape = RoundedCornerShape(geometry.radius.pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(onboarding.miniFieldHeight)
                .clip(fieldShape)
                .background(tokens.canvasBase.copy(alpha = 0.5f))
                .border(
                    geometry.glass.borderWidth,
                    tokens.accent.copy(alpha = 0.7f),
                    fieldShape,
                )
                .padding(start = geometry.spacing.md, end = geometry.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Icon(
                name = "search",
                contentDescription = null,
                tint = tokens.text,
                size = geometry.icons.sm,
            )
            Text(
                text = stringResource(R.string.onboarding_plate_move_query),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = Estedad),
                color = tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                name = "close",
                contentDescription = null,
                tint = tokens.textTertiary,
                size = geometry.icons.xs,
            )
        }

        // What the command line understood, stated live under the field — the same line the real
        // sheet prints before anything is committed.
        Text(
            text = stringResource(R.string.onboarding_plate_move_resolved),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
            color = tokens.textSecondary,
        )

        // The forms the command line accepts, as example pills.
        MoveExamples()

        MoveTabsMock()
        AtlasMock(Modifier.fillMaxWidth().height(onboarding.miniAtlasHeight))

        // Four live coordinates, in the atlas' own order: surah · juz · hizb · page.
        Row(modifier = Modifier.fillMaxWidth()) {
            MoveCoordinate(
                text = stringResource(R.string.onboarding_plate_move_surah),
                modifier = Modifier.weight(1f),
            )
            MoveCoordinate(
                text = stringResource(R.string.onboarding_plate_move_juz, digits(15, language)),
                modifier = Modifier.weight(1f),
            )
            MoveCoordinate(
                text = stringResource(R.string.onboarding_plate_move_hizb, digits(30, language)),
                modifier = Modifier.weight(1f),
            )
            MoveCoordinate(
                text = stringResource(R.string.onboarding_plate_move_page, digits(293, language)),
                modifier = Modifier.weight(1f),
            )
        }

        // The one action, naming its destination.
        val goShape = RoundedCornerShape(geometry.radius.pill)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(onboarding.miniGoHeight)
                .clip(goShape)
                .background(tokens.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.reader_move_go, digits(293, language)),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                fontWeight = FontWeight.SemiBold,
                color = tokens.onAccent,
                maxLines = 1,
            )
        }
    }
}

/** The query forms the command line understands, drawn as outlined example pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveExamples() {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shape = RoundedCornerShape(geometry.radius.pill)
    val examples = listOf(
        R.string.onboarding_plate_move_example_1,
        R.string.onboarding_plate_move_example_2,
        R.string.onboarding_plate_move_example_3,
        R.string.onboarding_plate_move_example_4,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        examples.forEach { label ->
            Box(
                modifier = Modifier
                    .clip(shape)
                    .border(geometry.glass.borderWidth, tokens.glassBorder, shape)
                    .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xxs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
                    color = tokens.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MoveTabsMock() {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.pill)
    val tabs = listOf(
        stringResource(R.string.reader_move_tab_map),
        stringResource(R.string.reader_move_tab_surahs),
        stringResource(R.string.reader_move_tab_pages),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape)
            .padding(geometry.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, label ->
            val selected = index == 0
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) tokens.onAccent else tokens.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (selected) tokens.accent else Color.Transparent)
                    .padding(vertical = geometry.spacing.xs),
            )
        }
    }
}

@Composable
private fun MoveCoordinate(text: String, modifier: Modifier = Modifier) {
    val tokens = LocalHawraaTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = tokens.text,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * The atlas, drawn as a picture rather than a control: three true-scale-style bands (surahs, juz,
 * hizb), a page ruler, and the khatam-topped needle. The spans are illustrative proportions — the
 * real atlas is built from the mushaf index — but the rhythm (surah tallest, hizb thinnest) is
 * the real map's.
 */
@Composable
private fun AtlasMock(modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val atlas = geometry.atlas
    val onboarding = geometry.onboarding
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bandColor = tokens.text
    val trackColor = tokens.textTertiary
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val gap = onboarding.atlasBandGap.toPx()
        val surahH = atlas.surahBand.toPx()
        val juzH = atlas.juzBand.toPx()
        val hizbH = atlas.hizbBand.toPx()
        val rulerH = atlas.ruler.toPx()
        val total = surahH + juzH + hizbH + rulerH + gap * 3
        var y = ((h - total) / 2f).coerceAtLeast(0f)

        val surahSpans = listOf(0.09f, 0.13f, 0.11f, 0.16f, 0.10f, 0.12f, 0.09f, 0.20f)
        val juzSpans = listOf(0.08f, 0.12f, 0.10f, 0.14f, 0.11f, 0.13f, 0.09f, 0.23f)
        val hizbSpans = listOf(
            0.05f, 0.06f, 0.07f, 0.05f, 0.08f, 0.06f, 0.07f, 0.05f,
            0.06f, 0.07f, 0.05f, 0.08f, 0.06f, 0.07f, 0.05f, 0.07f,
        )
        drawBand(y, surahH, surahSpans, bandColor.copy(alpha = 0.46f), trackColor.copy(alpha = 0.12f), gap, rtl)
        y += surahH + gap
        drawBand(y, juzH, juzSpans, bandColor.copy(alpha = 0.34f), trackColor.copy(alpha = 0.10f), gap, rtl)
        y += juzH + gap
        drawBand(y, hizbH, hizbSpans, bandColor.copy(alpha = 0.26f), trackColor.copy(alpha = 0.08f), gap, rtl)
        y += hizbH + gap

        // Page ruler: a hairline with a tick every twelfth of the book.
        val rulerY = y + rulerH / 2f
        drawLine(
            color = trackColor.copy(alpha = 0.55f),
            start = Offset(0f, rulerY),
            end = Offset(w, rulerY),
            strokeWidth = 1.dp.toPx(),
        )
        val ticks = 24
        for (i in 0..ticks) {
            val x = w * i / ticks
            val tickH = if (i % 6 == 0) rulerH else rulerH * 0.5f
            drawLine(
                color = trackColor.copy(alpha = 0.6f),
                start = Offset(x, rulerY - tickH / 2f),
                end = Offset(x, rulerY + tickH / 2f),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // The needle: halo, hairline, khatam knot.
        val fraction = 0.55f
        val needleX = if (rtl) w * (1f - fraction) else w * fraction
        drawCircle(
            color = tokens.accent.copy(alpha = 0.16f),
            radius = atlas.halo.toPx(),
            center = Offset(needleX, rulerY),
        )
        drawLine(
            color = tokens.accent,
            start = Offset(needleX, y - rulerH),
            end = Offset(needleX, rulerY),
            strokeWidth = atlas.needle.toPx(),
        )
        val knot = onboarding.atlasKnot.toPx() / 2f
        val top = y - rulerH - hizbH - gap
        val knotPath = Path().apply {
            moveTo(needleX, top - knot)
            lineTo(needleX + knot, top)
            lineTo(needleX, top + knot)
            lineTo(needleX - knot, top)
            close()
        }
        drawPath(knotPath, tokens.accent)
    }
}

private fun DrawScope.drawBand(
    y: Float,
    height: Float,
    spans: List<Float>,
    color: Color,
    track: Color,
    gap: Float,
    rtl: Boolean,
) {
    val w = size.width
    val radius = CornerRadius(height / 2f, height / 2f)
    drawRoundRect(
        color = track,
        topLeft = Offset(0f, y),
        size = Size(w, height),
        cornerRadius = radius,
    )
    val ordered = if (rtl) spans.reversed() else spans
    var x = 0f
    ordered.forEachIndexed { index, fraction ->
        val spanW = w * fraction
        val left = x + if (index == 0) 0f else gap / 2f
        val right = x + spanW - if (index == ordered.lastIndex) 0f else gap / 2f
        if (right > left) {
            drawRoundRect(
                color = color,
                topLeft = Offset(left, y),
                size = Size(right - left, height),
                cornerRadius = radius,
            )
        }
        x += spanW
    }
}

// ---- page 5: history ----------------------------------------------------------------------

@Composable
private fun HistoryPlate() {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val language = localeLanguage()
    val surah = stringResource(R.string.onboarding_plate_history_surah)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(onboarding.miniGap),
    ) {
        // The Voyage's own header: insights tile, title and overline.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(onboarding.miniTile)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(glass.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = "insights",
                    contentDescription = null,
                    tint = tokens.accent,
                    size = geometry.icons.sm,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.history_stats_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.history_stats_overline),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Hero: total time and the share of the Quran covered, the Voyage's opening card.
        val heroShape = RoundedCornerShape(geometry.radius.lg)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .background(glass.glassFill)
                .border(geometry.glass.borderWidth, glass.glassBorder, heroShape)
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.onboarding_plate_history_time_value),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = tokens.accent,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.user_stat_time),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                )
            }
            CoverageRing(
                fraction = 0.62f,
                centerText = stringResource(R.string.onboarding_plate_history_coverage_value),
            )
        }

        // Three quiet facts from the same card: active days, streak, best day.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            HistoryFact(
                value = digits(42, language),
                label = stringResource(R.string.stats_active_days),
                modifier = Modifier.weight(1f),
            )
            HistoryFact(
                value = stringResource(R.string.onboarding_plate_history_streak_value),
                label = stringResource(R.string.stats_streak),
                modifier = Modifier.weight(1f),
            )
            HistoryFact(
                value = stringResource(R.string.onboarding_plate_history_best_value),
                label = stringResource(R.string.stats_best_day),
                modifier = Modifier.weight(1f),
            )
        }

        // The tide: the Voyage's first instrument, twelve weeks of reading as one swell.
        Column(verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs)) {
            Text(
                text = stringResource(R.string.stats_tide_title),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
            )
            HistoryTide(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(onboarding.historyTideHeight),
            )
        }

        // Today — an automatic pattern's sitting, the record every statistic is built from.
        Text(
            text = stringResource(R.string.onboarding_plate_history_today),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
        )
        HistoryEntry(
            icon = "presetAuto",
            preset = stringResource(R.string.onboarding_plate_history_preset_auto),
            row = stringResource(
                R.string.onboarding_plate_history_row,
                surah,
                digits(6, language),
                digits(3, language),
            ),
            chip = stringResource(R.string.onboarding_plate_history_chip_auto),
        )
    }
}

@Composable
private fun HistoryFact(value: String, label: String, modifier: Modifier = Modifier) {
    val tokens = LocalHawraaTokens.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tokens.accent,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A miniature twelve-week swell: the same tide the Voyage opens with, without axes. */
@Composable
private fun HistoryTide(modifier: Modifier = Modifier) {
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val values = listOf(
        0.15f, 0.35f, 0.22f, 0.60f, 0.45f, 0.82f, 0.30f,
        0.55f, 0.90f, 0.40f, 0.70f, 0.50f, 0.28f, 0.64f,
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val points = values.mapIndexed { index, value ->
            val fraction = index.toFloat() / (values.size - 1)
            val x = if (rtl) w * (1f - fraction) else w * fraction
            Offset(x, h * 0.88f - h * 0.76f * value)
        }
        drawPath(
            path = smoothCurve(points),
            color = tokens.accent,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        // The sealed day in gold and the latest day in the accent.
        drawCircle(color = glass.mark, radius = 2.4.dp.toPx(), center = points[8])
        drawCircle(color = tokens.accent, radius = 2.dp.toPx(), center = points.last())
    }
}

@Composable
private fun HistoryEntry(icon: String, preset: String, row: String, chip: String) {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.lg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape)
            .padding(onboarding.miniRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(onboarding.miniTile)
                .clip(RoundedCornerShape(geometry.radius.tile))
                .background(glass.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                name = icon,
                contentDescription = null,
                tint = tokens.accent,
                size = geometry.icons.sm,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = preset,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = chip,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(geometry.radius.pill))
                .background(tokens.glassFill)
                .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xxs),
        )
    }
}

// ---- page 6: the player -------------------------------------------------------------------

@Composable
private fun PlayerPlate() {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        PlayerShot()
        PlayerFeatureStrip()
        MiniPlayerCapsule()
        Text(
            text = stringResource(R.string.onboarding_plate_player_mini),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The full player in miniature: the opaque reading card (zen and close bubbles, surah and rosette,
 * verse, translation layer and translation) over the player's canvas, then the wavy scrubber,
 * transport, the ambient bed with its own wave slider, and the sound chips. Drawn from the real
 * palette and wave component, so it re-themes with the app.
 */
@Composable
private fun PlayerShot() {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val quran = LocalQuranColors.current
    val language = localeLanguage()
    val shotShape = RoundedCornerShape(geometry.radius.lg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shotShape)
            .background(glass.canvas)
            .border(geometry.glass.borderWidth, glass.glassBorder, shotShape)
            .padding(onboarding.playerShotPadding),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        // The featured verse card — the one surface in the player that is opaque page, not glass.
        val cardShape = RoundedCornerShape(geometry.radius.xl)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(quran.page)
                .border(geometry.glass.borderWidth, quran.frameEdge, cardShape)
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
            ) {
                CardBubble(icon = "zen", quran = quran, size = onboarding.playerBubble)
                CardBubble(icon = "close", quran = quran, size = onboarding.playerBubble)
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.onboarding_plate_player_surah),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                    color = quran.letter,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(geometry.spacing.xxs))
                AyahOrnament(size = onboarding.miniSeal, number = 3)
            }
            QuranText(
                text = stringResource(R.string.onboarding_plate_reader_verse),
                letterColor = quran.letter,
                diacriticColor = quran.diacritic,
                fontSize = onboarding.playerVerseSp.sp,
                lineHeight = quranLineHeight(onboarding.playerVerseSp.roundToInt()),
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(geometry.glass.hairline)
                    .background(quran.hairline),
            )
            Text(
                text = stringResource(R.string.onboarding_plate_reader_translation),
                style = MaterialTheme.typography.bodySmall,
                color = quran.translation,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // The wavy scrubber and the transport, on the player's canvas.
        WavyProgress(
            progress = 0.34f,
            isPlaying = false,
            modifier = Modifier.fillMaxWidth(),
            waveSeed = "player-plate",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            MiniPlaySeal(icon = "previous", size = onboarding.playerBubble)
            Spacer(Modifier.width(geometry.spacing.lg))
            MiniPlaySeal(icon = "pause", filled = true, size = onboarding.playerPlay)
            Spacer(Modifier.width(geometry.spacing.lg))
            MiniPlaySeal(icon = "next", size = onboarding.playerBubble)
        }

        // The ambient bed's name and level, on the player's canvas.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            Icon(
                name = "music",
                contentDescription = null,
                tint = tokens.textSecondary,
                size = geometry.icons.sm,
            )
            Text(
                text = stringResource(R.string.tone_forest),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.text,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = digits(35, language) + "%",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = tokens.textSecondary,
                maxLines = 1,
            )
        }

        // The sound chips: speed, sound enhancement and the page download, one equal row so no
        // label can squeeze its neighbour at any text length or direction.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            PlayerChip(
                label = PlaybackSpeed.ONE_AND_QUARTER.label(persian = language == "fa"),
                modifier = Modifier.weight(1f),
            )
            PlayerChip(
                label = stringResource(R.string.player_enhancer_short),
                icon = "enhancer",
                highlighted = true,
                modifier = Modifier.weight(1f),
            )
            PlayerChip(
                label = stringResource(R.string.onboarding_plate_player_download),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CardBubble(icon: String, quran: QuranColors, size: Dp) {
    val geometry = LocalHawraaGeometry.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(quran.pageVariant)
            .border(geometry.glass.borderWidth, quran.frameEdge, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            name = icon,
            contentDescription = null,
            tint = quran.letterMuted,
            size = geometry.icons.xs,
        )
    }
}

@Composable
private fun PlayerChip(
    label: String,
    modifier: Modifier = Modifier,
    icon: String? = null,
    highlighted: Boolean = false,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.pill)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (highlighted) glass.glassFillStrong else tokens.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape)
            .padding(horizontal = geometry.spacing.xs, vertical = geometry.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                name = icon,
                contentDescription = null,
                tint = tokens.text,
                size = geometry.icons.xs,
            )
            Spacer(Modifier.width(geometry.spacing.xxs))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Names the three player features the plate draws: zen, the ambient bed and sound enhancement. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerFeatureStrip() {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = geometry.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
    ) {
        PlayerFeature(icon = "zen", label = stringResource(R.string.player_zen_enter))
        PlayerFeature(icon = "music", label = stringResource(R.string.player_tone_title))
        PlayerFeature(icon = "enhancer", label = stringResource(R.string.player_enhancer_title))
    }
}

@Composable
private fun PlayerFeature(icon: String, label: String) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        Icon(
            name = icon,
            contentDescription = null,
            tint = tokens.accent,
            size = geometry.icons.xs,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            maxLines = 1,
        )
    }
}

/** The dock's mini-player row: palette tile, surah and verse, wave, pause and the three bubbles. */
@Composable
private fun MiniPlayerCapsule() {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val language = localeLanguage()
    val shape = RoundedCornerShape(geometry.radius.lg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.glassFillStrong)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape)
            .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        PaletteTile(
            seedKey = "1",
            number = digits(1, language),
            size = onboarding.miniTile,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.onboarding_plate_player_surah),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.onboarding_plate_player_subtitle,
                    digits(3, language),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MiniPlaySeal(icon = "pause", filled = true, size = onboarding.playerPlay)
        MiniPlaySeal(icon = "playUntil", size = onboarding.playerBubble)
        MiniPlaySeal(icon = "preset", size = onboarding.playerBubble)
        MiniPlaySeal(icon = "close", size = onboarding.playerBubble)
    }
}

// ---- page 7: settings ---------------------------------------------------------------------

@Composable
private fun SettingsPlate() {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.lg)
    val rows = listOf(
        SettingRowData(
            icon = "contrast",
            label = stringResource(R.string.settings_appearance_language),
            value = stringResource(R.string.onboarding_plate_settings_dark),
        ),
        SettingRowData(
            icon = "sparkle",
            label = stringResource(R.string.settings_live_background),
            value = null,
        ),
        SettingRowData(
            icon = "playlist",
            label = stringResource(R.string.settings_manage_presets),
            value = null,
        ),
        SettingRowData(
            icon = "book",
            label = stringResource(R.string.settings_app_guide),
            value = null,
        ),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape),
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = geometry.spacing.md)
                        .height(geometry.glass.hairline)
                        .background(glass.glassBorder.copy(alpha = 0.5f)),
                )
            }
            SettingRow(row)
        }
    }
}

private data class SettingRowData(val icon: String, val label: String, val value: String?)

@Composable
private fun SettingRow(row: SettingRowData) {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = geometry.spacing.md, vertical = onboarding.miniRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(onboarding.miniTile)
                .clip(RoundedCornerShape(geometry.radius.tile))
                .background(glass.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                name = row.icon,
                contentDescription = null,
                tint = tokens.accent,
                size = geometry.icons.sm,
            )
        }
        Text(
            text = row.label,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.text,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        row.value?.let { value ->
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
                maxLines = 1,
                modifier = Modifier.widthIn(max = onboarding.settingsValueMax),
            )
        }
        ChevronIcon(
            pointsLeft = rtl,
            tint = tokens.textTertiary,
            size = geometry.icons.md,
        )
    }
}
