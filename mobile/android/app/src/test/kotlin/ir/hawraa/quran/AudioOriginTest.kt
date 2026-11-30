package ir.hawraa.quran

import ir.hawraa.quran.domain.download.AyahOrigin
import ir.hawraa.quran.domain.recitation.AudioOrigin
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.domain.recitation.AyahUrl
import ir.hawraa.quran.domain.recitation.Reciter
import ir.hawraa.quran.domain.recitation.ReciterGranularity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Origin classification and the per-verse fallback chain — plan 06's two pure decisions.
 *
 * Both are worth pinning because each fails in a way the reader would experience as a lie rather than a
 * fault: a mislabelled origin credits the wrong party for the audio, and a chain that repeats or keeps
 * the primary URL wastes the retry the listener is waiting on.
 */
class AudioOriginTest {

    @Test
    fun a_kept_verse_is_disk_not_network() {
        assertEquals(AudioOrigin.DISK, AudioOrigin.of("file:///data/user/0/ir.hawraa.quran/files/recitation/x.mp3"))
    }

    @Test
    fun our_own_mirror_is_detected_by_path_not_host() {
        // The same build runs against loopback, a LAN IP or the deployed domain. Matching `/uploads/`
        // rather than a hostname is what keeps "this came from us" true across all three.
        assertEquals(AudioOrigin.SELF, AudioOrigin.of("http://localhost:1407/uploads/recitation/a/ayah/001/001.mp3"))
        assertEquals(AudioOrigin.SELF, AudioOrigin.of("https://quran.example.org/uploads/recitation/a/ayah/001/001.mp3"))
    }

    @Test
    fun each_archive_names_itself() {
        assertEquals(AudioOrigin.NOOR, AudioOrigin.of("https://apiquran.inoor.ir/File/Sound/Recitation/0001/001001.mp3"))
        assertEquals(AudioOrigin.MOBIN, AudioOrigin.of("https://asset.nasimrezvan.com/data/Parhizgar/001001.mp3"))
        assertEquals(AudioOrigin.OTHER, AudioOrigin.of("https://cdn.islamic.network/quran/audio/48/ar.parhizgar/1.mp3"))
        assertEquals(AudioOrigin.OTHER, AudioOrigin.of("https://somewhere-unknown.example/x.mp3"))
    }

    @Test
    fun only_a_foreign_archive_counts_as_a_fallback() {
        assertFalse(AudioOrigin.DISK.isFallback)
        assertFalse(AudioOrigin.SELF.isFallback)
        // AlQuran Cloud is not our server either: if it is serving audio, the reader should know.
        assertTrue(AudioOrigin.OTHER.isFallback)
        assertTrue(AudioOrigin.NOOR.isFallback)
        assertTrue(AudioOrigin.MOBIN.isFallback)
    }

    @Test
    fun a_voice_chains_mirror_then_own_archive_then_partners() {
        val voice = Reciter(
            key = "parhizgar",
            nameFa = "پرهیزگار",
            nameEn = "Parhizgar",
            style = "murattal",
            bitrate = 48,
            urlTemplate = "http://srv/uploads/recitation/parhizgar-murattal-ayah-48/ayah/{surah3}/{ayah3}.mp3",
            editionKey = "parhizgar-murattal-ayah-48",
            fallbackTemplates = listOf(
                "https://asset.nasimrezvan.com/data/Parhizgar/{surah3}{ayah3}.mp3",
                "https://apiquran.inoor.ir/File/Sound/Recitation/0030/{surah3}{ayah3}.mp3",
            ),
        )
        val chain = voice.urlCandidates(2, 5, AyahNumbering.globalAyah(2, 5)!!)
        assertEquals(3, chain.size)
        assertEquals("http://srv/uploads/recitation/parhizgar-murattal-ayah-48/ayah/002/005.mp3", chain[0])
        assertEquals("https://asset.nasimrezvan.com/data/Parhizgar/002005.mp3", chain[1])
        assertEquals("https://apiquran.inoor.ir/File/Sound/Recitation/0030/002005.mp3", chain[2])
        assertEquals(AudioOrigin.SELF, AudioOrigin.of(chain[0]))
        assertEquals(AudioOrigin.MOBIN, AudioOrigin.of(chain[1]))
        assertEquals(AudioOrigin.NOOR, AudioOrigin.of(chain[2]))
    }

    @Test
    fun a_chain_never_repeats_a_url_or_keeps_an_unfilled_template() {
        val voice = Reciter(
            key = "x", nameFa = "", nameEn = "", style = "murattal", bitrate = 64,
            urlTemplate = "https://a/{ayah}.mp3",
                // Same resolved URL through a different placeholder, plus a whole-juz template that a
            // per-verse fill cannot answer and must therefore drop rather than pass through.
            fallbackTemplates = listOf("https://a/{surah3}{ayah3}.mp3", "https://b/{juz}.mp3"),
        )
        val chain = voice.urlCandidates(1, 1, 1)
        assertEquals(listOf("https://a/1.mp3", "https://a/001001.mp3"), chain)
    }

    @Test
    fun a_voice_with_no_chain_is_honest_about_it() {
        // Sudais exists on one archive. Padding the chain with the same URL twice would make the
        // engine retry a request it just made while the listener waits.
        val voice = Reciter(
            key = "sudais", nameFa = "", nameEn = "", style = "tartil", bitrate = 40,
            urlTemplate = "http://srv/uploads/recitation/sudais-tartil-ayah-inoor/ayah/{surah3}/{ayah3}.mp3",
        )
        assertEquals(1, voice.urlCandidates(1, 1, 1).size)
    }

    @Test
    fun mirror_path_layout_matches_the_backend() {
        assertEquals(
            "shakernejad-murattal-ayah-1014/ayah/002/255.mp3",
            AyahOrigin.relativePath("shakernejad-murattal-ayah-1014", 2, 255),
        )
        assertEquals(
            "https://srv/uploads/recitation/a/ayah/001/007.mp3",
            AyahOrigin.mirrorUrl("a/ayah/001/007.mp3", "https://srv/"),
        )
    }

    /** An empty template list resolves to no origins, which is how guya says "speak the text". */
    @Test
    fun no_templates_is_an_empty_chain_not_a_crash() {
        assertTrue(AyahUrl.fillAll(emptyList(), 1, 1, 1).isEmpty())
        assertTrue(AyahUrl.fillAll(listOf(""), 1, 1, 1).isEmpty())
    }
}
