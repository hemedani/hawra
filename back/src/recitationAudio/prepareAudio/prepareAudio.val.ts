import { boolean, enums, object, optional, string } from "lesan";
import { numeric, optionalFlag } from "../../../utils/numeric.ts";

/**
 * Same coordinates as `getDownloadManifest`, because it mirrors exactly what that act would
 * have told a device to download. Two different scope vocabularies would be two chances to
 * disagree about what "surah 2" means.
 *
 * Coordinates accept string numbers (`surah: "2"`) from the playground.
 */
export const prepareAudioValidator = () =>
  object({
    set: object({
      editionKey: string(),
      scope: enums(["ayah", "surah", "juz", "range"]),
      surah: optional(numeric()),
      ayah: optional(numeric()),
      juz: optional(numeric()),
      fromSurah: optional(numeric()),
      fromAyah: optional(numeric()),
      toSurah: optional(numeric()),
      toAyah: optional(numeric()),
      /** Re-fetch files the server already holds. Off by default; mirroring is idempotent. */
      force: optional(boolean()),
    }),
    get: optional(object({ result: optionalFlag() })),
  });
