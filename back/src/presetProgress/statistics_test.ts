import { assertEquals } from "jsr:@std/assert@^1";
import { globalAyahOf, TOTAL_AYAHS } from "../../content/quranIndex.ts";
import {
  foldStatistics,
  type PerAyahAggregate,
  type PerPresetAggregate,
  type PresetMeta,
} from "./statistics.ts";

interface RawRow {
  presetId: string;
  surah: number;
  ayah: number;
  plays: number;
}

const aggregate = (rows: RawRow[]) => {
  const perAyahMap = new Map<number, {
    plays: number;
    listenedSec: number;
    firstAt: number | null;
    lastAt: number | null;
  }>();
  const perPresetMap = new Map<string, {
    clientId: string;
    coveredAyahs: number;
    repeatedAyahs: number;
    totalPlays: number;
    listenedSec: number;
    firstAt: number | null;
    lastAt: number | null;
  }>();

  for (const row of rows) {
    const global = globalAyahOf(row.surah, row.ayah);
    if (global === undefined) continue;
    const rowPlays = Math.max(row.plays, 1);
    const rowListened = 40 * row.plays;
    const firstAt = 1_700_000_000_000 + global * 1_000;
    const lastAt = 1_700_500_000_000 + global * 1_000;

    const ayah = perAyahMap.get(global) ?? {
      plays: 0,
      listenedSec: 0,
      firstAt: null,
      lastAt: null,
    };
    ayah.plays += rowPlays;
    ayah.listenedSec += rowListened;
    ayah.firstAt = ayah.firstAt === null
      ? firstAt
      : Math.min(ayah.firstAt, firstAt);
    ayah.lastAt = ayah.lastAt === null ? lastAt : Math.max(ayah.lastAt, lastAt);
    perAyahMap.set(global, ayah);

    const preset = perPresetMap.get(row.presetId) ?? {
      clientId: row.presetId,
      coveredAyahs: 0,
      repeatedAyahs: 0,
      totalPlays: 0,
      listenedSec: 0,
      firstAt: null,
      lastAt: null,
    };
    preset.coveredAyahs += 1;
    if (rowPlays >= 2) preset.repeatedAyahs += 1;
    preset.totalPlays += rowPlays;
    preset.listenedSec += rowListened;
    preset.firstAt = preset.firstAt === null
      ? firstAt
      : Math.min(preset.firstAt, firstAt);
    preset.lastAt = preset.lastAt === null
      ? lastAt
      : Math.max(preset.lastAt, lastAt);
    perPresetMap.set(row.presetId, preset);
  }

  return {
    perAyah: [...perAyahMap.entries()].map(([global, value]) => ({
      _id: global,
      ...value,
    })) as PerAyahAggregate[],
    perPreset: [...perPresetMap.entries()].map(([id, value]) => ({
      _id: id,
      ...value,
    })) as PerPresetAggregate[],
  };
};

const fixtureRows = (): RawRow[] => {
  const rows: RawRow[] = [];
  for (let ayah = 1; ayah <= 7; ayah++) {
    rows.push({ presetId: "tahajjud", surah: 1, ayah, plays: 2 });
    rows.push({ presetId: "review", surah: 1, ayah, plays: 3 });
  }
  for (let ayah = 1; ayah <= 141; ayah++) {
    rows.push({ presetId: "tahajjud", surah: 2, ayah, plays: 1 });
  }
  for (let ayah = 1; ayah <= 10; ayah++) {
    rows.push({ presetId: "review", surah: 2, ayah, plays: 1 });
  }
  for (let ayah = 1; ayah <= 20; ayah++) {
    rows.push({ presetId: "review", surah: 36, ayah, plays: 3 });
  }
  for (let ayah = 1; ayah <= 13; ayah++) {
    rows.push({ presetId: "review", surah: 55, ayah, plays: 1 });
  }
  for (let ayah = 1; ayah <= 5; ayah++) {
    rows.push({ presetId: "old", surah: 67, ayah, plays: 4 });
  }
  return rows;
};

