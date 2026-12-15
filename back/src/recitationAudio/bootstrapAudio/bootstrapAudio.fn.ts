import type { ActFn, ObjectId } from "lesan";
import { bootstrapRun } from "../../../mod.ts";
import { throwError } from "@lib";
import { seedCatalogue } from "../../catalogue/seed.ts";
import { bootstrapAudio } from "../bootstrap.ts";
import { plannedEditions, startBootstrapRunInBackground } from "../runs.ts";

/**
 * Starts a `lite` or `full` bootstrap on this server, or plans one.
 *
 * The heavy run cannot be awaited inside an HTTP request (a lite run is ~25k files, a full run
 * ~360k), so the act creates the run row, lets the download run off the request, and returns the
 * run id. Poll `audioFile/getBootstrapReport` for progress, errors and the resume hint.
 *
 * Guarded by `requireGhost` in the `preAct` — only the `Ghost` account minted by `user/tempUser`
 * may call it. `dryRun: true` answers synchronously with the plan (editions + file counts).
 */
export const bootstrapAudioFn: ActFn = async (body) => {
  const { set } = body.details;

  if (set.dryRun) {
    // Seed first so a dry run on a fresh server plans against the catalogue instead of reporting
    // "missing from the catalogue". Idempotent; the real path seeds inside `createBootstrapRun`.
    await seedCatalogue();
    const plan = await bootstrapAudio({
      profile: set.method,
      editions: set.editions,
      dryRun: true,
    });
    return {
      dryRun: true,
      method: set.method,
      scope: plan.scope,
      ayahCount: plan.ayahCount,
      editions: plan.editions.map((edition) => ({
        key: edition.key,
        source: edition.source,
        fileCount: edition.fileCount,
      })),
      skipped: plan.skipped,
      totals: plan.totals,
    };
  }

  const runId = await startBootstrapRunInBackground({
    method: set.method,
    editions: set.editions,
    concurrency: set.concurrency,
    limit: set.limit,
    force: Boolean(set.force),
    trigger: "api",
  }).catch((error) =>
    throwError(error instanceof Error ? error.message : String(error))
  );

  const row = await bootstrapRun.findOne({
    filters: { _id: runId as ObjectId },
    projection: {
      _id: 1,
      method: 1,
      status: 1,
      scope: 1,
      ayahCount: 1,
      trigger: 1,
      startedAt: 1,
    },
  });

  return {
    runId: String(runId),
    method: set.method,
    status: "running",
    ayahCount: row?.ayahCount ?? null,
    scope: row?.scope ?? null,
    plannedEditions: await plannedEditions(set.method),
    poll: {
      model: "audioFile",
      act: "getBootstrapReport",
      set: { runId: String(runId) },
      get: { result: 1 },
    },
  };
};
