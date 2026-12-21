package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import ir.hawraa.quran.core.AppNotice
import ir.hawraa.quran.core.AppNoticeKind
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.AppNoticeHost
import ir.hawraa.quran.ui.components.LocalBackdrop
import ir.hawraa.quran.ui.components.backdropSource
import ir.hawraa.quran.ui.components.rememberBackdrop
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The account/connection toast in both themes and both locales, on the same glass as the shell. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class AppNoticeScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun shot(language: AppLanguage, theme: ThemeMode, kind: AppNoticeKind, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    val backdrop = rememberBackdrop()
                    CompositionLocalProvider(LocalBackdrop provides backdrop) {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().backdropSource(backdrop, zIndex = 1f)) {
                                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                            }
                            AppNoticeHost(
                                notices = flowOf(AppNotice(kind, action = { })),
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bmp = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun sessionExpired_light_fa() = shot(
        AppLanguage.PERSIAN, ThemeMode.LIGHT, AppNoticeKind.SESSION_EXPIRED,
        "app-notice-session-expired-light-fa.png",
    )

    @Test
    fun sessionExpired_dark_fa() = shot(
        AppLanguage.PERSIAN, ThemeMode.DARK, AppNoticeKind.SESSION_EXPIRED,
        "app-notice-session-expired-dark-fa.png",
    )

    @Test
    fun serverUnavailable_light_en() = shot(
        AppLanguage.ENGLISH, ThemeMode.LIGHT, AppNoticeKind.SERVER_UNAVAILABLE,
        "app-notice-server-unavailable-light-en.png",
    )

    @Test
    fun serverUnavailable_dark_en() = shot(
        AppLanguage.ENGLISH, ThemeMode.DARK, AppNoticeKind.SERVER_UNAVAILABLE,
        "app-notice-server-unavailable-dark-en.png",
    )
}