const fixturePresets: PresetMeta[] = [
  {
    _id: "tahajjud",
    clientId: "tahajjud",
    name: "تهجد",
    mode: "automatic",
    isArchived: false,
  },
  {
    _id: "review",
    clientId: "review",
    name: "مرور",
    mode: "automatic",
    isArchived: false,
  },
  {
    _id: "old",
    clientId: "old",
    name: "عادت کهنه",
    mode: "automatic",
    isArchived: true,
  },
  {
    _id: "hifz",
    clientId: "hifz",
    name: "حفظ صفحه",
    mode: "manual",
    isArchived: false,
  },
];

Deno.test("foldStatistics - reference fixture matches PresetStatisticsCalculator", () => {
  const { perAyah, perPreset } = aggregate(fixtureRows());
  const stats = foldStatistics(perAyah, perPreset, fixturePresets);

  assertEquals(stats.totalAyahs, 6236);
  assertEquals(stats.coveredAyahs, 186);
  assertEquals(stats.repeatedAyahs, 42);
  assertEquals(stats.totalPlays, 279);
  assertEquals(stats.listenedSec, 11_160);
  assertEquals(stats.maxPlays, 5);
  assertEquals(stats.khatms, 0);
  assertEquals(stats.extraPlays, 93);

  assertEquals(stats.buckets, [
    { tier: "once", ayahs: 144 },
    { tier: "twice", ayahs: 10 },
    { tier: "thrice", ayahs: 20 },
    { tier: "many", ayahs: 12 },
  ]);

  assertEquals(stats.surahs.length, 114);
  assertEquals(stats.surahs[0], {
    surah: 1,
    ayahCount: 7,
    coveredAyahs: 7,
    repeatedAyahs: 7,
    totalPlays: 35,
    maxPlays: 5,
    listenedSec: 1400,
  });
  assertEquals(stats.surahs[1], {
    surah: 2,
    ayahCount: 286,
    coveredAyahs: 141,
    repeatedAyahs: 10,
    totalPlays: 151,
    maxPlays: 2,
    listenedSec: 6040,
  });
  assertEquals(stats.surahs[35], {
    surah: 36,
    ayahCount: 83,
    coveredAyahs: 20,
    repeatedAyahs: 20,
    totalPlays: 60,
    maxPlays: 3,
    listenedSec: 2400,
  });
  assertEquals(stats.surahs[54], {
    surah: 55,
    ayahCount: 78,
    coveredAyahs: 13,
    repeatedAyahs: 0,
    totalPlays: 13,
    maxPlays: 1,
    listenedSec: 520,
  });
  assertEquals(stats.surahs[66], {
    surah: 67,
    ayahCount: 30,
    coveredAyahs: 5,
    repeatedAyahs: 5,
    totalPlays: 20,
    maxPlays: 4,
    listenedSec: 800,
  });
  assertEquals(
    stats.surahs.filter((row) => row.coveredAyahs >= row.ayahCount).length,
    1,
  );

  assertEquals(stats.juz.length, 30);
  assertEquals(stats.juz[0], {
    juz: 1,
    ayahCount: 148,
    coveredAyahs: 148,
    repeatedAyahs: 17,
    totalPlays: 186,
  });
  assertEquals(stats.juz[28], {
    juz: 29,
    ayahCount: 431,
    coveredAyahs: 5,
    repeatedAyahs: 5,
    totalPlays: 20,
  });
  assertEquals(
    stats.juz.filter((row) => row.coveredAyahs >= row.ayahCount).length,
    1,
  );

  assertEquals(stats.topRepeated.length, 8);
  assertEquals(
    stats.topRepeated.slice(0, 7).map((row) => ({
      globalAyah: row.globalAyah,
      surah: row.surah,
      ayah: row.ayah,
      plays: row.plays,
    })),
    [1, 2, 3, 4, 5, 6, 7].map((globalAyah) => ({
      globalAyah,
      surah: 1,
      ayah: globalAyah,
      plays: 5,
    })),
  );
  assertEquals(stats.topRepeated[7], {
    globalAyah: globalAyahOf(67, 1)!,
    surah: 67,
    ayah: 1,
    plays: 4,
  });

  assertEquals(stats.presets.map((row) => row.clientId), [
    "tahajjud",
    "review",
    "old",
  ]);
  assertEquals(stats.presets[0], {
    clientId: "tahajjud",
    name: "تهجد",
    mode: "automatic",
    archived: false,
    coveredAyahs: 148,
    repeatedAyahs: 7,
    totalPlays: 155,
    listenedSec: 6200,
    firstAt: 1_700_000_001_000,
    lastAt: 1_700_500_000_000 + globalAyahOf(2, 141)! * 1_000,
  });
  assertEquals(stats.presets[1], {
    clientId: "review",
    name: "مرور",
    mode: "automatic",
    archived: false,
    coveredAyahs: 50,
    repeatedAyahs: 27,
    totalPlays: 104,
    listenedSec: 4160,
    firstAt: 1_700_000_001_000,
    lastAt: 1_700_500_000_000 + globalAyahOf(55, 13)! * 1_000,
  });
  assertEquals(stats.presets[2], {
    clientId: "old",
    name: "عادت کهنه",
    mode: "automatic",
    archived: true,
    coveredAyahs: 5,
    repeatedAyahs: 5,
    totalPlays: 20,
    listenedSec: 800,
    firstAt: 1_700_000_000_000 + globalAyahOf(67, 1)! * 1_000,
    lastAt: 1_700_500_000_000 + globalAyahOf(67, 5)! * 1_000,
  });

  assertEquals(stats.firstAt, 1_700_000_001_000);
  assertEquals(
    stats.lastAt,
    1_700_500_000_000 + globalAyahOf(67, 5)! * 1_000,
  );
});

