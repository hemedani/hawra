/**
 * Seeds the recitation and verse-tied-media catalogue — the only data in this backend that is not
 * user activity.
 *
 * ```sh
 * deno task seed
 * ```
 *
 * The rows themselves live in [`src/catalogue/sources.ts`](src/catalogue/sources.ts) and the write
 * logic in [`src/catalogue/seed.ts`](src/catalogue/seed.ts), so `deno task bootstrap` can seed the
 * same catalogue without shelling out to this script. This file is only the runner.
 *
 * Idempotent: every row is keyed by its stable slug, so re-running updates in place and never
 * duplicates. Retired editions are deleted, which is what converges an existing database to the
 * current shape.
 *
 * Nothing here is sacred text — a name, a URL template, a bitrate and a licence note.
 */
import { seedCatalogue } from "./src/catalogue/seed.ts";

const report = await seedCatalogue((line) => console.log(line));

console.log(
  `\ncatalogue seeded: ${
    report.reciters.inserted + report.reciters.updated
  } reciters, ` +
    `${report.editions.inserted + report.editions.updated} editions, ` +
    `${
      report.mediaEditions.inserted + report.mediaEditions.updated
    } media editions` +
    (report.retired.length > 0 ? `, retired ${report.retired.join(", ")}` : ""),
);

if (report.orphanedMirrorRows > 0) {
  console.log(
    `  ${report.orphanedMirrorRows} mirror rows are orphaned under uploads/recitation/ (${
      report.orphanedPaths.join(", ")
    })`,
  );
  console.log(
    "  their bytes are still on disk; delete those directories to reclaim the space.",
  );
}

// Importing `mod.ts` opens a Mongo connection pool, which keeps the event loop alive. Without an
// explicit exit this script does all its work, prints, and then hangs until something kills it.
Deno.exit(0);
