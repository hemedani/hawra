import { enums, object, optional, string } from "lesan";
import { numeric, optionalFlag } from "../../../utils/numeric.ts";

/** Coordinates and `limit` accept string numbers (`surah: "2"`) from the playground. */
export const getDownloadedAudioReportValidator = () =>
  object({
    set: object({
      /** Only files fetched by this bootstrap method. */
      method: optional(enums(["dev", "lite", "full", "selected"])),
      editionKey: optional(string()),
      status: optional(enums(["stored", "failed"])),
      surah: optional(numeric()),
      page: optional(numeric()),
      limit: optional(numeric()),
    }),
    get: optional(object({ result: optionalFlag() })),
  });
