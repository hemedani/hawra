import { assertEquals } from "jsr:@std/assert@^1";
import { buildManifest } from "../recitationEditions/buildManifest.ts";
import { publicPathOf } from "../recitationAudio/paths.ts";
import {
  ESTIMATED_BYTES_PER_AYAH,
  FALLBACK_TEMPLATES,
  MEDIA_EDITIONS,
  RECITATION_EDITIONS,
  RECITERS,
  RETIRED_MEDIA_EDITIONS,
  RETIRED_RECITATION_EDITIONS,
} from "./sources.ts";

/**
 * Structural invariants of the source registry.
 *
 * These tables are the only data in the backend that no act validates: `seed.ts` writes whatever is
 * in them, and `buildManifest` only discovers a bad template at fetch time — thousands of downloads
 * later, on a device. So the cheap checks that would have caught a mistake live here instead, and run
 * on every `deno test`.
 */

const ALL_EDITION_KEYS = [
  ...RECITATION_EDITIONS.map((edition) => edition.key),
  ...MEDIA_EDITIONS.map((edition) => edition.key),
];

Deno.test("sources - every key is unique", () => {
  // `resolveEditionDescriptor` tries recitation first and then media. Two rows sharing a key would
  // make the mirror write one edition's files under the other's directory.
  assertEquals(new Set(ALL_EDITION_KEYS).size, ALL_EDITION_KEYS.length);
  assertEquals(
    new Set(RECITERS.map((reciter) => reciter.key)).size,
    RECITERS.length,
  );
});

Deno.test("sources - every edition points at a reciter that exists", () => {
  const keys = new Set(RECITERS.map((reciter) => reciter.key));
  const orphans = RECITATION_EDITIONS.filter((edition) =>
    !keys.has(edition.reciterKey)
  ).map((edition) => edition.key);
  assertEquals(orphans, []);
});

Deno.test("sources - an ayah edition's template carries an ayah placeholder", () => {
  // `buildManifest` throws at manifest time when this is missing. Finding it here is the difference
  // between a red test and a device that fails mid-download.
  const bad = RECITATION_EDITIONS.filter((edition) =>
    edition.granularity === "ayah" && !edition.urlTemplate.includes("{ayah}") &&
    !edition.urlTemplate.includes("{ayah3}")
  ).map((edition) => edition.key);
  assertEquals(bad, []);

  const badMedia = MEDIA_EDITIONS.filter((edition) =>
    edition.granularity === "ayah" && !edition.urlTemplate.includes("{ayah}") &&
    !edition.urlTemplate.includes("{ayah3}")
  ).map((edition) => edition.key);
  assertEquals(badMedia, []);
});

Deno.test("sources - an ayah edition claims 6236 files, no other count", () => {
  const wrong = [...RECITATION_EDITIONS, ...MEDIA_EDITIONS].filter((edition) =>
    edition.granularity === "ayah" && edition.totalFiles !== 6236
  ).map((edition) => edition.key);
  assertEquals(wrong, []);
});

Deno.test("sources - the KetabMobin archive is addressed by padded in-surah numbers", () => {
  const mobin = [...RECITATION_EDITIONS, ...MEDIA_EDITIONS].filter((edition) =>
    edition.urlTemplate.includes("asset.nasimrezvan.com")
  );
  assertEquals(mobin.length, 13);
  const wrong = mobin.filter((edition) =>
    !edition.urlTemplate.includes("/{surah3}{ayah3}.mp3")
  ).map((edition) => edition.key);
  assertEquals(wrong, []);
});

Deno.test("sources - at most one default media edition per content type per text", () => {
  // `chooseMediaEdition` (mobile) takes the first default among the text-matched editions. Two
  // defaults for the same `textKey` makes the app's choice depend on Mongo's return order.
  const seen = new Map<string, number>();
  for (const edition of MEDIA_EDITIONS) {
    if (!edition.isDefault) continue;
    const slot = `${edition.contentType}|${edition.textKey ?? ""}`;
    seen.set(slot, (seen.get(slot) ?? 0) + 1);
  }
  const duplicated = [...seen].filter(([, count]) => count > 1).map(([slot]) =>
    slot
  );
  assertEquals(duplicated, []);
});

Deno.test("sources - a retired key is never also an active one", () => {
  const retired = [...RETIRED_RECITATION_EDITIONS, ...RETIRED_MEDIA_EDITIONS];
  const resurrected = retired.filter((key) => ALL_EDITION_KEYS.includes(key));
  assertEquals(resurrected, []);
});

Deno.test("sources - plan 02 leaves nothing but verse-by-verse recitation", () => {
  const notAyah = RECITATION_EDITIONS.filter((e) => e.granularity !== "ayah")
    .map((e) => e.key);
  assertEquals(notAyah, []);
});

Deno.test("sources - size estimates name real editions", () => {
  const stale = Object.keys(ESTIMATED_BYTES_PER_AYAH).filter((key) =>
    !ALL_EDITION_KEYS.includes(key)
  );
  assertEquals(stale, []);
});

Deno.test("sources - a guya mirrorTemplate is exactly where the mirror writes", () => {
  // The cross-check that matters. `buildManifest` decides the on-disk path and `publicPathOf` decides
  // the URL it is served at; the client streams a media edition from `mirrorTemplate`. If those three
  // disagree, the app requests a path the bootstrap never wrote — a 404 for a file the server holds.
  // Deriving the expected value from the real functions (rather than restating the pattern) is what
  // makes this fail when the layout changes, instead of agreeing with itself.
  const mismatches: string[] = [];
  for (const edition of MEDIA_EDITIONS) {
    if (edition.mirrorTemplate === undefined) continue;
    const [file] = buildManifest(
      {
        key: edition.key,
        granularity: edition.granularity,
        urlTemplate: edition.urlTemplate,
        fileExtension: edition.fileExtension,
      },
      [{ surah: 2, ayah: 5, globalAyah: 262 }],
    );
    const expected = publicPathOf(file.relativePath);
    const filled = edition.mirrorTemplate
      .replace("{surah3}", "002")
      .replace("{ayah3}", "005");
    if (filled !== expected) {
      mismatches.push(`${edition.key}: ${filled} != ${expected}`);
    }
  }
  assertEquals(mismatches, []);
});

