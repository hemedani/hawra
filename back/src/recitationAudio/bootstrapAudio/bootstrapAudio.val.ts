import { array, boolean, enums, number, object, optional, string } from "lesan";

/**
 * `method` is the profile: `lite` = the whole Quran in four editions (Shakernejad, Minshawi,
 * Maleki guya, Ansarian guya); `full` = the whole Quran in every verified ayah edition, resuming
 * from whatever is already stored. `dev` (pages 1–5) stays a CLI-only smoke profile.
 */
export const bootstrapAudioValidator = () =>
  object({
    set: object({
      method: enums(["lite", "full"]),
      /** Narrow to specific edition keys; for `lite` they must be within the lite set. */
      editions: optional(array(string())),
      concurrency: optional(number()),
      limit: optional(number()),
      force: optional(boolean()),
      /** Plan only — no run row is created and nothing is fetched. */
      dryRun: optional(boolean()),
    }),
    // Every Lesan validator declares `get`, even for an act that returns a computed object: a
    // validator with only `set` rejects any request that carries `get` ("Expected never").
    get: optional(object({ result: optional(enums([0, 1])) })),
  });
