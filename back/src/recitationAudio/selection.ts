import {
  MEDIA_EDITIONS,
  RECITATION_EDITIONS,
  RECITERS,
} from "../catalogue/sources.ts";

/**
 * The **selector vocabulary** for `audioFile/bootstrapSelected`.
 *
 * The owner wants to bootstrap a hand-picked set from the playground, e.g.
 * `set: { fooladvand: 1 }`. Selectors are short names derived from the catalogue itself, never a
 * second hand-maintained list that can drift:
 *
 * - **Translation selectors** — one per guya `textKey` suffix: `fa.ansarian` → `ansarian`,
 *   `fa.fooladvand` → `fooladvand`, `en.pickthall` → `pickthall`. A text with two verified
 *   editions (`makarem`: mobin + inoor) selects both; use `editions: ["…"]` to pick one.
 * - **Reciter selectors** — one per reciter key: `minshawi` → every verified ayah edition of
 *   Minshawi; `shakernejad` → his single edition.
 *
 * Only `verified`, `ayah`-granularity editions are ever included — the same rule the bootstrap has
 * always enforced. A key collision between a reciter and a text suffix throws at module load
 * instead of silently picking one meaning.
 *
 * Pure: no `mod.ts`, no database, no network, so `selection_test.ts` pins the vocabulary.
 */

export interface SelectionEntry {
  key: string;
  kind: "reciter" | "translation";
  /** Catalogue edition keys this selector stands for (verified ayah editions only). */
  editionKeys: string[];
}

const isBootstrappableSeed = (edition: {
  granularity: string;
  availability: string;
}): boolean =>
  edition.granularity === "ayah" && edition.availability === "verified";

/** `fa.ansarian` → `ansarian`; a key without a language prefix stays as it is. */
export const selectorKeyOfTextKey = (textKey: string): string => {
  const dot = textKey.indexOf(".");
  return dot >= 0 ? textKey.slice(dot + 1) : textKey;
};

const buildEntries = (): SelectionEntry[] => {
  const entries: SelectionEntry[] = [];
  const seen = new Map<string, SelectionEntry>();
  const add = (entry: SelectionEntry) => {
    const clash = seen.get(entry.key);
    if (clash) {
      throw new Error(
        `selection key collision: "${entry.key}" is both a ${clash.kind} selector and a ${entry.kind} selector`,
      );
    }
    seen.set(entry.key, entry);
    entries.push(entry);
  };

  const mediaByText = new Map<string, string[]>();
  for (const media of MEDIA_EDITIONS) {
    if (!isBootstrappableSeed(media) || !media.textKey) continue;
    const key = selectorKeyOfTextKey(media.textKey);
    const list = mediaByText.get(key) ?? [];
    list.push(media.key);
    mediaByText.set(key, list);
  }
  for (const [key, editionKeys] of mediaByText) {
    add({ key, kind: "translation", editionKeys });
  }

  for (const reciter of RECITERS) {
    const editionKeys = RECITATION_EDITIONS
      .filter((edition) =>
        edition.reciterKey === reciter.key && isBootstrappableSeed(edition)
      )
      .map((edition) => edition.key);
    if (editionKeys.length > 0) {
      add({ key: reciter.key, kind: "reciter", editionKeys });
    }
  }
  return entries;
};

export const SELECTION_ENTRIES: readonly SelectionEntry[] = buildEntries();
export const SELECTION_KEYS: readonly string[] = SELECTION_ENTRIES.map(
  (entry) => entry.key,
);
export const SELECTION_BY_KEY: ReadonlyMap<string, SelectionEntry> = new Map(
  SELECTION_ENTRIES.map((entry) => [entry.key, entry]),
);

export interface SelectionFlagInput {
  /** Selector flags as sent in `set`: `{ fooladvand: 1 }`. `0` means "not selected". */
  flags?: Readonly<Record<string, number | undefined>>;
  /** Explicit catalogue edition keys (`editions: ["minshawi-murattal-ayah-mobin"]`). */
  editions?: readonly string[];
}

export interface ResolvedSelection {
  /** Selector keys switched on, in catalogue order — stored on the run for the resume call. */
  selectorKeys: string[];
  /** Resolved catalogue edition keys, de-duplicated, selectors first then explicit editions. */
  editionKeys: string[];
}

export interface AvailableEdition {
  key: string;
  granularity: string;
  availability: string;
}

/**
 * Turns selector flags + explicit edition keys into the exact edition keys to bootstrap.
 *
 * Fails loudly on every ambiguous input: an unknown selector, a selector that resolves to nothing
 * (catalogue not seeded), an unknown edition key, an edition that is not a verified ayah source,
 * or an empty selection. A silently empty selection would report a clean run over zero files.
 */
export const resolveSelection = (
  input: SelectionFlagInput,
  available: readonly AvailableEdition[],
): ResolvedSelection => {
  const bootstrappable = new Set(
    available.filter(isBootstrappableSeed).map((edition) => edition.key),
  );
  const known = new Set(available.map((edition) => edition.key));

  const selectorKeys: string[] = [];
  const editionKeys: string[] = [];
  const push = (key: string) => {
    if (!editionKeys.includes(key)) editionKeys.push(key);
  };

  // Validate every flag key first (a typo in a flag that is 0 still deserves an error).
  for (const flag of Object.keys(input.flags ?? {})) {
    if (!SELECTION_BY_KEY.has(flag)) {
      throw new Error(`unknown selection key: ${flag}`);
    }
  }
  // Walk the catalogue order, not the request's key order, so the resolved list is deterministic.
  for (const entry of SELECTION_ENTRIES) {
    if (input.flags?.[entry.key] !== 1) continue;
    const resolved = entry.editionKeys.filter((key) => bootstrappable.has(key));
    if (resolved.length === 0) {
      throw new Error(
        `selection "${entry.key}" resolves to no bootstrappable edition in the catalogue — run \`deno task seed\` first`,
      );
    }
    selectorKeys.push(entry.key);
    resolved.forEach(push);
  }

  if (input.editions && input.editions.length > 0) {
    const missing = input.editions.filter((key) => !known.has(key));
    if (missing.length > 0) {
      throw new Error(
        `unknown edition key(s): ${
          missing.join(", ")
        } — run \`deno task seed\` first`,
      );
    }
    const notBootstrappable = input.editions.filter((key) =>
      !bootstrappable.has(key)
    );
    if (notBootstrappable.length > 0) {
      throw new Error(
        `edition(s) not bootstrappable (must be verified ayah editions): ${
          notBootstrappable.join(", ")
        }`,
      );
    }
    input.editions.forEach(push);
  }

  if (editionKeys.length === 0) {
    throw new Error(
      "no audio selected — set at least one selector flag (e.g. { fooladvand: 1 }) or pass editions: [...]",
    );
  }
  return { selectorKeys, editionKeys };
};
