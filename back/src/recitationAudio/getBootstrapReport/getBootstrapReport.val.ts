import { number, object, optional, string } from "lesan";

export const getBootstrapReportValidator = () =>
  object({
    set: object({
      /** One run by id; omitted = the latest runs, newest first. */
      runId: optional(string()),
      limit: optional(number()),
    }),
  });
