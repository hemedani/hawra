import { array, boolean, object, optional, string } from "lesan";
import { numeric, optionalFlag } from "../../../utils/numeric.ts";
import { SELECTION_KEYS } from "../selection.ts";

/**
 * `audioFile/bootstrapSelected` — hand-pick which editions to bootstrap.
 *
 * Selector flags sit directly in `set` (the owner's example: `set: { fooladvand: 1 }`). Each flag
 * is one of [SELECTION_KEYS]: a reciter key (`shakernejad`, `minshawi`, …) or a translation text
 * name (`ansarian`, `fooladvand`, `maleki`, `makarem`, …). `1` selects, `0` leaves it out.
 * `editions` selects exact catalogue edition keys (for a single edition of a multi-edition reciter
 * or text). Both can be combined; the resolved set is their union.
 *
 * Flags and counts are lenient: the playground sends strings (`{ ansarian: "1" }`), so `flag()`
 * accepts `1`, `"1"`, `true`, `"true"` (and the zero forms) and `numeric()` parses `"5"` → `5`.
 */
const selectorFields = (): Record<string, ReturnType<typeof optionalFlag>> =>
  Object.fromEntries(SELECTION_KEYS.map((key) => [key, optionalFlag()]));

export const bootstrapSelectedValidator = () =>
  object({
    set: object({
      ...selectorFields(),
      /** Exact edition keys, e.g. `["minshawi-murattal-ayah-mobin"]`. */
      editions: optional(array(string())),
      concurrency: optional(numeric()),
      limit: optional(numeric()),
      force: optional(boolean()),
      /** Plan only — no run row is created and nothing is fetched. */
      dryRun: optional(boolean()),
    }),
    get: optional(object({ result: optionalFlag() })),
  });