Deno.test("foldStatistics - empty ledger returns the empty shape", () => {
  const stats = foldStatistics([], [], []);

  assertEquals(stats.totalAyahs, 6236);
  assertEquals(stats.coveredAyahs, 0);
  assertEquals(stats.repeatedAyahs, 0);
  assertEquals(stats.totalPlays, 0);
  assertEquals(stats.listenedSec, 0);
  assertEquals(stats.maxPlays, 0);
  assertEquals(stats.khatms, 0);
  assertEquals(stats.extraPlays, 0);
  assertEquals(stats.buckets, [
    { tier: "once", ayahs: 0 },
    { tier: "twice", ayahs: 0 },
    { tier: "thrice", ayahs: 0 },
    { tier: "many", ayahs: 0 },
  ]);
  assertEquals(stats.surahs.length, 114);
  assertEquals(
    stats.surahs.every((row) =>
      row.coveredAyahs === 0 && row.repeatedAyahs === 0 &&
      row.totalPlays === 0 && row.maxPlays === 0 && row.listenedSec === 0
    ),
    true,
  );
  assertEquals(stats.juz.length, 30);
  assertEquals(
    stats.juz.every((row) =>
      row.coveredAyahs === 0 && row.repeatedAyahs === 0 && row.totalPlays === 0
    ),
    true,
  );
  assertEquals(stats.presets, []);
  assertEquals(stats.topRepeated, []);
  assertEquals(stats.firstAt, null);
  assertEquals(stats.lastAt, null);
});

const fullQuran = (overrides: Record<number, number> = {}) => {
  const perAyah: PerAyahAggregate[] = Array.from(
    { length: TOTAL_AYAHS },
    (_, index) => {
      const global = index + 1;
      const plays = overrides[global] ?? 1;
      return {
        _id: global,
        plays,
        listenedSec: 10 * plays,
        firstAt: 1_000,
        lastAt: 2_000,
      };
    },
  );
  const totalPlays = perAyah.reduce((sum, row) => sum + row.plays, 0);
  const repeatedAyahs = perAyah.filter((row) => row.plays >= 2).length;
  const perPreset: PerPresetAggregate[] = [{
    _id: "p",
    clientId: "p",
    coveredAyahs: TOTAL_AYAHS,
    repeatedAyahs,
    totalPlays,
    listenedSec: 10 * totalPlays,
    firstAt: 1_000,
    lastAt: 2_000,
  }];
  const presets: PresetMeta[] = [{
    _id: "p",
    clientId: "p",
    name: "P",
    mode: "automatic",
    isArchived: false,
  }];
  return { perAyah, perPreset, presets };
};

Deno.test("foldStatistics - full Quran once is one khatm", () => {
  const { perAyah, perPreset, presets } = fullQuran();
  const stats = foldStatistics(perAyah, perPreset, presets);

  assertEquals(stats.coveredAyahs, 6236);
  assertEquals(stats.repeatedAyahs, 0);
  assertEquals(stats.totalPlays, 6236);
  assertEquals(stats.extraPlays, 0);
  assertEquals(stats.maxPlays, 1);
  assertEquals(stats.khatms, 1);
  assertEquals(stats.buckets[0], { tier: "once", ayahs: 6236 });
  assertEquals(
    stats.surahs.every((row) => row.coveredAyahs === row.ayahCount),
    true,
  );
  assertEquals(
    stats.juz.every((row) => row.coveredAyahs === row.ayahCount),
    true,
  );
  assertEquals(stats.presets[0].coveredAyahs, 6236);
});

