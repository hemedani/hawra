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
import kotlinx.coroutines.flow.first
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
    fun seeds_only_the_two_shipped_presets_on_an_empty_device() = runTest {
        repository.ensureBuiltins()
        val automatic = dao.byClientId(BuiltInPresets.DUAL_CLIENT_ID)
        val manual = dao.byClientId(BuiltInPresets.MANUAL_CLIENT_ID)
        assertNotNull(automatic)
        assertNotNull("round 16 seeds a manual preset too", manual)
        assertTrue("the automatic is the default layout", automatic!!.isDefault)
        assertEquals(false, manual!!.isDefault)
        assertEquals(2, dao.countActive())
    }

    @Test
    fun seeding_is_idempotent() = runTest {
        repository.ensureBuiltins()
        repository.ensureBuiltins()
        repository.ensureBuiltins()
        assertEquals(2, dao.countActive())
    }

    @Test
    fun does_not_seed_over_a_reader_who_already_has_a_preset() = runTest {
        repository.create(name = "من", steps = listOf(PresetStep.ayah()))
        repository.ensureBuiltins()
        // Only the reader's own preset exists; the built-ins were not resurrected.
        assertEquals(1, dao.countActive())
        assertNull(dao.byClientId(BuiltInPresets.DUAL_CLIENT_ID))
        assertNull(dao.byClientId(BuiltInPresets.MANUAL_CLIENT_ID))
    }

    @Test
    fun does_not_steal_an_existing_default() = runTest {
        repository.ensureBuiltins() // automatic becomes default
        repository.setDefault(BuiltInPresets.MANUAL_CLIENT_ID) // reader promotes manual
        repository.ensureBuiltins() // must be a no-op now
        assertEquals(BuiltInPresets.MANUAL_CLIENT_ID, dao.defaultPreset()?.clientId)
    }

    /**
     * The one ordered list every surface reads: a preset the reader made comes first, then the
     * shipped built-ins (خودکار then دستی). Pinned against the real Room query, because the
     * repository — not the DAO — is what re-orders the raw rows.
     */
    @Test
    fun the_presets_flow_lists_the_readers_own_preset_before_the_built_ins() = runTest {
        repository.ensureBuiltins()
        repository.create(name = "من", steps = listOf(PresetStep.ayah()))
        val names = repository.observePresets().first().map { it.name }
        assertEquals(listOf("من", "خودکار", "دستی"), names)
    }
}
