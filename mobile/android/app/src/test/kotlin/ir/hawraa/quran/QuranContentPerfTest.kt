package ir.hawraa.quran

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * AD45's performance guard (plan 09 task 7a): the full 604-page base must parse once, cold, and
 * serve the whole mushaf without the reader stalling. This is a JVM/Robolectric measurement, so its
 * ceiling is deliberately generous; the recorded number is compared against the device budget in
 * the plan, and a real regression still trips the ceiling long before a device test would.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class QuranContentPerfTest {

    @Test
    fun cold_parse_of_the_full_base_stays_within_budget() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()

        // Run 1 includes Kotlin/serialization class loading and JIT; later runs are the steady-state
        // cost of decode + model mapping, which is the number AD45's device budget compares against.
        val timings = (1..3).map { run ->
            val started = System.nanoTime()
            val content = QuranContentRepository(context).content()
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            println("AD45 cold content() run $run: $elapsedMs ms")

            // The asset's own assertions, so a fast parse of a truncated file cannot pass the gate.
            assertEquals(604, content.pages.size)
            assertEquals(6236, content.pages.sumOf { it.verses.size })
            assertEquals(114, content.surahs.size)
            elapsedMs
        }

        assertTrue("steady-state parse took ${timings[1]}ms", timings[1] < 2_000)
        assertTrue("steady-state parse took ${timings[2]}ms", timings[2] < 2_000)
    }
}
