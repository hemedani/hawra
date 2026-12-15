import { object, optional, string } from "lesan";
import { numeric, optionalFlag } from "../../../utils/numeric.ts";

/**
 * Report reads accept the playground's string numbers (`limit: "5"`) via `numeric()`, and an
 * empty `get: {}` via `optionalFlag()`.
 */
export const getBootstrapReportValidator = () =>
  object({
    set: object({
      /** One run by id; omitted = the latest runs, newest first. */
      runId: optional(string()),
      limit: optional(numeric()),
    }),
    get: optional(object({ result: optionalFlag() })),
  });
