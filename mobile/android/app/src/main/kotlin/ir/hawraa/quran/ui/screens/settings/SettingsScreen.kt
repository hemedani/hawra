package ir.hawraa.quran.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.preset.PresetOrder
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.domain.recitation.Reciter
import ir.hawraa.quran.domain.settings.DiacriticInk
import ir.hawraa.quran.domain.settings.LetterInk
import ir.hawraa.quran.domain.settings.QuranFace
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.domain.settings.RecitationSettings
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.ChevronIcon
import ir.hawraa.quran.ui.components.GlassChip
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSegments
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.PrimaryButton
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.components.SupportMessageText
import ir.hawraa.quran.ui.components.openSupportUrl
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.screens.presets.PresetEditorSheet
import ir.hawraa.quran.ui.screens.presets.PresetRow
import ir.hawraa.quran.ui.screens.presets.PresetsViewModel
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaDarkTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance
import ir.hawraa.quran.ui.theme.withReadingSettings
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onDownloads: () -> Unit = {},
    onPresets: () -> Unit = {},
    onGuide: () -> Unit = {},
    onAppGuide: () -> Unit = {},
    onUser: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
    presetsViewModel: PresetsViewModel = hiltViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val reading by viewModel.readingSettings.collectAsStateWithLifecycle()
    val previewText by viewModel.previewText.collectAsStateWithLifecycle()
    val translations by viewModel.translations.collectAsStateWithLifecycle()
    val language by viewModel.appLanguage.collectAsStateWithLifecycle()
    val recitation by viewModel.recitation.collectAsStateWithLifecycle()
    val reciters by viewModel.reciters.collectAsStateWithLifecycle()
    val liveBackgroundEnabled by viewModel.liveBackgroundEnabled.collectAsStateWithLifecycle()
    val presets by presetsViewModel.state.collectAsStateWithLifecycle()

    // The Settings page shows recent presets and offers a direct "add" action. The full manager
    // lives on its own page; this sheet is editor-only, so saving returns here.
    var editorOpen by rememberSaveable { mutableStateOf(false) }

    SettingsContent(
        themeMode = themeMode,
        language = language,
        reading = reading,
        previewText = previewText,
        translations = translations,
        recitation = recitation,
        reciters = reciters,
        liveBackgroundEnabled = liveBackgroundEnabled,
        presets = presets.rows,
        onBack = onBack,
        onLanguage = viewModel::setAppLanguage,
        onThemeMode = viewModel::setThemeMode,
        onFontSize = viewModel::setFontSize,
        onLetterInk = viewModel::setLetterInk,
        onDiacriticInk = viewModel::setDiacriticInk,
        onQuranFace = viewModel::setQuranFace,
        onDefaultTranslation = viewModel::setDefaultTranslation,
        onReciter = viewModel::setReciter,
        onLiveBackground = viewModel::setLiveBackgroundEnabled,
        onDownloads = onDownloads,
        onPresets = onPresets,
        onAddPreset = { editorOpen = true },
        onGuide = onGuide,
        onAppGuide = onAppGuide,
        onUser = onUser,
    )

    if (editorOpen) {
        PresetEditorSheet(onDismiss = { editorOpen = false })
    }
}

