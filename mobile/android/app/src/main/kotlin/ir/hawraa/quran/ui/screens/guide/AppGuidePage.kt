package ir.hawraa.quran.ui.screens.guide

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.components.ChevronIcon
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.oceanEntrance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The app guide: a quick-start walkthrough followed by deep, practical chapters and real captures
 * (or styled placeholders where a new capture is pending).
 *
 * The page is ordered the way a reader meets Hawraa — sixty-second Quick Start first, then Home,
 * the Mushaf page, Recitation Presets, the Full Player & Zen Mode, Quick Move, History, Audio &
 * Downloads, and Settings. Chips jump cleanly via [BringIntoViewRequester] without hiding content.
 */
@Composable
internal fun AppGuidePage(language: GuideLanguage) {
    val geometry = LocalHawraaGeometry.current
    val guide = geometry.guide
    val scope = rememberCoroutineScope()
    val requesters = GuideAppContent.categories.map { remember { BringIntoViewRequester() } }
    var entrance = 0

    GuideAppIntro(language = language, modifier = Modifier.oceanEntrance(entrance++))

    Spacer(Modifier.height(geometry.spacing.md))
    ChapterIndex(
        language = language,
        modifier = Modifier.oceanEntrance(entrance++),
        onChapter = { index -> scope.launch { requesters[index].bringIntoView() } },
    )

    GuideAppContent.categories.forEachIndexed { index, category ->
        Spacer(Modifier.height(guide.chapterGap))
        AppGuideChapter(
            index = index,
            category = category,
            language = language,
            modifier = Modifier
                .bringIntoViewRequester(requesters[index])
                .oceanEntrance(entrance++),
        )
    }
}

/**
 * One chapter: its header and its item cards.
 *
 * Split out of [AppGuidePage] so screenshot tests can render any single chapter at full length.
 */
@Composable
internal fun AppGuideChapter(
    index: Int,
    category: GuideAppCategory,
    language: GuideLanguage,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    var entrance = 0
    Column(modifier = modifier.fillMaxWidth()) {
        ChapterHeader(
            index = index,
            category = category,
            language = language,
            modifier = Modifier.oceanEntrance(entrance++),
        )
        category.items.forEach { item ->
            Spacer(Modifier.height(geometry.spacing.md))
            GuideItemCard(
                item = item,
                language = language,
                modifier = Modifier.oceanEntrance(entrance++),
            )
        }
    }
}

/** The guide's lead-in card: warm orientation and an invitation to start quickly. */
@Composable
private fun GuideAppIntro(language: GuideLanguage, modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("guide-app-intro"),
        shape = RoundedCornerShape(geometry.radius.card),
        strong = true,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.lg),
        ) {
            Text(
                text = GuideAppContent.subtitle.text(language),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
        }
    }
}

/**
 * The chapter index: one chip per chapter, wrapping cleanly across the page so every destination
 * is reachable in one tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChapterIndex(
    language: GuideLanguage,
    onChapter: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val guide = geometry.guide
    val shape = RoundedCornerShape(geometry.radius.pill)

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(guide.chipGap),
        verticalArrangement = Arrangement.spacedBy(guide.chipGap),
    ) {
        GuideAppContent.categories.forEachIndexed { index, category ->
            Row(
                modifier = Modifier
                    .height(guide.chipHeight)
                    .clip(shape)
                    .background(tokens.glassFill)
                    .clickable { onChapter(index) }
                    .testTag("guide-chapter-${category.key}")
                    .padding(horizontal = geometry.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                Text(
                    text = digits(index + 1, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accent,
                )
                Text(
                    text = category.title.text(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.text,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * A chapter's opening card: glyph on an accent-soft tile, chapter title, index ("۲ / ۹") and the
 * opening promise of what this chapter unlocks.
 */
@Composable
private fun ChapterHeader(
    index: Int,
    category: GuideAppCategory,
    language: GuideLanguage,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("guide-section-${category.key}"),
        shape = RoundedCornerShape(geometry.radius.card),
        strong = true,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.lg),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.md)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = category.icon,
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.lg,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = category.title.text(language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.text,
                    )
                    Text(
                        text = "${digits(index + 1, language)} / " +
                            digits(GuideAppContent.categories.size, language),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary,
                    )
                }
            }
            Spacer(Modifier.height(geometry.spacing.sm))
            Text(
                text = category.intro.text(language),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
        }
    }
}

/**
 * One documented feature or workflow step: optional step/tag eyebrow, title, clear prose,
 * scannable bullets, optional visual recipe flow, optional tip callout, and screenshot plate or
 * deliberate placeholder.
 */
