package ir.hawraa.quran.ui.quran

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import ir.hawraa.quran.domain.quran.SurahInfo
import ir.hawraa.quran.ui.appLocale

/**
 * Surah names are content, not UI chrome: they come from the bundled asset in both languages,
 * so adding a language costs no new strings.
 *
 * The language follows the **app** language, not the process default locale. `LocalizedApp`
 * applies per-app language to `LocalContext`/`LocalConfiguration` and deliberately never mutates
 * `Locale.getDefault()`, so reading the JVM default would keep returning English names on a
 * Persian app. [appLocale] is the same source `stringResource` uses.
 */
@Composable
fun SurahInfo.displayName(): String =
    displayName(LocalConfiguration.current.appLocale().language)

/** Pure form for tests and non-composable callers. Blank falls back to the other language. */
fun SurahInfo.displayName(languageTag: String): String =
    if (languageTag.startsWith("fa")) nameFa.ifBlank { nameEn } else nameEn.ifBlank { nameFa }
