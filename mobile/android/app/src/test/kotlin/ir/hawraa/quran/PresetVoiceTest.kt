package ir.hawraa.quran

import ir.hawraa.quran.data.quran.RecitationCatalog
import ir.hawraa.quran.domain.recitation.Reciter
import ir.hawraa.quran.domain.recitation.ReciterGranularity
import ir.hawraa.quran.ui.screens.reader.presetVoice
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The voice a preset run picks. The rule under test is the owner's: a preset recites **verse by
 * verse**, so it must land on a per-ayah edition, and the reciter it pins wins — a pinned juz-only
 * voice may never be substituted into a verse-level queue.
 *
 * The juz-only voice here is a **synthetic** one. Shakernejad — the catalogue's default and the voice
 * the shipped presets pin — is published verse by verse (Inoor edition `shakernejad-murattal-ayah-1014`),
 * so he must never be used as the "juz-only" example; the last test guards exactly that.
 */
class PresetVoiceTest {

    private fun ayahReciter(key: String) = Reciter(
        key = key,
        nameFa = key,
        nameEn = key,
        style = "murattal",
        bitrate = 48,
        urlTemplate = "https://cdn.test/$key/{ayah}.mp3",
        granularity = ReciterGranularity.AYAH,
    )

    private fun juzReciter(key: String) = ayahReciter(key).copy(
        style = "tartil",
        urlTemplate = "https://cdn.test/$key/{juz2}.mp3",
        granularity = ReciterGranularity.JUZ,
    )

    /** A juz-only voice, so the "skip a pin we cannot honour" branch has something to skip. */
    private val juzOnly = juzReciter("minshawi")

    private val catalog = RecitationCatalog(
        reciters = listOf(juzOnly, ayahReciter("shakernejad"), ayahReciter("parhizgar"), ayahReciter("alafasy")),
        defaultReciterKey = "shakernejad",
    )

    @Test
    fun the_pinned_per_ayah_reciter_wins() {
        val voice = presetVoice("alafasy", catalog, selected = ayahReciter("parhizgar"))
        assertEquals("alafasy", voice?.key)
    }

    @Test
    fun a_pinned_juz_reciter_falls_back_to_the_per_ayah_selection() {
        val voice = presetVoice("minshawi", catalog, selected = ayahReciter("parhizgar"))
        assertEquals("parhizgar", voice?.key)
    }

    @Test
    fun with_no_pin_the_per_ayah_selection_is_used() {
        val voice = presetVoice(null, catalog, selected = ayahReciter("alafasy"))
        assertEquals("alafasy", voice?.key)
    }

    @Test
    fun when_both_pin_and_selection_are_juz_only_the_per_ayah_default_is_picked() {
        // Both candidates are unusable, so the resolver reaches the catalogue default — which is
        // per-ayah and therefore honoured.
        val voice = presetVoice("minshawi", catalog, selected = juzOnly)
        assertEquals("shakernejad", voice?.key)
    }

    @Test
    fun with_no_catalogue_the_selection_is_returned_as_is() {
        val voice = presetVoice("minshawi", catalog = null, selected = juzOnly)
        assertEquals("minshawi", voice?.key)
    }

    /**
     * Round 17: the app's default voice is published verse by verse, so pinning him is not a
     * degraded case — the preset gets exactly the reciter it asked for.
     */
    @Test
    fun the_default_voice_is_honoured_because_it_is_per_ayah() {
        val voice = presetVoice("shakernejad", catalog, selected = ayahReciter("alafasy"))
        assertEquals("shakernejad", voice?.key)
    }
}
