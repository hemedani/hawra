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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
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
 * The app guide: chapters, each with a real capture of the screen it describes.
 *
 * The page is a **manual**, so it is ordered the way a reader meets the app rather than the way the
 * code is organised, and it opens with a chip index because seven chapters is more than a thumb
 * wants to scroll blind. The chips jump — `BringIntoViewRequester`, not a re-layout — so the reader
 * keeps their place in the page and can come back the same way.
 *
 * Nothing here is a mock-up. Every plate is `assets/guide/<lang>/<key>.webp`, captured from the
 * shipped screen in that language by the screenshot suite and downsized by `tools/guide_assets.py`;
 * `GuideAppContentTest` fails if the copy references a plate that is not packaged, so the page and
 * its pictures cannot drift apart.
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
 * Split out of [AppGuidePage] so a screenshot test can capture a single chapter at full length —
 * a page-sized capture of a manual only ever shows the top of it, and the chapters the owner asked
 * to be described in depth are exactly the ones that run past a screenful.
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

/** The chapter's lead-in: what this manual is, and that its pictures are of the real app. */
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
            // No title here: the header already says «راهنمای برنامه», and a card that repeats the
            // header spends its first line saying nothing.
            Text(
                text = GuideAppContent.subtitle.text(language),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
        }
    }
}

/**
 * The chapter index: one pill per chapter, in the manual's order, wrapping across the page.
 *
 * A pill is a jump, not a filter — the whole manual is already on the page, and hiding chapters
 * behind a filter would make the index the only way to find anything. It wraps rather than
 * scrolling sideways so the reader can see all seven chapters at once and pick the one they want.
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
 * A chapter's opening: its glyph on an accent-soft tile, its name, its place in the manual
 * ("۲ / ۷") and the line that says what it covers.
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
    val guide = geometry.guide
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
                        // The chapter's place in the manual, not a page number: the reader is
                        // told how far through they are, which is what a manual owes them.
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

/** One documented thing: what it is, how it behaves, and — when it is a page — what it looks like. */
@Composable
private fun GuideItemCard(
    item: GuideAppItem,
    language: GuideLanguage,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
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
            item.shot?.let { shot ->
                Spacer(Modifier.height(geometry.spacing.md))
                ShotPlate(shot = shot, language = language, pageColor = quran.page)
            }
        }
    }
}

/**
 * The capture itself.
 *
 * It sits on the **reading surface's** colour, not on glass, because a screenshot of a page is a
 * page: putting it on a frosted pane would tint the picture with whatever is behind the card and
 * make the chrome in the image unreadable. The plate is cropped from the top — the part of a screen
 * that identifies it — and named underneath in the reader's language.
 */
@Composable
private fun ShotPlate(
    shot: GuideShot,
    language: GuideLanguage,
    pageColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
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
                .border(BorderStroke(geometry.glass.borderWidth, tokens.glassBorder), shape)
                .testTag("guide-shot-${shot.key}"),
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = shot.caption.text(language),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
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

/**
 * Loads one plate off the main thread and keeps it for as long as the language does not change.
 *
 * The assets are WebP at roughly 700 px wide — big enough to read, small enough that seven of them
 * decode in a frame or two. A missing file is `null`, never a crash: the guide is the one page that
 * must still open on a build where an asset went missing.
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

/** A number in the manual's own digits, so the index does not read as a code in two languages. */
private fun digits(value: Int, language: GuideLanguage): String = when (language) {
    GuideLanguage.PERSIAN -> value.toPersianDigits()
    GuideLanguage.ARABIC -> value.toArabicDigits()
    GuideLanguage.ENGLISH -> value.toString()
}
