package ir.hawraa.quran

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import ir.hawraa.quran.data.local.HawraaDatabase
import ir.hawraa.quran.data.local.PresetSessionDao
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.data.sync.SyncScheduler
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetEventKind
import ir.hawraa.quran.domain.preset.PresetMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
 * The sitting lifecycle against the real Room schema — specifically the two rules that decide
 * whether the reader sees history at all.
 *
 * **Every teardown names its row** (D122). This is the regression test for the reported defect: the
 * "Read up to here" bar vanished without a tap and no entry was written. The mechanism was a
 * *stale* asynchronous close — a translation one-shot finishing, a stop, a pattern change — that
 * reached "whatever is open" and erased the row the reader had just opened. `finish` now requires
 * the name, so the stale call is a no-op instead.
 *
 * **Only a finished recitation is history** (D121): a sitting closed unfinished is deleted, a
 * marked manual sitting is archived, and [PresetSittingRepository.observeHistory] shows nothing
 * else.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class PresetSittingRepositoryTest {

    private lateinit var app: Application
    private lateinit var db: HawraaDatabase
    private lateinit var dao: PresetSessionDao
    private lateinit var repository: PresetSittingRepository

    private var now = 1_763_200_000_000L
    private val clock = Clock { now }

    private val manual = Preset(clientId = "p.manual", name = "تدریجی", mode = PresetMode.MANUAL)
    private val automatic = Preset(clientId = "p.auto", name = "روزانه", mode = PresetMode.AUTOMATIC)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext<Application>()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = Room.inMemoryDatabaseBuilder(app, HawraaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.presetSessionDao()
        repository = PresetSittingRepository(dao, clock, SyncScheduler(app))
    }

    @After
    fun tearDown() {
        db.close()
    }

    /**
     * The reported bug, expressed as a test: the reader opened a manual session, something else
     * started, and the *older* teardown ran afterwards. It must find nothing to close.
     */
    @Test
    fun a_stale_teardown_cannot_close_the_row_that_replaced_it() = runTest {
        val first = repository.start(manual, surah = 2, ayah = 5, page = 3, reciterKey = null, speed = 1f)
        now += 1_000
        val second = repository.start(automatic, surah = 2, ayah = 9, page = 3, reciterKey = null, speed = 1f)

        // The close that was decided for the *first* session runs late.
        repository.finish(completed = false, clientId = first.clientId)

        val survivor = dao.byClientId(second.clientId)
        assertNotNull("the newer row must still exist", survivor)
        assertNull("and must still be open, not silently closed", survivor!!.endedAt)
    }

    /** A row closed unfinished is deleted outright — it was never a recitation (D121). */
    @Test
    fun an_abandoned_sitting_is_deleted_rather_than_archived() = runTest {
        val sitting = repository.start(manual, surah = 1, ayah = 1, page = 1, reciterKey = null, speed = 1f)
        now += 5_000

        repository.finish(completed = false, clientId = sitting.clientId)

        assertNull(dao.byClientId(sitting.clientId))
        assertEquals(emptyList<Any>(), repository.observeHistory().first())
    }

    /** The mark is the one way a manual session becomes history. */
    @Test
    fun a_marked_manual_sitting_is_the_only_manual_history() = runTest {
        repository.start(manual, surah = 2, ayah = 5, page = 3, reciterKey = null, speed = 1f)
        now += 90_000

        val marked = repository.markReadUpTo(surah = 2, ayah = 6, page = 3)
        assertNotNull(marked)

        val history = repository.observeHistory().first()
        assertEquals(1, history.size)
        assertEquals(PresetMode.MANUAL, history.single().mode)
        assertEquals(2 to 6, history.single().toSurah to history.single().toAyah)
        // A manual session plays nothing, so the running-gap billing would be zero; the row is
        // billed by wall clock instead (the «۰ ثانیه» defect).
        assertEquals(90, history.single().activeSec)
    }

    /**
     * A mark *behind* the opening verse is refused and the session keeps its place — the screen
     * sends exactly that while the rule is still on the verse the session opened at (there is
     * nothing behind it yet), so this is the "you have not recited a full verse" gate.
     */
    @Test
    fun a_mark_behind_the_opening_verse_is_refused_and_the_session_stays_open() = runTest {
        val sitting = repository.start(manual, surah = 2, ayah = 5, page = 3, reciterKey = null, speed = 1f)
        now += 10_000

        assertNull(repository.markReadUpTo(surah = 2, ayah = 4, page = 3))
        assertNull(dao.byClientId(sitting.clientId)?.endedAt)
        assertEquals(emptyList<Any>(), repository.observeHistory().first())
    }

    /** An automatic run closed at its end is history, with the range its cues produced. */
    @Test
    fun a_completed_automatic_run_is_history() = runTest {
        val sitting = repository.start(automatic, surah = 3, ayah = 1, page = 4, reciterKey = null, speed = 1f)
        now += 30_000

        repository.finish(completed = true, clientId = sitting.clientId)

        val history = repository.observeHistory().first()
        assertEquals(1, history.size)
        assertEquals(PresetMode.AUTOMATIC, history.single().mode)
        assertEquals(3 to 1, history.single().fromSurah to history.single().fromAyah)
    }

    /**
     * The reported bug, at the repository seam: one full recipe was presented (the AYAH event),
     * then the reader paused. That sitting is a recitation and must be filed, not deleted.
     */
    @Test
    fun a_sitting_with_one_completed_cycle_closed_on_pause_is_history() = runTest {
        val sitting = repository.start(automatic, surah = 3, ayah = 1, page = 4, reciterKey = null, speed = 1f)
        now += 45_000
        repository.record(PresetEventKind.AYAH, surah = 3, ayah = 2, page = 4)

        repository.finish(completed = true, clientId = sitting.clientId)

        val history = repository.observeHistory().first()
        assertEquals(1, history.size)
        assertEquals(1, history.single().ayahsCompleted)
        assertEquals(3 to 2, history.single().toSurah to history.single().toAyah)
    }

    /** A killed process after a completed cycle must not lose the reader's history either. */
    @Test
    fun an_orphan_with_a_completed_cycle_is_filed_as_history() = runTest {
        val sitting = repository.start(automatic, surah = 3, ayah = 1, page = 4, reciterKey = null, speed = 1f)
        now += 10_000
        repository.record(PresetEventKind.AYAH, surah = 3, ayah = 1, page = 4)

        // A fresh instance has no in-memory sitting: this is what launch sees after the process died.
        val fresh = PresetSittingRepository(dao, clock, SyncScheduler(app))
        fresh.recoverOrphans()

        val history = fresh.observeHistory().first()
        assertEquals(1, history.size)
        assertEquals(1, history.single().ayahsCompleted)
        assertEquals(sitting.clientId, history.single().clientId)
    }
}