/** Stateless settings body, so it can be rendered in tests without Hilt. */
@Composable
internal fun SettingsContent(
    themeMode: ThemeMode,
    language: AppLanguage,
    reading: ReadingSettings,
    previewText: String,
    translations: List<ContentLayer> = emptyList(),
    recitation: RecitationSettings = RecitationSettings(),
    reciters: List<Reciter> = emptyList(),
    liveBackgroundEnabled: Boolean = true,
    presets: List<PresetRow> = emptyList(),
    onBack: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onFontSize: (Int) -> Unit,
    onLetterInk: (LetterInk) -> Unit,
    onDiacriticInk: (DiacriticInk) -> Unit,
    onQuranFace: (QuranFace) -> Unit = {},
    onDefaultTranslation: (String?) -> Unit = {},
    onReciter: (String?) -> Unit = {},
    onLiveBackground: (Boolean) -> Unit = {},
    onDownloads: () -> Unit = {},
    onPresets: () -> Unit = {},
    onAddPreset: () -> Unit = {},
    onGuide: () -> Unit = {},
    onAppGuide: () -> Unit = {},
    onUser: () -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shellInsets = LocalShellInsets.current
    val languageTag = LocalConfiguration.current.appLocale().language
    val persian = languageTag == "fa"
    // The same order as every other preset list: the reader's own presets first, then the shipped
    // built-ins (خودکار, دستی) — capped to the recent slice this section shows.
    val recentPresets = remember(presets) {
        val byId = presets.associateBy { it.preset.clientId }
        PresetOrder.userFirst(presets.map { it.preset })
            .mapNotNull { byId[it.clientId] }
            .take(RECENT_PRESET_COUNT)
    }

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.settings_title),
                userTitle = true,
                leading = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("back"),
                        contentDescription = stringResource(R.string.back),
                        onClick = onBack,
                        size = geometry.controls.md,
                    )
                },
                actions = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("person"),
                        contentDescription = stringResource(R.string.home_user),
                        onClick = onUser,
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
                // The guide is the first thing on the page: it is the answer to "what do those
                // tiny marks mean?", which is the question a new reader asks before tuning ink.
                GuideEntry(
                    onGuide = onGuide,
                    onAppGuide = onAppGuide,
                    modifier = Modifier.oceanEntrance(0),
                )

                Spacer(Modifier.height(geometry.spacing.md))

                SettingsSection(
                    title = stringResource(R.string.settings_appearance_language),
                    icon = "palette",
                    modifier = Modifier.oceanEntrance(1),
                ) {
                    SettingLabel(title = stringResource(R.string.settings_theme))
                    GlassSegments(
                        options = ThemeMode.entries,
                        selected = themeMode,
                        onSelect = onThemeMode,
                        label = { mode ->
                            when (mode) {
                                ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                            }
                        },
                    )
                    Spacer(Modifier.height(geometry.spacing.md))
                    SettingLabel(title = stringResource(R.string.settings_language))
                    GlassSegments(
                        options = AppLanguage.entries,
                        selected = language,
                        onSelect = onLanguage,
                        label = { option ->
                            when (option) {
                                AppLanguage.SYSTEM -> stringResource(R.string.language_system)
                                AppLanguage.PERSIAN -> stringResource(R.string.language_persian)
                                AppLanguage.ENGLISH -> stringResource(R.string.language_english)
                                AppLanguage.ARABIC -> stringResource(R.string.language_arabic)
                            }
                        },
                    )
                    Spacer(Modifier.height(geometry.spacing.lg))
                    ToggleRow(
                        title = stringResource(R.string.settings_live_background),
                        hint = stringResource(R.string.settings_live_background_hint),
                        checked = liveBackgroundEnabled,
                        onCheckedChange = onLiveBackground,
                        tag = "settings_live_background",
                    )
                }

                Spacer(Modifier.height(geometry.spacing.md))

                SettingsSection(
                    title = stringResource(R.string.settings_reading),
                    icon = "textSize",
                    modifier = Modifier.oceanEntrance(2),
                ) {
                    SettingLabel(
                        title = stringResource(R.string.settings_font_size),
                        value = reading.fontSizeSp.localizedDigits(languageTag),
                    )
                    Slider(
                        value = reading.fontSizeSp.toFloat(),
                        onValueChange = { value ->
                            val step = ReadingSettings.FONT_SIZE_STEP_SP
                            onFontSize((value / step).roundToInt() * step)
                        },
                        valueRange = ReadingSettings.MIN_FONT_SIZE_SP.toFloat()..
                            ReadingSettings.MAX_FONT_SIZE_SP.toFloat(),
                        steps = (ReadingSettings.MAX_FONT_SIZE_SP - ReadingSettings.MIN_FONT_SIZE_SP) /
                            ReadingSettings.FONT_SIZE_STEP_SP - 1,
                        colors = SliderDefaults.colors(
                            thumbColor = tokens.accent,
                            activeTrackColor = tokens.accent,
                            inactiveTrackColor = tokens.glassBorder,
                            activeTickColor = tokens.onAccent,
                            inactiveTickColor = tokens.textTertiary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings-font-size"),
                    )

                    ReadingPreview(
                        text = previewText,
                        settings = reading,
                        modifier = Modifier.testTag("settings-reading-preview"),
                    )

                    Spacer(Modifier.height(geometry.spacing.lg))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings-face-gallery"),
                    ) {
                        SettingLabel(title = stringResource(R.string.settings_quran_face))
                        FaceGallery(
                            previewText = previewText,
                            reading = reading,
                            onSelect = onQuranFace,
                        )
                    }

                    Spacer(Modifier.height(geometry.spacing.lg))
                    SettingLabel(title = stringResource(R.string.settings_letter_color))
                    GlassSegments(
                        options = LetterInk.entries,
                        selected = reading.letterInk,
                        onSelect = onLetterInk,
                        label = { ink ->
                            when (ink) {
                                LetterInk.INK -> stringResource(R.string.ink_ink)
                                LetterInk.GREEN -> stringResource(R.string.ink_green)
                                LetterInk.NAVY -> stringResource(R.string.ink_navy)
                            }
                        },
                    )

                    Spacer(Modifier.height(geometry.spacing.lg))
                    SettingLabel(title = stringResource(R.string.settings_diacritic_color))
                    GlassSegments(
                        options = DiacriticInk.entries,
                        selected = reading.diacriticInk,
                        onSelect = onDiacriticInk,
                        label = { ink ->
                            when (ink) {
                                DiacriticInk.GOLD -> stringResource(R.string.mark_gold)
                                DiacriticInk.GREEN -> stringResource(R.string.mark_green)
                                DiacriticInk.GREY -> stringResource(R.string.mark_grey)
                                DiacriticInk.BURGUNDY -> stringResource(R.string.mark_burgundy)
                            }
                        },
                    )

                    Spacer(Modifier.height(geometry.spacing.md))
                    WaqfLegend()
                }

                if (translations.isNotEmpty() || reciters.isNotEmpty()) {
                    Spacer(Modifier.height(geometry.spacing.md))
                    SettingsSection(
                        title = stringResource(R.string.settings_defaults),
                        icon = "tune",
                        modifier = Modifier.oceanEntrance(3),
                    ) {
                        if (translations.isNotEmpty()) {
                            SettingLabel(title = stringResource(R.string.settings_default_translation))
                            Text(
                                text = stringResource(R.string.settings_default_translation_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textTertiary,
                            )
                            Spacer(Modifier.height(geometry.spacing.sm))
                            TranslationChips(
                                translations = translations,
                                selectedKey = reading.defaultTranslationKey,
                                persian = persian,
                                onSelect = onDefaultTranslation,
                            )
                        }
                        if (reciters.isNotEmpty()) {
                            if (translations.isNotEmpty()) {
                                Spacer(Modifier.height(geometry.spacing.lg))
                            }
                            SettingLabel(title = stringResource(R.string.recitation_reciter))
                            ReciterChips(
                                reciters = reciters,
                                selectedKey = recitation.reciterKey,
                                persian = persian,
                                onSelect = onReciter,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(geometry.spacing.md))

                SettingsSection(
                    title = stringResource(R.string.settings_presets),
                    icon = "preset",
                    modifier = Modifier.oceanEntrance(4),
                ) {
                    Text(
                        text = stringResource(R.string.settings_presets_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary,
                    )
                    Spacer(Modifier.height(geometry.spacing.md))
                    if (recentPresets.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_presets_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                        )
                    } else {
                        recentPresets.forEachIndexed { index, row ->
                            RecentPresetRow(
                                row = row,
                                onClick = onPresets,
                                modifier = Modifier.testTag("settings_preset_${row.preset.clientId}"),
                            )
                            if (index != recentPresets.lastIndex) {
                                Spacer(Modifier.height(geometry.spacing.sm))
                            }
                        }
                    }

                    Spacer(Modifier.height(geometry.spacing.md))
                    ActionRow(
                        icon = "add",
                        label = stringResource(R.string.settings_add_preset),
                        tag = "settings_add_preset",
                        onClick = onAddPreset,
                    )
                    Spacer(Modifier.height(geometry.spacing.sm))
                    LinkRow(
                        title = stringResource(R.string.settings_manage_presets),
                        hint = stringResource(R.string.settings_manage_presets_hint),
                        icon = "playlist",
                        tag = "settings_presets",
                        onClick = onPresets,
                    )
                }

                Spacer(Modifier.height(geometry.spacing.md))

                // One destination, so it is a single card rather than a one-row section: a section
                // header here would only repeat the row's own title.
                LinkRow(
                    title = stringResource(R.string.settings_downloads),
                    hint = stringResource(R.string.settings_downloads_hint),
                    icon = "download",
                    tag = "settings_downloads",
                    onClick = onDownloads,
                    modifier = Modifier.oceanEntrance(5),
                )

                Spacer(Modifier.height(geometry.spacing.md))

                // The standing donation ask (plan 24). Unlike the header toast — which appears on a
                // three-day cadence and can be dismissed — this card is always here at the end of the
                // page, so a reader who missed or closed the ask still has a way to reach the support
                // link. Same message and same distinct, clickable link, plus a filled accent button.
                SupportCard(modifier = Modifier.oceanEntrance(6))

                Spacer(Modifier.height(geometry.spacing.xl))

                // The ayah marker is Delapouite's CC BY icon; the licence requires the
                // attribution to be visible in the product, not only in a text file.
                Text(
                    text = stringResource(R.string.settings_credits),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.recitation_credit),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(geometry.spacing.xl))
            }
        }
    }
}