@Composable
private fun GuideItemCard(
    item: GuideAppItem,
    language: GuideLanguage,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val guide = geometry.guide
    val quran = LocalQuranColors.current
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(geometry.radius.card),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.lg),
        ) {
            item.badge?.let { badge ->
                Text(
                    text = badge.text(language),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accent,
                )
                Spacer(Modifier.height(geometry.spacing.xs))
            }
            Text(
                text = item.title.text(language),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.text,
            )
            Spacer(Modifier.height(geometry.spacing.sm))
            Text(
                text = item.body.text(language),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
            if (item.recipe.isNotEmpty()) {
                Spacer(Modifier.height(geometry.spacing.md))
                RecipeStrip(steps = item.recipe, language = language)
            }
            item.bullets.forEach { bullet ->
                Spacer(Modifier.height(geometry.spacing.sm))
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier
                            .padding(top = geometry.spacing.sm)
                            .size(guide.bulletMark)
                            .background(tokens.accent, RoundedCornerShape(geometry.radius.pill)),
                    )
                    Spacer(Modifier.width(geometry.spacing.sm))
                    Text(
                        text = bullet.text(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item.tip?.let { tip ->
                Spacer(Modifier.height(geometry.spacing.md))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(geometry.radius.md))
                        .background(glass.accentSoft)
                        .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    Icon(
                        name = "sparkle",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.sm,
                        modifier = Modifier.padding(top = geometry.spacing.xxs),
                    )
                    Text(
                        text = tip.text(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.text,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item.shot?.let { shot ->
                Spacer(Modifier.height(geometry.spacing.md))
                ShotPlate(shot = shot, language = language, pageColor = quran.page)
            }
        }
    }
}

/** Visualizes an ordered step recipe (e.g. Verse ×3 -> Pause -> Translation) inline on a card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeStrip(
    steps: List<LocalizedText>,
    language: GuideLanguage,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tileShape = RoundedCornerShape(geometry.radius.sm)

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        steps.forEachIndexed { index, step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(tileShape)
                        .background(tokens.glassFill)
                        .border(geometry.glass.borderWidth, tokens.glassBorder, tileShape)
                        .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xs),
                ) {
                    Text(
                        text = step.text(language),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.text,
                    )
                }
                if (index < steps.lastIndex) {
                    Spacer(Modifier.width(geometry.spacing.xs))
                    ChevronIcon(
                        pointsLeft = rtl,
                        tint = tokens.accent,
                        size = geometry.icons.xs,
                    )
                }
            }
        }
    }
}

/**
 * The capture itself — or an intentional, styled screenshot placeholder when the asset for [shot]
 * is still pending capture.
 */
@Composable
private fun ShotPlate(
    shot: GuideShot,
    language: GuideLanguage,
    pageColor: Color,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val guide = geometry.guide
    val image = rememberGuideShot(shot.key, language)
    val shape = RoundedCornerShape(geometry.radius.md)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = geometry.maxContentWidth)
                .aspectRatio(guide.shotAspect)
                .clip(shape)
                .background(pageColor)
                .then(
                    if (image != null) {
                        Modifier.border(
                            BorderStroke(geometry.glass.borderWidth, tokens.glassBorder),
                            shape,
                        )
                    } else {
                        Modifier.drawBehind {
                            val strokeWidth = geometry.glass.borderWidth.toPx()
                            val dash = geometry.spacing.sm.toPx()
                            val gap = geometry.spacing.xs.toPx()
                            val corner = geometry.radius.md.toPx()
                            drawRoundRect(
                                color = tokens.accent.copy(alpha = 0.45f),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(
                                    width = strokeWidth,
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(dash, gap),
                                        0f,
                                    ),
                                ),
                            )
                        }
                    },
                )
                .testTag("guide-shot-${shot.key}"),
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = shot.caption.text(language),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PlaceholderPlateContent(
                    shot = shot,
                    language = language,
                    accentSoft = glass.accentSoft,
                )
            }
        }
        Spacer(Modifier.height(guide.shotCaptionGap))
        Text(
            text = shot.caption.text(language),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
        )
    }
}

@Composable
private fun PlaceholderPlateContent(
    shot: GuideShot,
    language: GuideLanguage,
    accentSoft: Color,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(geometry.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(geometry.tiles.xl)
                .clip(RoundedCornerShape(geometry.radius.lg))
                .background(accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                name = shot.icon,
                contentDescription = null,
                tint = tokens.accent,
                size = geometry.icons.xl,
            )
        }
        Spacer(Modifier.height(geometry.spacing.md))
        Text(
            text = GuideAppContent.placeholderLabel.text(language),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = tokens.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(geometry.spacing.xs))
        Text(
            text = shot.caption.text(language),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(geometry.spacing.sm))
        Text(
            text = "guide/${language.code}/${shot.key}.webp",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = tokens.textTertiary,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Loads one plate off the main thread and keeps it for as long as the language does not change.
 *
 * A missing file returns `null` rather than throwing, allowing pending placeholder frames to
 * render cleanly until captured and packaged into `assets/guide/<lang>/<key>.webp`.
 */
@Composable
private fun rememberGuideShot(key: String, language: GuideLanguage): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, key, language) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("guide/${language.code}/$key.webp").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return state
}

/** A number in the manual's own digits, so the index never reads as a code in two languages. */
private fun digits(value: Int, language: GuideLanguage): String = when (language) {
    GuideLanguage.PERSIAN -> value.toPersianDigits()
    GuideLanguage.ARABIC -> value.toArabicDigits()
    GuideLanguage.ENGLISH -> value.toString()
}
