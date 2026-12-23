package ir.hawraa.quran

import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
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
