package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import ir.hawraa.quran.data.local.AccountLocalData
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.repository.IdentityRepository
import ir.hawraa.quran.data.sync.SignedInGate
import ir.hawraa.quran.data.sync.SyncScheduler
import ir.hawraa.quran.data.sync.SyncWorker
import ir.hawraa.quran.data.sync.isActiveSync
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.ui.screens.history.maybeRequestHistorySync
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SyncSchedulerTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    private fun immediateWork() = WorkManager.getInstance(app)
        .getWorkInfosForUniqueWork(SyncWorker.UNIQUE_IMMEDIATE_WORK_NAME).get()

    @Test
    fun a_guest_does_not_enqueue_sync() = runBlocking {
        SyncScheduler(app, SignedInGate { false }).requestImmediate()
        assertTrue(immediateWork().isEmpty())
    }

    @Test
    fun a_signed_in_reader_enqueues_sync() = runBlocking {
        SyncScheduler(app, SignedInGate { true }).requestImmediate()
        assertEquals(1, immediateWork().size)
    }

    @Test
    fun a_new_immediate_request_replaces_a_parked_one() = runBlocking {
        val scheduler = SyncScheduler(app, SignedInGate { true })
        scheduler.requestImmediate()
        val first = immediateWork().single().id
        scheduler.requestImmediate()
        val active = immediateWork().filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, active.size)
        assertTrue("retry backoff must not park a new immediate request", first != active.single().id)
    }

    @Test
    fun only_running_work_counts_as_syncing() {
        assertTrue(WorkInfo.State.RUNNING.isActiveSync())
        assertFalse(WorkInfo.State.ENQUEUED.isActiveSync())
        assertFalse(WorkInfo.State.BLOCKED.isActiveSync())
    }

    private inner class AuthFixture {
        val db: HawraaDatabase = Room.inMemoryDatabaseBuilder(app, HawraaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(app.cacheDir, "scheduler-${System.nanoTime()}.preferences_pb")
        }
        val api = FakeAuthApi()
        val auth = AuthRepository(api, IdentityRepository(dataStore), AccountLocalData(db))
        val scheduler = SyncScheduler(app, SignedInGate { auth.state.value is AuthState.SignedIn })

        fun close() = db.close()
    }

    @Test
    fun opening_history_signed_out_does_not_enqueue_sync() = runBlocking {
        val fixture = AuthFixture()
        try {
            maybeRequestHistorySync(fixture.auth.state.value, fixture.scheduler)
            assertTrue(immediateWork().isEmpty())
        } finally {
            fixture.close()
        }
    }

    @Test
    fun opening_history_signed_in_enqueues_sync() = runBlocking {
        val fixture = AuthFixture()
        try {
            fixture.api.loginAnswer = Result.success(authSession("t", "u", "a@b.co"))
            fixture.auth.signIn("a@b.co", "password123")
            maybeRequestHistorySync(fixture.auth.state.value, fixture.scheduler)
            assertEquals(1, immediateWork().size)
        } finally {
            fixture.close()
        }
    }
}