private const val RECENT_PRESET_COUNT = 3

/** Digits follow the UI language: Persian gets ۰–۹, Arabic ٠–٩, everything else 0–9. */
private fun Int.localizedDigits(languageTag: String): String = when (languageTag) {
    "fa" -> toPersianDigits()
    "ar" -> toArabicDigits()
    else -> toString()
}

/**
 * The guide lead-in. It is a row rather than a bare button because the first destination is a
 * substantial reference, not a footnote: the title says what is inside, the hint says why it is
 * here, and the chevron promises a page rather than a setting.
 *
 * Two rows, not one: the **manual** (what this app is, page by page, with pictures) leads, and the
 * **symbols reference** follows it. They answer different questions — "what is this screen for" and
 * "what does this mark mean" — and a reader who has just installed the app has the first one.
 */
@Composable
private fun GuideEntry(
    onGuide: () -> Unit,
    onAppGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    Column(modifier = modifier.fillMaxWidth()) {
        GuideRow(
            icon = "help",
            title = stringResource(R.string.settings_app_guide),
            hint = stringResource(R.string.settings_app_guide_hint),
            strong = true,
            testTag = "settings_app_guide",
            onClick = onAppGuide,
        )
        Spacer(Modifier.height(geometry.spacing.sm))
        GuideRow(
            icon = "book",
            title = stringResource(R.string.settings_guide),
            hint = stringResource(R.string.settings_guide_hint),
            strong = false,
            testTag = "settings_guide",
            onClick = onGuide,
        )
    }
}

