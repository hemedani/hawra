package ir.hawraa.quran.domain.preset

import ir.hawraa.quran.domain.recitation.AyahNumbering

/**
 * One row of the coverage ledger, tagged with the preset it belongs to.
 *
 * The ledger itself is keyed by `(presetClientId, globalAyah)`, so a statistics view that wants
 * to answer "how much of the Quran have I recited with all my presets together" needs the owner
 * of each row as well as the row's counters. [PresetStatisticsCalculator] folds these into one
 * whole-Quran picture.
 */
data class PresetAyahEntry(
    val presetClientId: String,
    val progress: AyahProgress,
)

/**
 * How many completed passes an ayah has had across every preset, grouped for the ring and the
 * distribution chart.
 *
 * [index] is the tier's position in [PresetStatistics.playsByAyah] — 0 is untouched (not a
 * tier), 1…3 are exact counts, and [MANY] is "4 or more" so a verse repeated twenty times does
 * not stretch the scale for a verse repeated twice.
 */
enum class RepeatTier(val index: Int, val minPlays: Int) {
    ONCE(1, 1),
    TWICE(2, 2),
    THRICE(3, 3),
    MANY(4, 4),
    ;

    companion object {
        /** The tier for a play count, or null when the ayah has never been recited. */
        fun of(plays: Int): RepeatTier? = when {
            plays <= 0 -> null
            plays == 1 -> ONCE
            plays == 2 -> TWICE
            plays == 3 -> THRICE
            else -> MANY
        }

        /** The tier for a stored [RepeatTier.index] (0 = untouched → null). */
        fun fromIndex(index: Int): RepeatTier? = entries.firstOrNull { it.index == index }
    }
}

/** One surah's slice of the coverage ledger. */
data class SurahRecitation(
    val number: Int,
    val ayahCount: Int,
    val coveredAyahs: Int,
    /** Ayahs in this surah recited two or more times across all presets. */
    val repeatedAyahs: Int,
    val totalPlays: Int,
    val maxPlays: Int,
    val listenedSec: Int,
) {
    val fraction: Float get() = if (ayahCount <= 0) 0f else coveredAyahs.toFloat() / ayahCount
    val completed: Boolean get() = ayahCount > 0 && coveredAyahs >= ayahCount
}

/** One juz's slice of the coverage ledger. */
data class JuzRecitation(
    val number: Int,
    val ayahCount: Int,
    val coveredAyahs: Int,
    val repeatedAyahs: Int,
    val totalPlays: Int,
) {
    val fraction: Float get() = if (ayahCount <= 0) 0f else coveredAyahs.toFloat() / ayahCount
    val completed: Boolean get() = ayahCount > 0 && coveredAyahs >= ayahCount
}

/** One preset's contribution to the whole-Quran picture. */
data class PresetRecitation(
    val clientId: String,
    val name: String,
    val mode: PresetMode,
    val archived: Boolean,
    val coveredAyahs: Int,
    val repeatedAyahs: Int,
    val totalPlays: Int,
    val listenedSec: Int,
    val firstAt: Long,
    val lastAt: Long,
) {
    val fraction: Float get() = coveredAyahs.toFloat() / PresetCoverage.TOTAL_AYAHS
}

/** One bar of the repeat distribution: how many ayahs sit in [tier]. */
data class RepeatBucket(val tier: RepeatTier, val ayahs: Int)

/**
 * A verse the reader went back to: the most-repeated ayahs across the ledger, with their
 * mushaf coordinates so a single-preset page can name them (`Al-Baqarah 255`, `بقره ۲۵۵`).
 */
data class RepeatedAyah(
    val globalAyah: Int,
    val surah: Int,
    val ayah: Int,
    val plays: Int,
)

/**
 * The whole-Quran statistics derived from the presets' per-ayah coverage ledger.
 *
 * Pure and derived on every emission — nothing here is stored. The ledger is the same one the
 * presets page reads for its per-preset coverage bars, so the two pages can never disagree.
 * `playsByAyah` sums `plays` across presets: an ayah completed under two different presets is
 * two passes, which is exactly the "recited multiple times" question the ring answers.
 */
