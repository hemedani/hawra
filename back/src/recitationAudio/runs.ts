import { type Document, ObjectId } from "lesan";
import { audioFile, bootstrapRun } from "../../mod.ts";
import { seedCatalogue } from "../catalogue/seed.ts";
import { resolveScope } from "../recitationEditions/buildManifest.ts";
import {
  bootstrapAudio,
  type BootstrapReport,
  type EditionBootstrapResult,
} from "./bootstrap.ts";
import { type EditionDescriptor, listEditionDescriptors } from "./edition.ts";
import {
  type BootstrapMethod,
  isBootstrappable,
  LITE_EDITIONS,
  profileScope,
  restrictToProfile,
} from "./profiles.ts";

/**
 * Bootstrap **runs**: the record around `bootstrapAudio`.
 *
 * `bootstrapAudio` is the engine and stays stateless (it can be dry-run, tested, and called for a
 * single edition). This module wraps it with the three things an operator needs after a long
 * download:
 *
 * 1. **A persisted report per run** (`bootstrapRun`): method, status, per-edition results, totals,
 *    failures, progress heartbeat, timestamps. Both the CLI and the Ghost-gated act go through here,
 *    so a run started from a phone is just as inspectable as one started over SSH.
 * 2. **Resume semantics.** Nothing here tracks a cursor: re-running the same method reuses
 *    `mirrorFiles`' own resume (stored rows + intact files are skipped, `.part` continues with a
 *    `Range`, failed rows are retried). What this module adds is refusing to start a *second* run
 *    while one is heart-beating, and marking a run whose heartbeat stopped as `interrupted` so it
 *    does not block the next one forever.
 * 3. **Lite → full.** A `full` run selects every verified ayah edition and skips whatever is already
 *    stored — which is exactly the lite set plus nothing else when only lite has run. The run record
 *    counts how many stored files came from `lite` (`reusedFromLite`) so the transition is visible
 *    in the report rather than inferred.
 */

/** Heartbeat silence after which a `running` row is considered interrupted rather than active. */
const STALE_MS = 2 * 60 * 1000;
/** Progress writes are throttled: one row update per few seconds, not one per file. */
const PROGRESS_THROTTLE_MS = 3_000;
/** Cap on stored failure entries per edition; `failed` still carries the true count. */
export const MAX_STORED_FAILURES = 100;
const DEFAULT_CONCURRENCY = 4;

export interface RunOptions {
  method: BootstrapMethod;
  editions?: readonly string[];
  /** Selector flags of a `selected` run (e.g. `["fooladvand"]`) — stored for the resume call. */
  selection?: readonly string[];
  concurrency?: number;
  limit?: number;
  force?: boolean;
  trigger?: "cli" | "api";
  log?: (line: string) => void;
  /** Seed the catalogue before fetching. Default true — the act must work on an empty DB. */
  seed?: boolean;
}

const errorMessage = (error: unknown): string =>
  error instanceof Error ? error.message : String(error);

const capFailures = (
  result: EditionBootstrapResult,
): EditionBootstrapResult => ({
  ...result,
  failures: result.failures.slice(0, MAX_STORED_FAILURES),
});

/** Stored rows fetched by the lite method within [editionKeys] — what a later run skipped. */
const countLiteStored = async (
  editionKeys: readonly string[],
): Promise<number> => {
  if (editionKeys.length === 0) return 0;
  const rows = await audioFile
    .aggregation({
      pipeline: [
        {
          $match: {
            status: "stored",
            bootstrapMethod: "lite",
            editionKey: { $in: [...editionKeys] },
          },
        },
        { $group: { _id: null, count: { $sum: 1 } } },
      ],
      projection: { count: 1 },
    })
    .toArray();
  return Number(rows[0]?.count ?? 0);
};

/** Marks runs whose heartbeat stopped as `interrupted`, so they stop blocking new runs. */
export const interruptStaleRuns = async (): Promise<number> => {
  const running = await bootstrapRun
    .find({
      filters: { status: "running" },
      projection: { _id: 1, updatedAt: 1, startedAt: 1 },
    })
    .toArray();
  const cutoff = Date.now() - STALE_MS;
  let count = 0;
  for (const row of running) {
    const last = new Date(
      (row.updatedAt as Date) ?? (row.startedAt as Date) ?? 0,
    ).getTime();
    if (last >= cutoff) continue;
    await bootstrapRun.findOneAndUpdate({
      filter: { _id: row._id },
      update: {
        $set: {
          status: "interrupted",
          finishedAt: new Date(),
          error: "interrupted: no heartbeat for over 2 minutes",
          updatedAt: new Date(),
        },
      },
      projection: { _id: 1 },
    });
    count += 1;
  }
  return count;
};