@Composable
private fun GuideRow(
    icon: String,
    title: String,
    hint: String,
    strong: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(geometry.radius.card)
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = shape,
        strong = strong,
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
                    .background(
                        if (strong) LocalGlassColors.current.accentSoft else tokens.glassFill,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = icon,
                    contentDescription = null,
                    tint = if (strong) tokens.accent else tokens.textSecondary,
                    size = geometry.icons.lg,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }
            ChevronIcon(
                pointsLeft = rtl,
                tint = if (strong) tokens.accent else tokens.textSecondary,
                size = geometry.icons.md,
                strokeWidth = geometry.glass.borderWidth,
            )
        }
    }
}

/**
 * The standing donation ask at the end of Settings (plan 24). Always present — unlike the header toast,
 * which appears on a cadence and can be dismissed — so the support link is reachable from the one page a
 * reader goes to when they want to do something. It reuses the ask's own glass and the shared, distinct
 * link ([SupportMessageText]), and adds a filled accent button so the call to act is unmistakable.
 */
@Composable
private fun SupportCard(modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val context = LocalContext.current
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_support_card"),
        shape = RoundedCornerShape(geometry.radius.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                // The same accent-soft identity tile the sections use, so the ask belongs to this page.
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.md)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = "favorite",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.lg,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.support_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.text,
                    )
                    Spacer(Modifier.height(geometry.spacing.xs))
                    SupportMessageText(
                        onOpen = { context.openSupportUrl() },
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(geometry.spacing.md))
            PrimaryButton(
                label = stringResource(R.string.support_action),
                onClick = { context.openSupportUrl() },
            )
        }
    }
}

/**
 * One grouped settings card. The title names the group, not the card: everything that belongs
 * together sits on one pane, so a reader can scan by section instead of by control type.
 */
