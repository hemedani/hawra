package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.AyahProgress
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetAyahEntry
import ir.hawraa.quran.domain.preset.PresetCoverage
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import ir.hawraa.quran.domain.preset.PresetStatistics
import ir.hawraa.quran.domain.preset.PresetStatisticsCalculator
import ir.hawraa.quran.domain.preset.RepeatTier
import ir.hawraa.quran.domain.recitation.AyahNumbering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pure arithmetic behind the presets' statistics page (DESIGN.md §10.6.1).
 *
 * The page's charts are only as honest as this fold: every figure — the ring's per-ayah height,
 * the repeat tiers, the surah and juz slices, the khatm count and the per-preset shares — comes
 * out of [PresetStatisticsCalculator], so these tests pin the rules rather than the pixels.
 */
class PresetStatisticsTest {

    private fun ayah(
        global: Int,
        plays: Int = 1,
        listenedSec: Int = 30,
        firstAt: Long = 1_000,
        lastAt: Long = 2_000,
    ) = AyahProgress(
        surah = 1,
        ayah = 1,
        globalAyah = global,
        page = 1,
        plays = plays,
        listenedSec = listenedSec,
        firstAt = firstAt,
        lastAt = lastAt,
        lastKind = "ayah",
    )

    private fun preset(
        id: String,
        name: String = id,
        mode: PresetMode = PresetMode.AUTOMATIC,
        archived: Boolean = false,
    ) = Preset(
        clientId = id,
        name = name,
        mode = mode,
        isArchived = archived,
    )

    private fun entry(presetId: String, progress: AyahProgress) = PresetAyahEntry(presetId, progress)

    @Test
    fun an_empty_ledger_is_empty_and_still_has_the_full_shape_of_the_quran() {
        val stats = PresetStatisticsCalculator.of(emptyList(), emptyList())

        assertTrue(stats.isEmpty)
        assertEquals(PresetCoverage.TOTAL_AYAHS, stats.totalAyahs)
        assertEquals(PresetCoverage.TOTAL_AYAHS, stats.playsByAyah.size)
        assertTrue(stats.playsByAyah.all { it == 0 })
        assertEquals(0, stats.coveredAyahs)
        assertEquals(0, stats.repeatedAyahs)
        assertEquals(0, stats.totalPlays)
        assertEquals(0, stats.extraPlays)
        assertEquals(0, stats.khatms)
        assertEquals(0f, stats.fraction, 1e-9f)
        assertEquals(AyahNumbering.SURAH_COUNT, stats.surahs.size)
        assertEquals(AyahNumbering.JUZ_COUNT, stats.juz.size)
        assertTrue(stats.surahs.none { it.completed })
        assertTrue(stats.juz.none { it.completed })
        assertTrue(stats.presets.isEmpty())
        assertTrue(stats.buckets.all { it.ayahs == 0 })
        assertEquals(null, stats.firstAt)
        assertEquals(null, stats.lastAt)
    }

