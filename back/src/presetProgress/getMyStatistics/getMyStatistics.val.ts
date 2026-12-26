import { object, optional } from "lesan";
import { optionalFlag } from "../../../utils/numeric.ts";

/**
 * Whole-Quran statistics over the caller's coverage ledger. No arguments; the response is a
 * computed object, so `get` accepts the playground's empty `{}` or `{ result: 1 }`.
 */
export const getMyStatisticsValidator = () =>
  object({
    set: object({}),
    get: optional(object({ result: optionalFlag() })),
  });
