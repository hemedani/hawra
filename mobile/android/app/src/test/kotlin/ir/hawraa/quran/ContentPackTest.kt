package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.ContentPackCodec
import ir.hawraa.quran.data.quran.ContentPackStore
import ir.hawraa.quran.domain.quran.LayerKind
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A downloaded text pack is verified before it is ever used (plan 09 AD41/AD46): install writes a
 * temp file, checks sha256, renames atomically, then records it; remove deletes both the file and
 * the ledger entry. The codec is the only reader of the pack/catalogue JSON.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ContentPackTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun dataStore(): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    ) {
        File(context.cacheDir, "packs-${System.nanoTime()}.preferences_pb")
    }

    private fun store(): ContentPackStore = ContentPackStore(
        root = File(context.cacheDir, "content-${System.nanoTime()}"),
        dataStore = dataStore(),
    )

    private fun sha(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun packJson(key: String = "fa.fooladvand", version: Int = 1): String {
        val verses = """{"1:1":"فولادوند","2:1":"دوم"}"""
        return """
            {
              "schemaVersion": $version,
              "key": "$key",
              "kind": "translation",
              "nameFa": "ترجمه فولادوند",
              "nameEn": "Fooladvand",
              "language": "fa",
              "license": "Tanzil",
              "source": "Tanzil.net",
              "sourceUrl": "https://tanzil.net/trans/$key",
              "sha256OfSource": "abc",
              "verses": $verses
            }
        """.trimIndent()
    }

    private val catalogueJson = """
        {
          "schemaVersion": 1,
          "packs": [
            {
              "key": "fa.fooladvand",
              "kind": "translation",
              "nameFa": "ترجمه فولادوند",
              "nameEn": "Fooladvand",
              "language": "fa",
              "license": "Tanzil",
              "source": "Tanzil.net",
              "sourceUrl": "https://tanzil.net/trans/fa.fooladvand",
              "bytes": 1234,
              "sha256": "deadbeef",
              "path": "/uploads/content/fa.fooladvand.json",
              "verseCount": 6236
            }
          ]
        }
    """.trimIndent()

    @Test
    fun codec_reads_a_pack() {
        val pack = ContentPackCodec.pack(packJson())

        assertEquals("fa.fooladvand", pack.key)
        assertEquals(LayerKind.TRANSLATION, pack.kind)
        assertEquals("فولادوند", pack.verses["1:1"])
        assertEquals(2, pack.verses.size)
    }

    @Test
    fun codec_rejects_an_unknown_pack_version() {
        val result = runCatching { ContentPackCodec.pack(packJson(version = 99)) }
        assertTrue(result.isFailure)
    }

    @Test
    fun codec_reads_the_catalogue_with_size_and_checksum() {
        val packs = ContentPackCodec.catalogue(catalogueJson)

        assertEquals(1, packs.size)
        assertEquals(1234L, packs.single().bytes)
        assertEquals("deadbeef", packs.single().sha256)
        assertEquals("/uploads/content/fa.fooladvand.json", packs.single().path)
    }

    @Test
    fun install_writes_the_file_and_records_the_ledger() = runBlocking {
        val store = store()
        val bytes = packJson().toByteArray()

        val result = store.install("fa.fooladvand", bytes, sha(bytes))

        assertTrue(result.isSuccess)
        val installed = store.installed().first()
        assertEquals(setOf("fa.fooladvand"), installed)
        assertEquals("فولادوند", ContentPackCodec.pack(requireNotNull(store.read("fa.fooladvand"))).verses["1:1"])
        assertFalse(File(store.file("fa.fooladvand").path + ".part").exists())
    }

    @Test
    fun install_refuses_a_checksum_mismatch() = runBlocking {
        val store = store()
        val bytes = packJson().toByteArray()

        val result = store.install("fa.fooladvand", bytes, "0000")

        assertTrue(result.isFailure)
        assertTrue(store.installed().first().isEmpty())
        assertNull(store.read("fa.fooladvand"))
        assertFalse(store.file("fa.fooladvand").exists())
    }

    @Test
    fun install_refuses_a_truncated_download() = runBlocking {
        val store = store()
        val complete = packJson().toByteArray()
        val truncated = complete.copyOf(complete.size - 20)

        val result = store.install("fa.fooladvand", truncated, sha(complete))

        assertTrue(result.isFailure)
        assertTrue(store.installed().first().isEmpty())
        assertNull(store.read("fa.fooladvand"))
        assertFalse(store.file("fa.fooladvand").exists())
        assertFalse(File(store.file("fa.fooladvand").path + ".part").exists())
    }

    @Test
    fun remove_deletes_the_file_and_the_ledger_entry() = runBlocking {
        val store = store()
        val bytes = packJson().toByteArray()
        store.install("fa.fooladvand", bytes, sha(bytes))

        store.remove("fa.fooladvand")

        assertTrue(store.installed().first().isEmpty())
        assertFalse(store.file("fa.fooladvand").exists())
    }

    @Test
    fun reinstall_replaces_the_pack_atomically() = runBlocking {
        val store = store()
        val first = packJson().toByteArray()
        store.install("fa.fooladvand", first, sha(first))

        val second = packJson().replace("فولادوند", "نسخه دوم").toByteArray()
        store.install("fa.fooladvand", second, sha(second))

        val text = requireNotNull(store.read("fa.fooladvand"))
        assertEquals("نسخه دوم", ContentPackCodec.pack(text).verses["1:1"])
    }

    @Test
    fun a_tampered_file_is_refused_on_read() = runBlocking {
        val store = store()
        val bytes = packJson().toByteArray()
        store.install("fa.fooladvand", bytes, sha(bytes))

        store.file("fa.fooladvand").writeText("not the verified bytes")

        assertNull(store.read("fa.fooladvand"))
        assertFalse(store.installed().first().contains("fa.fooladvand"))
    }

    @Test
    fun codec_rejects_a_pack_whose_key_disagrees_with_its_file() {
        val result = runCatching {
            ContentPackCodec.pack(packJson("fa.fooladvand"), expectedKey = "fa.khorramshahi")
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun verify_installed_prunes_a_pack_the_catalogue_no_longer_offers() = runBlocking {
        val store = store()
        val bytes = packJson().toByteArray()
        store.install("fa.fooladvand", bytes, sha(bytes))

        store.verifyInstalled(setOf("fa.khorramshahi"))

        assertTrue(store.installed().first().isEmpty())
        assertFalse(store.file("fa.fooladvand").exists())
    }

    @Test
    fun verify_installed_self_heals_a_tampered_file() = runBlocking {
        val store = store()
        val bytes = packJson().toByteArray()
        store.install("fa.fooladvand", bytes, sha(bytes))
        store.file("fa.fooladvand").writeText("tampered")

        store.verifyInstalled(setOf("fa.fooladvand"))

        assertTrue(store.installed().first().isEmpty())
    }

    @Test
    fun verify_installed_keeps_packs_when_the_catalogue_was_unreadable() = runBlocking {
        val store = store()
        val bytes = packJson().toByteArray()
        store.install("fa.fooladvand", bytes, sha(bytes))

        store.verifyInstalled(emptySet())

        assertEquals(setOf("fa.fooladvand"), store.installed().first())
    }
}
