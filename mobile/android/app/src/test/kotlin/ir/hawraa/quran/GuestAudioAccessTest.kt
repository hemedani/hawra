package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.download.DownloadCodec
import ir.hawraa.quran.data.download.DownloadCatalogueClient
import ir.hawraa.quran.data.download.EditionDto
import ir.hawraa.quran.data.download.ManifestDto
import ir.hawraa.quran.data.download.ManifestFileDto
import ir.hawraa.quran.data.download.ReciterDto
import ir.hawraa.quran.data.local.AccountLocalData
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.media.MediaCatalogueClient
import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.data.media.MediaCodec
import ir.hawraa.quran.data.media.MediaEditionDto
import ir.hawraa.quran.data.media.MediaGuyaAudioSource
import ir.hawraa.quran.data.remote.LesanCaller
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.repository.IdentityRepository
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.LocalAudioIndex
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.quran.TranslationKeys
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guest mode must hear **all** sound, not only the reciter.
 *
 * The app's catalogue reads (`mediaEdition/gets`, `reciter/gets`, the two manifests) are public
 * reference data: a guest has no token, and the clients must still call them without one so the
 * spoken-translation catalogue, the recitation catalogue and every fallback origin are reachable.
 * Signed-in devices keep sending their token.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class GuestAudioAccessTest {

    private lateinit var db: HawraaDatabase
    private lateinit var identityStore: DataStore<Preferences>
    private lateinit var catalogueStore: DataStore<Preferences>
    private lateinit var api: FakeAuthApi
    private lateinit var auth: AuthRepository

    private val serverUrl = "https://example.invalid"

    private class RecordingCaller(
        private val answer: (model: String, act: String) -> JsonElement,
    ) : LesanCaller {
        val calls = mutableListOf<Triple<String, String, String?>>()

        override suspend fun callAct(
            model: String,
            act: String,
            set: JsonObject,
            get: JsonObject?,
            token: String?,
        ): Result<JsonElement> {
            calls += Triple(model, act, token)
            return Result.success(answer(model, act))
        }
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(context, HawraaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        identityStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "guest-identity-${System.nanoTime()}.preferences_pb")
        }
        catalogueStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "guest-catalogue-${System.nanoTime()}.preferences_pb")
        }
        api = FakeAuthApi()
        auth = AuthRepository(api, IdentityRepository(identityStore), AccountLocalData(db))
    }

    @After
    fun tearDown() {
        db.close()
    }

    private val mediaEdition = MediaEditionDto(
        key = "ansarian-guya-ayah-mobin",
        contentType = "translation",
        labelFa = "ترجمهٔ گویای انصاریان",
        labelEn = "Ansarian (spoken)",
        granularity = "ayah",
        urlTemplate = "https://upstream.example/{surah3}{ayah3}.mp3",
        mirrorTemplate = "/uploads/recitation/ansarian-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3",
        fallbackTemplates = listOf("https://fallback.example/{ayah}.mp3"),
        textKey = TranslationKeys.ANSARIAN,
        availability = "verified",
        isDefault = true,
    )

    private val mediaJson: JsonElement = MediaCodec.json.encodeToJsonElement(
        ListSerializer(MediaEditionDto.serializer()),
        listOf(mediaEdition),
    )

    private val recitersJson: JsonElement = DownloadCodec.json.encodeToJsonElement(
        ListSerializer(ReciterDto.serializer()),
        listOf(
            ReciterDto(
                key = "shakernejad",
                nameFa = "شاکرنژاد",
                nameEn = "Shakernejad",
                editions = listOf(
                    EditionDto(
                        key = "shakernejad-murattal-ayah-1014",
                        labelFa = "ترتیل",
                        labelEn = "Murattal",
                        style = "murattal",
                        granularity = "ayah",
                        availability = "verified",
                        urlTemplate = "https://upstream.example/recite/{ayah}.mp3",
                        fallbackTemplates = listOf("https://fallback.example/recite/{ayah}.mp3"),
                    ),
                ),
            ),
        ),
    )

    private val recitationManifestJson: JsonElement = DownloadCodec.json.encodeToJsonElement(
        ManifestDto.serializer(),
        ManifestDto(
            edition = EditionDto(
                key = "shakernejad-murattal-ayah-1014",
                labelFa = "ترتیل",
                labelEn = "Murattal",
                style = "murattal",
                granularity = "ayah",
                availability = "verified",
                urlTemplate = "https://upstream.example/recite/{ayah}.mp3",
            ),
            scope = "ayah",
            ayahCount = 1,
            fileCount = 1,
            files = listOf(
                ManifestFileDto(
                    key = "ayah:1:1",
                    surah = 1,
                    ayah = 1,
                    globalAyah = 1,
                    url = "https://upstream.example/recite/1.mp3",
                    relativePath = "shakernejad-murattal-ayah-1014/ayah/001/001.mp3",
                    mirrorPath = "/uploads/recitation/shakernejad-murattal-ayah-1014/ayah/001/001.mp3",
                    bytes = 12_345L,
                ),
            ),
        ),
    )

    private val mediaManifestJson: JsonElement = DownloadCodec.json.encodeToJsonElement(
        ManifestDto.serializer(),
        ManifestDto(
            edition = EditionDto(
                key = mediaEdition.key,
                labelFa = mediaEdition.labelFa,
                labelEn = mediaEdition.labelEn,
                granularity = "ayah",
                availability = "verified",
                urlTemplate = mediaEdition.urlTemplate,
            ),
            scope = "ayah",
            ayahCount = 1,
            fileCount = 1,
            files = listOf(
                ManifestFileDto(
                    key = "ayah:1:1",
                    surah = 1,
                    ayah = 1,
                    globalAyah = 1,
                    url = "https://upstream.example/001001.mp3",
                    relativePath = "${mediaEdition.key}/ayah/001/001.mp3",
                    mirrorPath = "/uploads/recitation/${mediaEdition.key}/ayah/001/001.mp3",
                    bytes = 9_876L,
                ),
            ),
        ),
    )

    private fun caller() = RecordingCaller { model, act ->
        when {
            model == "mediaEdition" && act == "gets" -> mediaJson
            model == "mediaEdition" && act == "getDownloadManifest" -> mediaManifestJson
            model == "reciter" && act == "gets" -> recitersJson
            model == "recitationEdition" && act == "getDownloadManifest" -> recitationManifestJson
            else -> error("unexpected call $model/$act")
        }
    }

    @Test
    fun a_guest_resolves_translation_audio_and_all_fallback_origins_without_a_token() = runBlocking {
        auth.restore()
        assertNull("a guest has no token", auth.token())
        val caller = caller()
        val catalogue = MediaCatalogueRepository(
            client = MediaCatalogueClient(caller, auth, serverUrl),
            dataStore = catalogueStore,
        )
        val source = MediaGuyaAudioSource(
            catalogue = catalogue,
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            serverUrl = serverUrl,
        )

        val origins = source.resolveOrigins(
            contentType = MediaContentType.TRANSLATION,
            textKey = TranslationKeys.ANSARIAN,
            surah = 1,
            ayah = 1,
            editionKey = null,
        )

        // Mirror (this backend) first, then the edition's archive, then its cross-archive partner.
        assertEquals(
            listOf(
                "$serverUrl/uploads/recitation/${mediaEdition.key}/ayah/001/001.mp3",
                "https://upstream.example/001001.mp3",
                "https://fallback.example/1.mp3",
            ),
            origins,
        )
        assertTrue("catalogue reads must not wait for an account", caller.calls.isNotEmpty())
        assertTrue(caller.calls.all { it.third == null })
    }

    @Test
    fun a_guest_can_read_the_recitation_catalogue_and_both_manifests_without_a_token() = runBlocking {
        auth.restore()
        val caller = caller()
        val recitation = DownloadCatalogueClient(caller, auth, serverUrl)
        val media = MediaCatalogueClient(caller, auth, serverUrl)

        val reciters = recitation.reciters().getOrThrow()
        assertEquals(1, reciters.size)
        assertEquals("shakernejad", reciters.single().key)
        assertEquals(
            listOf("https://upstream.example/recite/{ayah}.mp3", "https://fallback.example/recite/{ayah}.mp3"),
            reciters.single().editions.single().let { listOf(it.urlTemplate) + it.fallbackTemplates },
        )

        val recitationManifest = recitation.manifest(
            editionKey = "shakernejad-murattal-ayah-1014",
            reciterKey = "shakernejad",
            scope = DownloadScope.Ayah(1, 1),
        ).getOrThrow()
        assertEquals(
            "$serverUrl/uploads/recitation/shakernejad-murattal-ayah-1014/ayah/001/001.mp3",
            recitationManifest.files.single().url,
        )

        val edition = media.editions(MediaContentType.TRANSLATION).getOrThrow().single()
        assertEquals(mediaEdition.key, edition.key)
        assertEquals(listOf("https://fallback.example/{ayah}.mp3"), edition.fallbackTemplates)

        val mediaManifest = media.manifest(edition, DownloadScope.Ayah(1, 1)).getOrThrow()
        assertEquals(
            "$serverUrl/uploads/recitation/${mediaEdition.key}/ayah/001/001.mp3",
            mediaManifest.files.single().url,
        )
        assertTrue(caller.calls.all { it.third == null })
    }

    @Test
    fun a_signed_in_reader_still_sends_the_token_on_catalogue_reads() = runBlocking {
        api.loginAnswer = Result.success(authSession("token-1", "user-1", "syd@example.com"))
        auth.signIn("syd@example.com", "password123")
        assertEquals("token-1", auth.token())

        val caller = caller()
        MediaCatalogueClient(caller, auth, serverUrl).editions(MediaContentType.TRANSLATION).getOrThrow()
        DownloadCatalogueClient(caller, auth, serverUrl).reciters().getOrThrow()

        assertTrue(caller.calls.isNotEmpty())
        assertTrue(caller.calls.all { it.third == "token-1" })
    }
}