    @Test
    fun the_same_ayah_completed_under_two_presets_counts_as_two_passes() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a"), preset("b")),
            entries = listOf(
                entry("a", ayah(global = 1, plays = 2)),
                entry("b", ayah(global = 1, plays = 3)),
            ),
        )

        assertEquals(5, stats.playsByAyah[0])
        assertEquals(1, stats.coveredAyahs)
        assertEquals(1, stats.repeatedAyahs)
        assertEquals(5, stats.totalPlays)
        assertEquals(5, stats.maxPlays)
        assertEquals(4, stats.extraPlays)
        assertEquals(RepeatTier.MANY, stats.buckets.first { it.ayahs > 0 }.tier)
        assertEquals(1, stats.buckets.first { it.tier == RepeatTier.MANY }.ayahs)
    }

    @Test
    fun each_play_count_lands_in_its_own_repeat_tier() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a")),
            entries = listOf(
                entry("a", ayah(global = 1, plays = 1)),
                entry("a", ayah(global = 2, plays = 2)),
                entry("a", ayah(global = 3, plays = 3)),
                entry("a", ayah(global = 4, plays = 4)),
                entry("a", ayah(global = 5, plays = 12)),
            ),
        )

        val byTier = stats.buckets.associate { it.tier to it.ayahs }
        assertEquals(1, byTier[RepeatTier.ONCE])
        assertEquals(1, byTier[RepeatTier.TWICE])
        assertEquals(1, byTier[RepeatTier.THRICE])
        assertEquals(2, byTier[RepeatTier.MANY])
        assertEquals(stats.coveredAyahs, stats.buckets.sumOf { it.ayahs })
        assertEquals(4, stats.repeatedAyahs)
        assertEquals(12, stats.maxPlays)
        assertEquals(22, stats.totalPlays)
    }

    @Test
    fun a_legacy_row_with_zero_plays_still_counts_as_one_pass() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a")),
            entries = listOf(entry("a", ayah(global = 1, plays = 0))),
        )

        assertEquals(1, stats.playsByAyah[0])
        assertEquals(1, stats.coveredAyahs)
        assertEquals(0, stats.repeatedAyahs)
        assertEquals(0, stats.extraPlays)
        assertEquals(1, stats.buckets.first { it.tier == RepeatTier.ONCE }.ayahs)
    }

    @Test
    fun surah_slices_follow_the_mushaf_and_mark_completed_surahs() {
        // Surah 1 (al-Fatihah) is ayahs 1..7; surah 114 (an-Nas) is the last six ayahs.
        val entries = buildList {
            for (global in 1..AyahNumbering.ayahCount(1)) add(entry("a", ayah(global = global)))
            val lastSurahStart = AyahNumbering.globalAyah(AyahNumbering.SURAH_COUNT, 1)!!
            for (global in lastSurahStart..AyahNumbering.TOTAL_AYAHS) add(entry("a", ayah(global = global)))
        }
        val stats = PresetStatisticsCalculator.of(listOf(preset("a")), entries)

        val first = stats.surahs.first { it.number == 1 }
        assertEquals(AyahNumbering.ayahCount(1), first.coveredAyahs)
        assertTrue(first.completed)
        assertEquals(1f, first.fraction, 1e-9f)

        val last = stats.surahs.first { it.number == AyahNumbering.SURAH_COUNT }
        assertEquals(AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT), last.coveredAyahs)
        assertTrue(last.completed)

        val untouched = stats.surahs.first { it.number == 2 }
        assertEquals(0, untouched.coveredAyahs)
        assertFalse(untouched.completed)
        assertEquals(2, stats.surahsCompleted)
        assertEquals(7 + AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT), stats.coveredAyahs)
    }

    @Test
    fun surah_slices_track_repeats_plays_and_listening_time() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a"), preset("b")),
            entries = listOf(
                entry("a", ayah(global = 1, plays = 1, listenedSec = 40)),
                entry("b", ayah(global = 1, plays = 3, listenedSec = 60)),
                entry("a", ayah(global = 2, plays = 2, listenedSec = 20)),
            ),
        )

        val first = stats.surahs.first { it.number == 1 }
        assertEquals(2, first.coveredAyahs)
        assertEquals(2, first.repeatedAyahs)
        assertEquals(6, first.totalPlays)
        assertEquals(4, first.maxPlays)
        assertEquals(120, first.listenedSec)
        assertEquals(120, stats.listenedSec)
    }

    @Test
    fun juz_slices_span_from_each_juz_start_to_the_next() {
        // Juz 1 starts at 1:1 and juz 2 at 2:142; cover the whole first juz.
        val juzTwoStart = AyahNumbering.juzStart(2)!!
        val juzTwoGlobal = AyahNumbering.globalAyah(juzTwoStart.first, juzTwoStart.second)!!
        val entries = (1 until juzTwoGlobal).map { entry("a", ayah(global = it)) }
        val stats = PresetStatisticsCalculator.of(listOf(preset("a")), entries)

        val first = stats.juz.first { it.number == 1 }
        assertEquals(juzTwoGlobal - 1, first.ayahCount)
        assertEquals(first.ayahCount, first.coveredAyahs)
        assertTrue(first.completed)

        val second = stats.juz.first { it.number == 2 }
        assertEquals(0, second.coveredAyahs)
        assertFalse(second.completed)
        assertEquals(1, stats.juzCompleted)

        // Every juz's ayah count adds up to the whole book.
        assertEquals(PresetCoverage.TOTAL_AYAHS, stats.juz.sumOf { it.ayahCount })
    }

    @Test
    fun a_khatm_is_a_complete_reading_of_every_ayah_at_least_once() {
        val full = (1..PresetCoverage.TOTAL_AYAHS).map { entry("a", ayah(global = it, plays = 1)) }
        val once = PresetStatisticsCalculator.of(listOf(preset("a")), full)
        assertEquals(1, once.khatms)
        assertEquals(AyahNumbering.SURAH_COUNT, once.surahsCompleted)
        assertEquals(AyahNumbering.JUZ_COUNT, once.juzCompleted)

        // One ayah read five times does not create a second khatm; the minimum pass is still one.
        val uneven = full.map { entry ->
            if (entry.progress.globalAyah == 1) entry.copy(progress = entry.progress.copy(plays = 5)) else entry
        }
        assertEquals(1, PresetStatisticsCalculator.of(listOf(preset("a")), uneven).khatms)

        // Two complete readings: every ayah has at least two passes.
        val twice = full.map { entry ->
            entry.copy(progress = entry.progress.copy(plays = 2))
        }
        assertEquals(2, PresetStatisticsCalculator.of(listOf(preset("a")), twice).khatms)

        // Missing a single ayah means no complete khatm at all.
        val missingOne = full.drop(1)
        assertEquals(0, PresetStatisticsCalculator.of(listOf(preset("a")), missingOne).khatms)
    }

    @Test
    fun rows_outside_the_mushaf_are_ignored_rather_than_crashing() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a")),
            entries = listOf(
                entry("a", ayah(global = 0)),
                entry("a", ayah(global = PresetCoverage.TOTAL_AYAHS + 1)),
                entry("a", ayah(global = 7, plays = 2)),
            ),
        )

        assertEquals(1, stats.coveredAyahs)
        assertEquals(2, stats.totalPlays)
        assertEquals(2, stats.playsByAyah[6])
        assertEquals(0, stats.playsByAyah.first())
        assertEquals(1, stats.presets.single().coveredAyahs)
    }

    @Test
    fun preset_rows_are_fullest_first_and_keep_archived_and_unknown_owners() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(
                preset("small", name = "Small"),
                preset("big", name = "Big"),
                preset("gone", name = "Old habit", archived = true),
                preset("manual", name = "By hand", mode = PresetMode.MANUAL),
            ),
            entries = listOf(
                entry("small", ayah(global = 1)),
                entry("big", ayah(global = 1)),
                entry("big", ayah(global = 2)),
                entry("big", ayah(global = 3)),
                entry("gone", ayah(global = 4)),
                entry("deleted-on-other-device", ayah(global = 5)),
                entry("deleted-on-other-device", ayah(global = 6)),
            ),
        )

        assertEquals(
            listOf("big", "deleted-on-other-device", "gone", "small"),
            stats.presets.map { it.clientId },
        )
        val big = stats.presets.first()
        assertEquals("Big", big.name)
        assertEquals(3, big.coveredAyahs)
        assertEquals(PresetMode.AUTOMATIC, big.mode)
        assertFalse(big.archived)

        val gone = stats.presets.first { it.clientId == "gone" }
        assertTrue(gone.archived)
        assertEquals("Old habit", gone.name)

        // A ledger row whose preset no longer exists is still the reader's coverage.
        val unknown = stats.presets.first { it.clientId == "deleted-on-other-device" }
        assertEquals("", unknown.name)
        assertEquals(2, unknown.coveredAyahs)

        // Manual presets never write the ledger; if an old row exists it is not dropped.
        assertEquals(4, stats.presets.size)
        // Ayah 1 was covered by both "small" and "big", so the per-preset sum counts it twice
        // while the whole-Quran total counts it once; passes and time always add up.
        assertEquals(7, stats.presets.sumOf { it.coveredAyahs })
        assertEquals(6, stats.coveredAyahs)
        assertEquals(stats.totalPlays, stats.presets.sumOf { it.totalPlays })
        assertEquals(stats.listenedSec, stats.presets.sumOf { it.listenedSec })
    }

    @Test
    fun timestamps_track_the_earliest_first_heard_and_latest_last_heard() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a")),
            entries = listOf(
                entry("a", ayah(global = 1, firstAt = 5_000, lastAt = 9_000)),
                entry("a", ayah(global = 2, firstAt = 1_000, lastAt = 7_000)),
                entry("a", ayah(global = 3, firstAt = 0, lastAt = 12_000)),
            ),
        )

        assertEquals(1_000L, stats.firstAt)
        assertEquals(12_000L, stats.lastAt)
    }

    @Test
    fun shares_are_fractions_of_the_whole_quran() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a")),
            entries = listOf(
                entry("a", ayah(global = 1, plays = 1)),
                entry("a", ayah(global = 2, plays = 2)),
            ),
        )

        assertEquals(2f / PresetCoverage.TOTAL_AYAHS, stats.fraction, 1e-9f)
        assertEquals(1f / PresetCoverage.TOTAL_AYAHS, stats.repeatFraction, 1e-9f)
        assertEquals(2f / PresetCoverage.TOTAL_AYAHS, stats.presets.single().fraction, 1e-9f)
    }

    @Test
    fun most_repeated_verses_are_ranked_by_plays_then_mushaf_order_and_capped_at_eight() {
        val entries = buildList {
            // Ten repeated verses: one at 5 passes, three at 3, six at 2 — plus once-read ayahs
            // that must never appear in the list.
            add(entry("a", ayah(global = 10, plays = 5)))
            for (global in listOf(1, 2, 3)) add(entry("a", ayah(global = global, plays = 3)))
            for (global in 4..9) add(entry("a", ayah(global = global, plays = 2)))
            for (global in 11..20) add(entry("a", ayah(global = global, plays = 1)))
        }
        val stats = PresetStatisticsCalculator.of(listOf(preset("a")), entries)

        assertEquals(PresetStatistics.TOP_REPEATED, stats.topRepeated.size)
        assertEquals(listOf(10, 1, 2, 3, 4, 5, 6, 7), stats.topRepeated.map { it.globalAyah })
        assertEquals(listOf(5, 3, 3, 3, 2, 2, 2, 2), stats.topRepeated.map { it.plays })

        // A repeated verse knows where it sits in the mushaf: global 10 is 2:3 (surah 1 has 7).
        val top = stats.topRepeated.first()
        assertEquals(2, top.surah)
        assertEquals(3, top.ayah)
        val (surah, ayah) = AyahNumbering.surahAyah(10)!!
        assertEquals(surah, top.surah)
        assertEquals(ayah, top.ayah)
    }

    @Test
    fun a_ledger_without_returns_has_no_most_repeated_verses() {
        val stats = PresetStatisticsCalculator.of(
            presets = listOf(preset("a")),
            entries = listOf(entry("a", ayah(global = 1, plays = 1))),
        )

        assertTrue(stats.topRepeated.isEmpty())
    }

    @Test
    fun for_preset_folds_only_that_presets_rows() {
        val entries = listOf(
            entry("a", ayah(global = 1, plays = 2, firstAt = 1_000, lastAt = 5_000)),
            entry("a", ayah(global = 2, plays = 1, firstAt = 2_000, lastAt = 6_000)),
            entry("b", ayah(global = 1, plays = 3, firstAt = 100, lastAt = 900)),
            entry("b", ayah(global = 3, plays = 1, firstAt = 100, lastAt = 900)),
        )
        val presets = listOf(preset("a"), preset("b"))

        val a = PresetStatisticsCalculator.forPreset(presets, entries, "a")
        assertEquals(2, a.coveredAyahs)
        assertEquals(1, a.repeatedAyahs)
        assertEquals(3, a.totalPlays)
        assertEquals(1, a.extraPlays)
        assertEquals(2, a.playsByAyah[0])
        assertEquals(1, a.playsByAyah[1])
        assertEquals(0, a.playsByAyah[2])
        assertEquals(listOf("a"), a.presets.map { it.clientId })
        assertEquals(1_000L, a.firstAt)
        assertEquals(6_000L, a.lastAt)

        val b = PresetStatisticsCalculator.forPreset(presets, entries, "b")
        assertEquals(2, b.coveredAyahs)
        assertEquals(4, b.totalPlays)
        assertEquals(3, b.playsByAyah[0])
        assertEquals(1, b.playsByAyah[2])
        assertEquals(0, b.playsByAyah[1])
        assertEquals(listOf("b"), b.presets.map { it.clientId })

        // A preset with no ledger rows at all is an empty picture, not every preset's.
        val missing = PresetStatisticsCalculator.forPreset(presets, entries, "missing")
        assertTrue(missing.isEmpty)
        assertTrue(missing.presets.isEmpty())
        assertTrue(missing.playsByAyah.all { it == 0 })
    }

    @Test
    fun the_fixture_folds_for_one_preset_at_a_time() {
        val review = statsFixturePresetStatisticsFor("review")
        assertEquals(50, review.coveredAyahs)
        assertEquals(27, review.repeatedAyahs)
        assertEquals(104, review.totalPlays)
        assertEquals(54, review.extraPlays)
        assertEquals(1, review.surahsCompleted)
        assertEquals(0, review.juzCompleted)
        assertEquals(listOf(23, 0, 27, 0), review.buckets.map { it.ayahs })
        assertEquals(8, review.topRepeated.size)
        // The seven Fatihah verses at 3 passes, then Ya-Sin 1 at 3 passes (mushaf order).
        assertEquals(1, review.topRepeated.first().surah)
        assertEquals(3, review.topRepeated.first().plays)
        assertEquals(36, review.topRepeated.last().surah)
        assertEquals(1, review.topRepeated.last().ayah)
        assertEquals(3, review.topRepeated.last().plays)

        val tahajjud = statsFixturePresetStatisticsFor("tahajjud")
        assertEquals(148, tahajjud.coveredAyahs)
        assertEquals(7, tahajjud.repeatedAyahs)
        assertEquals(155, tahajjud.totalPlays)
        assertEquals(1, tahajjud.surahsCompleted)
        assertEquals(1, tahajjud.juzCompleted)
        assertEquals(listOf(141, 7, 0, 0), tahajjud.buckets.map { it.ayahs })
        assertEquals(7, tahajjud.topRepeated.size)
        assertTrue(tahajjud.topRepeated.all { it.plays == 2 })

        // The two automatic presets plus the archived one add up to the whole-Quran fixture.
        val all = statsFixturePresetStatistics()
        assertEquals(all.totalPlays, review.totalPlays + tahajjud.totalPlays + 20)
        assertEquals(8, all.topRepeated.size)
        assertEquals(5, all.topRepeated.first().plays)
        assertEquals(67, all.topRepeated.last().surah)
        assertEquals(4, all.topRepeated.last().plays)
    }

    private fun sitting(
        id: String,
        fromSurah: Int,
        fromAyah: Int,
        toSurah: Int,
        toAyah: Int,
        activeSec: Int,
        startedAt: Long = 1_000L,
        endedAt: Long = 2_000L,
        completed: Boolean = true,
        mode: PresetMode = PresetMode.MANUAL,
        presetName: String = "By hand",
    ) = PresetSitting(
        clientId = id,
        presetClientId = "hifz",
        presetName = presetName,
        startedAt = startedAt,
        endedAt = endedAt,
        activeSec = activeSec,
        fromSurah = fromSurah,
        fromAyah = fromAyah,
        toSurah = toSurah,
        toAyah = toAyah,
        lastEventAt = endedAt,
        status = PresetSittingStatus.FINALIZED,
        mode = mode,
        completed = completed,
    )

    @Test
    fun a_sitting_covers_its_range_once_and_spreads_its_time_over_it() {
        // 1:1–1:3 in 10 s (3 + 3 + 3, remainder to the first verse) and 1:2–1:4 in 6 s (2 each):
        // 1:2 and 1:3 were read twice, and the total time is exactly the sittings' own.
        val preset = preset("hifz", name = "By hand", mode = PresetMode.MANUAL)
        val stats = PresetStatisticsCalculator.fromSittings(
            preset = preset,
            sittings = listOf(
                sitting("s1", 1, 1, 1, 3, activeSec = 10),
                sitting("s2", 1, 2, 1, 4, activeSec = 6),
            ),
            presetClientId = "hifz",
        )

        assertEquals(4, stats.coveredAyahs)
        assertEquals(2, stats.repeatedAyahs)
        assertEquals(6, stats.totalPlays)
        assertEquals(2, stats.extraPlays)
        assertEquals(16, stats.listenedSec)
        assertEquals(2, stats.maxPlays)
        assertEquals(0, stats.khatms)
        assertEquals(listOf(1, 2, 2, 1), stats.playsByAyah.take(4))
        assertEquals(listOf(2, 2, 0, 0), stats.buckets.map { it.ayahs })
        assertEquals(listOf(2, 3), stats.topRepeated.map { it.globalAyah })
        assertEquals(listOf(2, 2), stats.topRepeated.map { it.plays })

        val surah = stats.surahs.first { it.number == 1 }
        assertEquals(4, surah.coveredAyahs)
        assertEquals(2, surah.repeatedAyahs)
        assertEquals(6, surah.totalPlays)
        assertEquals(2, surah.maxPlays)
        assertEquals(16, surah.listenedSec)
        assertFalse(surah.completed)

        assertEquals(1_000L, stats.firstAt)
        assertEquals(2_000L, stats.lastAt)

        val row = stats.presets.single()
        assertEquals("hifz", row.clientId)
        assertEquals("By hand", row.name)
        assertEquals(PresetMode.MANUAL, row.mode)
        assertFalse(row.archived)
        assertEquals(4, row.coveredAyahs)
        assertEquals(6, row.totalPlays)
        assertEquals(16, row.listenedSec)
    }

    @Test
    fun a_sitting_that_crosses_a_surah_boundary_covers_the_whole_span() {
        // 1:6 → 2:2 is 1:6, 1:7, 2:1, 2:2: two verses at the end of al-Fatihah and two at the
        // start of al-Baqarah. 10 s over four verses is 2 s each with 2 s left over, and the
        // remainder goes to the first verses, so the first surah gets 3 + 3 and the second 2 + 2.
        val stats = PresetStatisticsCalculator.fromSittings(
            preset = preset("hifz", name = "By hand", mode = PresetMode.MANUAL),
            sittings = listOf(sitting("s1", 1, 6, 2, 2, activeSec = 10)),
            presetClientId = "hifz",
        )

        assertEquals(4, stats.coveredAyahs)
        assertEquals(4, stats.totalPlays)
        assertEquals(10, stats.listenedSec)
        val first = stats.surahs.first { it.number == 1 }
        val second = stats.surahs.first { it.number == 2 }
        assertEquals(2, first.coveredAyahs)
        assertEquals(6, first.listenedSec)
        assertEquals(2, second.coveredAyahs)
        assertEquals(4, second.listenedSec)
        assertEquals(4, stats.juz.first { it.number == 1 }.coveredAyahs)
    }

    @Test
    fun a_full_quran_sitting_is_one_khatm() {
        val stats = PresetStatisticsCalculator.fromSittings(
            preset = preset("hifz", name = "By hand", mode = PresetMode.MANUAL),
            sittings = listOf(
                sitting("s1", 1, 1, AyahNumbering.SURAH_COUNT, AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT), activeSec = 6_236),
            ),
            presetClientId = "hifz",
        )

        assertEquals(PresetCoverage.TOTAL_AYAHS, stats.coveredAyahs)
        assertEquals(1, stats.khatms)
        assertEquals(AyahNumbering.SURAH_COUNT, stats.surahsCompleted)
        assertEquals(AyahNumbering.JUZ_COUNT, stats.juzCompleted)
        assertEquals(PresetCoverage.TOTAL_AYAHS, stats.buckets.first { it.tier == RepeatTier.ONCE }.ayahs)
    }

    @Test
    fun unfinished_and_backwards_sittings_are_ignored() {
        val preset = preset("hifz", name = "By hand", mode = PresetMode.MANUAL)
        val stats = PresetStatisticsCalculator.fromSittings(
            preset = preset,
            sittings = listOf(
                // Abandoned mid-session: crash evidence, not a recitation.
                sitting("abandoned", 1, 1, 1, 7, activeSec = 60, completed = false),
                // A mark before the opening verse describes nothing.
                sitting("backwards", 2, 5, 2, 1, activeSec = 60),
                sitting("valid", 1, 1, 1, 1, activeSec = 20),
            ),
            presetClientId = "hifz",
        )
        assertEquals(1, stats.coveredAyahs)
        assertEquals(1, stats.totalPlays)
        assertEquals(20, stats.listenedSec)

        // No sittings at all (or none valid) is an empty picture with no preset row.
        val empty = PresetStatisticsCalculator.fromSittings(
            preset = preset,
            sittings = listOf(sitting("abandoned", 1, 1, 1, 7, activeSec = 60, completed = false)),
            presetClientId = "hifz",
        )
        assertTrue(empty.isEmpty)
        assertTrue(empty.presets.isEmpty())
    }

    @Test
    fun a_deleted_manual_preset_is_named_from_its_newest_sitting_and_reads_archived() {
        val sittings = listOf(
            sitting("old", 1, 1, 1, 1, activeSec = 10, startedAt = 1_000L, presetName = "Old name"),
            sitting("new", 1, 2, 1, 2, activeSec = 10, startedAt = 5_000L, endedAt = 6_000L, presetName = "New name"),
        )

        // The live preset wins when it still exists: its current name, its mode, not archived.
        val live = PresetStatisticsCalculator.fromSittings(
            preset = preset("hifz", name = "Live name", mode = PresetMode.MANUAL),
            sittings = sittings,
            presetClientId = "hifz",
        )
        val liveRow = live.presets.single()
        assertEquals("Live name", liveRow.name)
        assertFalse(liveRow.archived)
        assertEquals(1_000L, live.firstAt)
        assertEquals(6_000L, live.lastAt)

        // Deleted: the newest sitting's snapshot names the row, and it reads as archived.
        val deleted = PresetStatisticsCalculator.fromSittings(
            preset = null,
            sittings = sittings,
            presetClientId = "hifz",
        )
        val deletedRow = deleted.presets.single()
        assertEquals("hifz", deletedRow.clientId)
        assertEquals("New name", deletedRow.name)
        assertEquals(PresetMode.MANUAL, deletedRow.mode)
        assertTrue(deletedRow.archived)
        assertEquals(2, deleted.coveredAyahs)
    }

    @Test
    fun the_manual_fixture_folds_from_sittings() {
        val stats = statsFixtureManualStatistics()

        assertEquals(37, stats.coveredAyahs)
        assertEquals(3, stats.repeatedAyahs)
        assertEquals(40, stats.totalPlays)
        assertEquals(3, stats.extraPlays)
        assertEquals(2_400, stats.listenedSec)
        assertEquals(2, stats.maxPlays)
        assertEquals(1, stats.surahsCompleted)
        assertEquals(0, stats.juzCompleted)
        assertEquals(listOf(34, 3, 0, 0), stats.buckets.map { it.ayahs })
        assertEquals(listOf(2 to 18, 2 to 19, 2 to 20), stats.topRepeated.map { it.surah to it.ayah })
        assertTrue(stats.topRepeated.all { it.plays == 2 })
        assertEquals(420, stats.surahs.first { it.number == 1 }.listenedSec)
        assertEquals(1_980, stats.surahs.first { it.number == 2 }.listenedSec)

        val row = stats.presets.single()
        assertEquals("hifz", row.clientId)
        assertEquals("حفظ صفحه", row.name)
        assertEquals(PresetMode.MANUAL, row.mode)
        assertEquals(37, row.coveredAyahs)
        assertEquals(2_400, row.listenedSec)
    }
}
