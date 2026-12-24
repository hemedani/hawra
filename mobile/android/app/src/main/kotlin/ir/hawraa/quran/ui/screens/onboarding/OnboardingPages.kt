package ir.hawraa.quran.ui.screens.onboarding

import androidx.annotation.StringRes
import ir.hawraa.quran.R

/** The drawn illustration a page carries. One plate per page, in the order the tour walks them. */
internal enum class OnboardingPlate {
    /** Light and dark miniature pages carrying one verse with its diacritics and waqf inks. */
    SCRIPT,

    /** A preset's ordered steps — verse, translation, translation — each with its play seal. */
    PRESETS,

    /** A miniature mushaf page: surah banner, juz boundary, verse frame and translation pane. */
    PAGE,

    /** The quick-move sheet: command line, tabs, atlas bands, coordinates and the go pill. */
    MOVE,

    /** The history summary strip and two sittings — one automatic, one manual. */
    HISTORY,

    /** The full player, the mini-player in the dock and the zen / ambient / enhancement trio. */
    PLAYER,

    /** The settings list: appearance, live background, presets and the app guide. */
    SETTINGS,
}

/** One tutorial page: a plate, a title, a paragraph and a short list of the points that matter. */
internal data class OnboardingPage(
    /** Stable key, used as the pager key so a language switch never re-identifies a page. */
    val key: String,
    @StringRes val title: Int,
    @StringRes val body: Int,
    @StringRes val bullets: List<Int>,
    val plate: OnboardingPlate,
    /** A closing dedication, drawn centred under the bullets of the last page. */
    @StringRes val dedication: Int? = null,
)

/**
 * The seven pages of the first-launch tour, in the order the owner asked for them: the script, the
 * presets, the page, finding a place, the history, the player (mini-player and full player) and
 * settings.
 *
 * The copy is trilingual in `strings.xml` (`values/`, `values-en/`, `values-ar/`), key-for-key
 * identical, because the tutorial's language pills switch the whole tour without touching the
 * app's own language — the strings live where `LocalizedApp` already knows how to resolve them.
 */
internal object OnboardingPages {
    val all: List<OnboardingPage> = listOf(
        OnboardingPage(
            key = "script",
            title = R.string.onboarding_script_title,
            body = R.string.onboarding_script_body,
            bullets = listOf(
                R.string.onboarding_script_bullet_1,
                R.string.onboarding_script_bullet_2,
                R.string.onboarding_script_bullet_3,
            ),
            plate = OnboardingPlate.SCRIPT,
        ),
        OnboardingPage(
            key = "presets",
            title = R.string.onboarding_presets_title,
            body = R.string.onboarding_presets_body,
            bullets = listOf(
                R.string.onboarding_presets_bullet_1,
                R.string.onboarding_presets_bullet_2,
                R.string.onboarding_presets_bullet_3,
            ),
            plate = OnboardingPlate.PRESETS,
        ),
        OnboardingPage(
            key = "page",
            title = R.string.onboarding_page_title,
            body = R.string.onboarding_page_body,
            bullets = listOf(
                R.string.onboarding_page_bullet_1,
                R.string.onboarding_page_bullet_2,
                R.string.onboarding_page_bullet_3,
            ),
            plate = OnboardingPlate.PAGE,
        ),
        OnboardingPage(
            key = "move",
            title = R.string.onboarding_move_title,
            body = R.string.onboarding_move_body,
            bullets = listOf(
                R.string.onboarding_move_bullet_1,
                R.string.onboarding_move_bullet_2,
                R.string.onboarding_move_bullet_3,
            ),
            plate = OnboardingPlate.MOVE,
        ),
        OnboardingPage(
            key = "history",
            title = R.string.onboarding_history_title,
            body = R.string.onboarding_history_body,
            bullets = listOf(
                R.string.onboarding_history_bullet_1,
                R.string.onboarding_history_bullet_2,
                R.string.onboarding_history_bullet_3,
            ),
            plate = OnboardingPlate.HISTORY,
        ),
        OnboardingPage(
            key = "player",
            title = R.string.onboarding_player_title,
            body = R.string.onboarding_player_body,
            bullets = listOf(
                R.string.onboarding_player_bullet_1,
                R.string.onboarding_player_bullet_2,
                R.string.onboarding_player_bullet_3,
                R.string.onboarding_player_bullet_4,
                R.string.onboarding_player_bullet_5,
            ),
            plate = OnboardingPlate.PLAYER,
        ),
        OnboardingPage(
            key = "settings",
            title = R.string.onboarding_settings_title,
            body = R.string.onboarding_settings_body,
            bullets = listOf(
                R.string.onboarding_settings_bullet_1,
                R.string.onboarding_settings_bullet_2,
                R.string.onboarding_settings_bullet_3,
            ),
            plate = OnboardingPlate.SETTINGS,
            dedication = R.string.onboarding_dedication,
        ),
    )
}
