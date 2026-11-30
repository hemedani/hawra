package ir.hawraa.quran

import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.domain.recitation.AyahUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The URL template contract, pinned on the client side.
 *
 * The backend fills the same placeholders in `src/recitationEditions/buildManifest.ts`, and the two
 * must agree exactly: a template the app resolves differently from the manifest produces a download
 * that lands at one path while playback asks for another, which fails as a 404 on a file the device
 * already holds. These tests are the cheap half of that guarantee.
 */
class AyahUrlTest {

    @Test
    fun `padded in-surah pair - the Inoor and KetabMobin naming`() {
        val template = "https://apiquran.inoor.ir/File/Sound/Recitation/1014/{surah3}{ayah3}.mp3"
        assertEquals(
            "https://apiquran.inoor.ir/File/Sound/Recitation/1014/002005.mp3",
            AyahUrl.fillForVerse(template, surah = 2, ayah = 5, globalAyah = 41),
        )
        // The last verse of the mushaf, and the first — the two ends a wrong pad would break.
        assertEquals(
            "https://x/001001.mp3",
            AyahUrl.fillForVerse("https://x/{surah3}{ayah3}.mp3", 1, 1, 1),
        )
        assertEquals(
            "https://x/114006.mp3",
            AyahUrl.fillForVerse("https://x/{surah3}{ayah3}.mp3", 114, 6, 6236),
        )
    }

    @Test
    fun `global ayah - the AlQuran Cloud naming`() {
        val template = "https://cdn.islamic.network/quran/audio/48/ar.parhizgar/{ayah}.mp3"
        // 2:255 is the 262nd verse of the mushaf (7 in al-Fatiha + 255 in al-Baqarah).
        assertEquals(
            "https://cdn.islamic.network/quran/audio/48/ar.parhizgar/262.mp3",
            AyahUrl.fillForVerse(template, surah = 2, ayah = 255, globalAyah = 262),
        )
    }

    @Test
    fun `the mirror layout matches what buildManifest writes`() {
        // `<editionKey>/ayah/<surah3>/<ayah3>.mp3` — the path the backend stores and serves. A drift
        // here is a device that downloads a file and then cannot find it.
        val template = "/uploads/recitation/shakernejad-murattal-ayah-1014/ayah/{surah3}/{ayah3}.mp3"
        assertEquals(
            "/uploads/recitation/shakernejad-murattal-ayah-1014/ayah/002/029.mp3",
            AyahUrl.fillForVerse(template, surah = 2, ayah = 29, globalAyah = 236),
        )
    }

    @Test
    fun `one template carries only the placeholders it names`() {
        // `{surah3}{ayah3}` must not be disturbed by a global `{ayah}` value, or vice versa.
        val padded = AyahUrl.fillForVerse("https://x/{surah3}{ayah3}.mp3", 2, 5, 41)
        assertFalse(padded.contains("41"))
        assertEquals("https://x/002005.mp3", padded)

        val global = AyahUrl.fillForVerse("https://x/{ayah}.mp3", 2, 5, 41)
        assertEquals("https://x/41.mp3", global)
    }

    @Test
    fun `unresolved placeholders are reported, not shipped`() {
        // A URL with a literal `{ayah3}` in it 404s and looks like a dead source. The resolver must be
        // able to tell "filled" from "I do not know this shape".
        assertFalse(AyahUrl.isUnresolved("https://x/002005.mp3"))
        assertTrue(AyahUrl.isUnresolved("https://x/{ayah3}.mp3"))
        assertTrue(AyahUrl.isUnresolved("https://x/{surah3}/005.mp3"))
        assertTrue(AyahUrl.isUnresolved("{ayah}"))
    }

    @Test
    fun `juz templates pad to two digits`() {
        assertEquals("https://x/Juz-01.mp3", AyahUrl.fillForJuz("https://x/Juz-{juz2}.mp3", 1))
        assertEquals("https://x/Juz-30.mp3", AyahUrl.fillForJuz("https://x/Juz-{juz2}.mp3", 30))
        assertEquals("https://x/7.mp3", AyahUrl.fillForJuz("https://x/{juz}.mp3", 7))
    }

    @Test
    fun `global numbering agrees with the ayah index the app already trusts`() {
        // The fill takes `globalAyah` from the caller; confirm the caller's source of truth produces
        // the numbers the templates were written against.
        assertEquals(1, AyahNumbering.globalAyah(1, 1))
        assertEquals(262, AyahNumbering.globalAyah(2, 255))
        assertEquals(6236, AyahNumbering.globalAyah(114, 6))
    }
}