data class PresetStatistics(
    val totalAyahs: Int,
    /** Index 0 = global ayah 1 (`1:1`), last index = `114:6`. Total passes across all presets. */
    val playsByAyah: List<Int>,
    val coveredAyahs: Int,
    /** Ayahs with two or more passes across all presets. */
    val repeatedAyahs: Int,
    val totalPlays: Int,
    val listenedSec: Int,
    val maxPlays: Int,
    /** Complete readings of the whole Quran: the minimum pass count over all 6,236 ayahs. */
    val khatms: Int,
    val surahs: List<SurahRecitation>,
    val juz: List<JuzRecitation>,
    /** Presets that have at least one covered ayah, fullest first. */
    val presets: List<PresetRecitation>,
    val buckets: List<RepeatBucket>,
    /** The most-repeated verses (two passes or more), fullest first, capped at [TOP_REPEATED]. */
    val topRepeated: List<RepeatedAyah>,
    val firstAt: Long?,
    val lastAt: Long?,
) {
    val isEmpty: Boolean get() = coveredAyahs == 0
    val fraction: Float get() = if (totalAyahs <= 0) 0f else coveredAyahs.toFloat() / totalAyahs
    val repeatFraction: Float get() = if (totalAyahs <= 0) 0f else repeatedAyahs.toFloat() / totalAyahs
    val surahsCompleted: Int get() = surahs.count { it.completed }
    val juzCompleted: Int get() = juz.count { it.completed }

    /** Passes beyond the first on every covered ayah — the size of the "read it again" effort. */
    val extraPlays: Int get() = (totalPlays - coveredAyahs).coerceAtLeast(0)

    companion object {
        val Empty: PresetStatistics = PresetStatisticsCalculator.of(emptyList(), emptyList())

        /** How many verses the "most returned" list holds. */
        const val TOP_REPEATED: Int = 8
    }
}

/**
 * Folds the per-preset ledger into [PresetStatistics].
 *
 * Deterministic and allocation-light: one pass over the entries fills the per-ayah totals and the
 * per-preset accumulators, then the fixed surah and juz tables are walked once. Rows whose
 * `globalAyah` is outside 1…6,236 are ignored rather than crashing the page, so a corrupt row from
 * an older build cannot take the statistics screen down.
 */
object PresetStatisticsCalculator {

    /**
     * The same fold, restricted to one preset: only that preset's ledger rows and only its own
     * record, so the single-preset page (opened from a History item) can never leak another
     * preset's coverage into its charts. The whole-Quran coverage and the repeat tiers are then
     * that preset's own numbers.
     */
    fun forPreset(
        presets: List<Preset>,
        entries: List<PresetAyahEntry>,
        presetClientId: String,
    ): PresetStatistics = of(
        presets = presets.filter { it.clientId == presetClientId },
        entries = entries.filter { it.presetClientId == presetClientId },
    )

