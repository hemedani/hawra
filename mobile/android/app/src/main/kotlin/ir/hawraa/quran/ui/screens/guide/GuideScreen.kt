package ir.hawraa.quran.ui.screens.guide

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.quran.WaqfHint
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.ChevronIcon
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.quran.LocalQuranFace
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.inkLayers
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance

/**
 * The Guide destination. Its language is the app language — there is no second switcher here.
 *
 * [initialTopic] lets a caller open the guide *at* a chapter instead of at the list: Settings does
 * that for the app guide, because "how does this app work" is a settings-page question and a row
 * that leads to a list that leads to the answer is a signpost to a signpost.
 */
@Composable
fun GuideScreen(
    onBack: () -> Unit,
    initialTopic: GuideTopic? = null,
) {
    var topic by rememberSaveable { mutableStateOf(initialTopic) }

    GuideContentScreen(
        topic = topic,
        onTopic = { topic = it },
        onTopics = { topic = null },
        onBack = onBack,
    )
}

/** Stateless body so screenshot tests can render any topic without navigation. */
@Composable
internal fun GuideContentScreen(
    topic: GuideTopic?,
    onTopic: (GuideTopic) -> Unit,
    onTopics: () -> Unit,
    onBack: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current
    val language = GuideLanguage.fromLocale(LocalConfiguration.current.appLocale().language)
    val title = if (topic == null) {
        GuideContent.title.text(language)
    } else {
        topic.title(language)
    }

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = title,
                userTitle = true,
                leading = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("back"),
                        contentDescription = stringResource(R.string.back),
                        onClick = if (topic == null) onBack else onTopics,
                        size = geometry.controls.md,
                    )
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
                        start = geometry.spacing.xl,
                        end = geometry.spacing.xl,
                        top = topInset,
                        bottom = shellInsets.bottom,
                    ),
            ) {
                when (topic) {
                    null -> GuideTopics(language = language, onTopic = onTopic)
                    GuideTopic.APP -> AppGuidePage(language = language)
                    GuideTopic.SYMBOLS -> SymbolsGuide(language = language)
                    else -> ComingSoon(topic = topic, language = language)
                }
                Spacer(Modifier.height(geometry.spacing.xl))
            }
        }
    }
}

@Composable
private fun GuideTopics(language: GuideLanguage, onTopic: (GuideTopic) -> Unit) {
    val geometry = LocalHawraaGeometry.current
    // The header already says "Guide"; the intro card is the lead-in sentence, not a second title.
    GuideCard(
        title = GuideContent.subtitle.text(language),
        modifier = Modifier.oceanEntrance(0),
    )

    GuideTopic.entries.forEachIndexed { index, entry ->
        Spacer(Modifier.height(geometry.spacing.md))
        TopicRow(
            topic = entry,
            language = language,
            onClick = { onTopic(entry) },
            modifier = Modifier.oceanEntrance(index + 1),
        )
    }
}

@Composable
private fun TopicRow(
    topic: GuideTopic,
    language: GuideLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(geometry.radius.card)
    // The manual leads: it is the row that answers "what is this app", and the reference chapters
    // below it answer "what does this mark mean". Whichever topic comes first gets the strong pane.
    val lead = topic == GuideTopic.entries.first()
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("guide-topic-${topic.key}"),
        shape = shape,
        strong = lead,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(geometry.tiles.md)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(if (lead) LocalGlassColors.current.accentSoft else tokens.glassFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = topic.icon,
                    contentDescription = null,
                    tint = if (lead) tokens.accent else tokens.textSecondary,
                    size = geometry.icons.lg,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = topic.title(language),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                )
                Text(
                    text = topic.subtitle(language),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }
            ChevronIcon(
                pointsLeft = rtl,
                tint = tokens.textSecondary,
                size = geometry.icons.md,
                strokeWidth = geometry.glass.borderWidth,
            )
        }
    }
}

@Composable
private fun ComingSoon(topic: GuideTopic, language: GuideLanguage) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    GuideCard(
        title = topic.title(language),
        body = when (language) {
            GuideLanguage.ARABIC -> GuideContent.COMING_SOON_TITLE_AR
            GuideLanguage.ENGLISH -> GuideContent.COMING_SOON_TITLE_EN
            GuideLanguage.PERSIAN -> GuideContent.COMING_SOON_TITLE_FA
        },
        modifier = Modifier.testTag("guide-coming-soon"),
    ) {
        Spacer(Modifier.height(geometry.spacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                name = "info",
                contentDescription = null,
                tint = tokens.accent,
                size = geometry.icons.lg,
            )
            Spacer(Modifier.width(geometry.spacing.sm))
            Text(
                text = GuideContent.comingSoon.text(language),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SymbolsGuide(language: GuideLanguage) {
    val geometry = LocalHawraaGeometry.current
    var entrance = 0

    GuideCard(
        title = GuideContent.symbolsIntroTitle.text(language),
        body = GuideContent.symbolsIntroBody.text(language),
        modifier = Modifier.oceanEntrance(entrance++),
    )

    Spacer(Modifier.height(geometry.spacing.md))
    ColorKeyCard(language = language, modifier = Modifier.oceanEntrance(entrance++))

    GuideContent.sections.forEach { section ->
        Spacer(Modifier.height(geometry.spacing.md))
        GuideCard(
            title = section.title.text(language),
            body = section.body.text(language),
            modifier = Modifier.oceanEntrance(entrance++),
        ) {
            section.items.forEach { item ->
                Spacer(Modifier.height(geometry.spacing.md))
                SymbolCard(item = item, language = language)
            }
        }
    }

    Spacer(Modifier.height(geometry.spacing.md))
    GuideCard(
        title = GuideContent.practiceTitle.text(language),
        body = GuideContent.practiceBody.text(language),
        modifier = Modifier.oceanEntrance(entrance++),
    ) {
        GuideContent.practice.forEach { step ->
            Spacer(Modifier.height(geometry.spacing.md))
            PracticeRow(step = step, language = language)
        }
    }
}

@Composable
private fun ColorKeyCard(language: GuideLanguage, modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    GuideCard(
        title = GuideContent.colorKeyTitle.text(language),
        body = GuideContent.colorKeyBody.text(language),
        modifier = modifier.testTag("guide-color-key"),
    ) {
        Spacer(Modifier.height(geometry.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm)) {
            GuideContent.colorKey.forEach { entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "●",
                        style = MaterialTheme.typography.titleMedium,
                        color = hintInk(entry.hint),
                    )
                    Spacer(Modifier.width(geometry.spacing.sm))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = entry.title.text(language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.text,
                        )
                        Text(
                            text = entry.meaning.text(language),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                        )
                    }
                    GlyphPreview(glyph = entry.glyph, layer = GuideGlyphLayer.WAQF, hint = entry.hint)
                }
            }
        }
    }
}