/** The run currently heart-beating, if any. */
export const findActiveRun = async (): Promise<Document | null> => {
  const rows = await bootstrapRun
    .find({
      filters: { status: "running" },
      projection: {
        _id: 1,
        method: 1,
        startedAt: 1,
        updatedAt: 1,
        progress: 1,
        totals: 1,
      },
    })
    .toArray();
  const cutoff = Date.now() - STALE_MS;
  const active = rows.filter((row) =>
    new Date(
      (row.updatedAt as Date) ?? (row.startedAt as Date) ?? 0,
    ).getTime() >= cutoff
  );
  if (active.length === 0) return null;
  return active.sort((a, b) =>
    new Date(b.updatedAt as Date).getTime() -
    new Date(a.updatedAt as Date).getTime()
  )[0];
};

/**
 * Creates the run row. Refuses while another run is active; seeds the catalogue when asked.
 *
 * The seed is part of the act path on purpose: the VPS starts with an empty catalogue, and a
 * bootstrap act that answered "0 editions eligible" because nobody ran `deno task seed` would look
 * like a working bootstrap that did nothing.
 */
export const createBootstrapRun = async (
  options: RunOptions,
): Promise<ObjectId> => {
  await interruptStaleRuns();
  const active = await findActiveRun();
  if (active) {
    throw new Error(
      `a bootstrap run is already in progress (id ${
        String(active._id)
      }, method ${
        String(active.method)
      }) — wait for it to finish or check audioFile/getBootstrapReport`,
    );
  }
  if (options.seed !== false) {
    await seedCatalogue();
  }
  if (
    options.method === "selected" &&
    (!options.editions || options.editions.length === 0)
  ) {
    throw new Error(
      "a selected bootstrap run requires at least one resolved edition key",
    );
  }

  const scope = profileScope(options.method);
  const ayahs = resolveScope(scope) ?? [];
  const inserted = await bootstrapRun.insertOne({
    doc: {
      method: options.method,
      status: "running",
      scope: {
        scope: scope.scope,
        fromSurah: scope.fromSurah ?? 0,
        fromAyah: scope.fromAyah ?? 0,
        toSurah: scope.toSurah ?? 0,
        toAyah: scope.toAyah ?? 0,
      },
      ayahCount: ayahs.length,
      selection: [...(options.selection ?? [])],
      selectedEditions: [...(options.editions ?? [])],
      editions: [],
      skipped: [],
      totals: {
        editions: 0,
        files: 0,
        stored: 0,
        skipped: 0,
        failed: 0,
        bytes: 0,
      },
      progress: { done: 0, total: 0 },
      reusedFromLite: 0,
      trigger: options.trigger ?? "cli",
      startedAt: new Date(),
      createdAt: new Date(),
      updatedAt: new Date(),
    },
    projection: { _id: 1 },
  });
  const id = inserted?._id as ObjectId | undefined;
  if (!id) throw new Error("the bootstrap run row was not created");
  return id;
};

