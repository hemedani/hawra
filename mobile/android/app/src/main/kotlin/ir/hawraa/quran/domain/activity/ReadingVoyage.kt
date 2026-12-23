package ir.hawraa.quran.domain.activity

import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.recitation.AyahNumbering
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * One day of the voyage window, as the tide chart draws it.
 *
 * [marked] is true when the reader sealed at least one manual sitting that day — the gold bead
 * means "the reader put their own mark here", the same meaning `mark` carries everywhere else.
 */
data class VoyageDay(
    val day: LocalDate,
    val seconds: Int,
    val sessions: Int,
    val marked: Boolean,
)

/**
 * One sitting's verse span, as a pair of **global** ayah numbers (1…6236).
 *
 * The mushaf ring draws every span as an arc, so overlaps show how often the reader returns to a
 * passage without any second lookup at draw time.
 */
data class VoyageSpan(
    val fromAyah: Int,
    val toAyah: Int,
    val manual: Boolean,
)

/** How much of the reader's time began (or passed) in one surah. */
data class VoyageSurah(
    val number: Int,
    val seconds: Int,
    val sessions: Int,
    val manualSessions: Int,
)

/** One hour of the day (0…23) and the time that started in it. */
data class VoyageHour(
    val hour: Int,
    val seconds: Int,
    val sessions: Int,
)

/** One recitation pattern's share of the reader's time. */
data class VoyagePattern(
    val key: String,
    val name: String,
    val manual: Boolean,
    val seconds: Int,
    val sessions: Int,
)

/** One reciter's share of the reader's time. */
data class VoyageReciter(
    val name: String,
    val seconds: Int,
    val sessions: Int,
)

/** One sitting as a pearl on the strand. */
data class VoyageBead(
    val clientId: String,
    val presetName: String,
    val startedAt: Long,
    val seconds: Int,
    val manual: Boolean,
    val ayahs: Int,
)

/**
 * The reader's activity, distilled for the Voyage page inside History.
 *
 * Pure and deterministic: it takes the sittings, the calendar day it should treat as "today" and
 * the zone the reader lives in — never the system clock — so every number is reproducible in a
 * test. It is computed from **history sittings only** (the completed patterns History lists), not
 * from the browsing ledger, and the page says so in its footnote.
 *
 * Nothing here is stored: the voyage is derived from the same rows the History list draws, so the
 * two can never disagree.
 */
