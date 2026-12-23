package ir.hawraa.quran

import ir.hawraa.quran.domain.activity.ReadingVoyageCalculator
import ir.hawraa.quran.domain.activity.ReadingVoyageDefaults
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Voyage page's numbers. Everything here is pure arithmetic over the same sittings History
 * lists, so each test pins one promise the charts make: the window ends on "today", a streak is
 * lenient by one day, a span that crosses a surah boundary splits by verses, and coverage is a
 * union (repeating a page never counts it twice).
 */
class ReadingVoyageTest {

    private val zone: ZoneId = ZoneId.of("Asia/Tehran")
    private val today: LocalDate = LocalDate.of(2026, 12, 23)

    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Long =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun sitting(
        id: String = "s",
        startedAt: Long,
        seconds: Int = 600,
        fromSurah: Int = 2,
        fromAyah: Int = 1,
        toSurah: Int = 2,
        toAyah: Int = 10,
        fromPage: Int? = 3,
        toPage: Int? = 4,
        mode: PresetMode = PresetMode.AUTOMATIC,
        markedManually: Boolean = false,
        presetClientId: String? = "p1",
        presetName: String = "تهجد",
        reciterName: String? = "عبدالباسط",
        ayahs: Int = 5,
        pauses: Int = 0,
        speed: Float = 1f,
        conditions: PlaybackConditions = PlaybackConditions(),
    ) = PresetSitting(
        clientId = id,
        presetClientId = presetClientId,
        presetName = presetName,
        startedAt = startedAt,
        endedAt = startedAt + seconds * 1_000L,
        activeSec = seconds,
        fromSurah = fromSurah,
        fromAyah = fromAyah,
        toSurah = toSurah,
        toAyah = toAyah,
        fromPage = fromPage,
        toPage = toPage,
        ayahsCompleted = ayahs,
        stepsCompleted = 0,
        playCount = 1,
        pauseCount = pauses,
        seekCount = 0,
        lastEventAt = startedAt + seconds * 1_000L,
        status = PresetSittingStatus.FINALIZED,
        speed = speed,
        mode = mode,
        conditions = conditions,
        reciterName = reciterName,
        completed = true,
        markedManually = markedManually,
    )

    private fun voyage(sittings: List<PresetSitting>, beadCap: Int = ReadingVoyageDefaults.BEAD_CAP) =
        ReadingVoyageCalculator.of(sittings, today = today, zone = zone, beadCap = beadCap)

    @Test
    fun an_empty_history_is_an_empty_voyage_with_full_zeroed_charts() {
        val v = voyage(emptyList())

        assertTrue(v.isEmpty)
        assertEquals(0, v.totalSeconds)
        assertEquals(0, v.totalSessions)
        assertEquals(12 * 7, v.days.size)
        assertEquals(today, v.days.last().day)
        assertTrue(v.days.all { it.seconds == 0 && it.sessions == 0 && !it.marked })
        assertEquals(24, v.hours.size)
        assertEquals(114, v.surahs.size)
        assertEquals(listOf(0, 0, 0, 0), v.dayParts)
        assertNull(v.peakHour)
        assertNull(v.bestDay)
        assertEquals(0, v.currentStreak)
        assertEquals(0, v.longestStreak)
        assertEquals(0f, v.uninterruptedShare, 0f)
        assertEquals(0f, v.ayahsCoveredShare, 0f)
    }

    @Test
    fun the_window_ends_on_today_and_older_sittings_still_count_towards_totals() {
        val v = voyage(
            listOf(
                sitting(id = "today", startedAt = at(today, 21), seconds = 600),
                sitting(id = "old", startedAt = at(today.minusDays(84), 20), seconds = 300),
            ),
        )

        assertEquals(900, v.totalSeconds)
        assertEquals(2, v.totalSessions)
        val last = v.days.last()
        assertEquals(today, last.day)
        assertEquals(600, last.seconds)
        assertEquals(1, last.sessions)
        // The 13-week-old sitting is outside the 84-day window, so only today is an active day.
        assertEquals(1, v.activeDays)
        assertEquals(today, v.bestDay?.day)
        assertEquals(600, v.bestDay?.seconds)
    }

