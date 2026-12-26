import { object, optional, string } from "lesan";
import { numeric, optionalFlag } from "../../../utils/numeric.ts";

/**
 * Keyset-paged pull of one preset's coverage ledger.
 *
 * `afterGlobalAyah` is the last global ayah the caller already has (0/omitted starts at the
 * beginning). `limit` defaults to 500 and is clamped to 1…1000 in the act. `numeric()` lets the
 * playground's string numbers through.
 */
export const pullProgressValidator = () =>
  object({
    set: object({
      presetClientId: string(),
      afterGlobalAyah: optional(numeric()),
      limit: optional(numeric()),
    }),
    get: optional(object({ result: optionalFlag() })),
  });
