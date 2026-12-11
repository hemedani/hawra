package ir.hawraa.quran

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.settings.QuranFace
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.quran.LocalQuranFace
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalQuranColors
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The ink-layer gate: does the three-layer split actually register on Android's own text stack,
 * and do the waqf signs print in the ink their meaning asks for?
 *
 * Robolectric's native graphics gives real Skia and real HarfBuzz over the **bundled** faces, so
 * this is the closest thing to the device that a JVM test can be. PNGs land in
 * `app/build/screenshots/quran-ink-*.png`.
 *
 * The verses are chosen for what they exercise, not for beauty:
 *
 *  * `17:15` — all three meanings on one line, so the per-meaning clip is doing real work;
 *  * `2:2`   — two ۛ (تعانق) signs on adjacent words, both stop;
 *  * `36:52` — the only word in the book with two different signs (`مَّرۡقَدِنَاۜۗ`);
 *  * `8:72`  — the owner's own example: `وَلَٰيَتِهِم`, whose dagger alef must be **ink, not gold**.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class QuranInkScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private companion object {
        val content by lazy {
            val context = ApplicationProvider.getApplicationContext<Context>()
            runBlocking { QuranContentRepository(context).content() }
        }

        /** The verses this gate photographs, and why each one is here. */
        val VERSE_KEYS = listOf(
            17 to 15, 2 to 2, 36 to 52, 8 to 72,
            51 to 6, 51 to 8, 51 to 15, 51 to 50,
            2 to 24, 2 to 262,
        )
    }

    private fun text(surah: Int, ayah: Int): String =
        content.pages.flatMap { it.verses }.first { it.surah == surah && it.ayah == ayah }.textUthmani

    private fun capture(name: String): Bitmap {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    @Composable
    private fun Verses(
        keys: List<Pair<Int, Int>> = VERSE_KEYS,
        size: Int = 30,
        muteSilentLetters: Boolean = true,
    ) {
        val quran = LocalQuranColors.current
        Column(Modifier.fillMaxSize().background(quran.page).padding(horizontal = 16.dp, vertical = 12.dp)) {
            for ((surah, ayah) in keys) {
                QuranText(
                    text = text(surah, ayah),
                    letterColor = quran.letter,
                    diacriticColor = quran.diacritic,
                    fontSize = size.sp,
                    lineHeight = quranLineHeight(size),
                    muteSilentLetters = muteSilentLetters,
                )
            }
        }
    }

    @Test
    fun every_face_in_light() = captureEveryFace(ThemeMode.LIGHT, "light")

    @Test
    fun every_face_in_dark() = captureEveryFace(ThemeMode.DARK, "dark")

    /**
     * One composition, four captures: `setContent` may only be called once per test, so the face is
     * a piece of state that the capture loop steps through.
     */
    private fun captureEveryFace(theme: ThemeMode, label: String) {
        val face = mutableStateOf(QuranFace.entries.first())
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = theme) {
                    CompositionLocalProvider(LocalQuranFace provides face.value) { Verses() }
                }
            }
        }
        for (candidate in QuranFace.entries) {
            composeRule.runOnIdle { face.value = candidate }
            capture("quran-ink-${candidate.key}-$label.png")
        }
    }

    /**
     * One verse at a time, large, so the smallest strokes on the page can actually be looked at:
     * this is the image to open when a sign's ink or its registration is in question.
     */
    /** The two owner-reported verses, in every face — the waqf placement differs by face. */
    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h2000dp-xxhdpi")
    fun reported_verses_in_every_face() {
        val face = mutableStateOf(QuranFace.SCHEHERAZADE)
        val key = mutableStateOf(2 to 24)
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalQuranFace provides face.value) {
                        Verses(keys = listOf(key.value), size = 44)
                    }
                }
            }
        }
        for (candidate in listOf(2 to 24, 2 to 262, 51 to 50)) {
            for (candidateFace in QuranFace.entries) {
                composeRule.runOnIdle {
                    face.value = candidateFace
                    key.value = candidate
                }
                capture("quran-ink-reported-${candidateFace.key}-${candidate.first}-${candidate.second}.png")
            }
        }
    }

    /**
     * Muting a silent letter must not move its neighbours. A `SpanStyle` used to end the shaping
     * run inside `ٱللَّهِ`: the lām jumped roughly a quarter em into the shadda while the marks
     * layer still shaped the whole word. Compare the two renders' *ink silhouettes* — a faint
     * muted letter and a full one both count as ink — over the verse's second line.
     */
    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h2000dp-xxhdpi")
    fun muting_a_silent_letter_does_not_move_the_allah_shadda() {
        val muted = mutableStateOf(true)
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalQuranFace provides QuranFace.SCHEHERAZADE) {
                        Verses(keys = listOf(2 to 262), size = 44, muteSilentLetters = muted.value)
                    }
                }
            }
        }
        val captures = mutableMapOf<Boolean, Bitmap>()
        for (on in listOf(true, false)) {
            composeRule.runOnIdle { muted.value = on }
            captures[on] = capture("quran-ink-silent-probe-${if (on) "muted" else "full"}.png")
        }
        assertSameInkGeometry(captures.getValue(true), captures.getValue(false))
    }

    private fun assertSameInkGeometry(muted: Bitmap, full: Bitmap) {
        val crop = Rect(600, 300, 900, 500) // the line carrying سَبِيلِ ٱللَّهِ in 2:262
        val background = full.getPixel(0, 0)
        val bg = (Color.red(background) + Color.green(background) + Color.blue(background)) / 3f
        fun mask(bitmap: Bitmap): BooleanArray {
            val region = Bitmap.createBitmap(bitmap, crop.left, crop.top, crop.width(), crop.height())
            val pixels = IntArray(region.width * region.height)
            region.getPixels(pixels, 0, region.width, 0, 0, region.width, region.height)
            val lightness = pixels.map {
                (Color.red(it) + Color.green(it) + Color.blue(it)) / 3f
            }
            val darkest = lightness.minOrNull() ?: return BooleanArray(pixels.size)
            // 12% of the letter/background contrast is faint enough to include a muted letter.
            val threshold = bg - 0.12f * (bg - darkest)
            return BooleanArray(pixels.size) { lightness[it] < threshold }
        }
        val a = mask(muted)
        val b = mask(full)
        val differing = a.indices.count { a[it] != b[it] }
        assertTrue(
            "muting moved glyphs: $differing of ${a.size} pixels differ in the Allah line",
            differing * 100 < a.size,
        )
    }

    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h2000dp-xxhdpi")
    fun each_verse_alone() {
        val key = mutableStateOf(VERSE_KEYS.first())
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalQuranFace provides QuranFace.SCHEHERAZADE) {
                        Verses(keys = listOf(key.value), size = 44)
                    }
                }
            }
        }
        for (candidate in VERSE_KEYS) {
            composeRule.runOnIdle { key.value = candidate }
            capture("quran-ink-verse-${candidate.first}-${candidate.second}.png")
        }
    }

    private fun pixels(bitmap: Bitmap): IntArray =
        IntArray(bitmap.width * bitmap.height).also { out ->
            bitmap.getPixels(out, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        }
}