data class ReadingVoyage(
    val totalSeconds: Int,
    val totalSessions: Int,
    val manualSessions: Int,
    val markedSessions: Int,
    /** Days with at least one sitting inside the window. */
    val activeDays: Int,
    val currentStreak: Int,
    val longestStreak: Int,
    /** Window days, oldest first, ending on [today]. */
    val days: List<VoyageDay>,
    val weeks: Int,
    val bestDay: VoyageDay?,
    val hours: List<VoyageHour>,
    val peakHour: Int?,
    /** Time per six-hour quarter: night (0–6), morning (6–12), afternoon (12–18), evening (18–24). */
    val dayParts: List<Int>,
    /** All 114 surahs in mushaf order, untouched ones at zero. */
    val surahs: List<VoyageSurah>,
    val surahsTouched: Int,
    val juzTouched: Int,
    val ayahsCovered: Int,
    val pagesCovered: Int,
    val spans: List<VoyageSpan>,
    val patterns: List<VoyagePattern>,
    val reciters: List<VoyageReciter>,
    /** Newest first, capped at [ReadingVoyageDefaults.BEAD_CAP]. */
    val beads: List<VoyageBead>,
    val beadsTotal: Int,
    val totalAyahs: Int,
    val totalSteps: Int,
    val playCount: Int,
    val pauseCount: Int,
    val seekCount: Int,
    val uninterruptedSessions: Int,
    val longestSessionSec: Int,
    val medianSessionSec: Int,
    val averageSessionSec: Int,
    val ambientSeconds: Int,
    val averageSpeed: Float,
) {
    val isEmpty: Boolean get() = totalSessions == 0

    val automaticSessions: Int get() = totalSessions - manualSessions

    val uninterruptedShare: Float
        get() = if (totalSessions == 0) 0f else uninterruptedSessions.toFloat() / totalSessions

    val ambientShare: Float
        get() = if (totalSeconds == 0) 0f else ambientSeconds.toFloat() / totalSeconds

    /** Share of the whole mushaf's verses that the reader's sittings have covered. */
    val ayahsCoveredShare: Float get() = ayahsCovered.toFloat() / AyahNumbering.TOTAL_AYAHS

    /** Share of the reader's total time that fell in [peakHour] (0 when there is none). */
    val peakHourShare: Float
        get() {
            val hour = peakHour ?: return 0f
            if (totalSeconds == 0) return 0f
            return (hours.getOrNull(hour)?.seconds ?: 0).toFloat() / totalSeconds
        }

    companion object {
        val Empty: ReadingVoyage = ReadingVoyage(
            totalSeconds = 0,
            totalSessions = 0,
            manualSessions = 0,
            markedSessions = 0,
            activeDays = 0,
            currentStreak = 0,
            longestStreak = 0,
            days = emptyList(),
            weeks = ReadingVoyageDefaults.WINDOW_WEEKS,
            bestDay = null,
            hours = emptyList(),
            peakHour = null,
            dayParts = emptyList(),
            surahs = emptyList(),
            surahsTouched = 0,
            juzTouched = 0,
            ayahsCovered = 0,
            pagesCovered = 0,
            spans = emptyList(),
            patterns = emptyList(),
            reciters = emptyList(),
            beads = emptyList(),
            beadsTotal = 0,
            totalAyahs = 0,
            totalSteps = 0,
            playCount = 0,
            pauseCount = 0,
            seekCount = 0,
            uninterruptedSessions = 0,
            longestSessionSec = 0,
            medianSessionSec = 0,
            averageSessionSec = 0,
            ambientSeconds = 0,
            averageSpeed = 0f,
        )
    }
}

object ReadingVoyageDefaults {
    /** The tide shows twelve weeks — long enough to see a habit, short enough to read at a glance. */
    const val WINDOW_WEEKS = 12

    /** The strand keeps the most recent sittings; older ones are summarised by the numbers. */
    const val BEAD_CAP = 36

    /** The Madani mushaf's printed page count (1…604), the denominator of "pages covered". */
    const val MUSHAF_PAGE_COUNT = 604
}

/**
 * Computes the voyage from history sittings.
 *
 * Everything is derived in one pass per question; the lists in the result are stable:
 * - [ReadingVoyage.days] always has `windowWeeks * 7` entries, oldest → newest, ending on [today];
 * - [ReadingVoyage.hours] always has 24 entries;
 * - [ReadingVoyage.surahs] always has 114 entries in mushaf order;
 * - [ReadingVoyage.dayParts] always has 4 entries.
 *
 * Time per surah is apportioned by verse count when a sitting crosses a surah boundary, so the
 * 114 values always add up to the total time and a long span does not credit all of its minutes to
 * the surah it merely started in. Coverage ("verses covered", "juz touched", "pages covered") is
 * the union of the sittings' spans, never their sum: repeating a page is not covering it twice.
 */
object ReadingVoyageCalculator {