    @Test
    fun the_current_streak_is_lenient_by_one_day_and_the_longest_run_spans_gaps() {
        val dates = listOf(
            today, today.minusDays(1), today.minusDays(2),
            today.minusDays(10), today.minusDays(11), today.minusDays(12),
            today.minusDays(13), today.minusDays(14),
        )
        val v = voyage(dates.mapIndexed { i, d -> sitting(id = "s$i", startedAt = at(d, 20)) })

        assertEquals(3, v.currentStreak)
        assertEquals(5, v.longestStreak)

        // Today has no sitting yet, but yesterday does: the streak is still alive.
        val lenient = voyage(
            listOf(
                sitting(id = "a", startedAt = at(today.minusDays(1), 20)),
                sitting(id = "b", startedAt = at(today.minusDays(2), 20)),
            ),
        )
        assertEquals(2, lenient.currentStreak)

        // A two-day-old last sitting ends the streak.
        val stale = voyage(listOf(sitting(id = "c", startedAt = at(today.minusDays(2), 20))))
        assertEquals(0, stale.currentStreak)
        assertEquals(1, stale.longestStreak)
    }

    @Test
    fun hours_fold_into_the_peak_hour_and_the_four_day_parts() {
        val v = voyage(
            listOf(
                sitting(id = "a", startedAt = at(today, 21, 30), seconds = 600),
                sitting(id = "b", startedAt = at(today, 21, 10), seconds = 200),
                sitting(id = "c", startedAt = at(today.minusDays(1), 5, 10), seconds = 200),
            ),
        )

        assertEquals(21, v.peakHour)
        assertEquals(800, v.hours[21].seconds)
        assertEquals(2, v.hours[21].sessions)
        assertEquals(200, v.hours[5].seconds)
        // 0–6 night, 6–12 morning, 12–18 afternoon, 18–24 evening.
        assertEquals(200, v.dayParts[0])
        assertEquals(0, v.dayParts[1])
        assertEquals(0, v.dayParts[2])
        assertEquals(800, v.dayParts[3])
        assertEquals(0.8f, v.peakHourShare, 0.0001f)
    }

    @Test
    fun time_in_a_single_surah_stays_there_and_a_span_across_surahs_splits_by_verses() {
        // 2:286 → 3:5 covers 1 verse of al-Baqarah (286) and 5 verses of Al-Imran (1…5).
        val v = voyage(
            listOf(
                sitting(id = "one", startedAt = at(today, 20), seconds = 600, fromAyah = 1, toAyah = 10),
                sitting(
                    id = "two",
                    startedAt = at(today.minusDays(1), 20),
                    seconds = 600,
                    fromSurah = 2,
                    fromAyah = 286,
                    toSurah = 3,
                    toAyah = 5,
                    fromPage = 49,
                    toPage = 50,
                ),
            ),
        )

        val baqarah = v.surahs.first { it.number == 2 }
        val imran = v.surahs.first { it.number == 3 }
        assertEquals(700, baqarah.seconds)
        assertEquals(500, imran.seconds)
        assertEquals(2, baqarah.sessions)
        assertEquals(1, imran.sessions)
        assertEquals(2, v.surahsTouched)
        // Apportioned time still adds up to the total.
        assertEquals(v.totalSeconds, v.surahs.sumOf { it.seconds })
    }

    @Test
    fun coverage_is_a_union_of_verses_juzs_and_pages_not_a_sum() {
        val v = voyage(
            listOf(
                // 2:1–2:10 overlaps 2:5–2:15: the union is 2:1–2:15 = 15 verses.
                sitting(id = "a", startedAt = at(today, 20), fromSurah = 2, fromAyah = 1, toSurah = 2, toAyah = 10, fromPage = 3, toPage = 4),
                sitting(id = "b", startedAt = at(today.minusDays(1), 20), fromSurah = 2, fromAyah = 5, toSurah = 2, toAyah = 15, fromPage = 4, toPage = 6),
            ),
        )

        assertEquals(15, v.ayahsCovered)
        assertEquals(1, v.juzTouched) // all inside juz 1 (1:1–2:141)
        assertEquals(4, v.pagesCovered) // pages 3…6

        // Crossing 2:142 enters juz 2, and a span already inside juz 1 must not add it again.
        val crossing = voyage(
            listOf(
                sitting(id = "a", startedAt = at(today, 20), fromSurah = 2, fromAyah = 1, toSurah = 2, toAyah = 10),
                sitting(id = "b", startedAt = at(today.minusDays(1), 20), fromSurah = 2, fromAyah = 140, toSurah = 2, toAyah = 150),
            ),
        )
        assertEquals(2, crossing.juzTouched)
        assertEquals(21, crossing.ayahsCovered) // 1..10 (10) + 140..150 (11)
    }

