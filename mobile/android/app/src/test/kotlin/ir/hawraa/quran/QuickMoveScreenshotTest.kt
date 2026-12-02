package ir.hawraa.quran

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.reader.MushafAtlas
import ir.hawraa.quran.ui.screens.reader.QuickMoveBody
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The quick-move atlas, captured (round 5, D54).
 *
 * The sheet body is composed **directly** rather than through `GlassSheet` (AD25): the sheet is a
 * `ModalBottomSheet`, which renders into its own window and never appears in
 * `captureToImage()`. The stage paints the sheet's own `canvasBase` underneath, so the capture is
 * the surface a reader actually sees rather than a transparent column on the ambient canvas.
 *
 * These captures are the gate for the map's legibility: the three bands must read as three
 * different rhythms (114 surahs, 30 juz, 60 hizb), the needle must be findable at a glance, and
 * the four coordinates must be readable without counting pixels.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class QuickMoveScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private fun atlas(): MushafAtlas = requireNotNull(MushafAtlas.build(content.pages, content.surahs))

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun stage(
        language: AppLanguage,
        theme: ThemeMode,
        surah: Int,
        ayah: Int,
        name: String,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    val tokens = LocalHawraaTokens.current
                    val geometry = LocalHawraaGeometry.current
                    val atlas = atlas()
                    val page = atlas.pageIndexOf(surah, ayah)
                    Box(Modifier.fillMaxSize().background(tokens.canvasBase)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(geometry.screenPadding),
                        ) {
                            QuickMoveBody(
                                atlas = atlas,
                                page = page,
                                ayah = ayah,
                                persian = language == AppLanguage.PERSIAN,
                                onPage = {},
                                onAyah = {},
                                onGo = {},
                            )
                        }
                    }
                }
            }
        }
        // The body must have drawn its map and its action before the shutter.
        composeRule.onNodeWithTag("quick-move-atlas").assertExists()
        composeRule.onNodeWithTag("quick-move-go").assertExists()
        capture(name)
    }

    /** Persian, light: al-Kahf 10 — a surah in the middle of the book, on page 294 of 604. */
    @Test
    fun quick_move_atlas_fa() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, surah = 18, ayah = 10, name = "quick-move-fa.png")
    }

    /** English, dark: al-Baqarah 255 — the widest surah band, so the map's scale is visible. */
    @Test
    fun quick_move_atlas_en_dark() {
        stage(
            AppLanguage.ENGLISH,
            ThemeMode.DARK,
            surah = 2,
            ayah = 255,
            name = "quick-move-en-dark.png",
        )
    }

    /** The opening of the book: the needle at the leading edge, the first surah band at full width. */
    @Test
    fun quick_move_atlas_first_page_fa() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, surah = 1, ayah = 1, name = "quick-move-start-fa.png")
    }
}
