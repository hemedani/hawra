package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.ktor.client.HttpClient
import ir.hawraa.quran.core.AudioNotices
import ir.hawraa.quran.data.download.AutoCacheMediaProvisioner
import ir.hawraa.quran.data.download.DownloadCatalogueClient
import ir.hawraa.quran.data.download.DownloadManager
import ir.hawraa.quran.data.download.DownloadScheduler
import ir.hawraa.quran.data.download.FileFetcher
import ir.hawraa.quran.data.download.MediaAutoCache
import ir.hawraa.quran.data.download.RecitationCatalogueRepository
import ir.hawraa.quran.data.local.DownloadEntity
import ir.hawraa.quran.data.local.DownloadState
import ir.hawraa.quran.data.local.AccountLocalData
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.media.MediaCatalogueClient
import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.data.media.MediaCodec
import ir.hawraa.quran.data.media.MediaEditionDto
import ir.hawraa.quran.data.media.MediaGuyaAudioSource
import ir.hawraa.quran.data.quran.RecitationRepository
import ir.hawraa.quran.data.remote.LesanClient
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.repository.IdentityRepository
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.LocalAudioEntry
import ir.hawraa.quran.domain.download.LocalAudioIndex
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.media.MediaContentType
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tests D77 and disk-first shortcuts for spoken translations (`guya`):
 * a pinned media edition already on disk must resolve immediately without waiting on
 * catalogue I/O or network clients, and `cachedEditionFor` answers synchronously from memory.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class InstantPlaybackTest {

    private lateinit var db: HawraaDatabase
    private lateinit var audioRoot: File
    private lateinit var rawDataStore: DataStore<Preferences>
    private lateinit var dataStore: CountingDataStore
    private lateinit var http: HttpClient

    private val serverUrl = "https://example.invalid"

    private class CountingDataStore(
        private val delegate: DataStore<Preferences>,
    ) : DataStore<Preferences> {
        var dataReads = 0
            private set

        override val data: Flow<Preferences>
            get() {
                dataReads++
                return delegate.data
            }

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = delegate.updateData(transform)
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HawraaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        audioRoot = File(context.cacheDir, "instant-playback-${System.nanoTime()}").apply { mkdirs() }
        rawDataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "instant-prefs-${System.nanoTime()}.preferences_pb")
        }
        dataStore = CountingDataStore(rawDataStore)
        http = HttpClient()
    }

    @After
    fun tearDown() {
        http.close()
        db.close()
        audioRoot.deleteRecursively()
    }

    private fun authRepository(): AuthRepository =
        AuthRepository(FakeAuthApi(), IdentityRepository(dataStore), AccountLocalData(db))

    private fun lesanClient(): LesanClient = LesanClient(http, "$serverUrl/lesan")

    private fun manager(): DownloadManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val auth = authRepository()
        val lesan = lesanClient()
        val mediaClient = MediaCatalogueClient(lesan, auth, serverUrl)
        val recitationClient = DownloadCatalogueClient(lesan, auth, serverUrl)
        return DownloadManager(
            dao = db.downloadDao(),
            catalogueClient = recitationClient,
            mediaClient = mediaClient,
            catalogue = RecitationCatalogueRepository(client = recitationClient, dataStore = dataStore),
            bundled = RecitationRepository(context, serverUrl),
            mediaCatalogue = MediaCatalogueRepository(client = mediaClient, dataStore = dataStore),
            fetcher = object : FileFetcher {
                override suspend fun fetch(url: String, target: File): Long = 0L
            },
            audioRoot = audioRoot,
            serverUrl = serverUrl,
            clock = Clock { 3_000L },
            scheduler = DownloadScheduler(context),
            scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob()),
        )
    }

    /**
     * The shape of a row written while the manifest server was unreachable: `LocalManifestFactory`
     * stamps a `juz` onto every per-ayah file. The file is saved and `done`, but the playback index
     * must still answer it — otherwise the reader streams a verse they already have and hears a
     * loading phase on every tap.
     */
    @Test
    fun a_downloaded_ayah_with_an_offline_juz_stamp_is_indexed_for_instant_play() = runTest {
        val relativePath = "shakernejad-murattal-ayah-1014/ayah/002/005.mp3"
        db.downloadDao().upsert(
            DownloadEntity(
                editionKey = "shakernejad-murattal-ayah-1014",
                reciterKey = "shakernejad",
                fileKey = "ayah:2:5",
                scope = "ayah",
                scopeKey = "ayah-2:5",
                surah = 2,
                ayah = 5,
                juz = 1,
                url = "$serverUrl/uploads/recitation/$relativePath",
                relativePath = relativePath,
                expectedBytes = null,
                bytes = 40_000L,
                state = DownloadState.DONE.key,
                requestedAt = 1_000L,
                completedAt = 2_000L,
            ),
        )
        val downloads = manager()
        downloads.refreshIndex()

        assertEquals(
            File(audioRoot, relativePath).absolutePath,
            downloads.current().find("shakernejad", "murattal", 2, 5),
        )
    }

    @Test
    fun pinned_media_on_disk_resolves_in_guya_source_without_catalogue_lookup() = runTest {
        val auth = authRepository()
        val lesan = lesanClient()
        val catalogue = MediaCatalogueRepository(
            client = MediaCatalogueClient(lesan, auth, serverUrl),
            dataStore = dataStore,
        )
        val index = LocalAudioIndex(
            entries = listOf(
                LocalAudioEntry(
                    reciterKey = "ansarian-guya",
                    style = "",
                    kind = EditionGranularity.AYAH,
                    surah = 2,
                    ayah = 5,
                    path = "/audio/ansarian-guya/ayah/002/005.mp3",
                ),
            ),
        )
        val source = MediaGuyaAudioSource(
            catalogue = catalogue,
            audio = LocalAudioSource { index },
            serverUrl = serverUrl,
        )

        val origins = source.resolveOrigins(
            contentType = MediaContentType.TRANSLATION,
            textKey = "fa.ansarian",
            surah = 2,
            ayah = 5,
            editionKey = "ansarian-guya",
        )

        assertEquals(listOf("file:///audio/ansarian-guya/ayah/002/005.mp3"), origins)
        assertEquals(0, dataStore.dataReads)
    }

    @Test
    fun pinned_media_with_done_row_returns_from_disk_before_resolveEdition() = runTest {
        val dao = db.downloadDao()
        dao.upsert(
            DownloadEntity(
                editionKey = "ansarian-guya",
                reciterKey = "ansarian-guya",
                fileKey = "ayah:2:10",
                scope = "ayah",
                scopeKey = "ayah-2:10",
                surah = 2,
                ayah = 10,
                juz = null,
                url = "$serverUrl/uploads/ansarian-guya/002/010.mp3",
                relativePath = "ansarian-guya/ayah/002/010.mp3",
                expectedBytes = 1024L,
                bytes = 1024L,
                state = DownloadState.DONE.key,
                requestedAt = 1_000L,
                completedAt = 2_000L,
            ),
        )

        val auth = authRepository()
        val lesan = lesanClient()
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val manager = manager()
        val mediaRepo = MediaCatalogueRepository(
            client = MediaCatalogueClient(lesan, auth, serverUrl),
            dataStore = dataStore,
        )
        manager.refreshIndex()
        val readsAfterIndex = dataStore.dataReads

        val provisioner = AutoCacheMediaProvisioner(
            mediaAutoCache = MediaAutoCache(manager, mediaRepo),
            downloads = manager,
            notices = AudioNotices(),
            scope = scope,
        )

        val path = provisioner.provision(
            contentType = MediaContentType.TRANSLATION,
            textKey = "fa.ansarian",
            editionKey = "ansarian-guya",
            surah = 2,
            ayah = 10,
            budgetMs = 1_500L,
        )

        assertNotNull(path)
        assertEquals(File(audioRoot, "ansarian-guya/ayah/002/010.mp3").absolutePath, path)
        assertEquals(readsAfterIndex, dataStore.dataReads)
    }

    @Test
    fun cachedEditionFor_reads_in_memory_catalogue_synchronously_without_datastore_io() = runTest {
        val dto = MediaEditionDto(
            key = "ansarian-guya-ayah-mobin",
            contentType = "translation",
            granularity = "ayah",
            urlTemplate = "https://example.invalid/{surah3}{ayah3}.mp3",
            mirrorTemplate = "/uploads/recitation/ansarian-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3",
            textKey = "fa.ansarian",
            availability = "verified",
            isDefault = true,
        )
        rawDataStore.edit { prefs ->
            prefs[stringPreferencesKey("media_catalogue_v1")] =
                MediaCodec.json.encodeToString(ListSerializer(MediaEditionDto.serializer()), listOf(dto))
        }

        val repo = MediaCatalogueRepository(
            client = MediaCatalogueClient(lesanClient(), authRepository(), serverUrl),
            dataStore = dataStore,
        )

        // Memory is still cold before `cached()`, so the non-suspending lookup does not hit DataStore.
        assertNull(repo.cachedEditionFor(MediaContentType.TRANSLATION, "fa.ansarian"))
        assertEquals(0, dataStore.dataReads)

        // Warm once, then `cachedEditionFor` answers from memory without further DataStore reads.
        val warmed = repo.cached()
        assertEquals(1, warmed.size)
        val readsAfterWarm = dataStore.dataReads

        val hit = repo.cachedEditionFor(MediaContentType.TRANSLATION, "fa.ansarian")
        assertEquals("ansarian-guya-ayah-mobin", hit?.key)
        assertNull(repo.cachedEditionFor(MediaContentType.TRANSLATION, "fa.maleki"))
        assertEquals(readsAfterWarm, dataStore.dataReads)
    }
}