    /**
     * The same picture built from a preset's recorded **sittings** instead of the coverage ledger.
     *
     * Manual presets never write the ledger — nothing plays, so no cue ever finishes — yet the
     * reader still wants to see what they recited with them. A finished manual sitting declares a
     * contiguous range: from the verse it opened on to the verse the reader marked. So each
     * completed sitting is one pass over that range, and its recorded recitation time is spread
     * evenly over the verses it covers (the remainder going to the first verses, so the total is
     * the sitting's own `activeSec`, never rounded away). Those synthetic entries are then folded
     * by [of], so the ring, the tiers, the juz grid, the skyline and the most-returned list obey
     * exactly the same rules as a ledger fold.
     *
     * Only `completed` sittings count: an abandoned row is crash evidence, not a recitation, and
     * the History list does not show it either. [preset] is the live preset when it still exists;
     * when it has been deleted the newest sitting's snapshot names the row (name and mode) and the
     * row reads as archived.
     */
    fun fromSittings(
        preset: Preset?,
        sittings: List<PresetSitting>,
        presetClientId: String,
    ): PresetStatistics {
        val total = PresetCoverage.TOTAL_AYAHS
        // The fold reads the ledger's own shape: one row per (preset, ayah) whose `plays` is the
        // number of completed passes. So the sittings are merged into that shape first — an ayah
        // read in three sittings becomes one row with plays = 3 — instead of handing the fold
        // duplicate rows (which would count the same verse three times in the preset's coverage).
        val plays = IntArray(total)
        val listened = IntArray(total)
        val firstAt = LongArray(total)
        val lastAt = LongArray(total)
        var newest: PresetSitting? = null

        sittings.forEach { sitting ->
            if (!sitting.completed) return@forEach
            val from = AyahNumbering.globalAyah(sitting.fromSurah, sitting.fromAyah) ?: return@forEach
            val to = AyahNumbering.globalAyah(sitting.toSurah, sitting.toAyah) ?: return@forEach
            if (from !in 1..total || to !in 1..total || to < from) return@forEach

            val startedAt = sitting.startedAt
            val endedAt = sitting.endedAt ?: sitting.lastEventAt
            val current = newest
            if (current == null || startedAt > current.startedAt) newest = sitting

            val count = to - from + 1
            val sec = sitting.activeSec.coerceAtLeast(0)
            val base = sec / count
            val extra = sec % count
            for (global in from..to) {
                val index = global - 1
                plays[index] += 1
                listened[index] += base + if (global - from < extra) 1 else 0
                firstAt[index] = if (firstAt[index] == 0L) startedAt else minOf(firstAt[index], startedAt)
                lastAt[index] = maxOf(lastAt[index], endedAt)
            }
        }

        val entries = buildList {
            for (index in 0 until total) {
                if (plays[index] <= 0) continue
                val (surah, ayah) = AyahNumbering.surahAyah(index + 1) ?: continue
                add(
                    PresetAyahEntry(
                        presetClientId = presetClientId,
                        progress = AyahProgress(
                            surah = surah,
                            ayah = ayah,
                            globalAyah = index + 1,
                            plays = plays[index],
                            listenedSec = listened[index],
                            firstAt = firstAt[index],
                            lastAt = lastAt[index],
                            lastKind = "ayah",
                        ),
                    ),
                )
            }
        }

        val effective = preset ?: newest?.let { sitting ->
            Preset(
                clientId = presetClientId,
                name = sitting.presetName,
                mode = sitting.mode,
                isArchived = true,
            )
        }
        return of(listOfNotNull(effective), entries)
    }

