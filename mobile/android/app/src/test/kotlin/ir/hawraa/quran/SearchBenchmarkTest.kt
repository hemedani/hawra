package ir.hawraa.quran

import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.SearchCancelledException
import ir.hawraa.quran.domain.search.SearchEngine
import ir.hawraa.quran.domain.search.SearchIndex
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchScope
import java.io.File
import java.util.Locale
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Performance measurements on the real 6 236-verse corpus (plan 29).
 *
 * This is a JVM benchmark, not a device benchmark: it measures the engine and index on the same
 * corpus the app ships, with the same code. Results are printed and written to
 * `build/benchmarks/search-benchmark.txt` so a run leaves its numbers behind. Assertions are
 * deliberately generous bounds that catch order-of-magnitude regressions without making the test
 * flaky on a loaded machine.
 */
class SearchBenchmarkTest {

    private data class Stats(val name: String, val samplesMs: List<Double>) {
        val min: Double get() = samplesMs.min()
        val median: Double get() = samplesMs.sorted()[samplesMs.size / 2]
        val p95: Double get() = samplesMs.sorted()[(samplesMs.size - 1) * 95 / 100]
        val max: Double get() = samplesMs.max()
        fun line(): String = String.format(
            Locale.ROOT,
            "%-34s min %7.3f ms  median %7.3f ms  p95 %7.3f ms  max %7.3f ms  (n=%d)",
            name, min, median, p95, max, samplesMs.size,
        )
    }

    private inline fun <T> measure(repeats: Int, warmup: Int = 0, block: () -> T): Pair<T, Stats> {
        var last: T? = null
        repeat(warmup) { last = block() }
        val samples = ArrayList<Double>(repeats)
        for (i in 0 until repeats) {
            val start = System.nanoTime()
            last = block()
            samples.add((System.nanoTime() - start) / 1_000_000.0)
        }
        @Suppress("UNCHECKED_CAST")
        return last as T to Stats("", samples)
    }

