import { ayahAt, JUZ, SURAHS, TOTAL_AYAHS } from "../../content/quranIndex.ts";

export type PresetMode = "automatic" | "manual";

export interface PerAyahAggregate {
  _id: number;
  plays: number;
  listenedSec: number;
  firstAt?: number | null;
  lastAt?: number | null;
}

export interface PerPresetAggregate {
  _id: unknown;
  clientId?: string | null;
  coveredAyahs: number;
  repeatedAyahs: number;
  totalPlays: number;
  listenedSec: number;
  firstAt?: number | null;
  lastAt?: number | null;
}

export interface PresetMeta {
  _id: unknown;
  clientId?: string | null;
  name?: string | null;
  mode?: string | null;
  isArchived?: boolean | null;
}

export interface RepeatBucket {
  tier: "once" | "twice" | "thrice" | "many";
  ayahs: number;
}

export interface SurahStatistics {
  surah: number;
  ayahCount: number;
  coveredAyahs: number;
  repeatedAyahs: number;
  totalPlays: number;
  maxPlays: number;
  listenedSec: number;
}

export interface JuzStatistics {
  juz: number;
  ayahCount: number;
  coveredAyahs: number;
  repeatedAyahs: number;
  totalPlays: number;
}

export interface PresetStatisticsRow {
  clientId: string;
  name: string;
  mode: PresetMode;
  archived: boolean;
  coveredAyahs: number;
  repeatedAyahs: number;
  totalPlays: number;
  listenedSec: number;
  firstAt: number;
  lastAt: number;
}

export interface RepeatedAyahRow {
  globalAyah: number;
  surah: number;
  ayah: number;
  plays: number;
}

export interface PresetStatisticsResult {
  totalAyahs: number;
  coveredAyahs: number;
  repeatedAyahs: number;
  totalPlays: number;
  listenedSec: number;
  maxPlays: number;
  khatms: number;
  extraPlays: number;
  buckets: RepeatBucket[];
  surahs: SurahStatistics[];
  juz: JuzStatistics[];
  presets: PresetStatisticsRow[];
  topRepeated: RepeatedAyahRow[];
  firstAt: number | null;
  lastAt: number | null;
}

const TOP_REPEATED = 8;

const positiveOrNull = (value: number | null | undefined): number | null =>
  typeof value === "number" && value > 0 ? value : null;

/**
 * Folds the two coverage aggregations into the whole-Quran statistics contract.
 *
 * Pure on purpose: the Mongo pipelines only group rows (per ayah and per preset), and every
 * formula — repeat tiers, khatms, surah/juz slices, preset ordering — lives here so it can be
 * unit-tested without a database and compared field for field with the Android
 * `PresetStatisticsCalculator`.
 */
