package ir.hawraa.quran

import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.AyahProgress
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetAyahEntry
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import ir.hawraa.quran.domain.preset.PresetStatistics
import ir.hawraa.quran.domain.preset.PresetStatisticsCalculator
import ir.hawraa.quran.domain.recitation.AyahNumbering
import java.time.LocalDate
import java.time.ZoneId

/**
 * One finalized sitting for the Voyage fixtures.
 *
 * The fixtures pin "today" to the test's own [LocalDate] so the twelve-week window, the streaks
 * and the tide readout are deterministic on any day the suite runs.
 */
internal fun statsSitting(
    id: String,
    today: LocalDate,
    daysAgo: Long,
    hour: Int,
    durationSec: Int,
    surah: Int = 2,
    fromAyah: Int = 1,
    toAyah: Int = 20,
    page: Int = 3,
    mode: PresetMode = PresetMode.AUTOMATIC,
    presetId: String = "tahajjud",
    presetName: String = "تهجد",
    marked: Boolean = false,
    reciter: String? = "عبدالباسط عبدالصمد",
    speed: Float = 1.25f,
    ambient: Boolean = false,
    pauses: Int = 0,
    ayahs: Int = 20,
): PresetSitting {
    val startedAt = today.minusDays(daysAgo).atTime(hour, 15)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return PresetSitting(
        clientId = id,
        presetClientId = presetId,
        presetName = presetName,
        startedAt = startedAt,
        endedAt = startedAt + durationSec * 1_000L,
        activeSec = durationSec,
        fromSurah = surah,
        fromAyah = fromAyah,
        toSurah = surah,
        toAyah = toAyah,
        fromPage = page,
        toPage = page,
        ayahsCompleted = ayahs,
        stepsCompleted = ayahs,
        playCount = 1,
        pauseCount = pauses,
        lastEventAt = startedAt + durationSec * 1_000L,
        status = PresetSittingStatus.FINALIZED,
        reciterName = reciter,
        speed = speed,
        mode = mode,
        conditions = PlaybackConditions(
            ambientTone = if (ambient) "rain" else PlaybackConditions.NO_TONE,
            ambientLevel = if (ambient) 40 else 0,
        ),
        completed = true,
        markedManually = marked,
    )
}

/**
 * A rich but small voyage: ten sittings across nine active days (a four-day current streak), three
 * patterns (one manual and sealed), two reciters, seven surahs, and a clear evening peak at 21:00.
 * Every chart has something to draw — empty bands or a single-day tide would pass the layout tests
 * while showing the reader nothing.
 */
internal fun statsFixtureSittings(today: LocalDate): List<PresetSitting> = listOf(
    statsSitting("s1", today, 0, 21, 1500, surah = 2, fromAyah = 1, toAyah = 40, page = 3, ayahs = 40, ambient = true),
    statsSitting(
        "s2", today, 0, 19, 420, surah = 18, fromAyah = 1, toAyah = 10, page = 293,
        mode = PresetMode.MANUAL, presetId = "hifz", presetName = "حفظ صفحه",
        marked = true, pauses = 2, ayahs = 10,
    ),
    statsSitting("s3", today, 1, 22, 900, surah = 36, fromAyah = 1, toAyah = 20, page = 440, ayahs = 20),
    statsSitting(
        "s4", today, 2, 5, 600, surah = 67, fromAyah = 1, toAyah = 15, page = 562,
        reciter = "مشاری راشد العفاسی", ayahs = 15,
    ),
    statsSitting("s5", today, 3, 21, 1200, surah = 2, fromAyah = 41, toAyah = 80, page = 5, ayahs = 40),
    statsSitting(
        "s6", today, 5, 7, 300, surah = 55, fromAyah = 1, toAyah = 13, page = 531,
        presetId = "review", presetName = "مرور", reciter = "مشاری راشد العفاسی", ayahs = 13,
    ),
    statsSitting("s7", today, 8, 21, 780, surah = 18, fromAyah = 11, toAyah = 30, page = 296, ayahs = 20),
    statsSitting(
        "s8", today, 13, 18, 540, surah = 1, fromAyah = 1, toAyah = 7, page = 1,
        mode = PresetMode.MANUAL, presetId = "hifz", presetName = "حفظ صفحه",
        marked = true, pauses = 1, ayahs = 7,
    ),
    statsSitting("s9", today, 21, 20, 660, surah = 78, fromAyah = 1, toAyah = 20, page = 582, ayahs = 20, ambient = true),
    statsSitting(
        "s10", today, 34, 23, 480, surah = 36, fromAyah = 21, toAyah = 40, page = 443,
        presetId = "review", presetName = "مرور", ayahs = 20,
    ),
)

internal val statsFixtureSurahNamesFa: Map<Int, String> = mapOf(
    1 to "فاتحه",
    2 to "بقره",
    18 to "کهف",
    36 to "یس",
    55 to "الرحمن",
    67 to "ملک",
    78 to "نبأ",
)

internal val statsFixtureSurahNamesEn: Map<Int, String> = mapOf(
    1 to "Al-Fatihah",
    2 to "Al-Baqarah",
    18 to "Al-Kahf",
    36 to "Ya-Sin",
    55 to "Ar-Rahman",
    67 to "Al-Mulk",
    78 to "An-Naba",
)

