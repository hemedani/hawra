import { array, boolean, enums, object, optional, string } from "lesan";
import { numeric, optionalFlag } from "../../../utils/numeric.ts";

/**
 * `method` is the profile: `lite` = the whole Quran in four editions (Shakernejad, Minshawi,
 * Maleki guya, Ansarian guya); `full` = the whole Quran in every verified ayah edition, resuming
 * from whatever is already stored. `dev` (pages 1–5) stays a CLI-only smoke profile.
 *
 * `concurrency` and `limit` use `numeric()` so the playground's string numbers (`"2"`) are parsed
 * instead of rejected; the same applies to the `get.result` flag.
 */
export const bootstrapAudioValidator = () =>
  object({
    set: object({
      method: enums(["lite", "full"]),
      /** Narrow to specific edition keys; for `lite` they must be within the lite set. */
      editions: optional(array(string())),
      concurrency: optional(numeric()),
      limit: optional(numeric()),
      force: optional(boolean()),
      /** Plan only — no run row is created and nothing is fetched. */
      dryRun: optional(boolean()),
    }),
    // Every Lesan validator declares `get`, even for an act that returns a computed object: a
    // validator with only `set` rejects any request that carries `get` ("Expected never").
    get: optional(object({ result: optionalFlag() })),
  });