    @Test
    fun patterns_are_grouped_by_preset_and_ordered_by_time_with_a_name_fallback() {
        val v = voyage(
            listOf(
                sitting(id = "a", startedAt = at(today, 20), seconds = 300, presetClientId = "p1", presetName = "تهجد"),
                sitting(id = "b", startedAt = at(today.minusDays(1), 20), seconds = 600, presetClientId = "p2", presetName = "حفظ", mode = PresetMode.MANUAL, markedManually = true),
                sitting(id = "c", startedAt = at(today.minusDays(2), 20), seconds = 300, presetClientId = null, presetName = "قدیمی"),
            ),
        )

        assertEquals(listOf("p2", "p1", "name:قدیمی"), v.patterns.map { it.key })
        assertEquals(listOf(600, 300, 300), v.patterns.map { it.seconds })
        assertTrue(v.patterns.first { it.key == "p2" }.manual)
        assertFalse(v.patterns.first { it.key == "p1" }.manual)
        assertEquals(1, v.patterns.first { it.key == "p2" }.sessions)
    }

    @Test
    fun the_strand_keeps_the_newest_sittings_first_and_caps_them() {
        val sittings = (0 until 5).map { i ->
            sitting(id = "s$i", startedAt = at(today.minusDays(i.toLong()), 20), seconds = 100 * (i + 1))
        }
        val v = voyage(sittings, beadCap = 3)

        assertEquals(5, v.beadsTotal)
        assertEquals(listOf("s0", "s1", "s2"), v.beads.map { it.clientId })
        assertEquals(listOf(100, 200, 300), v.beads.map { it.seconds })
    }

    @Test
    fun durations_report_the_longest_the_median_and_the_average() {
        val odd = voyage(
            listOf(
                sitting(id = "a", startedAt = at(today, 20), seconds = 100),
                sitting(id = "b", startedAt = at(today, 19), seconds = 300),
                sitting(id = "c", startedAt = at(today, 18), seconds = 200),
            ),
        )
        assertEquals(300, odd.longestSessionSec)
        assertEquals(200, odd.medianSessionSec)
        assertEquals(200, odd.averageSessionSec)

        val even = voyage(
            listOf(
                sitting(id = "a", startedAt = at(today, 20), seconds = 100),
                sitting(id = "b", startedAt = at(today, 19), seconds = 200),
                sitting(id = "c", startedAt = at(today, 18), seconds = 300),
                sitting(id = "d", startedAt = at(today, 17), seconds = 400),
            ),
        )
        assertEquals(250, even.medianSessionSec)
    }

    @Test
    fun sound_stats_are_time_weighted_and_count_only_sittings_with_a_bed() {
        val v = voyage(
            listOf(
                sitting(
                    id = "a",
                    startedAt = at(today, 20),
                    seconds = 300,
                    speed = 2f,
                    conditions = PlaybackConditions(ambientTone = "rain", ambientLevel = 40),
                ),
                sitting(id = "b", startedAt = at(today.minusDays(1), 20), seconds = 100, speed = 1f),
            ),
        )

        assertEquals(300, v.ambientSeconds)
        assertEquals(0.75f, v.ambientShare, 0.0001f)
        assertEquals(1.75f, v.averageSpeed, 0.0001f)
        assertEquals(listOf("عبدالباسط"), v.reciters.map { it.name })
        assertEquals(400, v.reciters.first().seconds)
    }

    @Test
    fun manual_and_uninterrupted_counts_follow_the_row_flags() {
        val v = voyage(
            listOf(
                sitting(id = "a", startedAt = at(today, 20), mode = PresetMode.MANUAL, markedManually = true),
                sitting(id = "b", startedAt = at(today.minusDays(1), 20), mode = PresetMode.MANUAL, markedManually = true, pauses = 0),
                sitting(id = "c", startedAt = at(today.minusDays(2), 20), pauses = 2),
            ),
        )

        assertEquals(3, v.totalSessions)
        assertEquals(2, v.manualSessions)
        assertEquals(2, v.markedSessions)
        assertEquals(1, v.automaticSessions)
        assertEquals(2, v.uninterruptedSessions)
        assertEquals(2f / 3f, v.uninterruptedShare, 0.0001f)
    }

    @Test
    fun merge_intervals_joins_overlapping_and_touching_ranges_only() {
        assertEquals(emptyList<IntRange>(), ReadingVoyageCalculator.mergeIntervals(emptyList()))
        assertEquals(listOf(1..8), ReadingVoyageCalculator.mergeIntervals(listOf(4..8, 1..5)))
        assertEquals(listOf(1..9), ReadingVoyageCalculator.mergeIntervals(listOf(1..5, 6..9)))
        assertEquals(listOf(1..2, 5..6), ReadingVoyageCalculator.mergeIntervals(listOf(5..6, 1..2)))
        assertEquals(listOf(1..10), ReadingVoyageCalculator.mergeIntervals(listOf(1..3, 5..10, 2..6)))
    }
}