/** Runs the bootstrap for an existing run row, updating it as editions finish. */
export const executeBootstrapRun = async (
  runId: ObjectId,
  options: RunOptions,
): Promise<BootstrapReport> => {
  const collected: EditionBootstrapResult[] = [];
  const totals = {
    editions: 0,
    files: 0,
    stored: 0,
    skipped: 0,
    failed: 0,
    bytes: 0,
  };
  let progress = {
    editionKey: undefined as string | undefined,
    done: 0,
    total: 0,
  };
  let lastProgressWrite = 0;
  let finalized = false;

  const writeProgress = async (force = false) => {
    if (finalized) return;
    const now = Date.now();
    if (!force && now - lastProgressWrite < PROGRESS_THROTTLE_MS) return;
    lastProgressWrite = now;
    await bootstrapRun.findOneAndUpdate({
      filter: { _id: runId },
      update: { $set: { progress, updatedAt: new Date() } },
      projection: { _id: 1 },
    });
  };

  try {
    const report = await bootstrapAudio({
      profile: options.method,
      editions: options.editions,
      concurrency: options.concurrency ?? DEFAULT_CONCURRENCY,
      limit: options.limit,
      force: options.force,
      log: options.log,
      onFileProgress: (editionKey, done, total) => {
        progress = { editionKey, done, total };
        void writeProgress().catch(() => {});
      },
      onEditionDone: async (_done, _total, result) => {
        collected.push(result);
        totals.editions += 1;
        totals.files += result.fileCount;
        totals.stored += result.stored;
        totals.skipped += result.skipped;
        totals.failed += result.failed;
        totals.bytes += result.bytes;
        progress = {
          editionKey: result.key,
          done: result.stored + result.skipped + result.failed,
          total: result.fileCount,
        };
        await writeProgress(true);
      },
    });

    const status = report.totals.failed > 0
      ? "completed_with_errors"
      : "completed";
    const reusedFromLite = options.method === "dev" || options.method === "lite"
      ? 0
      : await countLiteStored(
        options.method === "full"
          ? LITE_EDITIONS
          : (options.editions ?? []).filter((key) =>
            LITE_EDITIONS.includes(key)
          ),
      );
    finalized = true;
    await bootstrapRun.findOneAndUpdate({
      filter: { _id: runId },
      update: {
        $set: {
          status,
          finishedAt: new Date(),
          updatedAt: new Date(),
          editions: report.editions.map(capFailures),
          skipped: report.skipped,
          totals: report.totals,
          reusedFromLite,
          progress: {
            done: report.totals.stored + report.totals.skipped +
              report.totals.failed,
            total: report.totals.files,
          },
        },
      },
      projection: { _id: 1 },
    });
    return report;
  } catch (error) {
    finalized = true;
    await bootstrapRun.findOneAndUpdate({
      filter: { _id: runId },
      update: {
        $set: {
          status: "failed",
          error: errorMessage(error),
          finishedAt: new Date(),
          updatedAt: new Date(),
          editions: collected.map(capFailures),
          totals,
        },
      },
      projection: { _id: 1 },
    }).catch(() => {});
    throw error;
  }
};

/** Creates the run and waits for it — what the CLI uses. */
export const startBootstrapRun = async (
  options: RunOptions,
): Promise<{ runId: ObjectId; report: BootstrapReport }> => {
  const runId = await createBootstrapRun(options);
  const report = await executeBootstrapRun(runId, options);
  return { runId, report };
};

/**
 * Creates the run and lets it run off the request — what the API act uses.
 *
 * The promise is deliberately not awaited: a lite run is ~25k files and a full run ~360k, far past
 * any HTTP timeout. The act returns the run id immediately and the caller polls
 * `audioFile/getBootstrapReport`. The server process keeps the event loop alive, so the run
 * continues after the response is sent; if the process dies, the run is marked `interrupted` by the
 * next start and is resumed by re-running the same method.
 */
export const startBootstrapRunInBackground = async (
  options: RunOptions,
): Promise<ObjectId> => {
  const runId = await createBootstrapRun(options);
  void executeBootstrapRun(runId, options).catch((error) => {
    console.error(
      `bootstrap run ${String(runId)} failed: ${errorMessage(error)}`,
    );
  });
  return runId;
};

export interface PlannedEdition {
  key: string;
  source: "recitation" | "media";
  fileCount: number;
}

/**
 * The editions a method covers and how many files each needs — no network, no manifest strings.
 *
 * For `selected`, [editionKeys] is the resolved set stored on the run (the method alone cannot say
 * which editions were picked).
 */
export const plannedEditions = async (
  method: BootstrapMethod,
  editionKeys?: readonly string[],
): Promise<PlannedEdition[]> => {
  const all = await listEditionDescriptors();
  const scope = profileScope(method);
  const ayahs = resolveScope(scope) ?? [];
  let candidates: EditionDescriptor[];
  if (method === "selected") {
    const wanted = new Set(editionKeys ?? []);
    candidates = all.filter((edition) => wanted.has(edition.key));
  } else {
    candidates = restrictToProfile(method, all);
  }
  return candidates
    .filter(isBootstrappable)
    .map((edition) => ({
      key: edition.key,
      source: edition.source,
      fileCount: ayahs.length,
    }));
};
