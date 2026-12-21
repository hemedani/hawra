package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import ir.hawraa.quran.data.local.AccountLocalData
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.local.PresetEntity
import ir.hawraa.quran.data.local.PresetSessionDao
import ir.hawraa.quran.data.local.PresetSessionEntity
import ir.hawraa.quran.data.local.SyncStatus
import ir.hawraa.quran.data.remote.LesanCaller
import ir.hawraa.quran.data.remote.LesanException
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.repository.IdentityRepository
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.data.sync.PresetSync
import ir.hawraa.quran.data.sync.SyncScheduler
import ir.hawraa.quran.domain.Clock
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The pull half of [PresetSync]: presets and history come back from the server, merge with the
 * local rows without resurrecting deletions or overwriting newer edits, and a deleted history
 * row is pushed as a tombstone before it disappears locally.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class PresetSyncPullTest {

    private lateinit var app: Application
    private lateinit var db: HawraaDatabase
    private lateinit var sessions: PresetSessionDao
    private lateinit var repository: PresetSittingRepository
    private lateinit var dataStore: DataStore<Preferences>
    private var now = 1_763_200_000_000L
    private val clock = Clock { now }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = Room.inMemoryDatabaseBuilder(app, HawraaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sessions = db.presetSessionDao()
        repository = PresetSittingRepository(sessions, clock, SyncScheduler(app))
        dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(app.cacheDir, "preset-sync-${System.nanoTime()}.preferences_pb")
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun signing_out_mid_pull_does_not_repopulate_the_cleared_account() = runTest {
        val auth = signedIn()
        db.presetDao().upsert(localPreset("local-1", "محلی", updatedAtMs = 1_000L))
        val lesan = FakeLesan().apply {
            presetPages = listOf(buildJsonArray { add(serverPreset("remote-1", "از سرور", 2_000L)) })
            presetGate = CompletableDeferred()
        }
        val sync = PresetSync(lesan, auth, db.presetDao(), sessions, db.presetProgressDao(), clock)
        val job = launch { sync.syncPending() }
        lesan.presetStarted.await()
        auth.signOut()
        lesan.presetGate!!.complete(Unit)
        job.join()
        assertTrue("an in-flight pull must not restore the library after sign-out", db.presetDao().all().isEmpty())
        assertTrue(db.presetSessionDao().recent(10).isEmpty())
        assertTrue(db.presetProgressDao().forPreset("local-1").isEmpty())
    }

    @Test
    fun a_sitting_left_syncing_by_a_killed_sync_is_requeued() = runTest {
        val auth = signedIn()
        sessions.upsert(localSitting("stranded").copy(syncStatus = SyncStatus.SYNCING.key))
        val lesan = FakeLesan()
        val sync = PresetSync(lesan, auth, db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)

        assertEquals(SyncStatus.SYNCED.key, sessions.byClientId("stranded")!!.syncStatus)
        assertTrue(
            "a sitting stranded mid-push must be pushed on the next sync",
            lesan.calls.any { it.model == "presetSession" && it.act == "start" },
        )
    }

    // ---- fake wire -------------------------------------------------------------

    private class FakeLesan : LesanCaller {
        val calls = mutableListOf<Call>()
        var presetPages: List<JsonArray> = listOf(JsonArray(emptyList()))
        var historyPages: List<JsonArray> = listOf(JsonArray(emptyList()))
        var deleteAnswer: Result<JsonElement> = Result.success(buildJsonObject { put("deleted", true) })
        var presetSyncAnswer: Result<JsonElement> = Result.success(
            buildJsonObject {
                put("synced", 0)
                put("received", 0)
                putJsonArray("presets") {}
            },
        )

        /** Gates the presets pull so a test can sign out while the request is in flight. */
        var presetGate: CompletableDeferred<Unit>? = null
        val presetStarted = CompletableDeferred<Unit>()

        data class Call(
            val model: String,
            val act: String,
            val set: JsonObject,
            val get: JsonObject?,
            val token: String?,
        )

        override suspend fun callAct(
            model: String,
            act: String,
            set: JsonObject,
            get: JsonObject?,
            token: String?,
        ): Result<JsonElement> {
            calls += Call(model, act, set, get, token)
            return when ("$model/$act") {
                "preset/gets" -> {
                    presetStarted.complete(Unit)
                    presetGate?.await()
                    val page = (set["page"] as? JsonPrimitive)?.int ?: 1
                    Result.success(presetPages.getOrElse(page - 1) { JsonArray(emptyList()) })
                }
                "presetSession/getMyPresetHistory" -> {
                    val page = (set["page"] as? JsonPrimitive)?.int ?: 1
                    Result.success(historyPages.getOrElse(page - 1) { JsonArray(emptyList()) })
                }
                "presetSession/delete" -> deleteAnswer
                "preset/syncPresets" -> presetSyncAnswer
                "presetAyahProgress/syncProgress" -> Result.success(
                    buildJsonObject { put("received", 0) },
                )
                else -> Result.success(buildJsonObject { put("ok", true) })
            }
        }
    }

    private suspend fun signedIn(): AuthRepository {
        val api = FakeAuthApi().apply {
            loginAnswer = Result.success(authSession("token-1", "user-1", "a@b.co"))
        }
        val auth = AuthRepository(api, IdentityRepository(dataStore), AccountLocalData(db))
        auth.signIn("a@b.co", "password123")
        return auth
    }

    private fun serverPreset(
        clientId: String,
        name: String,
        updatedAtMs: Long,
        isDefault: Boolean = false,
        isArchived: Boolean = false,
        serverId: String = "srv-$clientId",
    ): JsonObject = buildJsonObject {
        put("_id", serverId)
        put("clientId", clientId)
        put("name", name)
        put("mode", "automatic")
        putJsonArray("steps") {
            addJsonObject {
                put("kind", "ayah")
                put("repeat", 1)
                put("gapMs", 0)
                put("pauseFromVerse", false)
            }
        }
        put("autoAdvance", true)
        put("ayahGapMs", 0)
        put("isDefault", isDefault)
        put("isArchived", isArchived)
        put("revision", 2)
        put("updatedAtMs", updatedAtMs)
    }

    private fun serverSitting(
        clientId: String,
        presetClientId: String? = "p1",
        completed: Boolean = true,
        endedAt: Long? = 1_763_200_100_000L,
        name: String = "روزانه",
        status: String = if (completed) "finalized" else "abandoned",
        includeCompleted: Boolean = true,
    ): JsonObject = buildJsonObject {
        put("_id", "srv-$clientId")
        put("clientId", clientId)
        put("presetName", name)
        put("startedAt", 1_763_200_000_000L)
        if (endedAt != null) put("endedAt", endedAt)
        put("activeSec", 120)
        put("fromSurah", 2)
        put("fromAyah", 5)
        put("toSurah", 2)
        put("toAyah", 9)
        put("fromPage", 3)
        put("toPage", 4)
        put("ayahsCompleted", 5)
        put("stepsCompleted", 10)
        put("playCount", 3)
        put("pauseCount", 2)
        put("seekCount", 1)
        put("lastEventAt", 1_763_200_090_000L)
        put("status", status)
        put("speed", 1.25)
        put("mode", "automatic")
        put("ambientTone", "rain")
        put("ambientLevel", 40)
        put("volume", 80)
        put("enhancerEnabled", true)
        put("enhancerBoostDb", 0.0)
        put("enhancerBassDb", 3.0)
        put("enhancerTrebleDb", 0.0)
        if (includeCompleted) put("completed", completed)
        put("markedManually", false)
        putJsonArray("events") {}
        if (presetClientId != null) {
            putJsonObject("preset") { put("clientId", presetClientId) }
        }
    }

    private fun localPreset(
        clientId: String,
        name: String,
        updatedAtMs: Long,
        syncStatus: String = SyncStatus.SYNCED.key,
    ) = PresetEntity(
        clientId = clientId,
        name = name,
        stepsJson = "[]",
        updatedAtMs = updatedAtMs,
        syncStatus = syncStatus,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )

    private fun localSitting(clientId: String, name: String = "local") = PresetSessionEntity(
        clientId = clientId,
        presetName = name,
        startedAt = 1_763_200_000_000L,
        endedAt = 1_763_200_100_000L,
        fromSurah = 1,
        fromAyah = 1,
        toSurah = 1,
        toAyah = 2,
        lastEventAt = 1_763_200_090_000L,
        completed = true,
        syncStatus = SyncStatus.SYNCED.key,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )

    // ---- presets ---------------------------------------------------------------

    @Test
    fun a_server_preset_the_device_has_never_seen_is_inserted_as_synced() = runTest {
        val lesan = FakeLesan().apply {
            presetPages = listOf(buildJsonArray { add(serverPreset("srv-1", "از سرور", 2_000L)) })
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)

        val row = db.presetDao().byClientId("srv-1")
        assertNotNull(row)
        assertEquals("از سرور", row!!.name)
        assertEquals("srv-srv-1", row.serverId)
        assertEquals(SyncStatus.SYNCED.key, row.syncStatus)
        val gets = lesan.calls.first { it.model == "preset" && it.act == "gets" }
        assertEquals("true", (gets.set["includeArchived"] as JsonPrimitive).content)
        assertEquals("token-1", gets.token)
    }

    @Test
    fun a_newer_local_edit_is_not_overwritten_by_the_servers_older_copy() = runTest {
        db.presetDao().upsert(localPreset("p1", "ویرایش محلی", updatedAtMs = 5_000L))
        val lesan = FakeLesan().apply {
            presetPages = listOf(buildJsonArray { add(serverPreset("p1", "نسخهٔ سرور", 1_000L)) })
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)

        val row = db.presetDao().byClientId("p1")!!
        assertEquals("ویرایش محلی", row.name)
        // Queued so the next push can bring the server up to date.
        assertEquals(SyncStatus.PENDING.key, row.syncStatus)
    }

    @Test
    fun a_newer_server_edit_replaces_the_local_copy_and_adopts_the_default() = runTest {
        db.presetDao().upsert(localPreset("p1", "قدیمی", updatedAtMs = 1_000L))
        db.presetDao().upsert(localPreset("p2", "پیش‌فرض محلی", updatedAtMs = 1_000L).copy(isDefault = true))
        val lesan = FakeLesan().apply {
            presetPages = listOf(
                buildJsonArray { add(serverPreset("p1", "جدید", 2_000L, isDefault = true)) },
            )
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)

        val p1 = db.presetDao().byClientId("p1")!!
        assertEquals("جدید", p1.name)
        assertEquals(2_000L, p1.updatedAtMs)
        assertEquals(SyncStatus.SYNCED.key, p1.syncStatus)
        assertTrue(p1.isDefault)
        assertTrue("the previous local default must be demoted", !db.presetDao().byClientId("p2")!!.isDefault)
    }

    // ---- history ---------------------------------------------------------------

    @Test
    fun history_pull_inserts_completed_rows_with_their_preset_link_and_skips_the_rest() = runTest {
        db.presetSessionDao().upsert(localSitting("already-local", name = "محلی"))
        val lesan = FakeLesan().apply {
            historyPages = listOf(
                buildJsonArray {
                    add(serverSitting("remote-1", presetClientId = "p1"))
                    add(serverSitting("already-local", name = "نسخهٔ سرور"))
                    add(serverSitting("abandoned-1", completed = false))
                },
            )
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)

        val pulled = db.presetSessionDao().byClientId("remote-1")!!
        assertEquals("p1", pulled.presetClientId)
        assertEquals(SyncStatus.SYNCED.key, pulled.syncStatus)
        assertEquals(3, pulled.fromPage)
        assertEquals(4, pulled.toPage)
        assertEquals("srv-remote-1", pulled.serverId)
        assertTrue(pulled.completed)
        // The local row owns its timeline: the server copy must not overwrite its name.
        assertEquals("محلی", db.presetSessionDao().byClientId("already-local")!!.presetName)
        // An abandoned sitting is not history.
        assertNull(db.presetSessionDao().byClientId("abandoned-1"))
        // The pull asks for the preset relation so presetClientId comes back.
        val get = lesan.calls.first { it.act == "getMyPresetHistory" }.get
        assertNotNull(get)
        assertTrue(get!!.containsKey("preset"))
        assertEquals(2, repository.observeHistory().first().size)
    }

    @Test
    fun history_pull_adopts_legacy_finalized_rows_that_predate_the_completed_flag() = runTest {
        val lesan = FakeLesan().apply {
            historyPages = listOf(
                buildJsonArray {
                    add(serverSitting("legacy-finalized-1", presetClientId = "p1", includeCompleted = false))
                    add(serverSitting("legacy-abandoned-1", includeCompleted = false, completed = false))
                    add(serverSitting("finalized-without-completion", completed = false, status = "finalized"))
                },
            )
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)

        val pulled = db.presetSessionDao().byClientId("legacy-finalized-1")!!
        assertTrue("a legacy finalized row is history", pulled.completed)
        assertEquals("p1", pulled.presetClientId)
        assertNull(db.presetSessionDao().byClientId("legacy-abandoned-1"))
        assertNull("an explicit completed = false stays out of history", db.presetSessionDao().byClientId("finalized-without-completion"))
        assertEquals(1, repository.observeHistory().first().size)
    }

    @Test
    fun deleting_a_history_row_hides_it_then_pushes_the_delete_and_drops_the_tombstone() = runTest {
        db.presetSessionDao().upsert(localSitting("gone"))
        repository.delete("gone")

        // Hidden from every reader-facing view immediately, before any sync runs.
        assertTrue(repository.observeHistory().first().isEmpty())
        assertEquals(0, repository.observeCount().first())
        assertEquals(SyncStatus.DELETED.key, db.presetSessionDao().byClientId("gone")!!.syncStatus)

        val lesan = FakeLesan()
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)
        assertTrue(sync.syncPending().isSuccess)

        val deleteCall = lesan.calls.firstOrNull { it.model == "presetSession" && it.act == "delete" }
        assertNotNull(deleteCall)
        assertEquals("gone", (deleteCall!!.set["clientId"] as JsonPrimitive).content)
        assertNull("the tombstone is dropped once the server confirms", db.presetSessionDao().byClientId("gone"))
    }

    @Test
    fun a_delete_the_server_already_forgot_still_clears_the_tombstone() = runTest {
        db.presetSessionDao().upsert(localSitting("gone"))
        repository.delete("gone")

        val lesan = FakeLesan().apply {
            deleteAnswer = Result.failure(LesanException("preset session gone was not found"))
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)
        assertNull(db.presetSessionDao().byClientId("gone"))
    }

    @Test
    fun a_failed_push_does_not_block_the_history_pull() = runTest {
        db.presetDao().upsert(localPreset("pending-1", "در انتظار", 5_000L, syncStatus = SyncStatus.PENDING.key))
        val lesan = FakeLesan().apply {
            presetSyncAnswer = Result.failure(java.io.IOException("offline"))
            historyPages = listOf(buildJsonArray { add(serverSitting("remote-1")) })
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue("the failed push still asks the worker to retry", sync.syncPending().isFailure)
        assertEquals(SyncStatus.FAILED.key, db.presetDao().byClientId("pending-1")!!.syncStatus)
        assertNotNull("history must still arrive when a push stream failed", db.presetSessionDao().byClientId("remote-1"))
    }

    @Test
    fun a_network_failure_on_delete_keeps_the_tombstone_for_the_next_attempt() = runTest {
        db.presetSessionDao().upsert(localSitting("gone"))
        repository.delete("gone")

        val lesan = FakeLesan().apply {
            deleteAnswer = Result.failure(java.io.IOException("offline"))
        }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isFailure)
        assertEquals(SyncStatus.DELETED.key, db.presetSessionDao().byClientId("gone")!!.syncStatus)
        assertTrue("still hidden while the delete waits", repository.observeHistory().first().isEmpty())
    }

    @Test
    fun pull_paginates_until_a_short_page_arrives() = runTest {
        val first = buildJsonArray {
            repeat(50) { i -> add(serverPreset("bulk-$i", "الگو $i", 1_000L + i)) }
        }
        val second = buildJsonArray { add(serverPreset("tail-1", "آخر", 3_000L)) }
        val lesan = FakeLesan().apply { presetPages = listOf(first, second) }
        val sync = PresetSync(lesan, signedIn(), db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isSuccess)

        assertNotNull(db.presetDao().byClientId("bulk-49"))
        assertNotNull(db.presetDao().byClientId("tail-1"))
        val pages = lesan.calls.filter { it.model == "preset" && it.act == "gets" }
            .map { (it.set["page"] as JsonPrimitive).int }
        assertEquals(listOf(1, 2), pages)
    }

    @Test
    fun without_a_session_nothing_is_called() = runBlocking {
        val lesan = FakeLesan()
        val api = FakeAuthApi()
        val auth = AuthRepository(api, IdentityRepository(dataStore), AccountLocalData(db))
        val sync = PresetSync(lesan, auth, db.presetDao(), sessions, db.presetProgressDao(), clock)

        assertTrue(sync.syncPending().isFailure)
        assertTrue(lesan.calls.isEmpty())
    }
}
