import { assertEquals, assertThrows } from "jsr:@std/assert@^1";
import {
  isBootstrappable,
  LITE_EDITIONS,
  parseEditionFilter,
  profileScope,
  restrictToProfile,
  selectEditions,
} from "./profiles.ts";
import { MEDIA_EDITIONS, RECITATION_EDITIONS } from "../catalogue/sources.ts";

/**
 * The two decisions the bootstrap makes before it touches a network socket: how wide the scope is,
 * and which editions are allowed in it. Both are pure, so both are pinned here without Mongo.
 */

const descriptor = (
  key: string,
  granularity: "ayah" | "surah" | "juz",
  availability: "verified" | "unverified" | "blocked",
) => ({
  key,
  granularity,
  availability,
  urlTemplate: `https://example.invalid/${key}.mp3`,
  fileExtension: "mp3",
  source: "recitation" as const,
});

Deno.test("profileScope - dev is mushaf pages 1-5, i.e. 1:1 through 2:29", () => {
  assertEquals(profileScope("dev"), {
    scope: "range",
    fromSurah: 1,
    fromAyah: 1,
    toSurah: 2,
    toAyah: 29,
  });
});

Deno.test("profileScope - full is the whole Quran", () => {
  assertEquals(profileScope("full"), {
    scope: "range",
    fromSurah: 1,
    fromAyah: 1,
    toSurah: 114,
    toAyah: 6,
  });
});

Deno.test("profileScope - lite is also the whole Quran (a narrower edition set, not a narrower range)", () => {
  assertEquals(profileScope("lite"), profileScope("full"));
  assertEquals(profileScope("selected"), profileScope("full"));
});

Deno.test("profileScope - an unknown profile throws instead of widening", () => {
  // The failure mode this guards is a typo (`--profile=fulll`, `--profile=all`) silently falling back
  // to "everything" on a 25 GB source set.
  assertThrows(
    () => profileScope("everything"),
    Error,
    'expected "dev" (pages 1–5), "lite"',
  );
});

Deno.test("restrictToProfile - lite keeps exactly the four core editions", () => {
  const list = [
    descriptor("shakernejad-murattal-ayah-1014", "ayah", "verified"),
    descriptor("parhizgar-murattal-ayah-48", "ayah", "verified"),
    descriptor("minshawi-murattal-ayah-128", "ayah", "verified"),
    descriptor("maleki-guya-ayah-mobin", "ayah", "verified"),
    descriptor("ansarian-guya-ayah-mobin", "ayah", "verified"),
  ];
  assertEquals(
    restrictToProfile("lite", list).map((e) => e.key),
    [
      "shakernejad-murattal-ayah-1014",
      "minshawi-murattal-ayah-128",
      "maleki-guya-ayah-mobin",
      "ansarian-guya-ayah-mobin",
    ],
  );
  // dev/full keep the list untouched.
  assertEquals(restrictToProfile("full", list).length, 5);
  assertEquals(restrictToProfile("dev", list).length, 5);
});

Deno.test("restrictToProfile - a lite edition missing from the catalogue throws", () => {
  assertThrows(
    () => restrictToProfile("lite", [descriptor("a", "ayah", "verified")]),
    Error,
    "lite profile: edition(s) missing from the catalogue",
  );
});

Deno.test("LITE_EDITIONS - every key is a seeded, verified ayah edition", () => {
  // A lite profile that names a retired or unverified key would fail on the VPS, not in a unit test.
  assertEquals(LITE_EDITIONS.length, 4);
  const seeded = [...RECITATION_EDITIONS, ...MEDIA_EDITIONS];
  for (const key of LITE_EDITIONS) {
    const edition = seeded.find((e) => e.key === key);
    if (!edition) {
      throw new Error(`lite edition not in catalogue seeds: ${key}`);
    }
    assertEquals(edition.granularity, "ayah", key);
    assertEquals(edition.availability, "verified", key);
  }
});

Deno.test("isBootstrappable - only verified ayah editions", () => {
  assertEquals(isBootstrappable(descriptor("a", "ayah", "verified")), true);
  assertEquals(isBootstrappable(descriptor("b", "ayah", "unverified")), false);
  assertEquals(isBootstrappable(descriptor("c", "ayah", "blocked")), false);
  // Plan 02 is verse-by-verse only: the granularity a source publishes is not negotiable.
  assertEquals(isBootstrappable(descriptor("d", "surah", "verified")), false);
  assertEquals(isBootstrappable(descriptor("e", "juz", "verified")), false);
});

Deno.test("selectEditions - no filter keeps the list and its order", () => {
  const list = [
    descriptor("a", "ayah", "verified"),
    descriptor("b", "ayah", "verified"),
  ];
  assertEquals(selectEditions(list).map((e) => e.key), ["a", "b"]);
  assertEquals(selectEditions(list, []).map((e) => e.key), ["a", "b"]);
});

Deno.test("selectEditions - a filter narrows without reordering", () => {
  const list = [
    descriptor("a", "ayah", "verified"),
    descriptor("b", "ayah", "verified"),
  ];
  assertEquals(selectEditions(list, ["b", "a"]).map((e) => e.key), ["a", "b"]);
  assertEquals(selectEditions(list, ["b"]).map((e) => e.key), ["b"]);
});

Deno.test("selectEditions - an unknown key throws rather than selecting nothing", () => {
  // A silently-empty selection would report a clean run over zero editions: the most misleading
  // success this command could produce.
  const list = [descriptor("a", "ayah", "verified")];
  assertThrows(
    () => selectEditions(list, ["parhizgar-murattal-ayah-999"]),
    Error,
    "unknown edition key(s)",
  );
});

Deno.test("parseEditionFilter - trims, de-duplicates, rejects empties", () => {
  assertEquals(parseEditionFilter(undefined), undefined);
  assertEquals(parseEditionFilter("a,b"), ["a", "b"]);
  assertEquals(parseEditionFilter(" a , a , b "), ["a", "b"]);
  assertThrows(() => parseEditionFilter(" ,, "), Error, "no keys");
});
