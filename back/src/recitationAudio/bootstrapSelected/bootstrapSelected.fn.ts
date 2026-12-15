import type { ActFn, ObjectId } from "lesan";
import { bootstrapRun } from "../../../mod.ts";
import { throwError } from "@lib";
import { seedCatalogue } from "../../catalogue/seed.ts";
import { bootstrapAudio } from "../bootstrap.ts";
import { listEditionDescriptors } from "../edition.ts";
import { plannedEditions, startBootstrapRunInBackground } from "../runs.ts";
import { resolveSelection, SELECTION_BY_KEY } from "../selection.ts";

/**
 * Hand-picked bootstrap: the whole Quran, exactly the editions chosen by selector flags and/or
 * explicit edition keys — e.g. `set: { fooladvand: 1 }` or `set: { shakernejad: 1, maleki: 1 }`.
 *
 * Like `bootstrapAudio`, the heavy work runs off the request and the act returns the run id; poll
 * `audioFile/getBootstrapReport` for progress, failures and the resume hint. **Resume is the same
 * call again** (or the `resume.act` from the report): stored files are skipped, `.part` files are
 * continued, failed rows are retried. `dryRun: true` returns the resolved plan synchronously.
 *
 * Ghost-only (`requireGhost` in the `preAct`).
 */
export const bootstrapSelectedFn: ActFn = async (body) => {
  const { set } = body.details;

  // Every selector flag lives beside the options at the top level of `set`; collect the ones
  // switched on (value 1) and hand them to the pure resolver with any explicit `editions`.
  const flags: Record<string, number | undefined> = {};
  for (const key of Object.keys(set)) {
    if (SELECTION_BY_KEY.has(key)) {
      flags[key] = set[key] as number | undefined;
    }
  }

  // The catalogue must exist before selectors can resolve; seed once on an empty database.
  let available = await listEditionDescriptors();
  if (available.length === 0) {
    await seedCatalogue();
    available = await listEditionDescriptors();
  }

  const resolved = await Promise.resolve()
    .then(() => resolveSelection({ flags, editions: set.editions }, available))
    .catch((error) =>
      throwError(error instanceof Error ? error.message : String(error))
    );

  if (set.dryRun) {
    const plan = await bootstrapAudio({
      profile: "selected",
      editions: resolved.editionKeys,
      dryRun: true,
    });
    return {
      dryRun: true,
      method: "selected",
      selection: resolved.selectorKeys,
      selectedEditions: resolved.editionKeys,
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
    method: "selected",
    editions: resolved.editionKeys,
    selection: resolved.selectorKeys,
    concurrency: set.concurrency,
    limit: set.limit,
    force: Boolean(set.force),
    trigger: "api",
    // The catalogue was seeded above if it was empty.
    seed: false,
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
      selection: 1,
      selectedEditions: 1,
      trigger: 1,
      startedAt: 1,
    },
  });

  return {
    runId: String(runId),
    method: "selected",
    status: "running",
    selection: resolved.selectorKeys,
    selectedEditions: resolved.editionKeys,
    ayahCount: row?.ayahCount ?? null,
    scope: row?.scope ?? null,
    plannedEditions: await plannedEditions("selected", resolved.editionKeys),
    poll: {
      model: "audioFile",
      act: "getBootstrapReport",
      set: { runId: String(runId) },
      get: { result: 1 },
    },
  };
};
