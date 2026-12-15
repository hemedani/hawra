import { assertEquals, assertThrows } from "jsr:@std/assert@^1";
import { MEDIA_EDITIONS, RECITATION_EDITIONS } from "../catalogue/sources.ts";
import {
  resolveSelection,
  SELECTION_ENTRIES,
  SELECTION_KEYS,
  selectorKeyOfTextKey,
} from "./selection.ts";

/**
 * The selector vocabulary behind `audioFile/bootstrapSelected` is pure, so the mapping from short
 * names (`fooladvand`, `minshawi`) to catalogue edition keys is pinned without Mongo or a network.
 */

const available = [...RECITATION_EDITIONS, ...MEDIA_EDITIONS].map((
  edition,
) => ({
  key: edition.key,
  granularity: edition.granularity,
  availability: edition.availability,
}));

Deno.test("selector keys are unique and cover the example selectors", () => {
  const keys = SELECTION_KEYS;
  assertEquals(new Set(keys).size, keys.length);
  for (
    const key of [
      "fooladvand",
      "ansarian",
      "maleki",
      "shakernejad",
      "minshawi",
    ]
  ) {
    if (!keys.includes(key)) throw new Error(`missing selector: ${key}`);
  }
  // Every entry resolves to at least one edition.
  for (const entry of SELECTION_ENTRIES) {
    if (entry.editionKeys.length === 0) {
      throw new Error(`selector ${entry.key} resolves to nothing`);
    }
  }
});

Deno.test("selectorKeyOfTextKey - strips the language prefix", () => {
  assertEquals(selectorKeyOfTextKey("fa.fooladvand"), "fooladvand");
  assertEquals(selectorKeyOfTextKey("en.pickthall"), "pickthall");
  assertEquals(selectorKeyOfTextKey("bare"), "bare");
});

Deno.test("resolveSelection - { fooladvand: 1 } selects the Fooladvand guya edition", () => {
  const resolved = resolveSelection({ flags: { fooladvand: 1 } }, available);
  assertEquals(resolved.selectorKeys, ["fooladvand"]);
  assertEquals(resolved.editionKeys, ["fooladvand-guya-ayah-mobin"]);
});

Deno.test("resolveSelection - a reciter selector selects every verified ayah edition of him", () => {
  const resolved = resolveSelection({ flags: { minshawi: 1 } }, available);
  assertEquals(resolved.selectorKeys, ["minshawi"]);
  assertEquals(resolved.editionKeys, [
    "minshawi-murattal-ayah-128",
    "minshawi-mujawwad-ayah-mobin",
    "minshawi-murattal-ayah-mobin",
    "minshawi-tahqig-ayah-inoor",
    "minshawi-tartil-ayah-inoor",
  ]);
  const single = resolveSelection({ flags: { shakernejad: 1 } }, available);
  assertEquals(single.editionKeys, ["shakernejad-murattal-ayah-1014"]);
});

Deno.test("resolveSelection - a text with two editions selects both", () => {
  const resolved = resolveSelection({ flags: { makarem: 1 } }, available);
  assertEquals(resolved.editionKeys, [
    "makarem-guya-ayah-mobin",
    "makarem-guya-ayah-inoor",
  ]);
});

Deno.test("resolveSelection - flags and explicit editions union without duplicates", () => {
  const resolved = resolveSelection(
    {
      flags: { fooladvand: 1, ansarian: 1 },
      editions: [
        "ansarian-guya-ayah-mobin",
        "minshawi-murattal-ayah-mobin",
      ],
    },
    available,
  );
  assertEquals(resolved.selectorKeys, ["ansarian", "fooladvand"]);
  assertEquals(resolved.editionKeys, [
    "ansarian-guya-ayah-mobin",
    "fooladvand-guya-ayah-mobin",
    "minshawi-murattal-ayah-mobin",
  ]);
});

Deno.test("resolveSelection - 0 flags are ignored", () => {
  const resolved = resolveSelection(
    { flags: { fooladvand: 1, maleki: 0 } },
    available,
  );
  assertEquals(resolved.editionKeys, ["fooladvand-guya-ayah-mobin"]);
});

Deno.test("resolveSelection - empty selection throws instead of a clean zero-file run", () => {
  assertThrows(
    () => resolveSelection({ flags: {} }, available),
    Error,
    "no audio selected",
  );
  assertThrows(
    () => resolveSelection({ flags: { maleki: 0 } }, available),
    Error,
    "no audio selected",
  );
});

Deno.test("resolveSelection - unknown and non-bootstrappable editions throw", () => {
  assertThrows(
    () => resolveSelection({ editions: ["not-an-edition"] }, available),
    Error,
    "unknown edition key(s)",
  );
  // Tafsir guya is seeded `unverified` — explicit selection must refuse it, not skip it silently.
  assertThrows(
    () =>
      resolveSelection({ editions: ["tafsir-guya-qaraati-ayah"] }, available),
    Error,
    "not bootstrappable",
  );
});

Deno.test("resolveSelection - unknown selector flag throws", () => {
  assertThrows(
    () => resolveSelection({ flags: { nobody: 1 } }, available),
    Error,
    "unknown selection key",
  );
});
