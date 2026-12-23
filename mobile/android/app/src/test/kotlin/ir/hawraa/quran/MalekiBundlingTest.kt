package ir.hawraa.quran

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.PageLayout
import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.TranslationKeys
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Maleki is bundled (plan 10 MD1) — the whole point of the drop-file + builder change. This reads the
 * *real committed asset* so the claim "both translations are available on install" is proven against
 * what ships, not a fixture.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class MalekiBundlingTest {

    private companion object {
        val content: ir.hawraa.quran.domain.quran.QuranContent by lazy {
            runBlocking {
                QuranContentRepository(ApplicationProvider.getApplicationContext()).content()
            }
        }
    }

    @Test
    fun the_registry_carries_ansarian_then_maleki() {
        val translations = content.layers.filter { it.kind == LayerKind.TRANSLATION }.map { it.key }
        assertEquals(listOf(TranslationKeys.ANSARIAN, TranslationKeys.MALEKI), translations)
    }

    @Test
    fun a_verse_carries_both_translations() {
        val v11 = content.pages.first().verses.first { it.surah == 1 && it.ayah == 1 }
        assertNotNull(v11.layerText(TranslationKeys.ANSARIAN))
        assertNotNull(v11.layerText(TranslationKeys.MALEKI))
        val maleki = v11.layerText(TranslationKeys.MALEKI).orEmpty()
        assertTrue("Maleki 1:1 is the readable basmala", maleki.contains("به نام خدا"))
    }

    @Test
    fun the_dual_builtin_projects_verse_and_both_translations() {
        val layers = PageLayout.fromPreset(BuiltInPresets.automatic, content.layers)
        assertEquals(
            listOf(PageLayerKind.VERSE, PageLayerKind.TRANSLATION, PageLayerKind.TRANSLATION),
            layers.map { it.kind },
        )
        assertEquals(listOf(TranslationKeys.MALEKI, TranslationKeys.ANSARIAN), layers.drop(1).map { it.key })
    }

    @Test
    fun maleki_covers_the_overwhelming_majority_of_verses() {
        val total = content.pages.sumOf { it.verses.size }
        val withMaleki = content.pages.sumOf { page ->
            page.verses.count { it.layerText(TranslationKeys.MALEKI) != null }
        }
        // The readable translation merges a few verses into one paragraph, so a small number of gaps
        // are expected and honest; the coverage must still be near-complete.
        assertTrue("Maleki coverage too low: $withMaleki/$total", withMaleki.toDouble() / total >= 0.95)
    }
}
