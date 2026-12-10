package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.domain.preset.PageLayout
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetMode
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
        val layers = PageLayout.fromPreset(preset(PresetStep.translation("fa.shirazi")), registry)
        assertEquals(1, layers.size)
        assertEquals(PageLayerKind.VERSE, layers.single().kind)
    }

    @Test
    fun the_dual_builtin_projects_verse_plus_both_translations() {
        // Plan 10: with Maleki bundled, the dual preset arranges verse → Ansarian → Maleki.
        val withMaleki = registry + ContentLayer("fa.maleki", LayerKind.TRANSLATION, "ترجمهٔ خواندنی ملکی", "Maleki", "fa")
        val layers = PageLayout.fromPreset(BuiltInPresets.dual, withMaleki)
        assertEquals(
            listOf(PageLayerKind.VERSE, PageLayerKind.TRANSLATION, PageLayerKind.TRANSLATION),
            layers.map { it.kind },
        )
        assertEquals(listOf("fa.ansarian", "fa.maleki"), layers.drop(1).map { it.key })
    }

    @Test
    fun the_dual_builtin_drops_maleki_until_its_text_is_bundled() {
        // Before the owner drops the Maleki text, the registry lacks it — the pane is dropped, never
        // shown empty, and the verse + Ansarian still render (plan 10 MD1).
        val layers = PageLayout.fromPreset(BuiltInPresets.dual, registry)
        assertEquals(listOf("fa.ansarian"), layers.drop(1).map { it.key })
    }

    @Test
    fun the_single_builtin_projects_verse_plus_ansarian() {
        val layers = PageLayout.fromPreset(BuiltInPresets.single, registry)
        assertEquals(
            listOf(PageLayerKind.VERSE, PageLayerKind.TRANSLATION),
            layers.map { it.kind },
        )
        assertEquals("fa.ansarian", layers[1].key)
    }

    /**
     * Round 16: the shipped **manual** preset and the shipped automatic one must put the *same* page
     * in front of the reader. The only difference is behaviour (D124), and a projection that
     * disagreed would be a silent bug — the reader would see one page while the recipe described
     * another.
     */
    @Test
    fun the_manual_builtin_projects_the_same_page_as_the_automatic_one() {
        val withMaleki = registry + ContentLayer("fa.maleki", LayerKind.TRANSLATION, "ترجمهٔ خواندنی ملکی", "Maleki", "fa")
        val automatic = PageLayout.fromPreset(BuiltInPresets.dual, withMaleki)
        val manual = PageLayout.fromPreset(BuiltInPresets.manual, withMaleki)
        assertEquals(automatic.map { it.kind }, manual.map { it.kind })
        assertEquals(automatic.map { it.key }, manual.map { it.key })
        assertEquals(listOf("fa.ansarian", "fa.maleki"), manual.drop(1).map { it.key })
    }

    @Test
    fun a_pinned_audio_edition_marks_the_layer_audio_based_even_before_the_catalogue_loads() {
        val layers = PageLayout.fromPreset(
            preset(PresetStep.translation("fa.ansarian", audioEditionKey = "tarjomeh-guya-ansarian-ayah")),
            registry,
        )
        assertTrue(layers.single { it.key == "fa.ansarian" }.hasAudio)
    }

    /**
     * Round 15 (D124): a **manual** pattern arranges the page exactly like an automatic one. Its
     * steps are not a recipe — nothing ever plays them — but they are the panes, in order.
     */
    @Test
    fun a_manual_pattern_arranges_the_page_from_its_own_layers() {
        val manual = Preset(
            clientId = "p.manual",
            name = "تدریجی",
            mode = PresetMode.MANUAL,
            steps = listOf(PresetStep.tafsir("ar.muyassar"), PresetStep.translation("fa.ansarian")),
        )
        val layers = PageLayout.fromPreset(manual, registry)

        assertEquals(
            listOf(PageLayerKind.VERSE, PageLayerKind.TAFSIR, PageLayerKind.TRANSLATION),
            layers.map { it.kind },
        )
        assertEquals(listOf("ar.muyassar", "fa.ansarian"), layers.drop(1).map { it.key })
    }

    /**
     * A manual pattern switched from an automatic one keeps that recipe (D111), so its ayah and
     * silence steps are still in the list. They must arrange nothing: the page shows panes, and
     * only text steps are panes.
     */
    @Test
    fun a_kept_recipe_contributes_no_panes_to_a_manual_pattern() {
        val switched = Preset(
            clientId = "p.switched",
            name = "تدریجی",
            mode = PresetMode.MANUAL,
            steps = listOf(
                PresetStep.ayah(repeat = 2),
                PresetStep.silence(1_000),
                PresetStep.translation("fa.ansarian"),
            ),
        )
        assertEquals(1, switched.arrangement.size)
        assertEquals(1, switched.layerCount)
        assertEquals(
            listOf(PageLayerKind.VERSE, PageLayerKind.TRANSLATION),
            PageLayout.fromPreset(switched, registry).map { it.kind },
        )
    }

    /** A pattern that arranges nothing says so, instead of claiming an empty layout. */
    @Test
    fun a_manual_pattern_without_layers_arranges_nothing() {
        val bare = Preset(clientId = "p.bare", name = "دستی", mode = PresetMode.MANUAL)
        assertEquals(false, bare.hasArrangement)
        assertEquals(0, bare.layerCount)
        assertEquals(listOf(PageLayerKind.VERSE), PageLayout.fromPreset(bare, registry).map { it.kind })
    }
}
