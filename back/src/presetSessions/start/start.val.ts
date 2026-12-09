import { boolean, enums, number, object, optional, string } from "lesan";
import { selectStruct } from "../../../mod.ts";

/**
 * Opens a sitting. `clientId` is minted by the device, so a retried start after a lost
 * response returns the same row instead of opening a second sitting.
 *
 * The mode and the sound are **optional** (plan 05 BD14): an older build omits them, and
 * rejecting its start would strand the sitting in `pending` forever. The act fills any absent
 * value from the model default, which is exactly what an untouched device would send.
 */
export const startValidator = () =>
  object({
    set: object({
      clientId: string(),
      /** The preset being played, by the client id the device knows. */
      presetClientId: optional(string()),
      /** Snapshot of its name, so history survives the preset being archived. */
      presetName: string(),
      startedAt: number(),
      surah: number(),
      ayah: number(),
      page: optional(number()),
      reciterKey: optional(string()),
      reciterName: optional(string()),
      speed: optional(number()),
      /** `automatic` | `manual` — the pattern's kind at start (BD3). */
      mode: optional(enums(["automatic", "manual"])),
      /** The sound it was heard in (BD4/BD5) — snapshot, stored as sent. */
      ambientTone: optional(string()),
      ambientLevel: optional(number()),
      volume: optional(number()),
      enhancerEnabled: optional(boolean()),
      enhancerBoostDb: optional(number()),
      enhancerBassDb: optional(number()),
      enhancerTrebleDb: optional(number()),
    }),
    get: optional(selectStruct("presetSession", 2)),
  });