@Composable
private fun SymbolCard(item: SymbolGuideItem, language: GuideLanguage) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shape = RoundedCornerShape(geometry.radius.md)
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide-symbol-${item.id}"),
        shape = shape,
        rimLight = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphPreview(
                    glyph = item.glyph,
                    layer = item.layer,
                    hint = item.hint,
                )
                Spacer(Modifier.width(geometry.spacing.md))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.title.text(language),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.text,
                    )
                    Text(
                        text = item.meaning.text(language),
                        style = MaterialTheme.typography.labelMedium,
                        color = item.hint?.let { hintInk(it) } ?: tokens.accent,
                    )
                }
            }

            Spacer(Modifier.height(geometry.spacing.sm))
            Text(
                text = item.detail.text(language),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )

            val code = item.codepoint
            if (code != null) {
                Spacer(Modifier.height(geometry.spacing.xs))
                Text(
                    text = "${GuideContent.codeLabel.text(language)}: $code",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                )
            }
            if (item.reference == null) {
                Spacer(Modifier.height(geometry.spacing.xs))
                Text(
                    text = GuideContent.notInMushaf.text(language),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                )
            }

            val example = item.example
            val reference = item.reference
            if (example != null && reference != null) {
                MushafExample(
                    text = example,
                    reference = reference,
                    language = language,
                    modifier = Modifier.padding(top = geometry.spacing.md),
                )
            }
        }
    }
}

@Composable
private fun GlyphPreview(glyph: String, layer: GuideGlyphLayer, hint: WaqfHint?) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val face = LocalQuranFace.current
    val family = when (layer) {
        GuideGlyphLayer.WAQF -> face.inkLayers.waqf
        GuideGlyphLayer.MARKS -> face.inkLayers.marks
        GuideGlyphLayer.LETTERS -> face.inkLayers.letters
    }
    Box(
        modifier = Modifier
            .size(geometry.tiles.md)
            .clip(RoundedCornerShape(geometry.radius.tile))
            .background(tokens.glassFill),
        contentAlignment = Alignment.Center,
    ) {
        // A waqf/vowel mark is a zero-width combining sign: on its own HarfBuzz has no base
        // to attach it to and the preview looks empty. Give it a neutral carrier rasm; a
        // letter glyph already has its own body and is shown as-is.
        val preview = if (layer == GuideGlyphLayer.LETTERS) glyph else "ا$glyph"
        Text(
            text = preview,
            fontFamily = family,
            color = hint?.let { hintInk(it) } ?: tokens.text,
            fontSize = 28.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun MushafExample(
    text: String,
    reference: String,
    language: GuideLanguage,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val quran = LocalQuranColors.current
    val shape = RoundedCornerShape(geometry.radius.md)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "${GuideContent.exampleLabel.text(language)} · $reference",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
        )
        Spacer(Modifier.height(geometry.spacing.xs))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(geometry.tiles.numeralHero)
                .clip(shape)
                .background(quran.page)
                .border(BorderStroke(geometry.glass.borderWidth, tokens.glassBorder), shape)
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            QuranText(
                text = text,
                letterColor = quran.letter,
                diacriticColor = quran.diacritic,
                fontSize = 19.sp,
                lineHeight = quranLineHeight(19),
                maxLines = 3,
                face = LocalQuranFace.current,
            )
        }
    }
}

@Composable
private fun PracticeRow(step: PracticeStep, language: GuideLanguage) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(geometry.tiles.sm)
                .clip(RoundedCornerShape(geometry.radius.pill))
                .background(LocalGlassColors.current.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = step.number,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.accent,
            )
        }
        Spacer(Modifier.width(geometry.spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                text = step.title.text(language),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.text,
            )
            Text(
                text = step.body.text(language),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
        }
    }
}

@Composable
private fun GuideCard(
    title: String,
    body: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(geometry.radius.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.lg),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.text,
            )
            if (body != null) {
                Spacer(Modifier.height(geometry.spacing.sm))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                )
            }
            content()
        }
    }
}

@Composable
private fun hintInk(hint: WaqfHint) = when (hint) {
    WaqfHint.OPEN -> LocalQuranColors.current.waqfOpen
    WaqfHint.CONTINUE -> LocalQuranColors.current.waqfContinue
    WaqfHint.STOP -> LocalQuranColors.current.waqfStop
    WaqfHint.PROHIBITED -> LocalQuranColors.current.waqfProhibited
}
