package ir.hawraa.quran

import ir.hawraa.quran.data.quran.ContentPackCodec
import ir.hawraa.quran.domain.quran.ContentPackEntry
import ir.hawraa.quran.domain.quran.LayerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The text-download fallback (plan 10): the app rebuilds a pack from a raw `sura|aya|text` upstream
 * when the backend mirror is down. These are the pure pieces — the parse, the re-serialise, and the
 * "can we fall back at all" gate.
 */
class ContentPackFallbackTest {

    private fun entry(upstream: String = "https://tanzil.net/trans/fa.fooladvand", srcSha: String = "deadbeef") =
        ContentPackEntry(
            key = "fa.fooladvand", kind = LayerKind.TRANSLATION, nameFa = "فولادوند", nameEn = "Fooladvand",
            language = "fa", license = "Tanzil", source = "Tanzil.net", sourceUrl = "https://tanzil.net/trans/fa.fooladvand",
            bytes = 100, sha256 = "packsha", path = "/uploads/content/fa.fooladvand.json", verseCount = 2,
            upstreamUrl = upstream, sourceSha256 = srcSha,
        )

    @Test
    fun tanzil_text_parses_into_the_verse_map() {
        val raw = "# comment\n1|1|به نام خدا\n1|2|ستایش خدا را\n2|1|الحمدلله با خطای | مجاز\n"
        val verses = ContentPackCodec.tanzilVerses(raw)
        assertEquals("به نام خدا", verses["1:1"])
        assertEquals("ستایش خدا را", verses["1:2"])
        // A pipe inside the text is preserved (split with limit 3).
        assertEquals("الحمدلله با خطای | مجاز", verses["2:1"])
        assertEquals(3, verses.size)
    }

    @Test
    fun a_rebuilt_pack_reads_back_as_the_same_layer() {
        val e = entry()
        val verses = mapOf("1:1" to "الف", "1:2" to "ب")
        val json = ContentPackCodec.encodePack(e, verses)
        val pack = ContentPackCodec.pack(json, expectedKey = "fa.fooladvand")
        assertEquals(LayerKind.TRANSLATION, pack.kind)
        assertEquals("الف", pack.verses["1:1"])
        assertEquals("ب", pack.verses["1:2"])
    }

    @Test
    fun fallback_needs_both_an_upstream_and_its_checksum() {
        assertTrue(entry().hasFallback)
        assertFalse(entry(upstream = "").hasFallback)
        assertFalse(entry(srcSha = "").hasFallback)
    }
}