Deno.test("sources - every reciter with a verified edition has exactly one default", () => {
  const verified = RECITATION_EDITIONS.filter((e) =>
    e.availability === "verified"
  );
  const byReciter = new Map<string, number>();
  for (const edition of verified) {
    if (!edition.isDefault) continue;
    byReciter.set(
      edition.reciterKey,
      (byReciter.get(edition.reciterKey) ?? 0) + 1,
    );
  }
  const recitersWithEditions = new Set(verified.map((e) => e.reciterKey));
  const missing = [...recitersWithEditions].filter((key) =>
    (byReciter.get(key) ?? 0) !== 1
  );
  assertEquals(missing, []);
});

// ---- plan 04: upstream fallback chains -------------------------------------------------

const ALL_EDITIONS = [...RECITATION_EDITIONS, ...MEDIA_EDITIONS];
const urlTemplateByKey = new Map(
  ALL_EDITIONS.map((e) => [e.key, e.urlTemplate]),
);

Deno.test("fallbacks - every key names a real edition", () => {
  const orphans = Object.keys(FALLBACK_TEMPLATES).filter((key) =>
    !ALL_EDITION_KEYS.includes(key)
  );
  assertEquals(orphans, []);
});

Deno.test("fallbacks - never a mirror path", () => {
  // A `/uploads/...` fallback points straight back at the server that just failed. It would consume
  // a retry and change nothing, while making the chain look longer than it is.
  const mirrored = Object.entries(FALLBACK_TEMPLATES).flatMap(([key, list]) =>
    list.filter((t) => t.startsWith("/")).map((t) => `${key} -> ${t}`)
  );
  assertEquals(mirrored, []);
});

Deno.test("fallbacks - never the edition's own urlTemplate", () => {
  // Step two of the client's chain is already `urlTemplate`; repeating it here burns a request on a
  // URL that was just tried.
  const self = Object.entries(FALLBACK_TEMPLATES).flatMap(([key, list]) =>
    list
      .filter((t) => t === urlTemplateByKey.get(key))
      .map((t) => `${key} -> ${t}`)
  );
  assertEquals(self, []);
});

Deno.test("fallbacks - every template carries a verse placeholder", () => {
  // `buildManifest` fills these; a fallback without one resolves to a literal `{ayah3}` and 404s
  // during the one situation (a dead origin) where the app is already degraded.
  const bad = Object.entries(FALLBACK_TEMPLATES).flatMap(([key, list]) =>
    list
      .filter((t) => !t.includes("{ayah}") && !t.includes("{ayah3}"))
      .map((t) => `${key} -> ${t}`)
  );
  assertEquals(bad, []);
});

Deno.test("fallbacks - only archives these plans actually verified", () => {
  const allowed = [
    "https://cdn.islamic.network/quran/audio/",
    "https://asset.nasimrezvan.com/data/",
    "https://apiquran.inoor.ir/File/Sound/Recitation/",
  ];
  const unknown = Object.values(FALLBACK_TEMPLATES).flat().filter(
    (t) => !allowed.some((host) => t.startsWith(host)),
  );
  assertEquals([...new Set(unknown)], []);
});

Deno.test("fallbacks - a chain never crosses into a non-substitutable style", () => {
  // tartil and murattal are one measured recitation under two archive conventions; mujawwad, tahqig,
  // tahdir and muallim are different performances and must not stand in for anything.
  const styleByKey = new Map(
    RECITATION_EDITIONS.map((e) => [e.key, e.style]),
  );
  const CLASS = new Set(["murattal", "tartil"]);
  const offenders: string[] = [];
  for (const [key, list] of Object.entries(FALLBACK_TEMPLATES)) {
    const from = styleByKey.get(key);
    if (from === undefined) continue; // media edition (guya): judged by translation, not style
    for (const template of list) {
      const owner = ALL_EDITIONS.find((e) =>
        e.urlTemplate === template && styleByKey.has(e.key)
      );
      if (!owner) continue;
      const to = styleByKey.get(owner.key)!;
      const compatible = from === to ||
        (CLASS.has(from) && CLASS.has(to));
      if (!compatible) {
        offenders.push(`${key} (${from}) -> ${owner.key} (${to})`);
      }
    }
  }
  assertEquals(offenders, []);
});

Deno.test("fallbacks - chains are symmetric where both sides exist", () => {
  // If A names B as a fallback, B should name A. An asymmetric chain means one edition can degrade
  // and its twin cannot, which is a data-entry bug rather than a design choice.
  const byTemplate = new Map<string, string[]>();
  for (const e of ALL_EDITIONS) {
    byTemplate.set(e.urlTemplate, e.key ? [e.key] : []);
  }
  const asymmetric: string[] = [];
  for (const [key, list] of Object.entries(FALLBACK_TEMPLATES)) {
    const self = urlTemplateByKey.get(key);
    for (const template of list) {
      const partner = ALL_EDITIONS.find((e) => e.urlTemplate === template);
      if (!partner) continue;
      const back = FALLBACK_TEMPLATES[partner.key] ?? [];
      if (self && !back.includes(self)) {
        asymmetric.push(`${key} -> ${partner.key}`);
      }
    }
  }
  assertEquals(asymmetric, []);
});