    fun of(
        sittings: List<PresetSitting>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        windowWeeks: Int = ReadingVoyageDefaults.WINDOW_WEEKS,
        beadCap: Int = ReadingVoyageDefaults.BEAD_CAP,
    ): ReadingVoyage {
        val weeks = windowWeeks.coerceAtLeast(1)
        val totalSeconds = sittings.sumOf { it.activeSec }
        val totalSessions = sittings.size

        // ---- per-day accumulators (all time, for streaks and the best day) ------------------
        val daySeconds = HashMap<LocalDate, Int>()
        val daySessions = HashMap<LocalDate, Int>()
        val dayMarked = HashSet<LocalDate>()
        val hoursSeconds = IntArray(24)
        val hoursSessions = IntArray(24)

        var manualSessions = 0
        var markedSessions = 0
        var totalAyahs = 0
        var totalSteps = 0
        var playCount = 0
        var pauseCount = 0
        var seekCount = 0
        var uninterrupted = 0
        var ambientSeconds = 0
        var speedWeighted = 0.0
        var speedPlain = 0.0
        var longest = 0
        val durations = ArrayList<Int>(totalSessions)

        val surahSeconds = DoubleArray(AyahNumbering.SURAH_COUNT + 1)
        val surahSessions = IntArray(AyahNumbering.SURAH_COUNT + 1)
        val surahManual = IntArray(AyahNumbering.SURAH_COUNT + 1)
        val spans = ArrayList<VoyageSpan>(totalSessions)
        val patternMap = LinkedHashMap<String, PatternAccumulator>()
        val reciterMap = LinkedHashMap<String, ReciterAccumulator>()

        for (sitting in sittings) {
            val manual = sitting.mode.isManual || sitting.markedManually
            if (manual) manualSessions++
            if (sitting.markedManually) markedSessions++

            val started = Instant.ofEpochMilli(sitting.startedAt).atZone(zone)
            val date = started.toLocalDate()
            daySeconds[date] = (daySeconds[date] ?: 0) + sitting.activeSec
            daySessions[date] = (daySessions[date] ?: 0) + 1
            if (sitting.markedManually) dayMarked += date
            hoursSeconds[started.hour] += sitting.activeSec
            hoursSessions[started.hour] += 1

            totalAyahs += sitting.ayahsCompleted
            totalSteps += sitting.stepsCompleted
            playCount += sitting.playCount
            pauseCount += sitting.pauseCount
            seekCount += sitting.seekCount
            if (sitting.pauseCount == 0) uninterrupted++
            if (sitting.conditions.ambientActive) ambientSeconds += sitting.activeSec
            speedWeighted += sitting.activeSec * sitting.speed.toDouble()
            speedPlain += sitting.speed.toDouble()
            durations += sitting.activeSec
            if (sitting.activeSec > longest) longest = sitting.activeSec

            // ---- the verse span ------------------------------------------------------------
            val from = AyahNumbering.globalAyah(sitting.fromSurah, sitting.fromAyah)
            val to = AyahNumbering.globalAyah(sitting.toSurah, sitting.toAyah)
            if (from != null && to != null) {
                val lo: Int = minOf(from, to)
                val hi: Int = maxOf(from, to)
                spans += VoyageSpan(fromAyah = lo, toAyah = hi, manual = manual)
                val count: Int = hi - lo + 1
                var cursor: Int = lo
                while (cursor <= hi) {
                    val pair = AyahNumbering.surahAyah(cursor) ?: break
                    val surah: Int = pair.first
                    val ayah: Int = pair.second
                    val lastInSurah: Int = cursor + (AyahNumbering.ayahCount(surah) - ayah)
                    val segmentEnd: Int = minOf(hi, lastInSurah)
                    val segmentLength: Int = segmentEnd - cursor + 1
                    surahSeconds[surah] += sitting.activeSec.toDouble() * segmentLength / count
                    cursor = segmentEnd + 1
                }
            } else {
                // A row whose verse pair is outside the mushaf is still time the reader spent;
                // credit it to the surah it names rather than dropping it from the ring.
                val surah = sitting.fromSurah.coerceIn(1, AyahNumbering.SURAH_COUNT)
                surahSeconds[surah] += sitting.activeSec.toDouble()
            }
            val firstSurah = minOf(sitting.fromSurah, sitting.toSurah).coerceIn(1, AyahNumbering.SURAH_COUNT)
            val lastSurah = maxOf(sitting.fromSurah, sitting.toSurah).coerceIn(1, AyahNumbering.SURAH_COUNT)
            for (surah in firstSurah..lastSurah) {
                surahSessions[surah] += 1
                if (manual) surahManual[surah] += 1
            }

            // ---- patterns ------------------------------------------------------------------
            val patternKey = sitting.presetClientId ?: "name:${sitting.presetName}"
            val pattern = patternMap.getOrPut(patternKey) {
                PatternAccumulator(key = patternKey, name = sitting.presetName)
            }
            pattern.seconds += sitting.activeSec
            pattern.sessions += 1
            if (manual) pattern.manual = true

            // ---- reciters (only a named voice is a fact worth charting) --------------------
            val reciterName = sitting.reciterName?.takeIf { it.isNotBlank() }
            if (reciterName != null) {
                val reciter = reciterMap.getOrPut(reciterName) { ReciterAccumulator(name = reciterName) }
                reciter.seconds += sitting.activeSec
                reciter.sessions += 1
            }
        }

        // ---- window days, streaks and the best day -------------------------------------------
        val windowStart = today.minusDays((weeks * 7 - 1).toLong())
        val days = (0 until weeks * 7).map { offset ->
            val date = windowStart.plusDays(offset.toLong())
            VoyageDay(
                day = date,
                seconds = daySeconds[date] ?: 0,
                sessions = daySessions[date] ?: 0,
                marked = date in dayMarked,
            )
        }
        val activeDays = days.count { it.sessions > 0 }

        val allDays = daySeconds.keys.sorted()
        val longestStreak = longestRun(allDays)
        val currentStreak = currentRun(allDays.toSet(), today)
        val bestDay = daySeconds.keys
            .maxWithOrNull(compareBy<LocalDate> { daySeconds[it] ?: 0 }.thenBy { it.toEpochDay() })
            ?.let { date ->
                VoyageDay(
                    day = date,
                    seconds = daySeconds[date] ?: 0,
                    sessions = daySessions[date] ?: 0,
                    marked = date in dayMarked,
                )
            }
            ?.takeIf { it.seconds > 0 }

        // ---- hours and the four day parts ----------------------------------------------------
        val hours = (0 until 24).map { VoyageHour(it, hoursSeconds[it], hoursSessions[it]) }
        val peakHour = hours.filter { it.seconds > 0 }.maxByOrNull { it.seconds }?.hour
        val dayParts = (0 until 4).map { part ->
            var sum = 0
            for (hour in part * 6 until part * 6 + 6) sum += hoursSeconds[hour]
            sum
        }

        // ---- surahs and coverage -------------------------------------------------------------
        val surahs = (1..AyahNumbering.SURAH_COUNT).map { number ->
            VoyageSurah(
                number = number,
                seconds = surahSeconds[number].roundToInt(),
                sessions = surahSessions[number],
                manualSessions = surahManual[number],
            )
        }
        val surahsTouched = surahs.count { it.sessions > 0 }

        val mergedVerses = mergeIntervals(spans.map { it.fromAyah..it.toAyah })
        val ayahsCovered = mergedVerses.sumOf { it.last - it.first + 1 }
        val juzTouched = (1..AyahNumbering.JUZ_COUNT).count { juz -> overlapsAny(juzRange(juz), mergedVerses) }
        val mergedPages = mergeIntervals(
            sittings.mapNotNull { sitting ->
                val fromPage = sitting.fromPage?.coerceAtLeast(1) ?: return@mapNotNull null
                val toPage = (sitting.toPage ?: fromPage).coerceAtLeast(1)
                minOf(fromPage, toPage)..maxOf(fromPage, toPage)
            },
        )
        val pagesCovered = mergedPages.sumOf { it.last - it.first + 1 }

        // ---- patterns and reciters -----------------------------------------------------------
        val patterns = patternMap.values
            .map { VoyagePattern(it.key, it.name, it.manual, it.seconds, it.sessions) }
            .sortedWith(
                compareByDescending<VoyagePattern> { it.seconds }
                    .thenByDescending { it.sessions }
                    .thenBy { it.name },
            )
        val reciters = reciterMap.values
            .map { VoyageReciter(it.name, it.seconds, it.sessions) }
            .sortedWith(compareByDescending<VoyageReciter> { it.seconds }.thenBy { it.name })

        // ---- the strand: newest sittings first, capped ---------------------------------------
        val beads = sittings
            .sortedByDescending { it.startedAt }
            .take(beadCap.coerceAtLeast(0))
            .map { sitting ->
                VoyageBead(
                    clientId = sitting.clientId,
                    presetName = sitting.presetName,
                    startedAt = sitting.startedAt,
                    seconds = sitting.activeSec,
                    manual = sitting.mode.isManual || sitting.markedManually,
                    ayahs = sitting.ayahsCompleted,
                )
            }

        // ---- durations ------------------------------------------------------------------------
        val sortedDurations = durations.sorted()
        val median = when {
            sortedDurations.isEmpty() -> 0
            else -> (sortedDurations[(sortedDurations.size - 1) / 2] + sortedDurations[sortedDurations.size / 2]) / 2
        }
        val averageSpeed = when {
            totalSeconds > 0 -> (speedWeighted / totalSeconds).toFloat()
            totalSessions > 0 -> (speedPlain / totalSessions).toFloat()
            else -> 0f
        }

        return ReadingVoyage(
            totalSeconds = totalSeconds,
            totalSessions = totalSessions,
            manualSessions = manualSessions,
            markedSessions = markedSessions,
            activeDays = activeDays,
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            days = days,
            weeks = weeks,
            bestDay = bestDay,
            hours = hours,
            peakHour = peakHour,
            dayParts = dayParts,
            surahs = surahs,
            surahsTouched = surahsTouched,
            juzTouched = juzTouched,
            ayahsCovered = ayahsCovered,
            pagesCovered = pagesCovered,
            spans = spans,
            patterns = patterns,
            reciters = reciters,
            beads = beads,
            beadsTotal = totalSessions,
            totalAyahs = totalAyahs,
            totalSteps = totalSteps,
            playCount = playCount,
            pauseCount = pauseCount,
            seekCount = seekCount,
            uninterruptedSessions = uninterrupted,
            longestSessionSec = longest,
            medianSessionSec = median,
            averageSessionSec = if (totalSessions > 0) totalSeconds / totalSessions else 0,
            ambientSeconds = ambientSeconds,
            averageSpeed = averageSpeed,
        )
    }

