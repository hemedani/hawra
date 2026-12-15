import type { ActFn, Document } from "lesan";
import { audioFile } from "../../../mod.ts";

/**
 * The **per-file report**: which audio files this server holds, where each one was fetched from,
 * and which bootstrap method fetched it.
 *
 * `sourceUrl` is the exact upstream URL the mirror fetched; `sourceHost` is its host, so "how were
 * these retrieved?" is readable at a glance (`asset.nasimrezvan.com`, `apiquran.inoor.ir`,
 * `cdn.islamic.network`). `bootstrapMethod` is `lite` / `full` / `dev` — the method of the run that
 * last stored the file; a full run that skips a lite file leaves `lite` in place, so the split
 * between "came in with lite" and "added by full" is visible per file.
 *
 * The aggregates (`byMethod`, `byEdition`, `totals`) are computed over the whole filtered set, not
 * just the returned page — paging through 25k rows must not make the totals shrink.
 */

const FILE_FIELDS = {
  _id: 1,
  editionKey: 1,
  fileKey: 1,
  kind: 1,
  surah: 1,
  ayah: 1,
  juz: 1,
  globalAyah: 1,
  relativePath: 1,
  sourceUrl: 1,
  bootstrapMethod: 1,
  status: 1,
  bytes: 1,
  sha256: 1,
  contentType: 1,
  attempts: 1,
  error: 1,
  fetchedAt: 1,
} as const;

const hostOf = (url: unknown): string | null => {
  if (typeof url !== "string" || url.length === 0) return null;
  try {
    return new URL(url).host;
  } catch {
    return null;
  }
};

export const getDownloadedAudioReportFn: ActFn = async (body) => {
  const { set } = body.details;

  const match: Document = {};
  if (set.method) match.bootstrapMethod = set.method;
  if (set.editionKey) match.editionKey = set.editionKey;
  if (set.status) match.status = set.status;
  if (set.surah !== undefined) match.surah = set.surah;

  const grouped = await audioFile
    .aggregation({
      pipeline: [
        { $match: match },
        {
          $group: {
            _id: {
              editionKey: "$editionKey",
              method: "$bootstrapMethod",
              status: "$status",
            },
            files: { $sum: 1 },
            bytes: { $sum: "$bytes" },
          },
        },
      ],
      projection: { _id: 1, files: 1, bytes: 1 },
    })
    .toArray();

  const byMethodMap = new Map<
    string,
    { files: number; bytes: number; stored: number; failed: number }
  >();
  const byEditionMap = new Map<
    string,
    { files: number; bytes: number; stored: number; failed: number }
  >();
  const totals = { files: 0, bytes: 0, stored: 0, failed: 0 };

  for (const row of grouped) {
    const id = row._id as {
      editionKey: string;
      method?: string;
      status: string;
    };
    const files = row.files as number;
    const bytes = row.bytes as number;
    totals.files += files;
    totals.bytes += bytes;
    if (id.status === "stored") totals.stored += files;
    else totals.failed += files;

    const methodKey = id.method ?? "unknown";
    const methodBucket = byMethodMap.get(methodKey) ??
      { files: 0, bytes: 0, stored: 0, failed: 0 };
    methodBucket.files += files;
    methodBucket.bytes += bytes;
    if (id.status === "stored") methodBucket.stored += files;
    else methodBucket.failed += files;
    byMethodMap.set(methodKey, methodBucket);

    const editionBucket = byEditionMap.get(id.editionKey) ??
      { files: 0, bytes: 0, stored: 0, failed: 0 };
    editionBucket.files += files;
    editionBucket.bytes += bytes;
    if (id.status === "stored") editionBucket.stored += files;
    else editionBucket.failed += files;
    byEditionMap.set(id.editionKey, editionBucket);
  }

  const limit = Math.min(Math.max(set.limit ?? 100, 1), 1000);
  const page = Math.max(set.page ?? 1, 1);

  const rows = await audioFile
    .aggregation({
      pipeline: [
        { $match: match },
        { $sort: { editionKey: 1, fileKey: 1 } },
        { $skip: (page - 1) * limit },
        { $limit: limit },
      ],
      projection: { ...FILE_FIELDS },
    })
    .toArray();

  return {
    filters: {
      method: set.method ?? null,
      editionKey: set.editionKey ?? null,
      status: set.status ?? null,
      surah: set.surah ?? null,
    },
    totals,
    byMethod: [...byMethodMap.entries()]
      .sort(([a], [b]) => a.localeCompare(b))
      .map(([method, bucket]) => ({ method, ...bucket })),
    byEdition: [...byEditionMap.entries()]
      .sort(([a], [b]) => a.localeCompare(b))
      .map(([editionKey, bucket]) => ({ editionKey, ...bucket })),
    page,
    limit,
    files: rows.map((row) => ({
      editionKey: row.editionKey,
      fileKey: row.fileKey,
      kind: row.kind,
      surah: row.surah ?? null,
      ayah: row.ayah ?? null,
      juz: row.juz ?? null,
      globalAyah: row.globalAyah ?? null,
      relativePath: row.relativePath,
      sourceUrl: row.sourceUrl,
      sourceHost: hostOf(row.sourceUrl),
      bootstrapMethod: row.bootstrapMethod ?? null,
      status: row.status,
      bytes: row.bytes,
      sha256: row.sha256 ?? null,
      contentType: row.contentType ?? null,
      attempts: row.attempts ?? 1,
      error: row.error ?? null,
      fetchedAt: row.fetchedAt ?? null,
    })),
  };
};
