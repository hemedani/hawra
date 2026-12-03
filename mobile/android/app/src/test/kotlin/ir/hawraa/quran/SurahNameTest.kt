package ir.hawraa.quran

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.quran.SurahInfo
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.quran.displayName
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Surah names are content in both languages; they follow the **app** language, not the JVM
 * default locale. The device here is pinned English so a Persian assertion can only pass if
 * [LocalizedApp] really overrode the locale and [displayName] reads it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
class SurahNameTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val baqarah = SurahInfo(
        number = 2,
        nameArabic = "البقرة",
        nameFa = "بقره",
        nameEn = "Al-Baqarah",
        ayahCount = 286,
        revelationPlace = "madinah",
        bismillahPre = true,
    )

    @Test
    fun pure_displayName_honors_tag_and_falls_back_on_blank() {
        assertEquals("بقره", baqarah.displayName("fa"))
        assertEquals("Al-Baqarah", baqarah.displayName("en"))
        assertEquals("بقره", baqarah.copy(nameEn = "").displayName("en"))
        assertEquals("Al-Baqarah", baqarah.copy(nameFa = "").displayName("fa"))
    }

    @Test
    fun persian_app_language_uses_persian_name_when_system_is_english() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                Text(baqarah.displayName())
            }
        }
        composeRule.onNodeWithText("بقره").assertIsDisplayed()
    }

    @Test
    fun english_app_language_uses_english_name_when_system_is_english() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.ENGLISH) {
                Text(baqarah.displayName())
            }
        }
        composeRule.onNodeWithText("Al-Baqarah").assertIsDisplayed()
    }

    @Test
    fun persian_app_language_names_surah_in_separator_too() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                Text(baqarah.displayName())
            }
        }
        composeRule.onNodeWithText("Al-Baqarah").assertDoesNotExist()
        composeRule.onNodeWithText("بقره").assertIsDisplayed()
    }
}