    // ---- pure helpers (also exercised directly by the tests) ------------------------------

    /**
     * Merges overlapping or touching integer ranges into a sorted, disjoint list.
     * `1..5` and `4..8` become one `1..8`, so coverage counts each verse once.
     */
    internal fun mergeIntervals(ranges: List<IntRange>): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val merged = ArrayList<IntRange>(sorted.size)
        var start = sorted.first().first
        var end = sorted.first().last
        for (index in 1 until sorted.size) {
            val range = sorted[index]
            if (range.first <= end + 1) {
                if (range.last > end) end = range.last
            } else {
                merged += start..end
                start = range.first
                end = range.last
            }
        }
        merged += start..end
        return merged
    }

    /** Longest run of consecutive calendar days in [days] (ascending, distinct). */
    internal fun longestRun(days: List<LocalDate>): Int {
        if (days.isEmpty()) return 0
        var best = 1
        var run = 1
        for (index in 1 until days.size) {
            run = if (days[index] == days[index - 1].plusDays(1)) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }

    /**
     * Consecutive days ending at [today] — or, leniently, at yesterday while today has no sitting
     * yet, the same rule History's summary uses.
     */
    internal fun currentRun(days: Set<LocalDate>, today: LocalDate): Int {
        var cursor = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> return 0
        }
        var run = 0
        while (cursor in days) {
            run++
            cursor = cursor.minusDays(1)
        }
        return run
    }

    /** Global ayah range of juz [juz] (1…30), inclusive. */
    internal fun juzRange(juz: Int): IntRange {
        val start = AyahNumbering.juzStart(juz)?.let { AyahNumbering.globalAyah(it.first, it.second) }
            ?: return IntRange.EMPTY
        val end = if (juz < AyahNumbering.JUZ_COUNT) {
            val next = AyahNumbering.juzStart(juz + 1)?.let { AyahNumbering.globalAyah(it.first, it.second) }
            if (next != null) next - 1 else AyahNumbering.TOTAL_AYAHS
        } else {
            AyahNumbering.TOTAL_AYAHS
        }
        return start..end
    }

    private fun overlapsAny(range: IntRange, merged: List<IntRange>): Boolean {
        if (range.isEmpty()) return false
        // `merged` is sorted and disjoint, so a linear scan with early exit is enough for 30 juz.
        for (part in merged) {
            if (part.last < range.first) continue
            if (part.first > range.last) return false
            return true
        }
        return false
    }

    private class PatternAccumulator(val key: String, val name: String) {
        var seconds: Int = 0
        var sessions: Int = 0
        var manual: Boolean = false
    }

    private class ReciterAccumulator(val name: String) {
        var seconds: Int = 0
        var sessions: Int = 0
    }
}
