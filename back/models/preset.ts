import { coreApp } from "../mod.ts";
import {
  array,
  boolean,
  defaulted,
  enums,
  number,
  object,
  optional,
  type RelationDataType,
  type RelationSortOrderType,
  string,
} from "lesan";
import { createUpdateAt } from "../utils/createUpdateAt.ts";
import { user_excludes } from "./excludes.ts";

/**
 * One step of a recitation pattern.
 *
 * A step is a *verb*, not content: "play this ayah's audio", "speak this ayah's Ansarian
 * translation", "pause for a moment". The text itself is referenced by `textKey` and never
 * stored (back/AGENTS.md D2) — the device owns the translations and commentaries it bundles.
 *
 * `repeat` is what makes the owner's second example expressible: `[ayah ×2,
 * translation(fa.ansarian), ayah ×1]` is "play the verse twice, read the translation, play
 * the verse once more, then move on".
 */
export const presetStep_pure = object({
  kind: enums(["ayah", "translation", "tafsir", "silence"]),
  /**
   * Which translation/commentary to speak. `fa.ansarian`, `fa.maleki`, `al-mizan`…
   * Required for `translation`/`tafsir`, ignored otherwise. A key the device has not
   * bundled is skipped by the client, not rejected by the server.
   */
  textKey: optional(string()),
  /** How many times to run this step for one ayah. 1–10; clamped by the client. */
  repeat: defaulted(number(), 1),
  /** Playback speed for `ayah` steps. Absent = the user's current speed. */
  speed: optional(number()),
  /** Pause after this step finishes, milliseconds. */
  gapMs: defaulted(number(), 0),
  /** BCP-47 language of the spoken text, so the device can pick a TTS voice. */
  languageCode: optional(string()),
  /**
   * Preset v2 (mobile plan 03 D37): which reciter performs an `ayah` step. A reciter `key`;
   * absent = the preset's pinned voice, else the device's current one. An edition that cannot
   * recite verse-by-verse is degraded to a per-ayah voice by the client — never substituted
   * silently into a wrong-sounding queue.
   */
  reciterKey: optional(string()),
  /**
   * Preset v2: which media edition (`mediaEdition.key`) narrates a `translation`/`tafsir`
   * step. Absent = the verified edition for `textKey`, else device TTS.
   */
  audioEditionKey: optional(string()),
  /**
   * Preset v2: a `silence` step whose length is about the *tartil* of the verse itself,
   * measured by the device from the preceding recitation. `gapMs` is its fallback.
   */
  pauseFromVerse: defaulted(boolean(), false),
});

/**
 * A user's recitation **pattern** — the answer to "how do I want to listen?".
 *
 * A preset is range-independent: the same pattern applies to a page, a selection, a surah
 * or a juz. That is what lets coverage be tracked *per preset* over the whole Quran, and it
 * is why nothing here mentions a start or an end position.
 *
 * `clientId` is minted on the device so the same preset can be edited offline on two
 * devices and reconciled: the server keeps the row with the higher `updatedAtMs` (last
 * write wins) and never overwrites a newer edit with an older one.
 */
export const preset_pure = {
  /** Client-generated UUID; the idempotency key for sync. Unique + sparse. */
  clientId: optional(string()),
  name: string(),
  description: optional(string()),
  /**
   * Which kind of pattern this is (plan 05 BD1). An `automatic` pattern is an ordered `steps`
   * recipe the player runs by itself; a `manual` one is the reader reciting at their own pace,
   * with `steps` describing the page *arrangement* rather than a recipe (plan 06 BD16).
   *
   * Stored, never inferred from `steps.length === 0` (BD2): a manual pattern may legitimately
   * carry steps, and a half-built automatic one may briefly carry none.
   */
  mode: defaulted(enums(["automatic", "manual"]), "automatic"),
  /**
   * The pattern, applied to each ayah of whatever range is played. When `mode` is `manual` this
   * is the page **arrangement** (ordered translation/tafsir layers), never a recipe — see plan 06
   * BD16/BD18. The server stores it verbatim and never infers behaviour from it.
   */
  steps: defaulted(array(presetStep_pure), []),
  /**
   * The pattern's voice, a reciter `key` (`shakernejad`). For an `automatic` pattern it is the
   * run's default voice for `ayah` steps (a step's own `reciterKey` still wins); for a `manual`
   * one it is the **voice of the session**, applied to the reader's own play taps (plan 06
   * BD19). Absent = the device's current voice.
   */
  reciterKey: optional(string()),
  /** Move to the next ayah after the last step (true) or stop there (false). */
  autoAdvance: defaulted(boolean(), true),
  /** Extra pause between ayahs, milliseconds. */
  ayahGapMs: defaulted(number(), 0),
  /** Exactly one preset per user is the default; `preset/setDefault` maintains that. */
  isDefault: defaulted(boolean(), false),
  /** Archived presets keep their coverage but are not offered for playback. */
  isArchived: defaulted(boolean(), false),
  /** Incremented on every server-side edit. Informational; `updatedAtMs` decides conflicts. */
  revision: defaulted(number(), 1),
  /** Device clock of the last edit, epoch ms — the LWW comparison value. */
  updatedAtMs: defaulted(number(), 0),
  ...createUpdateAt,
};

export const preset_relations = {
  user: {
    schemaName: "user",
    type: "single" as RelationDataType,
    optional: false,
    excludes: user_excludes,
    relatedRelations: {
      // A user owns a handful of presets, so a reverse array is safe and useful.
      presets: {
        type: "multiple" as RelationDataType,
        limit: 50,
        sort: { field: "_id", order: "desc" as RelationSortOrderType },
      },
    },
  },
};

export const presets = () =>
  coreApp.odm.newModel("preset", preset_pure, preset_relations, {
    createIndex: {
      indexSpec: { clientId: 1 },
      options: { unique: true, sparse: true },
    },
  });