@Composable
private fun SettingsSection(
    title: String,
    icon: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(geometry.radius.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.sm)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = icon,
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.md,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                )
            }
            Spacer(Modifier.height(geometry.spacing.md))
            content()
        }
    }
}

/** A row in Settings that leads somewhere rather than changing something. */
@Composable
private fun LinkRow(
    title: String,
    hint: String,
    icon: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(geometry.radius.card)
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = shape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Icon(
                name = icon,
                contentDescription = null,
                tint = tokens.accent,
                size = geometry.icons.md,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.text,
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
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

/** A direct action row, distinct from a navigation link by its plus tile and accent label. */
@Composable
private fun ActionRow(
    icon: String,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.md)
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = shape,
        rimLight = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(geometry.tiles.sm)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(glass.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = icon,
                    contentDescription = null,
                    tint = tokens.accent,
                    size = geometry.icons.md,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.accent,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * A setting that changes something here, drawn as a label plus a token-coloured switch. The switch is
 * Material's shape but every colour comes from the theme, so it never introduces a second palette.
 */
@Composable
private fun ToggleRow(
    title: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.text,
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accent,
                checkedBorderColor = tokens.accent,
                uncheckedThumbColor = tokens.textSecondary,
                uncheckedTrackColor = glass.track,
                uncheckedBorderColor = tokens.glassBorder,
            ),
        )
    }
}

/**
 * One recent preset. The mode mark is the same semantic pair the full presets page uses, so a
 * reader recognises "this one recites by itself" before reading the name.
 */
