/**
 * The deploy-time bootstrap: seed the catalogue, then pull every verse-by-verse audio file onto this
 * server so the app can get its audio from us instead of from a third party.
 *
 * ```sh
 * deno task bootstrap                          # dev: mushaf pages 1–5, every source
 * deno task bootstrap --profile=lite           # production VPS: whole Quran, 4 core editions
 * deno task bootstrap --profile=full           # production VPS: all 6236 ayahs, all sources
 * deno task bootstrap --profile=full --dry-run # what it would fetch, and how much space that is
 * deno task bootstrap --editions=ansarian-guya-ayah-mobin --limit=3
 * ```
 *
 * Every real run is recorded in `bootstrapRun` (see `src/recitationAudio/runs.ts`), so the same
 * report is readable afterwards via `audioFile/getBootstrapReport` and every stored file carries the
 * method that fetched it (`audioFile.bootstrapMethod`, reported by `audioFile/getDownloadedAudioReport`).
 * A `lite` run followed by `full` resumes: full skips everything lite already stored.
 *
 * **Run it once, after the first deploy.** It is a command and not a boot hook on purpose: a 25 GB
 * pull must never start because a container restarted (plan 02, BD1). It is safe to re-run — stored
 * files are skipped, interrupted ones resume from their `.part` — so it doubles as the repair command
 * after a network drop.
 *
 * Run from `back/`: the audio root is `${cwd}/uploads/recitation` and Lesan's static handler serves
 * `${cwd}${url.pathname}`, so the working directory is part of the contract. `deno task` guarantees it.
 */
import { parseArgs } from "jsr:@std/cli@^1/parse-args";
import { seedCatalogue } from "../src/catalogue/seed.ts";
import { ESTIMATED_BYTES_PER_AYAH } from "../src/catalogue/sources.ts";
import { resolveScope } from "../src/recitationEditions/buildManifest.ts";
import {
  bootstrapAudio,
  describeReport,
  PROFILE_LABELS,
} from "../src/recitationAudio/bootstrap.ts";
import {
  type BootstrapMethod,
  parseEditionFilter,
  profileScope,
} from "../src/recitationAudio/profiles.ts";
import { startBootstrapRun } from "../src/recitationAudio/runs.ts";

const USAGE = `
Bootstrap the audio catalogue onto this server.

  deno task bootstrap [options]

  Local development            deno task bootstrap
  Production VPS, lite         deno task bootstrap --profile=lite
  Production VPS, everything   deno task bootstrap --profile=full

Options:
  --profile=dev|lite|full   dev = pages 1-5 (1:1-2:29), lite = whole Quran, 4 core editions
                            (Shakernejad, Minshawi, Maleki guya, Ansarian guya), full = whole
                            Quran, every verified ayah edition. Default dev.
  --editions=a,b,c          only these edition keys (default: every verified ayah edition
                            in the profile; for lite they must be within the lite set)
  --concurrency=<n>         parallel downloads per edition, default 4
  --limit=<n>               stop after n files per edition (smoke test)
  --force                   re-fetch files that are already stored
  --dry-run                 plan and size the run, write nothing
  --estimate                print the expected byte total and exit
  --no-seed                 skip seeding the catalogue (it must already be seeded)
  -h, --help                this text

Re-running the same command resumes: stored files are skipped, failed ones retried, and a full
run after lite skips everything lite already fetched.
`;

const args = parseArgs(Deno.args, {
  string: ["profile", "editions", "concurrency", "limit"],
  boolean: ["force", "dry-run", "estimate", "no-seed", "help"],
  alias: { h: "help" },
});

if (args.help) {
  console.log(USAGE.trim());
  Deno.exit(0);
}

const positiveInt = (
  value: string | undefined,
  name: string,
): number | undefined => {
  if (value === undefined) return undefined;
  const parsed = Number(value);
  if (!Number.isInteger(parsed) || parsed <= 0) {
    console.error(`✗ --${name}=${value} must be a positive integer`);
    Deno.exit(1);
  }
  return parsed;
};

const profile = (args.profile as string | undefined) ?? "dev";
let editions: readonly string[] | undefined;
let scope = null as ReturnType<typeof profileScope> | null;
try {
  editions = parseEditionFilter(args.editions as string | undefined);
  scope = profileScope(profile); // validated before any work touches the database or the disk
} catch (error) {
  console.error(`✗ ${error instanceof Error ? error.message : String(error)}`);
  Deno.exit(1);
}

const gb = (bytes: number) => (bytes / (1024 * 1024 * 1024)).toFixed(2);
const mb = (bytes: number) => (bytes / (1024 * 1024)).toFixed(1);

