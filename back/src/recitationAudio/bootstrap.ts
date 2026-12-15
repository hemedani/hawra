import {
  buildManifest,
  type ManifestScopeInput,
  resolveScope,
} from "../recitationEditions/buildManifest.ts";
import { listEditionDescriptors } from "./edition.ts";
import {
  type MirrorFailure,
  type MirrorFileInput,
  mirrorFiles,
} from "./mirror.ts";
import { audioRoot } from "./paths.ts";
import {
  type BootstrapProfile,
  isBootstrappable,
  LITE_EDITIONS,
  PROFILE_LABELS,
  profileScope,
  restrictToProfile,
  selectEditions,
} from "./profiles.ts";
import { lesanMirrorStore } from "./store.ts";

/**
 * The one function that makes the whole catalogue reachable **from this server**.
 *
 * `deno task bootstrap` is the deploy step the owner asked for: seed the catalogue, then fetch every
 * verse-by-verse file into `uploads/recitation/`, once, resumably. After it, the app's manifests carry
 * `mirrorPath` for everything and the device no longer needs a third-party host to play a verse.
 *
 * ## Why this is a loop over editions rather than one big file list
 *
 * [mirrorFiles] already does concurrency, resume, MP3 verification and per-file rows for a *single*
 * edition. Reusing it per edition keeps one engine and one set of invariants; wrapping 18 editions ×
 * 6236 files in a single flat list would lose the per-edition accounting the operator needs to know
 * which source died.
 *
 * ## Resumable by construction
 *
 * Nothing here tracks progress of its own. `mirrorFiles` skips a file whose row is `stored` and whose
 * bytes on disk match, and resumes a `.part` with a `Range`. So an interrupted 25 GB run is restarted
 * with the same command and continues, and a re-run after completion is all skips. That is the whole
 * reason a "single bootstrap process" is safe to advertise.
 *
 * ## Failures are counted, not thrown
 *
 * The source itself declares a handful of files pending publication (plan 02 §2). Aborting on the
 * first 404 would make a 25 GB run fail at 3 % and never finish, so a per-file failure lands in
 * `failures` and the run continues. The caller decides what a non-zero `failed` means.
 */

export interface BootstrapOptions {
  /** `dev` = mushaf pages 1–5, `full` = all 6236 ayahs. */
  profile: BootstrapProfile | string;
  /** Restrict to these edition keys; omitted = every eligible edition. */
  editions?: readonly string[];
  concurrency?: number;
  /** Stop after this many files **per edition**. For a smoke test. */
  limit?: number;
  force?: boolean;
  dryRun?: boolean;
  log?: (line: string) => void;
  /** Fired after each file finishes, whatever the outcome — for a run's progress heartbeat. */
  onFileProgress?: (editionKey: string, done: number, total: number) => void;
  /** Fired once per edition, after it finishes. Awaited, so a run record can persist it. */
  onEditionDone?: (
    done: number,
    total: number,
    result: EditionBootstrapResult,
  ) => void | Promise<void>;
}

export interface EditionBootstrapResult {
  key: string;
  source: "recitation" | "media";
  ayahCount: number;
  fileCount: number;
  stored: number;
  skipped: number;
  failed: number;
  bytes: number;
  failures: MirrorFailure[];
}

export interface SkippedEdition {
  key: string;
  source: "recitation" | "media";
  reason: string;
}

export interface BootstrapReport {
  profile: string;
  scope: ManifestScopeInput;
  ayahCount: number;
  editions: EditionBootstrapResult[];
  skipped: SkippedEdition[];
  totals: {
    editions: number;
    files: number;
    stored: number;
    skipped: number;
    failed: number;
    bytes: number;
  };
}

const skipReason = (edition: {
  granularity: string;
  availability: string;
}): string =>
  edition.granularity !== "ayah"
    ? `${edition.granularity}-granularity — plan 02 is verse-by-verse only`
    : edition.availability !== "verified"
    ? `availability is "${edition.availability}" — never verified, refusing to fetch`
    : "unreachable filter";