@Composable
private fun RecentPresetRow(
    row: PresetRow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val preset = row.preset
    val shape = RoundedCornerShape(geometry.radius.md)
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        rimLight = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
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
                    contentDescription = stringResource(
                        if (preset.mode.isManual) R.string.preset_mode_manual else R.string.preset_mode_auto,
                    ),
                    tint = tokens.accent,
                    size = geometry.icons.md,
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (preset.isDefault) {
                        Spacer(Modifier.width(geometry.spacing.xs))
                        Text(
                            text = stringResource(R.string.presets_default_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accent,
                        )
                    }
                }
                Text(
                    text = preset.description?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.settings_preset_no_description),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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

/**
 * The face picker as a gallery of sample tiles, not a stack of enum labels. Each tile shows the
 * chosen ayah in that face, so the reader compares the actual script they will read — including
 * how its waqf signs sit — instead of guessing from a name.
 */
@Composable
private fun FaceGallery(
    previewText: String,
    reading: ReadingSettings,
    onSelect: (QuranFace) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val themeQuran = LocalQuranColors.current
    val dark = LocalHawraaDarkTheme.current
    val quran = remember(themeQuran, reading, dark) {
        themeQuran.withReadingSettings(reading, dark)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        QuranFace.entries.forEach { face ->
            val selected = face == reading.quranFace
            val faceName = when (face) {
                QuranFace.SCHEHERAZADE -> stringResource(R.string.face_scheherazade)
                QuranFace.NOTO -> stringResource(R.string.face_noto)
                QuranFace.LATEEF -> stringResource(R.string.face_lateef)
                QuranFace.HARMATTAN -> stringResource(R.string.face_harmattan)
                QuranFace.VAZEH -> stringResource(R.string.face_vazeh)
                QuranFace.VAZEH2 -> stringResource(R.string.face_vazeh2)
            }
            val shape = RoundedCornerShape(geometry.radius.card)
            GlassSurface(
                modifier = Modifier
                    .width(geometry.tiles.numeralHero)
                    .clip(shape)
                    .clickable(onClick = { onSelect(face) })
                    .testTag("settings_face_${face.key}"),
                shape = shape,
                strong = selected,
            ) {
                Column(
                    modifier = Modifier.padding(geometry.spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = faceName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) tokens.accent else tokens.textSecondary,
                            maxLines = 1,
                        )
                        if (selected) {
                            Icon(
                                name = "check",
                                contentDescription = stringResource(R.string.selected),
                                tint = tokens.accent,
                                size = geometry.icons.sm,
                            )
                        }
                    }
                    Spacer(Modifier.height(geometry.spacing.sm))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(geometry.tiles.hero)
                            .clip(RoundedCornerShape(geometry.radius.tile))
                            .background(quran.page)
                            .border(
                                BorderStroke(geometry.glass.borderWidth, tokens.glassBorder),
                                RoundedCornerShape(geometry.radius.tile),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewText.isNotBlank()) {
                            QuranText(
                                text = previewText,
                                letterColor = quran.letter,
                                diacriticColor = quran.diacritic,
                                fontSize = 17.sp,
                                lineHeight = quranLineHeight(17),
                                maxLines = 2,
                                face = face,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Four short labels, not a paragraph: the reader learns "halt / carry on / either / do not stop"
 * once and then reads the page without thinking about colour. The swatches are the real
 * [LocalQuranColors] inks, so the legend can never drift from what the mushaf draws.
 */
@Composable
private fun WaqfLegend() {
    val quran = LocalQuranColors.current
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WaqfLegendItem(quran.waqfStop, stringResource(R.string.waqf_hint_stop), tokens.textSecondary)
        WaqfLegendItem(
            quran.waqfContinue,
            stringResource(R.string.waqf_hint_continue),
            tokens.textSecondary,
        )
        WaqfLegendItem(quran.waqfOpen, stringResource(R.string.waqf_hint_open), tokens.textSecondary)
        WaqfLegendItem(
            quran.waqfProhibited,
            stringResource(R.string.waqf_hint_prohibited),
            tokens.textSecondary,
        )
    }
}

@Composable
private fun WaqfLegendItem(color: Color, label: String, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "●",
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
        Spacer(Modifier.width(LocalHawraaGeometry.current.spacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
        )
    }
}

/** Live preview of the chosen ink, size and face, on the actual mushaf paper color. */
@Composable
private fun ReadingPreview(
    text: String,
    settings: ReadingSettings,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val themeQuran = LocalQuranColors.current
    val dark = LocalHawraaDarkTheme.current
    val quran = remember(themeQuran, settings, dark) {
        themeQuran.withReadingSettings(settings, dark)
    }
    if (text.isBlank()) return

    Spacer(Modifier.height(geometry.spacing.md))
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(geometry.radius.md))
            .background(quran.page)
            .border(
                BorderStroke(geometry.glass.borderWidth, tokens.glassBorder),
                RoundedCornerShape(geometry.radius.md),
            )
            .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        QuranText(
            text = text,
            letterColor = quran.letter,
            diacriticColor = quran.diacritic,
            fontSize = settings.fontSizeSp.sp,
            lineHeight = quranLineHeight(settings.fontSizeSp),
            face = settings.quranFace,
        )
    }
}

/**
 * The default translation is a preference, not a visibility switch: the preset/page arrangement
 * decides which layers appear, while this chooses the translation a plain page falls back to.
 * "Automatic" means the first bundled translation, exactly as the reader did before this setting
 * existed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranslationChips(
    translations: List<ContentLayer>,
    selectedKey: String?,
    persian: Boolean,
    onSelect: (String?) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    FlowRow(
        modifier = Modifier.fillMaxWidth().testTag("settings-translations"),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        GlassChip(
            label = stringResource(R.string.settings_translation_automatic),
            selected = selectedKey == null,
            onClick = { onSelect(null) },
        )
        translations.forEach { layer ->
            GlassChip(
                label = layer.shortName(persian),
                selected = layer.key == selectedKey,
                onClick = { onSelect(layer.key) },
                modifier = Modifier.testTag("settings_translation_${layer.key}"),
            )
        }
    }
}

/**
 * Reciter chips rather than a segmented control: the labels are names, not two-word enum cases,
 * and the list is meant to grow — the same picker the downloads screen uses.
 *
 * `selectedKey == null` means "whatever the catalogue defaults to", so the default chip
 * is highlighted without the user having to have ever chosen anything.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReciterChips(
    reciters: List<Reciter>,
    selectedKey: String?,
    persian: Boolean,
    onSelect: (String?) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    FlowRow(
        modifier = Modifier.fillMaxWidth().testTag("reciter-chips"),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        reciters.forEach { reciter ->
            GlassChip(
                label = reciter.displayName(persian),
                selected = reciter.key == selectedKey,
                onClick = { onSelect(reciter.key) },
            )
        }
    }
}

@Composable
private fun SettingLabel(title: String, value: String? = null) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = geometry.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textSecondary,
        )
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.text,
            )
        }
    }
}