/**
 * A rich preset-coverage ledger for the statistics page fixtures.
 *
 * Three presets carry coverage (one archived, one manual that never writes the ledger) over five
 * surahs and all four repeat tiers:
 *
 *  - surah 1 (al-Fatihah): read 2× by "tahajjud" and 3× by "review" → 5 passes (many);
 *  - surah 2 (al-Baqarah) ayahs 1–141: once by "tahajjud", plus 1–10 again by "review" → the
 *    first ten verses sit at 2 passes (twice) and the rest at 1 (once); this completes juz 1;
 *  - surah 36 (Ya-Sin) ayahs 1–20: 3 passes under "review" → thrice;
 *  - surah 55 (ar-Rahman) ayahs 1–13: once → completes the surah;
 *  - surah 67 (al-Mulk) ayahs 1–5: 4× by the archived "old" preset → many.
 *
 * Totals: 186 covered verses, 42 repeated, 279 passes, 93 extra passes, 1 completed surah
 * (al-Fatihah), 1 completed juz, no complete khatm, 5 as the most repeated count.
 */
internal fun statsFixturePresetStatistics(): PresetStatistics =
    PresetStatisticsCalculator.of(statsFixturePresets(), statsFixtureEntries())

/**
 * The same fixture ledger folded for **one** preset, the way the single-preset page opened from a
 * History record reads it (DESIGN.md §10.6.1). "review" carries 50 covered verses (23 once, 27
 * thrice — 104 passes, 54 extra), completes al-Fatihah, and returns to 27 verses; "tahajjud"
 * carries 148 covered verses (141 once, 7 twice — 155 passes), completes al-Fatihah and juz 1.
 */
internal fun statsFixturePresetStatisticsFor(presetId: String): PresetStatistics =
    PresetStatisticsCalculator.forPreset(statsFixturePresets(), statsFixtureEntries(), presetId)

private fun statsFixturePresets(): List<Preset> = listOf(
    Preset(clientId = "tahajjud", name = "تهجد", isDefault = true),
    Preset(clientId = "review", name = "مرور"),
    Preset(clientId = "old", name = "عادت کهنه", isArchived = true),
    Preset(clientId = "hifz", name = "حفظ صفحه", mode = PresetMode.MANUAL),
)

private fun statsFixtureEntries(): List<PresetAyahEntry> {
    fun entry(presetId: String, surah: Int, ayah: Int, plays: Int): PresetAyahEntry {
        val global = AyahNumbering.globalAyah(surah, ayah)
            ?: error("surah $surah ayah $ayah is outside the mushaf")
        return PresetAyahEntry(
            presetClientId = presetId,
            progress = AyahProgress(
                surah = surah,
                ayah = ayah,
                globalAyah = global,
                page = 1,
                plays = plays,
                listenedSec = 40 * plays,
                firstAt = 1_700_000_000_000L + global * 1_000L,
                lastAt = 1_700_500_000_000L + global * 1_000L,
                lastKind = "ayah",
            ),
        )
    }

    return buildList {
        for (ayah in 1..7) {
            add(entry("tahajjud", 1, ayah, plays = 2))
            add(entry("review", 1, ayah, plays = 3))
        }
        for (ayah in 1..141) add(entry("tahajjud", 2, ayah, plays = 1))
        for (ayah in 1..10) add(entry("review", 2, ayah, plays = 1))
        for (ayah in 1..20) add(entry("review", 36, ayah, plays = 3))
        for (ayah in 1..13) add(entry("review", 55, ayah, plays = 1))
        for (ayah in 1..5) add(entry("old", 67, ayah, plays = 4))
    }
}

/**
 * A **manual** preset's statistics: "hifz" (حفظ صفحه) never writes the coverage ledger — nothing
 * plays, so no cue ever finishes — so its page is built from its completed sittings instead
 * ([PresetStatisticsCalculator.fromSittings]).
 *
 * Sittings:
 *  - 1:1–1:7 in 420 s  → al-Fatihah complete, one pass;
 *  - 2:1–2:20 in 1,200 s;
 *  - 2:18–2:30 in 780 s → 2:18–2:20 are a second pass.
 *
 * Totals: 37 covered verses (7 + 30), 3 repeated, 40 passes, 3 extra passes, 2,400 s listened,
 * 2 as the most repeated count, 1 completed surah (al-Fatihah), 0 completed juz, and
 * `topRepeated` = 2:18, 2:19, 2:20 at 2 passes each.
 */
internal fun statsFixtureManualStatistics(): PresetStatistics {
    val today = LocalDate.of(2026, 12, 26)
    val preset = Preset(clientId = "hifz", name = "حفظ صفحه", mode = PresetMode.MANUAL)
    val sittings = listOf(
        statsSitting(
            "m1", today, 10, 20, 420, surah = 1, fromAyah = 1, toAyah = 7, page = 1,
            mode = PresetMode.MANUAL, presetId = "hifz", presetName = "حفظ صفحه", ayahs = 7,
        ),
        statsSitting(
            "m2", today, 5, 21, 1200, surah = 2, fromAyah = 1, toAyah = 20, page = 3,
            mode = PresetMode.MANUAL, presetId = "hifz", presetName = "حفظ صفحه", ayahs = 20,
        ),
        statsSitting(
            "m3", today, 2, 22, 780, surah = 2, fromAyah = 18, toAyah = 30, page = 4,
            mode = PresetMode.MANUAL, presetId = "hifz", presetName = "حفظ صفحه", ayahs = 13,
        ),
    )
    return PresetStatisticsCalculator.fromSittings(preset, sittings, "hifz")
}
