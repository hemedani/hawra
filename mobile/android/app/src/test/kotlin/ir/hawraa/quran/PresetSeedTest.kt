package ir.hawraa.quran

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.local.PresetDao
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.data.sync.SyncScheduler
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.PresetStep
import kotlinx.coroutines.test.runTest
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
 * The built-in preset seeding (plan 10 MD2) against the real Room schema.
 *
 * The behaviour that matters is the *guard*, not the insert: built-ins appear on a fresh device and
 * are never resurrected over a reader who has curated (or deleted) their list. Both are exercised
 * here, plus idempotency — a re-entrant call (reader and presets screen both seed) must not duplicate.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class PresetSeedTest {

    private lateinit var db: HawraaDatabase
    private lateinit var dao: PresetDao
    private lateinit var repository: PresetRepository

    private val t0 = 1_763_200_000_000L

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = Room.inMemoryDatabaseBuilder(app, HawraaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.presetDao()
        val clock = Clock { t0 }
        repository = PresetRepository(dao, clock, SyncScheduler(app))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun seeds_all_builtins_on_an_empty_device() = runTest {
        repository.ensureBuiltins()
        val dual = dao.byClientId(BuiltInPresets.DUAL_CLIENT_ID)
        val manual = dao.byClientId(BuiltInPresets.MANUAL_CLIENT_ID)
        val single = dao.byClientId(BuiltInPresets.SINGLE_CLIENT_ID)
        assertNotNull(dual)
        assertNotNull("round 16 seeds a manual preset too", manual)
        assertNotNull(single)
        assertTrue("the dual is the default layout", dual!!.isDefault)
        assertEquals(false, manual!!.isDefault)
        assertEquals(false, single!!.isDefault)
        assertEquals(3, dao.countActive())
    }

    @Test
    fun seeding_is_idempotent() = runTest {
        repository.ensureBuiltins()
        repository.ensureBuiltins()
        repository.ensureBuiltins()
        assertEquals(3, dao.countActive())
    }

    @Test
    fun does_not_seed_over_a_reader_who_already_has_a_preset() = runTest {
        repository.create(name = "من", steps = listOf(PresetStep.ayah()))
        repository.ensureBuiltins()
        // Only the reader's own preset exists; the built-ins were not resurrected.
        assertEquals(1, dao.countActive())
        assertNull(dao.byClientId(BuiltInPresets.DUAL_CLIENT_ID))
        assertNull(dao.byClientId(BuiltInPresets.MANUAL_CLIENT_ID))
        assertNull(dao.byClientId(BuiltInPresets.SINGLE_CLIENT_ID))
    }

    @Test
    fun does_not_steal_an_existing_default() = runTest {
        repository.ensureBuiltins() // dual becomes default
        repository.setDefault(BuiltInPresets.SINGLE_CLIENT_ID) // reader promotes single
        repository.ensureBuiltins() // must be a no-op now
        assertEquals(BuiltInPresets.SINGLE_CLIENT_ID, dao.defaultPreset()?.clientId)
    }
}