Deno.test("foldStatistics - one ayah read five times still has one khatm", () => {
  const { perAyah, perPreset, presets } = fullQuran({ 1: 5 });
  const stats = foldStatistics(perAyah, perPreset, presets);

  assertEquals(stats.coveredAyahs, 6236);
  assertEquals(stats.repeatedAyahs, 1);
  assertEquals(stats.totalPlays, 6240);
  assertEquals(stats.extraPlays, 4);
  assertEquals(stats.maxPlays, 5);
  assertEquals(stats.khatms, 1);
  assertEquals(stats.buckets, [
    { tier: "once", ayahs: 6235 },
    { tier: "twice", ayahs: 0 },
    { tier: "thrice", ayahs: 0 },
    { tier: "many", ayahs: 1 },
  ]);
  assertEquals(stats.topRepeated, [{
    globalAyah: 1,
    surah: 1,
    ayah: 1,
    plays: 5,
  }]);
});

Deno.test("foldStatistics - legacy plays 0 row counts once", () => {
  const stats = foldStatistics(
    [{ _id: 1, plays: 0, listenedSec: 0, firstAt: 0, lastAt: 0 }],
    [{
      _id: "p",
      clientId: "p",
      coveredAyahs: 1,
      repeatedAyahs: 0,
      totalPlays: 0,
      listenedSec: 0,
      firstAt: 0,
      lastAt: 0,
    }],
    [{
      _id: "p",
      clientId: "p",
      name: "P",
      mode: "automatic",
      isArchived: false,
    }],
  );

  assertEquals(stats.coveredAyahs, 1);
  assertEquals(stats.repeatedAyahs, 0);
  assertEquals(stats.totalPlays, 1);
  assertEquals(stats.maxPlays, 1);
  assertEquals(stats.buckets[0], { tier: "once", ayahs: 1 });
  assertEquals(stats.presets[0].totalPlays, 1);
  assertEquals(stats.firstAt, null);
  assertEquals(stats.lastAt, null);
});

Deno.test("foldStatistics - out-of-range rows are ignored", () => {
  const stats = foldStatistics(
    [
      { _id: 0, plays: 5, listenedSec: 50, firstAt: 1, lastAt: 2 },
      { _id: 6237, plays: 5, listenedSec: 50, firstAt: 1, lastAt: 2 },
      { _id: 1, plays: 1, listenedSec: 10, firstAt: 100, lastAt: 200 },
    ],
    [{
      _id: "p",
      clientId: "p",
      coveredAyahs: 1,
      repeatedAyahs: 0,
      totalPlays: 1,
      listenedSec: 10,
      firstAt: 100,
      lastAt: 200,
    }],
    [{
      _id: "p",
      clientId: "p",
      name: "P",
      mode: "automatic",
      isArchived: false,
    }],
  );

  assertEquals(stats.coveredAyahs, 1);
  assertEquals(stats.totalPlays, 1);
  assertEquals(stats.listenedSec, 10);
  assertEquals(stats.maxPlays, 1);
  assertEquals(stats.firstAt, 100);
  assertEquals(stats.lastAt, 200);
});

Deno.test("foldStatistics - a row whose preset document is missing keeps its coverage", () => {
  const stats = foldStatistics(
    [{ _id: 1, plays: 2, listenedSec: 20, firstAt: 100, lastAt: 200 }],
    [{
      _id: "missing",
      clientId: "ghost",
      coveredAyahs: 1,
      repeatedAyahs: 1,
      totalPlays: 2,
      listenedSec: 20,
      firstAt: 100,
      lastAt: 200,
    }],
    [],
  );

  assertEquals(stats.presets, [{
    clientId: "ghost",
    name: "",
    mode: "automatic",
    archived: false,
    coveredAyahs: 1,
    repeatedAyahs: 1,
    totalPlays: 2,
    listenedSec: 20,
    firstAt: 100,
    lastAt: 200,
  }]);
});