// ---- 1. the catalogue -------------------------------------------------------------------------
// Seeding first is what makes `bootstrap` the *single* deploy step: a fresh server with an empty
// database has no editions to fetch, and asking an operator to remember the order is how you end up
// mirroring nothing and calling it success.
if (!args["no-seed"]) {
  console.log("\n▸ seeding the catalogue");
  const seed = await seedCatalogue((line) => console.log(`  ${line}`));
  console.log(
    `  ${seed.reciters.inserted + seed.reciters.updated} reciters · ` +
      `${seed.editions.inserted + seed.editions.updated} editions · ` +
      `${
        seed.mediaEditions.inserted + seed.mediaEditions.updated
      } media editions`,
  );
  if (seed.retired.length > 0) {
    console.log(`  retired: ${seed.retired.join(", ")}`);
    if (seed.orphanedMirrorRows > 0) {
      console.log(
        `  ${seed.orphanedMirrorRows} mirror rows are orphaned under uploads/recitation/` +
          ` (${
            seed.orphanedPaths.join(", ")
          }) — delete them by hand to reclaim the disk`,
      );
    }
  }
}

// ---- 2. the plan ------------------------------------------------------------------------------
// A silent dry run first: it gives the operator the file count and the byte estimate *before* 25 GB
// of traffic, and it is the same code path the real run takes, so the plan cannot lie about it.
const plan = await bootstrapAudio({
  profile,
  editions,
  dryRun: true,
  log: () => {},
});

const ayahCount = (resolveScope(scope!) ?? []).length;
console.log(
  `\n▸ profile ${
    PROFILE_LABELS[profile as BootstrapMethod]
  } → ${ayahCount} ayahs`,
);
console.log(
  `  ${plan.editions.length} edition(s) eligible · ${plan.totals.files} files · ` +
    `≈ ${
      gb(plan.editions.reduce((sum, e) =>
        sum + (ESTIMATED_BYTES_PER_AYAH[e.key] ?? 0) * e.ayahCount, 0))
    } GB expected`,
);

const unsampled = plan.editions.filter((e) =>
  ESTIMATED_BYTES_PER_AYAH[e.key] === undefined
);
if (unsampled.length > 0) {
  console.log(
    `  (no size sample for: ${
      unsampled.map((e) => e.key).join(", ")
    } — excluded from the estimate)`,
  );
}
for (const skip of plan.skipped) {
  console.log(`  – skipped ${skip.key}: ${skip.reason}`);
}

if (args.estimate) Deno.exit(0);
if (args["dry-run"]) {
  console.log("\ndry run — nothing was fetched.\n");
  Deno.exit(0);
}

// ---- 3. the fetch -----------------------------------------------------------------------------
console.log("");
const { runId, report } = await startBootstrapRun({
  method: profile as BootstrapMethod,
  editions,
  concurrency: positiveInt(args.concurrency, "concurrency"),
  limit: positiveInt(args.limit, "limit"),
  force: Boolean(args.force),
  trigger: "cli",
  // The catalogue was seeded above (unless --no-seed); don't seed a second time.
  seed: false,
  log: (line) => console.log(line),
});

// ---- 4. the report ----------------------------------------------------------------------------
console.log(
  "\n  edition                              stored  skipped  failed       bytes",
);
for (const edition of report.editions) {
  console.log(
    `  ${edition.key.padEnd(34)} ${String(edition.stored).padStart(6)}` +
      ` ${String(edition.skipped).padStart(8)} ${
        String(edition.failed).padStart(7)
      }` +
      ` ${(mb(edition.bytes) + " MB").padStart(13)}`,
  );
}
console.log(`\n  ${describeReport(report)}`);
console.log(
  `  run ${runId} recorded — inspect with audioFile/getBootstrapReport`,
);

const failures = report.editions.flatMap((edition) =>
  edition.failures.map((failure) => ({ edition: edition.key, ...failure }))
);
if (failures.length > 0) {
  console.log("\nFailures (first 20):");
  for (const failure of failures.slice(0, 20)) {
    console.log(`  ${failure.edition} ${failure.fileKey}: ${failure.error}`);
  }
  if (failures.length > 20) console.log(`  … and ${failures.length - 20} more`);
  console.log(
    "\nRe-running the same command retries only what is missing. The source itself declares a",
  );
  console.log(
    "few files pending publication (plan 02 §2), so a small count here is expected.",
  );
}

// An edition that fetched **nothing at all** is a dead source, and that is worth failing a deploy
// over. A handful of misses inside an otherwise complete edition is the source's own published gap,
// and failing on it would turn every future run red forever.
const dead = report.editions.filter((edition) =>
  edition.fileCount > 0 && edition.stored === 0 && edition.skipped === 0 &&
  edition.failed > 0
);

if (dead.length > 0) {
  console.log(
    `\n✗ ${dead.length} edition(s) fetched nothing: ${
      dead.map((e) => e.key).join(", ")
    }`,
  );
  Deno.exit(1);
}

console.log(
  `\n✓ this backend now serves audio for ${
    report.totals.stored + report.totals.skipped
  } of ${report.totals.files} files.`,
);
console.log(
  "  the app's download manifests carry mirrorPath for all of them.\n",
);
if (
  profile === "lite" && report.totals.failed === 0 &&
  report.totals.stored + report.totals.skipped === report.totals.files
) {
  console.log(
    "  lite is complete. To add the remaining editions later, run",
  );
  console.log(
    "  `deno task bootstrap --profile=full` — files already stored are skipped, not re-fetched.\n",
  );
}

// Exit explicitly. Importing `mod.ts` opens a Mongo connection pool, which keeps the event loop
// alive — without this the tool finishes, prints, and then sits there until something kills it.
Deno.exit(0);
