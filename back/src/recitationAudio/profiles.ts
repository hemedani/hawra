import type { ManifestScopeInput } from "../recitationEditions/buildManifest.ts";
import type { EditionDescriptor } from "./edition.ts";

/**
 * What a bootstrap run covers, and which editions it is allowed to touch.
 *
 * Pure on purpose — no `mod.ts`, no database, no network — because these two decisions are the ones
 * worth pinning with a test. A profile that silently widened to "the whole Quran" would turn a
 * development run into a 25 GB pull, which is the same class of mistake `scope.ts` guards against for
 * a single edition.
 */

export type BootstrapProfile = "dev" | "full";

/**
 * Mushaf pages 1–5 of the Madani 604-page layout are Al-Fatiha plus Al-Baqarah 1–29, i.e. the verse
 * range below. This is the content scope pinned by the root `AGENTS.md` (invariant 8), restated here
 * as an explicit range because `content/quranIndex.ts` carries surah/juz structure but **no page
 * index** — there is nothing to ask for "page 5" of.
 */
export const DEV_PAGE_RANGE: ManifestScopeInput = {
  scope: "range",
  fromSurah: 1,
  fromAyah: 1,
  toSurah: 2,
  toAyah: 29,
};

/** 1:1 through 114:6 — all 6236 ayahs. */
export const FULL_RANGE: ManifestScopeInput = {
  scope: "range",
  fromSurah: 1,
  fromAyah: 1,
  toSurah: 114,
  toAyah: 6,
};

export const PROFILE_LABELS: Record<BootstrapProfile, string> = {
  dev: "dev — mushaf pages 1–5 (1:1–2:29)",
  full: "full — the whole Quran (1:1–114:6)",
};

/** Resolves a profile name to a scope. Unknown names throw instead of defaulting. */
export const profileScope = (profile: string): ManifestScopeInput => {
  switch (profile) {
    case "dev":
      return DEV_PAGE_RANGE;
    case "full":
      return FULL_RANGE;
    default:
      throw new Error(
        `--profile=${profile}: expected "dev" (pages 1–5) or "full" (the whole Quran)`,
      );
  }
};

/**
 * Whether the bootstrap may fetch this edition.
 *
 * Two conditions, both load-bearing:
 * - **`ayah` granularity only.** The owner's scope for plan 02 is the verse-by-verse section; a juz or
 *   surah file is not a smaller version of an ayah file, it is a different artifact.
 * - **`verified` availability only.** `mirrorFiles` would happily fetch a `blocked` URL and write the
 *   HTML error page's bytes if `looksLikeMp3` let it through. Refusing here is the cheaper guarantee.
 */
export const isBootstrappable = (edition: EditionDescriptor): boolean =>
  edition.granularity === "ayah" && edition.availability === "verified";

/**
 * Narrows a candidate list to explicit edition keys.
 *
 * An unknown key throws rather than being ignored: a typo in `--editions` that quietly selected
 * nothing would report a clean run over zero editions, which is the most misleading success available.
 * The returned order follows the input list, not the filter, so editions keep their catalogue order.
 */
export const selectEditions = <T extends { key: string }>(
  editions: readonly T[],
  wanted?: readonly string[],
): T[] => {
  if (!wanted || wanted.length === 0) return [...editions];
  const missing = wanted.filter((key) => !editions.some((e) => e.key === key));
  if (missing.length > 0) {
    throw new Error(
      `unknown edition key(s): ${
        missing.join(", ")
      } — run \`deno task seed\` first`,
    );
  }
  return editions.filter((edition) => wanted.includes(edition.key));
};

/** Parses a comma-separated `--editions=` value into a trimmed, de-duplicated list. */
export const parseEditionFilter = (raw?: string): string[] | undefined => {
  if (!raw) return undefined;
  const keys = [
    ...new Set(raw.split(",").map((key) => key.trim()).filter(Boolean)),
  ];
  if (keys.length === 0) {
    throw new Error("--editions= given with no keys");
  }
  return keys;
};