export const foldStatistics = (
  perAyah: PerAyahAggregate[],
  perPreset: PerPresetAggregate[],
  presets: PresetMeta[],
): PresetStatisticsResult => {
  const plays = new Array<number>(TOTAL_AYAHS).fill(0);
  const listened = new Array<number>(TOTAL_AYAHS).fill(0);
  let firstAt: number | null = null;
  let lastAt: number | null = null;

  for (const row of perAyah) {
    const global = Number(row._id);
    if (!Number.isInteger(global) || global < 1 || global > TOTAL_AYAHS) {
      continue;
    }

    // A row exists only once an ayah was completed; a legacy row with plays = 0 still means
    // "heard once" rather than "not heard", matching the presets page's coverage.
    const rowPlays = Math.max(Number(row.plays) || 0, 1);
    const rowListened = Math.max(Number(row.listenedSec) || 0, 0);

    plays[global - 1] = rowPlays;
    listened[global - 1] = rowListened;

    const rowFirst = positiveOrNull(row.firstAt);
    if (rowFirst !== null) {
      firstAt = firstAt === null ? rowFirst : Math.min(firstAt, rowFirst);
    }
    const rowLast = positiveOrNull(row.lastAt);
    if (rowLast !== null) {
      lastAt = lastAt === null ? rowLast : Math.max(lastAt, rowLast);
    }
  }

  let coveredAyahs = 0;
  let repeatedAyahs = 0;
  let totalPlays = 0;
  let listenedSec = 0;
  let maxPlays = 0;
  const bucketCounts = { once: 0, twice: 0, thrice: 0, many: 0 };

  for (let index = 0; index < TOTAL_AYAHS; index++) {
    const value = plays[index];
    listenedSec += listened[index];
    if (value <= 0) continue;

    coveredAyahs += 1;
    if (value >= 2) repeatedAyahs += 1;
    totalPlays += value;
    if (value > maxPlays) maxPlays = value;

    if (value === 1) bucketCounts.once += 1;
    else if (value === 2) bucketCounts.twice += 1;
    else if (value === 3) bucketCounts.thrice += 1;
    else bucketCounts.many += 1;
  }

  const khatms = coveredAyahs === TOTAL_AYAHS && TOTAL_AYAHS > 0
    ? Math.min(...plays)
    : 0;
  const extraPlays = Math.max(0, totalPlays - coveredAyahs);

  const buckets: RepeatBucket[] = [
    { tier: "once", ayahs: bucketCounts.once },
    { tier: "twice", ayahs: bucketCounts.twice },
    { tier: "thrice", ayahs: bucketCounts.thrice },
    { tier: "many", ayahs: bucketCounts.many },
  ];

  const surahs: SurahStatistics[] = SURAHS.map((row) => {
    const start = row.startGlobalAyah - 1;
    const end = Math.min(start + row.ayahCount, TOTAL_AYAHS);
    let covered = 0;
    let repeated = 0;
    let surahPlays = 0;
    let surahMax = 0;
    let surahListened = 0;

    for (let index = start; index < end; index++) {
      const value = plays[index];
      surahListened += listened[index];
      if (value > 0) {
        covered += 1;
        if (value >= 2) repeated += 1;
        surahPlays += value;
        if (value > surahMax) surahMax = value;
      }
    }

    return {
      surah: row.number,
      ayahCount: row.ayahCount,
      coveredAyahs: covered,
      repeatedAyahs: repeated,
      totalPlays: surahPlays,
      maxPlays: surahMax,
      listenedSec: surahListened,
    };
  });

  const juz: JuzStatistics[] = JUZ.map((row) => {
    const start = row.startGlobalAyah - 1;
    const end = Math.min(start + row.ayahCount, TOTAL_AYAHS);
    let covered = 0;
    let repeated = 0;
    let juzPlays = 0;

    for (let index = start; index < end; index++) {
      const value = plays[index];
      if (value > 0) {
        covered += 1;
        if (value >= 2) repeated += 1;
        juzPlays += value;
      }
    }

    return {
      juz: row.number,
      ayahCount: row.ayahCount,
      coveredAyahs: covered,
      repeatedAyahs: repeated,
      totalPlays: juzPlays,
    };
  });

  const topRepeated: RepeatedAyahRow[] = [];
  for (let global = 1; global <= TOTAL_AYAHS; global++) {
    const value = plays[global - 1];
    if (value < 2) continue;
    const ref = ayahAt(global);
    if (!ref) continue;
    topRepeated.push({
      globalAyah: global,
      surah: ref.surah,
      ayah: ref.ayah,
      plays: value,
    });
  }
  topRepeated.sort((a, b) => b.plays - a.plays || a.globalAyah - b.globalAyah);
  topRepeated.splice(TOP_REPEATED);

  const byId = new Map<string, PresetMeta>();
  for (const meta of presets) byId.set(String(meta._id), meta);

  const presetRows: PresetStatisticsRow[] = perPreset.map((row) => {
    const meta = byId.get(String(row._id));
    const covered = Math.max(Number(row.coveredAyahs) || 0, 0);
    const total = Math.max(Number(row.totalPlays) || 0, covered);
    const repeated = Math.min(
      Math.max(Number(row.repeatedAyahs) || 0, 0),
      covered,
    );
    const mode: PresetMode = meta?.mode === "manual" ? "manual" : "automatic";

    return {
      clientId: meta?.clientId ?? row.clientId ?? String(row._id),
      name: meta?.name ?? "",
      mode,
      archived: meta?.isArchived ?? false,
      coveredAyahs: covered,
      repeatedAyahs: repeated,
      totalPlays: total,
      listenedSec: Math.max(Number(row.listenedSec) || 0, 0),
      firstAt: positiveOrNull(row.firstAt) ?? 0,
      lastAt: positiveOrNull(row.lastAt) ?? 0,
    };
  });
  presetRows.sort((a, b) =>
    b.coveredAyahs - a.coveredAyahs ||
    b.totalPlays - a.totalPlays ||
    (a.name < b.name ? -1 : a.name > b.name ? 1 : 0)
  );

  return {
    totalAyahs: TOTAL_AYAHS,
    coveredAyahs,
    repeatedAyahs,
    totalPlays,
    listenedSec,
    maxPlays,
    khatms,
    extraPlays,
    buckets,
    surahs,
    juz,
    presets: presetRows,
    topRepeated,
    firstAt,
    lastAt,
  };
};
