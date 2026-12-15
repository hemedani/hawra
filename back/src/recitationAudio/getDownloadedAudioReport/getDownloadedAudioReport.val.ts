import { enums, number, object, optional, string } from "lesan";

export const getDownloadedAudioReportValidator = () =>
  object({
    set: object({
      /** Only files fetched by this bootstrap method. */
      method: optional(enums(["dev", "lite", "full", "selected"])),
      editionKey: optional(string()),
      status: optional(enums(["stored", "failed"])),
      surah: optional(number()),
      page: optional(number()),
      limit: optional(number()),
    }),
    get: optional(object({ result: optional(enums([0, 1])) })),
  });
