package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.LocalBackdrop
import ir.hawraa.quran.ui.components.SupportToastBanner
import ir.hawraa.quran.ui.components.backdropSource
import ir.hawraa.quran.ui.components.rememberBackdrop
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The support ask tucked under the header (plan 24, D6/D10).
 *
 * This mirrors `ScreenFrame`'s chrome ordering — body, then the banner, then the header on top — so the
 * capture proves the three things the owner asked for: the **header sits in front** of the ask, the ask's
 * **square top corners are hidden** behind the capsule (no "muffin top"), and its **first text line is
 * fully visible**. The banner is drawn directly (rather than through the cadence store) so the state is
 * deterministic; the geometry constants are the same ones `ScreenFrame` uses.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class SupportToastScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun Frame() {
        val geo = LocalHawraaGeometry.current
        val density = LocalDensity.current
        val backdrop = rememberBackdrop()
        var headerHeight by remember { mutableStateOf(100.dp) }

        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().backdropSource(backdrop, zIndex = 1f)) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFF6F0DE)))
                }
                // Banner first (below), header second (on top) — the fixed ScreenFrame ordering.
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(top = headerHeight - geo.header.margin - geo.radius.xl)
                        .clipToBounds(),
                ) {
                    SupportToastBanner(
                        onDismiss = {},
                        modifier = Modifier.padding(horizontal = geo.header.margin),
                    )
                }
                GlassHeader(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .onGloballyPositioned { c ->
                            if (c.size.height > 0) {
                                headerHeight = with(density) { c.size.height.toDp() }
                            }
                        },
                    title = stringResource(R.string.settings_title),
                    userTitle = true,
                )
            }
        }
    }

    private fun shot(language: AppLanguage, theme: ThemeMode, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) { Frame() }
            }
        }
        composeRule.waitForIdle()
        val bmp = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun supportToast_light_fa() = shot(AppLanguage.PERSIAN, ThemeMode.LIGHT, "support-toast-light-fa.png")

    @Test
    fun supportToast_dark_fa() = shot(AppLanguage.PERSIAN, ThemeMode.DARK, "support-toast-dark-fa.png")

    @Test
    fun supportToast_light_en() = shot(AppLanguage.ENGLISH, ThemeMode.LIGHT, "support-toast-light-en.png")

    @Test
    fun supportToast_dark_en() = shot(AppLanguage.ENGLISH, ThemeMode.DARK, "support-toast-dark-en.png")
}