export const bootstrapAudio = async (
  options: BootstrapOptions,
): Promise<BootstrapReport> => {
  const log = options.log ?? (() => {});
  const scope = profileScope(options.profile);
  const ayahs = resolveScope(scope);
  if (!ayahs || ayahs.length === 0) {
    throw new Error(`profile "${options.profile}" resolved to no ayahs`);
  }

  const all = await listEditionDescriptors();
  // Validated against the **full** list, then filtered: an explicitly named edition that exists but
  // is out of scope should be reported as "juz-granularity, skipped", not as "unknown edition key".
  let selected: typeof all;
  if (options.editions && options.editions.length > 0) {
    if (options.profile === "lite") {
      const outside = options.editions.filter((key) =>
        !LITE_EDITIONS.includes(key)
      );
      if (outside.length > 0) {
        throw new Error(
          `--editions=${outside.join(",")} is outside the lite profile (${
            LITE_EDITIONS.join(", ")
          })`,
        );
      }
    }
    selected = selectEditions(all, options.editions);
    if (options.profile === "selected") {
      const notBootstrappable = selected.filter((edition) =>
        !isBootstrappable(edition)
      );
      if (notBootstrappable.length > 0) {
        throw new Error(
          `edition(s) not bootstrappable (must be verified ayah editions): ${
            notBootstrappable.map((edition) =>
              `${edition.key} (${edition.granularity}, ${edition.availability})`
            ).join(", ")
          }`,
        );
      }
    }
  } else {
    if (options.profile === "selected") {
      throw new Error(
        "the selected profile requires at least one edition key in `editions`",
      );
    }
    // `lite` narrows the *edition set* (4 keys), not the Quran; dev/full keep every edition.
    selected = restrictToProfile(options.profile, all);
  }
  const wanted = selected.filter(isBootstrappable);
  const chosen = new Set(wanted.map((edition) => edition.key));

  const skipped: SkippedEdition[] = all
    .filter((edition) => !chosen.has(edition.key))
    .map((edition) => ({
      key: edition.key,
      source: edition.source,
      reason: !isBootstrappable(edition)
        ? skipReason(edition)
        : options.profile === "lite" && !LITE_EDITIONS.includes(edition.key)
        ? "outside the lite profile"
        : options.editions && options.editions.length > 0
        ? "not selected"
        : "not selected by profile",
    }));

  const report: BootstrapReport = {
    profile: options.profile,
    scope,
    ayahCount: ayahs.length,
    editions: [],
    skipped,
    totals: {
      editions: 0,
      files: 0,
      stored: 0,
      skipped: 0,
      failed: 0,
      bytes: 0,
    },
  };

  if (wanted.length === 0) {
    log(
      "no eligible edition to mirror — the catalogue has no verified ayah edition",
    );
    return report;
  }

  const root = audioRoot();
  let done = 0;

  for (const edition of wanted) {
    const manifest = buildManifest(
      {
        key: edition.key,
        granularity: edition.granularity,
        urlTemplate: edition.urlTemplate,
        fileExtension: edition.fileExtension,
      },
      ayahs,
    );

    const files: MirrorFileInput[] = manifest.map((file) => ({
      fileKey: file.key,
      kind: file.kind,
      surah: file.surah,
      ayah: file.ayah,
      juz: file.juz,
      globalAyah: file.globalAyah,
      relativePath: file.relativePath,
      url: file.url,
    }));

    // A dry run reports the plan and stops. It deliberately does **not** consult the store: asking
    // "is this file already here?" for 81,000 rows is minutes of database work for a command whose
    // whole purpose is to answer "how big is this?" before anything happens.
    if (options.dryRun) {
      const result: EditionBootstrapResult = {
        key: edition.key,
        source: edition.source,
        ayahCount: ayahs.length,
        fileCount: files.length,
        stored: 0,
        skipped: 0,
        failed: 0,
        bytes: 0,
        failures: [],
      };
      report.editions.push(result);
      report.totals.editions += 1;
      report.totals.files += files.length;
      done += 1;
      await options.onEditionDone?.(done, wanted.length, result);
      continue;
    }

    log(
      `\n[${
        done + 1
      }/${wanted.length}] ${edition.key} · ${edition.source} · ${files.length} files`,
    );

    const summary = await mirrorFiles(files, lesanMirrorStore, {
      editionKey: edition.key,
      root,
      // Stamped on every stored row so the per-file report can attribute it to this method.
      method: options.profile,
      concurrency: options.concurrency,
      limit: options.limit,
      force: options.force,
      dryRun: options.dryRun,
      log,
      onProgress: options.onFileProgress
        ? (done, total) => options.onFileProgress!(edition.key, done, total)
        : undefined,
    });

    const result: EditionBootstrapResult = {
      key: edition.key,
      source: edition.source,
      ayahCount: ayahs.length,
      fileCount: files.length,
      stored: summary.stored,
      skipped: summary.skipped,
      failed: summary.failed,
      bytes: summary.bytes,
      failures: summary.failures,
    };

    report.editions.push(result);
    report.totals.editions += 1;
    report.totals.files += files.length;
    report.totals.stored += summary.stored;
    report.totals.skipped += summary.skipped;
    report.totals.failed += summary.failed;
    report.totals.bytes += summary.bytes;

    done += 1;
    await options.onEditionDone?.(done, wanted.length, result);
  }

  return report;
};

/** A one-line human summary of a report, for the tail of a run. */
export const describeReport = (report: BootstrapReport): string => {
  const mb = (bytes: number) => (bytes / (1024 * 1024)).toFixed(1);
  return (
    `${report.totals.editions} edition(s) · ${report.totals.files} files · ` +
    `${report.totals.stored} stored (${mb(report.totals.bytes)} MB) · ` +
    `${report.totals.skipped} already present · ${report.totals.failed} failed`
  );
};

export { PROFILE_LABELS };
