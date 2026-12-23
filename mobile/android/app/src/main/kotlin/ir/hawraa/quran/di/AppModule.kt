package ir.hawraa.quran.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import ir.hawraa.quran.BuildConfig
import ir.hawraa.quran.data.local.DownloadDao
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.local.PresetDao
import ir.hawraa.quran.data.local.PresetProgressDao
import ir.hawraa.quran.data.local.PresetSessionDao
import ir.hawraa.quran.data.local.ReadingSessionDao
import ir.hawraa.quran.data.download.FileFetcher
import ir.hawraa.quran.data.download.HttpFileFetcher
import ir.hawraa.quran.data.remote.AuthApi
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.sync.SignedInGate
import ir.hawraa.quran.data.sync.SyncMonitor
import ir.hawraa.quran.data.sync.WorkManagerSyncMonitor
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.data.remote.LesanAuthApi
import ir.hawraa.quran.data.remote.LesanClient
import ir.hawraa.quran.domain.Clock
import java.io.File
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideClock(): Clock = Clock { System.currentTimeMillis() }

    /**
     * Application-lifetime scope for work that must survive a ViewModel going away —
     * notably finalizing a reading session when the reader screen is popped.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The main thread, for the one piece of work that must be there: driving the Media3 player.
     * The preset run loop lives on [ApplicationScope] (IO) but hops here for every engine call —
     * see [Main].
     */
    @Provides
    @Main
    fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile("hawraa_settings")
        }

    /**
     * The account is deliberately in its own file: `hawraa_settings` is restored by Auto Backup
     * (the reader's language, theme and layout must survive a reinstall), but a restored token must
     * not sign anyone back in. Android's backup rules exclude this file; see `backup_rules.xml` and
     * `data_extraction_rules.xml`. A removed-and-reinstalled app therefore always reaches the gate.
     */
    @Provides
    @Singleton
    @Named("identity")
    fun provideIdentityDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile("hawraa_identity")
        }

    /**
     * Search history and saved searches live in their own file (plan 29): clearing them is then a
     * single file's worth of keys, and reading preferences are never touched by the search screen.
     */
    @Provides
    @Singleton
    @Named("search")
    fun provideSearchDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile("hawraa_search")
        }

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            })
        }
    }

    @Provides
    @Singleton
    @ServerUrl
    fun provideServerUrl(): String = BuildConfig.SERVER_URL

    /**
     * Lesan only answers `POST /lesan`; a request to the root comes back
     * `{"message":"Invalid request: Expected POST to /lesan, got POST to /"}` with status 501.
     * The endpoint is therefore built here, once, from an origin that carries no path — so the
     * one place that knows the wire path is the one place that creates the client.
     */
    @Provides
    @Singleton
    fun provideLesanClient(http: HttpClient): LesanClient =
        LesanClient(http, "${BuildConfig.SERVER_URL}/lesan")

    @Provides
    @Singleton
    fun provideLesanCaller(client: LesanClient): ir.hawraa.quran.data.remote.LesanCaller = client

    /**
     * The one implementation of [AuthApi]. Explicit rather than `@Binds` because this module is an
     * `object`; the indirection is what lets the auth repository's rules be tested against a fake.
     */
    @Provides
    @Singleton
    fun provideAuthApi(client: LesanClient): AuthApi = LesanAuthApi(client)

    @Provides
    @Singleton
    fun provideSignedInGate(auth: AuthRepository): SignedInGate =
        SignedInGate { auth.state.value is AuthState.SignedIn }

    @Provides
    @Singleton
    fun provideSyncMonitor(monitor: WorkManagerSyncMonitor): SyncMonitor = monitor

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HawraaDatabase =
        Room.databaseBuilder(context, HawraaDatabase::class.java, HawraaDatabase.NAME)
            .addMigrations(
                HawraaDatabase.MIGRATION_1_2,
                HawraaDatabase.MIGRATION_2_3,
                HawraaDatabase.MIGRATION_3_4,
            )
            .build()

    @Provides
    fun provideReadingSessionDao(db: HawraaDatabase): ReadingSessionDao =
        db.readingSessionDao()

    @Provides
    fun providePresetDao(db: HawraaDatabase): PresetDao = db.presetDao()

    @Provides
    fun providePresetSessionDao(db: HawraaDatabase): PresetSessionDao = db.presetSessionDao()

    @Provides
    fun providePresetProgressDao(db: HawraaDatabase): PresetProgressDao = db.presetProgressDao()

    @Provides
    fun provideDownloadDao(db: HawraaDatabase): DownloadDao = db.downloadDao()

    /**
     * Where downloaded recitation audio lives.
     *
     * `filesDir`, not `cacheDir`: these files are what the user asked for, and the system is
     * free to delete a cache whenever it needs space. Losing a downloaded juz to a cache
     * eviction would look like a bug to the person who waited for it.
     */
    @Provides
    @Singleton
    @AudioRoot
    fun provideAudioRoot(@ApplicationContext context: Context): File =
        File(context.filesDir, AUDIO_DIR).apply { if (!exists()) mkdirs() }

    /**
     * Where installed text packs live. `filesDir` for the same reason as audio: these are files the
     * reader asked for, never cache the system may evict.
     */
    @Provides
    @Singleton
    @ContentRoot
    fun provideContentRoot(@ApplicationContext context: Context): File =
        File(context.filesDir, CONTENT_DIR).apply { if (!exists()) mkdirs() }

    @Provides
    @Singleton
    fun provideFileFetcher(): FileFetcher = HttpFileFetcher()

    private const val AUDIO_DIR = "recitation"
    private const val CONTENT_DIR = "content"
}
