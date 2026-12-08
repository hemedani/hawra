package ir.hawraa.quran

import ir.hawraa.quran.data.download.LocalManifestFactory
import ir.hawraa.quran.domain.download.AyahOrigin
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.EditionInfo
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * The contract between this app's offline manifest builder and the backend's `buildManifest.ts`.
 *
 * The fixtures in `src/test/resources/manifest-vectors.json` are **generated from the real server
 * function** (`cd back && deno task manifest-vectors > …`), not hand-written. That is the whole point:
 * plan 06 lets the app queue a download with the server unreachable, which means two implementations of
 * one file-naming rule exist, and the Room primary key `(editionKey, fileKey)` plus the on-disk
 * `relativePath` must agree between them. If they drift, every already-downloaded verse silently looks
 * undownloaded and is fetched again — a failure the reader experiences as the app forgetting their
 * library.
 *
 * Regenerate the fixture whenever `buildManifest.ts` or [AyahOrigin] changes.
 */
class LocalManifestFactoryTest {

    private val serverUrl = "http://192.168.1.111:1407"

    private data class Vector(
        val editionKey: String,
        val urlTemplate: String,
        val fallbackTemplates: List<String>,
        val scope: DownloadScope,
        val ayahCount: Int,
        val files: List<JsonObject>,
    )

    private fun load(): List<Vector> {
        val root = Json.parseToJsonElement(
            File("src/test/resources/manifest-vectors.json").readText(),
        ).jsonObject
        return root["vectors"]!!.jsonArray.map { element ->
            val o = element.jsonObject
            Vector(
                editionKey = o["editionKey"]!!.jsonPrimitive.content,
                urlTemplate = o["urlTemplate"]!!.jsonPrimitive.content,
                fallbackTemplates = o["fallbackTemplates"]!!.jsonArray.map {
                    it.jsonPrimitive.content
                },
                scope = scopeOf(o["scope"]!!.jsonObject),
                ayahCount = o["ayahCount"]!!.jsonPrimitive.int,
                files = o["files"]!!.jsonArray.map { it.jsonObject },
            )
        }
    }

    private fun scopeOf(o: JsonObject): DownloadScope = when (o["scope"]!!.jsonPrimitive.content) {
        "ayah" -> DownloadScope.Ayah(o["surah"]!!.jsonPrimitive.int, o["ayah"]!!.jsonPrimitive.int)
        "surah" -> DownloadScope.Surah(o["surah"]!!.jsonPrimitive.int)
        "juz" -> DownloadScope.Juz(o["juz"]!!.jsonPrimitive.int)
        else -> DownloadScope.Range(
            o["fromSurah"]!!.jsonPrimitive.int, o["fromAyah"]!!.jsonPrimitive.int,
            o["toSurah"]!!.jsonPrimitive.int, o["toAyah"]!!.jsonPrimitive.int,
        )
    }

    private fun edition(v: Vector) = EditionInfo(
        key = v.editionKey,
        reciterKey = v.editionKey.substringBefore('-'),
        labelFa = v.editionKey,
        labelEn = v.editionKey,
        style = "murattal",
        granularity = EditionGranularity.AYAH,
        bitrateKbps = 64,
        totalFiles = 6236,
        availability = "verified",
        sourceName = "fixture",
        urlTemplate = v.urlTemplate,
        fallbackTemplates = v.fallbackTemplates,
    )

    @Test
    fun the_fixture_is_not_empty() {
        val vectors = load()
        assertNotNull(vectors)
        assertEquals(true, vectors.isNotEmpty())
        // A silently-empty fixture would make every assertion below vacuously true.
        assertEquals(true, vectors.size >= 5)
    }

    @Test
    fun file_keys_and_paths_match_the_backends_buildManifest_exactly() {
        for (v in load()) {
            val built = LocalManifestFactory.build(edition(v), v.scope, serverUrl)
            assertNotNull("no manifest for ${v.editionKey} ${v.scope.scopeKey}", built)
            built!!
            assertEquals("${v.editionKey} ayahCount", v.ayahCount, built.ayahCount)
            assertEquals("${v.editionKey} fileCount", v.files.size, built.fileCount)
            assertEquals("${v.editionKey} file keys", v.files.map { it["key"]!!.jsonPrimitive.content }, built.files.map { it.key })
            assertEquals(
                "${v.editionKey} relativePaths",
                v.files.map { it["relativePath"]!!.jsonPrimitive.content },
                built.files.map { it.relativePath },
            )
            assertEquals(
                "${v.editionKey} global ayah numbering",
                v.files.map { it["globalAyah"]!!.jsonPrimitive.long },
                built.files.map { it.globalAyah!!.toLong() },
            )
        }
    }