    fun of(presets: List<Preset>, entries: List<PresetAyahEntry>): PresetStatistics {
        val total = PresetCoverage.TOTAL_AYAHS
        val plays = IntArray(total)
        val listened = IntArray(total)

        var totalListened = 0
        var firstAt: Long? = null
        var lastAt: Long? = null

        data class Acc(
            var covered: Int = 0,
            var repeated: Int = 0,
            var plays: Int = 0,
            var listened: Int = 0,
            var firstAt: Long = 0L,
            var lastAt: Long = 0L,
        )

        val perPreset = HashMap<String, Acc>()

        entries.forEach { entry ->
            val progress = entry.progress
            val global = progress.globalAyah
            if (global !in 1..total) return@forEach

            // A row exists only once an ayah was completed; a legacy row with plays = 0 still
            // means "heard once" rather than "not heard", matching the presets page's coverage.
            val rowPlays = progress.plays.coerceAtLeast(1)
            val rowListened = progress.listenedSec.coerceAtLeast(0)

            plays[global - 1] += rowPlays
            listened[global - 1] += rowListened
            totalListened += rowListened

            if (progress.firstAt > 0L) {
                firstAt = firstAt?.let { minOf(it, progress.firstAt) } ?: progress.firstAt
            }
            if (progress.lastAt > 0L) {
                lastAt = lastAt?.let { maxOf(it, progress.lastAt) } ?: progress.lastAt
            }

            val acc = perPreset.getOrPut(entry.presetClientId) { Acc() }
            acc.covered += 1
            if (rowPlays >= 2) acc.repeated += 1
            acc.plays += rowPlays
            acc.listened += rowListened
            if (progress.firstAt > 0L) {
                acc.firstAt = if (acc.firstAt == 0L) progress.firstAt else minOf(acc.firstAt, progress.firstAt)
            }
            if (progress.lastAt > 0L) acc.lastAt = maxOf(acc.lastAt, progress.lastAt)
        }

        val surahs = (1..AyahNumbering.SURAH_COUNT).map { surah ->
            val count = AyahNumbering.ayahCount(surah)
            val start = AyahNumbering.globalAyah(surah, 1) ?: 1
            var covered = 0
            var repeated = 0
            var surahPlays = 0
            var max = 0
            var sec = 0
            for (index in start - 1 until (start - 1 + count).coerceAtMost(total)) {
                val value = plays[index]
                if (value > 0) {
                    covered += 1
                    if (value >= 2) repeated += 1
                    surahPlays += value
                    if (value > max) max = value
                }
                sec += listened[index]
            }
            SurahRecitation(
                number = surah,
                ayahCount = count,
                coveredAyahs = covered,
                repeatedAyahs = repeated,
                totalPlays = surahPlays,
                maxPlays = max,
                listenedSec = sec,
            )
        }

        val juzStarts = (1..AyahNumbering.JUZ_COUNT).map { juz ->
            val (surah, ayah) = AyahNumbering.juzStart(juz) ?: error("juz $juz has no start")
            AyahNumbering.globalAyah(surah, ayah) ?: error("juz $juz starts outside the mushaf")
        }
        val juz = (1..AyahNumbering.JUZ_COUNT).map { number ->
            val from = juzStarts[number - 1]
            val to = if (number < AyahNumbering.JUZ_COUNT) juzStarts[number] - 1 else total
            var covered = 0
            var repeated = 0
            var juzPlays = 0
            for (index in from - 1 until to.coerceAtMost(total)) {
                val value = plays[index]
                if (value > 0) {
                    covered += 1
                    if (value >= 2) repeated += 1
                    juzPlays += value
                }
            }
            JuzRecitation(
                number = number,
                ayahCount = (to - from + 1).coerceAtLeast(0),
                coveredAyahs = covered,
                repeatedAyahs = repeated,
                totalPlays = juzPlays,
            )
        }

        val bucketCounts = IntArray(RepeatTier.entries.size)
        var covered = 0
        var repeated = 0
        var totalPlays = 0
        var maxPlays = 0
        plays.forEach { value ->
            if (value > 0) {
                covered += 1
                if (value >= 2) repeated += 1
                totalPlays += value
                if (value > maxPlays) maxPlays = value
                RepeatTier.of(value)?.let { tier -> bucketCounts[tier.ordinal] += 1 }
            }
        }
        val buckets = RepeatTier.entries.map { tier ->
            RepeatBucket(tier = tier, ayahs = bucketCounts[tier.ordinal])
        }
        val khatms = if (covered == total && total > 0) plays.min() else 0

        // The verses the reader returned to most: two passes or more, fullest first, then in
        // mushaf order so equal counts read as a sequence rather than an arbitrary ranking.
        val topRepeated = buildList {
            for (index in 0 until total) {
                val value = plays[index]
                if (value < 2) continue
                val (surah, ayah) = AyahNumbering.surahAyah(index + 1) ?: continue
                add(RepeatedAyah(globalAyah = index + 1, surah = surah, ayah = ayah, plays = value))
            }
        }
            .sortedWith(compareByDescending<RepeatedAyah> { it.plays }.thenBy { it.globalAyah })
            .take(PresetStatistics.TOP_REPEATED)

        val byId = presets.associateBy { it.clientId }
        val presetRows = perPreset.map { (clientId, acc) ->
            val preset = byId[clientId]
            PresetRecitation(
                clientId = clientId,
                name = preset?.name.orEmpty(),
                mode = preset?.mode ?: PresetMode.AUTOMATIC,
                archived = preset?.isArchived ?: false,
                coveredAyahs = acc.covered,
                repeatedAyahs = acc.repeated,
                totalPlays = acc.plays,
                listenedSec = acc.listened,
                firstAt = acc.firstAt,
                lastAt = acc.lastAt,
            )
        }.sortedWith(
            compareByDescending<PresetRecitation> { it.coveredAyahs }
                .thenByDescending { it.totalPlays }
                .thenBy { it.name },
        )

        return PresetStatistics(
            totalAyahs = total,
            playsByAyah = plays.toList(),
            coveredAyahs = covered,
            repeatedAyahs = repeated,
            totalPlays = totalPlays,
            listenedSec = totalListened,
            maxPlays = maxPlays,
            khatms = khatms,
            surahs = surahs,
            juz = juz,
            presets = presetRows,
            buckets = buckets,
            topRepeated = topRepeated,
            firstAt = firstAt,
            lastAt = lastAt,
        )
    }
}
