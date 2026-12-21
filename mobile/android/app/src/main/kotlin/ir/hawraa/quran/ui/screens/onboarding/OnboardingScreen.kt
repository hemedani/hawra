package ir.hawraa.quran.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.DiamondBullet
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.PrimaryButton
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.oceanEntrance
import kotlinx.coroutines.launch

/**
 * The first-launch tour (DESIGN.md §10.13): seven pages, one per part of the app — the script, the
 * presets, the reading page, quick move, history, the player and settings — each with a drawn plate
 * above a title, a paragraph and the points that matter; the closing page ends with a dedication.
 *
 * It runs **before the gate**, because it is the one thing a reader should see before being asked
 * for an account: what the app is. `HawraaShell` mounts it once, when `onboarding_seen` is false,
 * over the ambient canvas and without the dock; finishing or skipping writes the flag through
 * [onDone] and the shell moves on to the gate (or the app, for a returning reader).
 *
 * ## Language
 *
 * The three pills at the top switch the **tour's own** language — a nested [LocalizedApp] resolves
 * every string in the chosen locale and flips the layout direction with it — and report the choice
 * through [onLanguage], so the app the reader lands in speaks the language they just picked. The
 * pills are labelled in their own script (`فارسی`, `العربية`, `English`) and never translate, so
 * the way back is always legible whatever the tour is currently showing.
 *
 * The initial language follows the app's current UI language (the shell is already wrapped in
 * `LocalizedApp(appLanguage)`), falling back to Persian — the install default — for any locale the
 * app has no translation for.
 */
@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    onLanguage: (AppLanguage) -> Unit = {},
    initialLanguage: AppLanguage? = null,
    initialPage: Int = 0,
) {
    val current = when (LocalConfiguration.current.appLocale().language) {
        "fa" -> AppLanguage.PERSIAN
        "ar" -> AppLanguage.ARABIC
        "en" -> AppLanguage.ENGLISH
        else -> AppLanguage.DEFAULT
    }
    // Saved by key, not by enum: the tour's language survives a rotation even if the app-level
    // language write is still in flight.
    var languageKey by rememberSaveable {
        mutableStateOf((initialLanguage ?: current).key)
    }
    val language = AppLanguage.entries.firstOrNull { it.key == languageKey } ?: AppLanguage.DEFAULT

    OnboardingContent(
        language = language,
        onSelectLanguage = { picked ->
            languageKey = picked.key
            onLanguage(picked)
        },
        onDone = onDone,
        initialPage = initialPage,
    )
}

/**
 * Stateless body, so the tour can be rendered in tests without Hilt and in any language without
 * touching the persisted setting.
 */
@Composable
internal fun OnboardingContent(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDone: () -> Unit,
    initialPage: Int = 0,
) {
    LocalizedApp(language) {
        val geometry = LocalHawraaGeometry.current
        val onboarding = geometry.onboarding
        val pages = OnboardingPages.all
        val lastIndex = pages.lastIndex
        val pagerState = rememberPagerState(
            initialPage = initialPage.coerceIn(0, lastIndex),
            pageCount = { pages.size },
        )
        val scope = rememberCoroutineScope()
        val currentPage = pagerState.currentPage

        val backOwner = LocalOnBackPressedDispatcherOwner.current
        if (backOwner != null) {
            // Back walks the tour rather than closing the app — except on the first page, where
            // leaving is the platform's business.
            BackHandler(enabled = currentPage > 0) {
                scope.launch { pagerState.animateScrollToPage(currentPage - 1) }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = geometry.maxContentWidth)
                    .fillMaxSize()
                    .padding(horizontal = onboarding.gutter),
            ) {
                OnboardingTopBar(
                    language = language,
                    onSelectLanguage = onSelectLanguage,
                    onSkip = onDone,
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    key = { pages[it].key },
                    beyondViewportPageCount = 1,
                ) { index ->
                    OnboardingPageView(page = pages[index], index = index)
                }
                OnboardingFoot(
                    currentPage = currentPage,
                    pageCount = pages.size,
                    language = language,
                    onBack = { scope.launch { pagerState.animateScrollToPage(currentPage - 1) } },
                    onNext = {
                        if (currentPage >= lastIndex) {
                            onDone()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                        }
                    },
                )
            }
        }
    }
}

// ---- chrome -------------------------------------------------------------------------------

/** Arabic, Persian, English — the order the tour's language row reads in. */
private val LanguageChoices = listOf(
    AppLanguage.ARABIC to R.string.onboarding_lang_ar,
    AppLanguage.PERSIAN to R.string.onboarding_lang_fa,
    AppLanguage.ENGLISH to R.string.onboarding_lang_en,
)

