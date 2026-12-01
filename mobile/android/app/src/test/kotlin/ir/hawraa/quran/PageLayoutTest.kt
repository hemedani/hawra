package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.domain.preset.PageLayout
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page layout is the *display projection* of a preset (plan 03 D36): ordered layers,
 * repeats collapsed, silence invisible, the verse always first. These are the rules the reader
 * renders and play follows — pinned here so the two can never drift apart silently.
 */
class PageLayoutTest {

    private val registry = listOf(
        ContentLayer("fa.ansarian", LayerKind.TRANSLATION, "ترجمه انصاریان", "Ansarian", "fa"),
        ContentLayer("fa.fooladvand", LayerKind.TRANSLATION, "ترجمه فولادوند", "Fooladvand", "fa"),
        ContentLayer("ar.muyassar", LayerKind.TAFSIR, "تفسیر بسیار ساده", "Muyassar", "ar"),
    )

    private fun preset(vararg steps: PresetStep) =
        Preset(clientId = "p", name = "چیدمان", steps = steps.toList())

    @Test
    fun no_preset_means_the_default_arrangement() {
        assertTrue(PageLayout.fromPreset(null, registry).isEmpty())
    }

    @Test
    fun the_verse_always_leads_and_repeats_collapse() {
        val layers = PageLayout.fromPreset(
            preset(
                PresetStep.ayah(repeat = 2, reciterKey = "shakernejad"),
                PresetStep.translation("fa.ansarian"),
                PresetStep.translation("fa.ansarian"),
                PresetStep.silence(800, fromVerse = true),
            ),
            registry,
        )
        assertEquals(
            listOf(PageLayerKind.VERSE, PageLayerKind.TRANSLATION),
            layers.map { it.kind },
        )
        assertEquals("fa.ansarian", layers[1].key)
    }

    @Test
    fun a_recipe_starting_on_a_translation_still_shows_the_ayah_first() {
        val layers = PageLayout.fromPreset(
            preset(PresetStep.translation("fa.fooladvand"), PresetStep.ayah()),
            registry,
        )
        assertEquals(PageLayerKind.VERSE, layers.first().kind)
        assertEquals("fa.fooladvand", layers[1].key)
    }

    @Test
    fun tafsir_layers_are_named_and_flagged_for_audio() {
        val layers = PageLayout.fromPreset(
            preset(PresetStep.tafsir("ar.muyassar")),
            registry,
            audioKeys = setOf("ar.muyassar"),
        )
        val tafsir = layers.single { it.kind == PageLayerKind.TAFSIR }
        assertEquals("تفسیر بسیار ساده", tafsir.nameFa)
        assertTrue(tafsir.hasAudio)
        val silent = PageLayout.fromPreset(preset(PresetStep.tafsir("ar.muyassar")), registry)
        assertTrue(silent.single { it.kind == PageLayerKind.TAFSIR }.hasAudio.not())
    }

    @Test
    fun a_step_naming_an_unbundled_key_gets_no_pane() {
        // The page must never show an empty pane for a key the bundle lacks; playback reports
        // the miss separately (PresetSequence.missingTextKeys).
        val layers = PageLayout.fromPreset(preset(PresetStep.translation("fa.maleki")), registry)
        assertEquals(1, layers.size)
        assertEquals(PageLayerKind.VERSE, layers.single().kind)
    }

    @Test
    fun short_names_drop_the_kind_word_in_both_scripts() {
        // Plan 03 D49: the page carries «انصاریان», never «ترجمه انصاریان».
        assertEquals("انصاریان", ir.hawraa.quran.domain.preset.shortLayerName("ترجمه انصاریان"))
        assertEquals("فولادوند", ir.hawraa.quran.domain.preset.shortLayerName("ترجمه فولادوند"))
        assertEquals("خرمشاهی", ir.hawraa.quran.domain.preset.shortLayerName("ترجمه خرمشاهی"))
        assertEquals("بسیار ساده", ir.hawraa.quran.domain.preset.shortLayerName("تفسیر بسیار ساده (عربی)"))
        assertEquals("انصاریان", ir.hawraa.quran.domain.preset.shortLayerName("ترجمهٔ انصاریان"))
        assertEquals("Ansarian", ir.hawraa.quran.domain.preset.shortLayerName("Ansarian (Persian)"))
        assertEquals("Fooladvand", ir.hawraa.quran.domain.preset.shortLayerName("Fooladvand (Persian)"))
        assertEquals("Muyassar", ir.hawraa.quran.domain.preset.shortLayerName("Tafsir Muyassar (Arabic)"))
        assertEquals("Al-Mizan", ir.hawraa.quran.domain.preset.shortLayerName("Al-Mizan Tafsir"))
        assertEquals("Ansarian", ir.hawraa.quran.domain.preset.shortLayerName("Ansarian Translation"))
        assertEquals("Ansarian", ir.hawraa.quran.domain.preset.shortLayerName("Translation Ansarian"))
    }

    @Test
    fun short_names_never_strip_to_blank() {
        // A name that is only a kind word keeps its full form; the label must never be empty.
        assertEquals("ترجمه", ir.hawraa.quran.domain.preset.shortLayerName("ترجمه"))
        assertEquals("Tafsir", ir.hawraa.quran.domain.preset.shortLayerName("Tafsir"))
        val layer = ir.hawraa.quran.domain.preset.PageLayer(
            kind = PageLayerKind.TRANSLATION,
            key = "fa.ansarian",
            nameFa = "ترجمه انصاریان",
            nameEn = "Ansarian (Persian)",
            hasAudio = false,
        )
        assertEquals("انصاریان", layer.shortName(persian = true))
        assertEquals("Ansarian", layer.shortName(persian = false))
    }

    @Test
    fun a_pinned_audio_edition_marks_the_layer_audio_based_even_before_the_catalogue_loads() {
        val layers = PageLayout.fromPreset(
            preset(PresetStep.translation("fa.ansarian", audioEditionKey = "tarjomeh-guya-ansarian-ayah")),
            registry,
        )
        assertTrue(layers.single { it.key == "fa.ansarian" }.hasAudio)
    }
}