    @Test
    fun real_corpus_benchmarks() {
        val content = SearchTestCorpus.content
        // Load classes and JIT paths before measuring.
        val warmIndex = SearchIndex(content)
        SearchEngine(warmIndex).search("الرحمن", SearchMode.SIMPLE, SearchOptions(limit = 5))
        warmIndex.arabic(ArabicNormalizationProfile.ORTHOGRAPHIC)
        warmIndex.translation("fa.ansarian", ArabicNormalizationProfile.ORTHOGRAPHIC)

        val lines = ArrayList<String>()
        fun record(label: String, samples: List<Double>) {
            val stats = Stats(label, samples)
            lines += stats.line()
        }

        // ---- index builds (cold, fresh index each time) ----
        val indexBuild = ArrayList<Double>()
        val arabicBuild = HashMap<ArabicNormalizationProfile, ArrayList<Double>>()
        for (profile in ArabicNormalizationProfile.entries) arabicBuild[profile] = ArrayList()
        repeat(5) {
            val start = System.nanoTime()
            val idx = SearchIndex(content)
            val constructMs = (System.nanoTime() - start) / 1_000_000.0
            indexBuild += constructMs
            for (profile in ArabicNormalizationProfile.entries) {
                val pStart = System.nanoTime()
                idx.arabic(profile)
                arabicBuild.getValue(profile) += (System.nanoTime() - pStart) / 1_000_000.0
            }
        }
        record("index construction (fresh)", indexBuild)
        for (profile in ArabicNormalizationProfile.entries) {
            record("arabic index build [${profile.key}]", arabicBuild.getValue(profile))
        }

        val translationBuild = ArrayList<Double>()
        repeat(5) {
            val idx = SearchIndex(content)
            val start = System.nanoTime()
            idx.translation("fa.ansarian", ArabicNormalizationProfile.ORTHOGRAPHIC)
            translationBuild += (System.nanoTime() - start) / 1_000_000.0
        }
        record("translation index build [fa.ansarian]", translationBuild)

        // ---- warm query latency ----
        val index = SearchIndex(content)
        val engine = SearchEngine(index)
        index.arabic(ArabicNormalizationProfile.ORTHOGRAPHIC)
        index.translation("fa.ansarian", ArabicNormalizationProfile.ORTHOGRAPHIC)
        index.surahNames(ArabicNormalizationProfile.ORTHOGRAPHIC)

        data class Scenario(val name: String, val query: String, val mode: SearchMode, val options: SearchOptions)

        val scenarios = listOf(
            Scenario("exact word (الرحمن)", "الرحمن", SearchMode.SIMPLE, SearchOptions()),
            Scenario("exact phrase", "الحمد لله رب العالمين", SearchMode.PHRASE, SearchOptions()),
            Scenario("advanced filter", "surah:2 AND إبراهيم", SearchMode.ADVANCED, SearchOptions()),
            Scenario("proximity", "الله NEAR/2 الرحيم", SearchMode.ADVANCED, SearchOptions()),
            Scenario("prefix wildcard", "الرحم*", SearchMode.SIMPLE, SearchOptions()),
            Scenario("fuzzy ~1", "الرحييم~1", SearchMode.SIMPLE, SearchOptions()),
            Scenario("regex", "رحيم|غفور", SearchMode.REGEX, SearchOptions()),
            Scenario("reference", "2:255", SearchMode.SIMPLE, SearchOptions()),
            Scenario(
                "translation scope (fa.ansarian)",
                "جهانیان",
                SearchMode.SIMPLE,
                SearchOptions(scope = SearchScope(arabic = false, translations = setOf("fa.ansarian"))),
            ),
            Scenario(
                "surah-name scope",
                "بقره",
                SearchMode.SIMPLE,
                SearchOptions(scope = SearchScope(arabic = false, surahNames = true)),
            ),
        )

        val allQueryStats = ArrayList<Stats>()
        for (scenario in scenarios) {
            repeat(3) { engine.search(scenario.query, scenario.mode, scenario.options) }
            val samples = ArrayList<Double>(20)
            var lastCount = 0
            for (i in 0 until 20) {
                val start = System.nanoTime()
                val result = engine.search(scenario.query, scenario.mode, scenario.options)
                samples.add((System.nanoTime() - start) / 1_000_000.0)
                lastCount = result.totalVerses
            }
            val stats = Stats(scenario.name, samples)
            allQueryStats += stats
            lines += stats.line() + "  hits=$lastCount"
            assertTrue("${scenario.name} found nothing", lastCount > 0)
        }

        // ---- memory: approximate retained heap after building the Arabic + one translation index ----
        System.gc()
        Thread.sleep(60)
        val usedBefore = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
        val kept = SearchIndex(content)
        kept.arabic(ArabicNormalizationProfile.ORTHOGRAPHIC)
        kept.translation("fa.ansarian", ArabicNormalizationProfile.ORTHOGRAPHIC)
        System.gc()
        Thread.sleep(60)
        val usedAfter = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
        val approxMb = (usedAfter - usedBefore).coerceAtLeast(0L) / (1024.0 * 1024.0)

        // ---- cancellation: a cancelled search stops promptly ----
        val cancelStart = System.nanoTime()
        assertThrows(SearchCancelledException::class.java) {
            engine.search("رحيم|غفور", SearchMode.REGEX, SearchOptions()) { true }
        }
        val cancelMs = (System.nanoTime() - cancelStart) / 1_000_000.0
        lines += String.format(
            Locale.ROOT,
            "cancellation (regex, cancelled before start): %.3f ms",
            cancelMs,
        )
        lines += String.format(
            Locale.ROOT,
            "approximate retained heap (arabic + fa.ansarian indexes): %.1f MB",
            approxMb,
        )

        val report = buildString {
            appendLine("Hawraa search benchmark — real corpus: ${index.verses.size} verses, ${index.surahs.size} surahs")
            appendLine("JVM ${System.getProperty("java.version")} · ${System.getProperty("os.arch")} · available processors ${Runtime.getRuntime().availableProcessors()}")
            appendLine("Corpus already parsed into QuranContent (as in the running app); index builds measured from there.")
            lines.forEach { appendLine(it) }
        }
        println(report)
        val dir = File("build/benchmarks").apply { mkdirs() }
        File(dir, "search-benchmark.txt").writeText(report)

        // Generous regression bounds (not device targets).
        assertTrue("cold index build too slow", indexBuild.sorted()[2] < 3000.0)
        for (stats in allQueryStats) {
            assertTrue("${stats.name} median too slow: ${stats.median} ms", stats.median < 250.0)
        }
        assertTrue("cancellation did not stop promptly: $cancelMs ms", cancelMs < 100.0)
    }
}