    /**
     * The case that breaks a reimplementation: a range crossing a surah boundary. The **global** ayah
     * number keeps counting while the **in-surah** number restarts at 1, and the file name uses the
     * second while `{ayah}` templates use the first.
     */
    @Test
    fun a_range_crossing_a_surah_boundary_numbers_both_ways_correctly() {
        val v = load().first {
            it.scope is DownloadScope.Range && it.scope.fromSurah == 1 && it.scope.toSurah == 2
        }
        val built = LocalManifestFactory.build(edition(v), v.scope, serverUrl)!!
        assertEquals(
            listOf("ayah:1:6", "ayah:1:7", "ayah:2:1", "ayah:2:2"),
            built.files.map { it.key },
        )
        assertEquals(
            listOf(
                "${v.editionKey}/ayah/001/006.mp3",
                "${v.editionKey}/ayah/001/007.mp3",
                "${v.editionKey}/ayah/002/001.mp3",
                "${v.editionKey}/ayah/002/002.mp3",
            ),
            built.files.map { it.relativePath },
        )
        assertEquals(listOf(6, 7, 8, 9), built.files.map { it.globalAyah })
    }

    /**
     * A per-ayah file is never a whole-juz file. The server leaves `juz` unset for these
     * (see the vectors), and the playback index treats any row with a `juz` as a whole-juz
     * file that cannot start at a verse. Stamping one here makes every file downloaded
     * while the server is unreachable invisible to verse lookup, so it streams on every
     * later play — with a loading indicator — even though it is on the device.
     */
    @Test
    fun offline_ayah_files_do_not_carry_a_juz_number() {
        for (v in load()) {
            val built = LocalManifestFactory.build(edition(v), v.scope, serverUrl)!!
            assertEquals(
                "${v.editionKey} ${v.scope.scopeKey} must not label ayah files as juz",
                v.files.map {
                    (it["juz"] as? JsonPrimitive)?.content?.toIntOrNull()
                },
                built.files.map { it.juz },
            )
        }
    }

    @Test
    fun the_offline_url_is_the_mirror_path_the_server_would_have_given() {
        // Online, `DownloadCodec.resolve` prefers `mirrorPath`; offline the app must produce the same
        // string, or a verse fetched while the server was down is stored somewhere else than the row
        // the server would later describe.
        val v = load().first()
        val built = LocalManifestFactory.build(edition(v), v.scope, serverUrl)!!
        val file = built.files.first()
        assertEquals(
            serverUrl + "/uploads/recitation/" + file.relativePath,
            file.url,
        )
        assertEquals(
            AyahOrigin.mirrorUrl(file.relativePath, serverUrl),
            file.url,
        )
    }

    /**
     * `bytes` is the size the server measured on its own disk. Nothing offline can know it, so every
     * locally-built row must report "unknown" rather than a number the device would then trust.
     */
    @Test
    fun a_local_manifest_promises_no_byte_count() {
        for (v in load()) {
            val built = LocalManifestFactory.build(edition(v), v.scope, serverUrl)!!
            assertEquals(
                "${v.editionKey} must not claim sizes",
                emptyList<Long>(),
                built.files.mapNotNull { it.bytes },
            )
        }
    }

    @Test
    fun an_edition_with_no_templates_builds_nothing() {
        // An older cached catalogue predates plan 06 and carries no templates. Fabricating a URL for it
        // would produce a queue of rows that each fail on their own — the exact shape the online path
        // avoids by fetching the manifest first.
        val v = load().first()
        val blind = edition(v).copy(urlTemplate = "", fallbackTemplates = emptyList())
        assertEquals(null, LocalManifestFactory.build(blind, v.scope, serverUrl))
    }

    @Test
    fun a_non_ayah_granularity_builds_nothing() {
        val v = load().first()
        val juzEdition = edition(v).copy(granularity = EditionGranularity.JUZ)
        assertEquals(null, LocalManifestFactory.build(juzEdition, v.scope, serverUrl))
    }

    @Test
    fun juz_and_last_ayah_scopes_resolve() {
        val v = load().first()
        val juz = LocalManifestFactory.build(edition(v), DownloadScope.Juz(30), serverUrl)
        assertNotNull(juz)
        // Juz 30 runs from 78:1 to the last ayah of the mushaf — 564 verses.
        assertEquals(564, juz!!.ayahCount)
        assertEquals("ayah:114:6", juz.files.last().key)

        val last = LocalManifestFactory.build(
            edition(v), DownloadScope.Ayah(114, 6), serverUrl,
        )
        assertEquals(listOf("ayah:114:6"), last!!.files.map { it.key })
        assertEquals(6236, last.files.first().globalAyah)
    }
}
