package ir.hawraa.quran

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.ContentPackCodec
import ir.hawraa.quran.data.quran.ContentPackStore
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.quran.sha256
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The content boundary with installed packs (plan 09 AD42): the base is the whole mushaf with
 * Ansarian only; an installed, verified pack adds its layer and text; a corrupt pack never does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class QuranContentPacksTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun store(): ContentPackStore = ContentPackStore(
        root = File(context.cacheDir, "packs-${System.nanoTime()}"),
        dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) { File(context.cacheDir, "packs-ledger-${System.nanoTime()}.preferences_pb") },
    )

    private fun packJson(key: String, text: String): String = """
        {
          "schemaVersion": 1,
          "key": "$key",
          "kind": "translation",
          "nameFa": "ترجمه",
          "nameEn": "Translation",
          "language": "fa",
          "license": "Tanzil",
          "source": "Tanzil.net",
          "sourceUrl": "https://tanzil.net/trans/$key",
          "sha256OfSource": "abc",
          "verses": {"1:1": "$text"}
        }
    """.trimIndent()

    @Test
    fun the_bundled_catalogue_is_generated_and_parseable() = runBlocking {
        val raw = context.assets.open("quran/content-catalogue.json")
            .bufferedReader().use { it.readText() }

        val packs = ContentPackCodec.catalogue(raw)

        assertEquals(
            listOf("fa.fooladvand", "fa.khorramshahi", "ar.muyassar"),
            packs.map { it.key },
        )
        assertTrue(packs.all { it.sha256.length == 64 && it.bytes > 0 })
        assertTrue(packs.all { it.path == "/uploads/content/${it.key}.json" })
    }

    @Test
    fun without_a_pack_the_base_is_the_whole_mushaf_with_bundled_translations() = runBlocking {
        val content = QuranContentRepository(context, store()).content()

        assertEquals(604, content.pages.size)
        assertEquals(6236, content.pages.sumOf { it.verses.size })
        assertEquals(listOf("fa.ansarian", "fa.maleki"), content.layers.map { it.key })
        assertEquals(
            listOf("fa.ansarian", "fa.maleki"),
            content.pages[0].verses[0].translations.map { it.key },
        )
    }

    @Test
    fun an_installed_pack_adds_its_layer_and_text() = runBlocking {
        val store = store()
        val repo = QuranContentRepository(context, store)
        val bytes = packJson("fa.fooladvand", "فولادوند").toByteArray()
        store.install("fa.fooladvand", bytes, sha256(bytes))
        repo.invalidatePacks()

        val content = repo.content()

        assertTrue(content.layers.any { it.key == "fa.fooladvand" })
        val first = content.pages[0].verses.first { it.key == "1:1" }
        assertEquals("فولادوند", first.translations.single { it.key == "fa.fooladvand" }.text)
        // The bundled default stays first.
        assertEquals("fa.ansarian", content.layers.first().key)
    }

    @Test
    fun installed_packs_follow_catalogue_order_not_alphabetical() = runBlocking {
        val store = store()
        val repo = QuranContentRepository(context, store)
        val muyassar = packJson("ar.muyassar", "میسر").toByteArray()
        val khorramshahi = packJson("fa.khorramshahi", "خرمشاهی").toByteArray()
        // Install in reverse-alphabetical order; the rail must still match the catalogue's order.
        store.install("ar.muyassar", muyassar, sha256(muyassar))
        store.install("fa.khorramshahi", khorramshahi, sha256(khorramshahi))
        repo.invalidatePacks()

        val keys = repo.content().layers.map { it.key }

        assertEquals(listOf("fa.ansarian", "fa.maleki", "fa.khorramshahi", "ar.muyassar"), keys)
    }

    @Test
    fun a_pack_with_a_bad_checksum_never_reaches_the_model() = runBlocking {
        val store = store()
        val repo = QuranContentRepository(context, store)
        val bytes = packJson("fa.fooladvand", "x").toByteArray()
        val result = store.install("fa.fooladvand", bytes, "not-the-sha")
        repo.invalidatePacks()

        assertTrue(result.isFailure)
        assertFalse(repo.content().layers.any { it.key == "fa.fooladvand" })
    }

    @Test
    fun a_tampered_file_is_dropped_from_the_merged_content() = runBlocking {
        val store = store()
        val repo = QuranContentRepository(context, store)
        val bytes = packJson("fa.fooladvand", "x").toByteArray()
        store.install("fa.fooladvand", bytes, sha256(bytes))
        repo.invalidatePacks()
        assertTrue(repo.content().layers.any { it.key == "fa.fooladvand" })

        store.file("fa.fooladvand").writeText("tampered")
        repo.invalidatePacks()

        assertFalse(repo.content().layers.any { it.key == "fa.fooladvand" })
    }
}
