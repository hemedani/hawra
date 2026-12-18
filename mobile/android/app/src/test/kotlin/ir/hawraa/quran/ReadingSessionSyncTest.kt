package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.local.AccountLocalData
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.local.ReadingSessionEntity
import ir.hawraa.quran.data.local.SyncStatus
import ir.hawraa.quran.data.remote.LesanCaller
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.repository.IdentityRepository
import ir.hawraa.quran.data.sync.ReadingSessionSync
import ir.hawraa.quran.domain.Clock
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class ReadingSessionSyncTest {
    private lateinit var app: Application
    private lateinit var db: HawraaDatabase
    private lateinit var dataStore: DataStore<Preferences>
    private val now = 1_763_200_000_000L
    private val clock = Clock { now }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, HawraaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(app.cacheDir, "reading-sync-${System.nanoTime()}.preferences_pb")
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun signedIn(): AuthRepository {
        val api = FakeAuthApi().apply {
            loginAnswer = Result.success(authSession("token-1", "user-1", "a@b.co"))
        }
        val auth = AuthRepository(api, IdentityRepository(dataStore), AccountLocalData(db))
        auth.signIn("a@b.co", "password123")
        return auth
    }

    private class RecordingCaller(private val answer: Result<JsonElement>) : LesanCaller {
        data class Call(
            val model: String,
            val act: String,
            val set: JsonObject,
            val get: JsonObject?,
            val token: String?,
        )

        val calls = mutableListOf<Call>()

        override suspend fun callAct(
            model: String,
            act: String,
            set: JsonObject,
            get: JsonObject?,
            token: String?,
        ): Result<JsonElement> {
            calls += Call(model, act, set, get, token)
            return answer
        }
    }

    @Test
    fun a_reading_session_is_sent_as_the_array_the_server_expects() = runTest {
        val dao = db.readingSessionDao()
        dao.upsert(
            ReadingSessionEntity(
                clientId = "s1",
                startedAt = now - 60_000L,
                endedAt = now,
                surah = 2,
                fromAyah = 5,
                toAyah = 9,
                fromPage = 3,
                toPage = 4,
                durationReadSec = 60,
                completed = true,
                syncStatus = SyncStatus.PENDING.key,
                createdAt = now - 60_000L,
                updatedAt = now - 60_000L,
            ),
        )
        val caller = RecordingCaller(
            Result.success(
                buildJsonObject {
                    put("synced", 1)
                    putJsonArray("sessions") {
                        add(buildJsonObject {
                            put("clientId", "s1")
                            put("serverId", "srv-1")
                        })
                    }
                },
            ),
        )
        val sync = ReadingSessionSync(caller, signedIn(), dao, clock)

        assertTrue(sync.syncPending().isSuccess)

        val call = caller.calls.single()
        assertEquals("readingSession", call.model)
        assertEquals("syncReadingSessions", call.act)
        assertEquals("token-1", call.token)
        val sessions = call.set["sessions"]
        assertTrue("set.sessions must be the array itself, not a wrapper object", sessions is JsonArray)
        val first = (sessions as JsonArray).single().jsonObject
        assertEquals("s1", (first["clientId"] as JsonPrimitive).content)

        val stored = dao.byClientId("s1")!!
        assertEquals(SyncStatus.SYNCED.key, stored.syncStatus)
        assertEquals("srv-1", stored.serverId)
    }

    @Test
    fun a_refused_batch_marks_the_rows_failed() = runBlocking {
        val dao = db.readingSessionDao()
        dao.upsert(
            ReadingSessionEntity(
                clientId = "s2",
                startedAt = now - 60_000L,
                endedAt = now,
                surah = 1,
                fromAyah = 1,
                toAyah = 1,
                durationReadSec = 60,
                completed = true,
                syncStatus = SyncStatus.PENDING.key,
                createdAt = now - 60_000L,
                updatedAt = now - 60_000L,
            ),
        )
        val caller = RecordingCaller(Result.failure(java.io.IOException("offline")))
        val sync = ReadingSessionSync(caller, signedIn(), dao, clock)

        assertTrue(sync.syncPending().isFailure)
        assertEquals(SyncStatus.FAILED.key, dao.byClientId("s2")!!.syncStatus)
    }
}
