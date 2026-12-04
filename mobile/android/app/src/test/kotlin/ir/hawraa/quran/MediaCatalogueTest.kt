package ir.hawraa.quran

import ir.hawraa.quran.data.media.MediaCodec
import ir.hawraa.quran.data.media.MediaEditionDto
import ir.hawraa.quran.data.media.chooseMediaEdition
import ir.hawraa.quran.data.media.mediaForDownload
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The media catalogue's two pure decisions: how a wire row becomes a domain edition, and which
 * verified edition a step asking for a content type + text key should use. Both run without a
 * client or a coroutine, so the policy that decides what guya audio plays is pinned here.
 */
class MediaCatalogueTest {

    private fun edition(
        key: String,
        type: MediaContentType = MediaContentType.TRANSLATION,
        textKey: String? = null,
        availability: String = "verified",
        isDefault: Boolean = false,
    ) = MediaEdition(
        key = key,
        contentType = type,
        labelFa = key,
        labelEn = key,
        granularity = EditionGranularity.AYAH,
        urlTemplate = "/uploads/recitation/$key/ayah/{ayah}.mp3",
        fileExtension = "mp3",
        language = "fa",
        textKey = textKey,
        narrator = null,
        availability = availability,
        isDefault = isDefault,
    )

    @Test
    fun a_matching_default_beats_everything() {
        val exactDefault = edition("exact-default", textKey = "fa.ansarian", isDefault = true)
        val other = edition("other", textKey = "fa.maleki")
        val pick = chooseMediaEdition(listOf(other, exactDefault), textKey = "fa.ansarian")
        assertEquals("exact-default", pick?.key)
    }

    @Test
    fun a_matching_non_default_beats_a_default_of_another_text() {
        val matching = edition("matching", textKey = "fa.ansarian")
        val otherDefault = edition("other-default", textKey = "fa.maleki", isDefault = true)
        val pick = chooseMediaEdition(listOf(otherDefault, matching), textKey = "fa.ansarian")
        assertEquals("matching", pick?.key)
    }

    @Test
    fun a_named_text_with_no_matching_edition_is_null_not_another_texts_audio() {
        // The Khorramshahi bug: the catalogue had only Ansarian audio, and the old policy played it
        // for a Khorramshahi step — the wrong translation out loud. A named text is an identity, so
        // no match means no audio (the caller falls back to TTS reading the right text).
        val default = edition("default", textKey = "fa.maleki", isDefault = true)
        val other = edition("other", textKey = "fa.other")
        assertNull(chooseMediaEdition(listOf(other, default), textKey = "fa.khorramshahi"))
    }

    @Test
    fun without_a_named_text_the_content_default_is_used() {
        val default = edition("default", textKey = "fa.maleki", isDefault = true)
        val other = edition("other", textKey = "fa.other")
        val pick = chooseMediaEdition(listOf(other, default), textKey = null)
        assertEquals("default", pick?.key)
    }

    @Test
    fun without_a_named_text_or_a_default_any_verified_is_used() {
        val a = edition("a", textKey = "fa.maleki")
        val b = edition("b", textKey = "fa.other")
        val pick = chooseMediaEdition(listOf(a, b), textKey = null)
        assertEquals("a", pick?.key)
    }

    @Test
    fun an_empty_verified_set_is_null() {
        assertNull(chooseMediaEdition(emptyList(), textKey = "fa.ansarian"))
        assertNull(chooseMediaEdition(emptyList(), textKey = null))
    }

    @Test
    fun an_unknown_content_type_decodes_to_null() {
        val dto = MediaEditionDto(key = "x", contentType = "smell")
        assertNull(MediaCodec.editionOf(dto))
    }

    @Test
    fun a_known_content_type_and_fields_round_trip() {
        val dto = MediaEditionDto(
            key = "tafsir-guya-qaraati-ayah",
            contentType = "tafsir",
            labelFa = "تفسیرگویا",
            labelEn = "Spoken tafsir",
            granularity = "ayah",
            urlTemplate = "/uploads/recitation/tafsir-guya-qaraati-ayah/ayah/{ayah}.mp3",
            language = "fa",
            textKey = "tafsir-guya",
            narrator = "Qaraati",
            availability = "verified",
            isDefault = true,
        )
        val e = MediaCodec.editionOf(dto)
        assertEquals(MediaContentType.TAFSIR, e?.contentType)
        assertEquals("tafsir-guya", e?.textKey)
        assertEquals(true, e?.isVerified)
    }

    @Test
    fun a_mirror_template_survives_decoding() {
        // Plan 02: the backend now declares where *it* serves a guya file, separate from the upstream
        // origin it mirrors from. If this field were dropped on the wire the player would silently go
        // back to streaming from the third-party archive, which is the thing the bootstrap exists to
        // avoid — so the round trip is worth pinning.
        val dto = MediaEditionDto(
            key = "ansarian-guya-ayah-mobin",
            contentType = "translation",
            urlTemplate = "https://asset.nasimrezvan.com/data/ansarian/{surah3}{ayah3}.mp3",
            mirrorTemplate = "/uploads/recitation/ansarian-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3",
            textKey = "fa.ansarian",
            availability = "verified",
        )
        val e = MediaCodec.editionOf(dto)
        assertEquals(
            "/uploads/recitation/ansarian-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3",
            e?.mirrorTemplate,
        )
    }

    @Test
    fun an_absent_or_blank_mirror_template_is_null() {
        // An older backend sends no field; a blank one must not become a `/uploads/recitation//ayah/…`
        // path. Both decode to null, so the resolver falls back to `urlTemplate`.
        val absent = MediaCodec.editionOf(
            MediaEditionDto(key = "x", contentType = "translation", urlTemplate = "https://y/{ayah}.mp3"),
        )
        assertNull(absent?.mirrorTemplate)

        val blank = MediaCodec.editionOf(
            MediaEditionDto(
                key = "x",
                contentType = "translation",
                urlTemplate = "https://y/{ayah}.mp3",
                mirrorTemplate = "   ",
            ),
        )
        assertNull(blank?.mirrorTemplate)
    }

    @Test
    fun a_bitrate_round_trips_and_defaults_to_64() {
        val dto = MediaEditionDto(
            key = "x",
            contentType = "translation",
            urlTemplate = "https://y/{ayah}.mp3",
            bitrateKbps = 96,
        )
        assertEquals(96, MediaCodec.editionOf(dto)?.bitrateKbps)
        // An older backend omits the column; the picker still needs a number to show.
        assertEquals(64, MediaCodec.editionOf(MediaEditionDto(key = "y", contentType = "translation"))?.bitrateKbps)
    }

    @Test
    fun the_download_list_is_verified_translations_and_tafsir_only() {
        val list = listOf(
            edition("t1"),
            edition("x1", type = MediaContentType.TAFSIR),
            edition("rec", type = MediaContentType.RECITATION),
            edition("pending", availability = "unverified"),
        )
        assertEquals(listOf("t1", "x1"), mediaForDownload(list).map { it.key })
    }
}