@Composable
private fun OnboardingTopBar(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSkip: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = geometry.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        LanguageSwitch(
            language = language,
            onSelectLanguage = onSelectLanguage,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(geometry.radius.pill))
                .clickable(role = Role.Button, onClick = onSkip)
                .testTag("onboarding-skip")
                .heightIn(min = geometry.controls.lg)
                .padding(horizontal = geometry.spacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.onboarding_skip),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                color = tokens.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LanguageSwitch(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val pill = RoundedCornerShape(geometry.radius.pill)
    GlassSurface(shape = pill) {
        Row(
            modifier = Modifier.padding(geometry.spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanguageChoices.forEach { (choice, label) ->
                val isSelected = choice == language
                Box(
                    modifier = Modifier
                        .clip(pill)
                        .background(if (isSelected) tokens.accent else Color.Transparent)
                        .clickable(role = Role.Tab) {
                            if (!isSelected) onSelectLanguage(choice)
                        }
                        .semantics { selected = isSelected }
                        .testTag("onboarding-lang-${choice.key}")
                        .heightIn(min = geometry.controls.lg)
                        .padding(horizontal = geometry.spacing.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) tokens.onAccent else tokens.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ---- one page -----------------------------------------------------------------------------

@Composable
private fun OnboardingPageView(page: OnboardingPage, index: Int) {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("onboarding-page-${page.key}")
            .verticalScroll(rememberScrollState())
            .padding(bottom = geometry.spacing.md),
    ) {
        OnboardingPlateView(
            plate = page.plate,
            index = index,
            modifier = Modifier.oceanEntrance(0),
        )
        Spacer(Modifier.height(onboarding.plateToTitle))
        Text(
            text = stringResource(page.title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = Estedad,
                fontWeight = FontWeight.Bold,
            ),
            color = tokens.text,
            modifier = Modifier.oceanEntrance(1),
        )
        Spacer(Modifier.height(onboarding.titleToBody))
        Text(
            text = stringResource(page.body),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            modifier = Modifier.oceanEntrance(2),
        )
        Spacer(Modifier.height(onboarding.bodyToBullets))
        Column(verticalArrangement = Arrangement.spacedBy(onboarding.bulletGap)) {
            page.bullets.forEachIndexed { bulletIndex, bullet ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .oceanEntrance(3 + bulletIndex),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    DiamondBullet(tint = tokens.accent, size = onboarding.bulletDot)
                    Text(
                        text = stringResource(bullet),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        page.dedication?.let { dedication ->
            Spacer(Modifier.height(onboarding.bodyToBullets))
            Text(
                text = stringResource(dedication),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .oceanEntrance(3 + page.bullets.size),
            )
        }
    }
}

// ---- foot ---------------------------------------------------------------------------------

@Composable
private fun OnboardingFoot(
    currentPage: Int,
    pageCount: Int,
    language: AppLanguage,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val onboarding = geometry.onboarding
    val tokens = LocalHawraaTokens.current
    val lastPage = currentPage == pageCount - 1
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = onboarding.pagerToFoot, bottom = geometry.spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            PageDots(current = currentPage, count = pageCount)
            Text(
                text = stringResource(
                    R.string.onboarding_step,
                    digits(currentPage + 1, language),
                    digits(pageCount, language),
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = tokens.textTertiary,
                maxLines = 1,
                modifier = Modifier.testTag("onboarding-step"),
            )
        }
        Spacer(Modifier.height(onboarding.stepToButtons))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            if (currentPage > 0) {
                SecondaryPill(
                    label = stringResource(R.string.onboarding_back),
                    onClick = onBack,
                    modifier = Modifier.testTag("onboarding-back"),
                )
            }
            PrimaryButton(
                label = stringResource(
                    if (lastPage) R.string.onboarding_start else R.string.onboarding_next,
                ),
                onClick = onNext,
                modifier = Modifier.weight(1f).testTag("onboarding-next"),
            )
        }
    }
}

@Composable
private fun PageDots(current: Int, count: Int, modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Row(
        modifier = modifier.testTag("onboarding-dots"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.onboarding.dotGap),
    ) {
        repeat(count) { index ->
            val active = index == current
            val width by animateDpAsState(
                targetValue = if (active) {
                    geometry.onboarding.dotActiveWidth
                } else {
                    geometry.onboarding.dot
                },
                label = "onboardingDot",
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = geometry.onboarding.dot)
                    .clip(RoundedCornerShape(geometry.radius.pill))
                    .background(if (active) tokens.accent else tokens.glassBorder),
            )
        }
    }
}

/** The quiet companion to [PrimaryButton]: a glass pill for "go back", never filled. */
@Composable
private fun SecondaryPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val pill = RoundedCornerShape(geometry.radius.pill)
    Box(
        modifier = modifier
            .clip(pill)
            .background(tokens.glassFill)
            .border(geometry.glass.borderWidth, tokens.glassBorder, pill)
            .clickable(role = Role.Button, onClick = onClick)
            .height(geometry.controls.xl)
            .padding(horizontal = geometry.spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
            color = tokens.text,
            maxLines = 1,
        )
    }
}

/** Digits in the script of the language the tour is being read in. */
private fun digits(value: Int, language: AppLanguage): String = when (language) {
    AppLanguage.PERSIAN -> value.toPersianDigits()
    AppLanguage.ARABIC -> value.toArabicDigits()
    else -> value.toString()
}
