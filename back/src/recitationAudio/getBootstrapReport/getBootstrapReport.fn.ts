import { type ActFn, type Document, ObjectId } from "lesan";
import { audioFile, bootstrapRun } from "../../../mod.ts";
import { throwError } from "@lib";
import { type BootstrapMethod, LITE_EDITIONS } from "../profiles.ts";
import { type PlannedEdition, plannedEditions } from "../runs.ts";

/**
 * The **run report**: what a bootstrap run did, what failed, and how to continue.
 *
 * Two questions, one act:
 *
 * - "what took place?" — status, per-edition stored/skipped/failed/bytes, totals, timestamps,
 *   `reusedFromLite` on a full run.
 * - "where do I go from here?" — `remaining` (files still missing per edition, computed from the
 *   method's planned set minus what `audioFile` holds as stored), `failures` (capped list from the
 *   run), `resume` (the exact CLI command and act call that continues), and `nextStep` — which for a
 *   completed lite run is "run full", because full skips everything lite stored.
 *
 * `heartbeatStale` flags a `running` row whose progress stopped updating: the next bootstrap call
 * marks it `interrupted` and resumes from the stored files.
 */

const RUN_FIELDS = {
  _id: 1,
  method: 1,
  status: 1,
  scope: 1,
  ayahCount: 1,
  selection: 1,
  selectedEditions: 1,
  editions: 1,
  skipped: 1,
  totals: 1,
  progress: 1,
  reusedFromLite: 1,
  error: 1,
  trigger: 1,
  startedAt: 1,
  finishedAt: 1,
  updatedAt: 1,
} as const;

const STALE_MS = 2 * 60 * 1000;
const MAX_REPORTED_FAILURES = 200;

interface EditionCounts {
  stored: number;
  failed: number;
  bytes: number;
}

export const getBootstrapReportFn: ActFn = async (body) => {
  const { set } = body.details;
  const limit = Math.min(Math.max(set.limit ?? 5, 1), 20);

  let rows: Document[];
  if (set.runId) {
    if (!/^[0-9a-fA-F]{24}$/.test(set.runId)) {
      throwError("runId is not a valid bootstrap run id");
    }
    const one = await bootstrapRun.findOne({
      filters: { _id: new ObjectId(set.runId) },
      projection: { ...RUN_FIELDS },
    });
    if (!one) throwError(`unknown bootstrap run: ${set.runId}`);
    rows = [one];
  } else {
    rows = await bootstrapRun
      .aggregation({
        pipeline: [
          { $sort: { startedAt: -1, _id: -1 } },
          { $limit: limit },
        ],
        projection: { ...RUN_FIELDS },
      })
      .toArray();
  }

  // One grouped read answers "how much does the mirror hold per edition" for every run below.
  const grouped = await audioFile
    .aggregation({
      pipeline: [
        { $match: { status: { $in: ["stored", "failed"] } } },
        {
          $group: {
            _id: { editionKey: "$editionKey", status: "$status" },
            files: { $sum: 1 },
            bytes: { $sum: "$bytes" },
          },
        },
      ],
      projection: { _id: 1, files: 1, bytes: 1 },
    })
    .toArray();

  const counts = new Map<string, EditionCounts>();
  for (const row of grouped) {
    const id = row._id as { editionKey: string; status: string };
    const bucket = counts.get(id.editionKey) ??
      { stored: 0, failed: 0, bytes: 0 };
    if (id.status === "stored") {
      bucket.stored += row.files as number;
      bucket.bytes += row.bytes as number;
    } else {
      bucket.failed += row.files as number;
    }
    counts.set(id.editionKey, bucket);
  }

  const plannedCache = new Map<string, PlannedEdition[]>();
  const runs = [];

  for (const row of rows) {
    const method = row.method as BootstrapMethod;
    const selectedEditions = (row.selectedEditions ?? []) as string[];
    const plannedKey = `${method}|${selectedEditions.join(",")}`;
    let planned = plannedCache.get(plannedKey);
    if (!planned) {
      planned = await plannedEditions(
        method,
        method === "selected" ? selectedEditions : undefined,
      );
      plannedCache.set(plannedKey, planned);
    }

    const byEdition = planned.map((edition) => {
      const bucket = counts.get(edition.key) ??
        { stored: 0, failed: 0, bytes: 0 };
      const stored = Math.min(bucket.stored, edition.fileCount);
      return {
        key: edition.key,
        source: edition.source,
        fileCount: edition.fileCount,
        stored,
        failed: bucket.failed,
        remaining: Math.max(0, edition.fileCount - bucket.stored),
        bytes: bucket.bytes,
      };
    });
    const remainingFiles = byEdition.reduce((sum, e) => sum + e.remaining, 0);
    const failedFiles = byEdition.reduce((sum, e) => sum + e.failed, 0);

    const editionRows = (row.editions ?? []) as {
      key: string;
      failures?: { fileKey: string; url: string; error: string }[];
    }[];
    const failures = editionRows.flatMap((edition) =>
      (edition.failures ?? []).map((failure) => ({
        editionKey: edition.key,
        ...failure,
      }))
    );
    const totalFailed =
      (row.totals as { failed?: number } | undefined)?.failed ?? 0;

    const complete = remainingFiles === 0 && failedFiles === 0;
    const isSelected = method === "selected";
    const resume = complete ? null : {
      method,
      command: isSelected
        ? `deno task bootstrap --profile=selected --editions=${
          selectedEditions.join(",")
        }`
        : `deno task bootstrap --profile=${method}`,
      act: isSelected
        ? {
          model: "audioFile",
          act: "bootstrapSelected",
          set: { editions: selectedEditions },
        }
        : {
          model: "audioFile",
          act: "bootstrapAudio",
          set: { method },
        },
      remainingFiles,
      failedFiles,
    };

    const nextStep = complete
      ? method === "lite"
        ? `lite is complete — run method "full" to add the remaining editions; the ${
          String(row.reusedFromLite ?? 0)
        } files already stored are skipped, not re-fetched`
        : isSelected
        ? "selected bootstrap is complete"
        : `${method} is complete`
      : isSelected
      ? `re-run bootstrapSelected with the same selection (or the resume act set) to resume — stored files are skipped and missing/failed ones are retried`
      : `re-run method "${method}" to resume — stored files are skipped and missing/failed ones are retried`;

    const updatedAt = row.updatedAt ? new Date(row.updatedAt as Date) : null;
    const heartbeatStale = row.status === "running" &&
      (updatedAt === null || Date.now() - updatedAt.getTime() > STALE_MS);

    runs.push({
      runId: String(row._id),
      method,
      status: row.status,
      trigger: row.trigger ?? "cli",
      scope: row.scope,
      ayahCount: row.ayahCount,
      /** Selector flags of a `selected` run, e.g. `["fooladvand"]`. */
      selection: (row.selection ?? []) as string[],
      /** Resolved edition keys of a `selected` run. */
      selectedEditions,
      startedAt: row.startedAt ?? null,
      finishedAt: row.finishedAt ?? null,
      heartbeatStale,
      totals: row.totals,
      progress: row.progress,
      reusedFromLite: row.reusedFromLite ?? 0,
      error: row.error ?? null,
      editions: editionRows,
      failures: failures.slice(0, MAX_REPORTED_FAILURES),
      failuresTruncated: Math.max(0, totalFailed - failures.length),
      remaining: {
        files: remainingFiles,
        failedFiles,
        byEdition,
      },
      resume,
      nextStep,
    });
  }

  return {
    liteEditions: [...LITE_EDITIONS],
    runs,
  };
};
