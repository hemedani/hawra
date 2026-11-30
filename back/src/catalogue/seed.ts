import {
  audioFile,
  mediaEdition,
  recitationEdition,
  reciter,
} from "../../mod.ts";
import type { ObjectId } from "lesan";
import {
  type EditionSeed,
  FALLBACK_TEMPLATES,
  MEDIA_EDITIONS,
  type MediaEditionSeed,
  RECITATION_EDITIONS,
  RECITERS,
  type ReciterSeed,
  RETIRED_MEDIA_EDITIONS,
  RETIRED_RECITATION_EDITIONS,
} from "./sources.ts";

/**
 * Writes the source registry into the database. Idempotent: every row is keyed by its stable slug,
 * so a re-run updates in place and never duplicates.
 *
 * It lives here rather than in the root `seed.ts` because two things need it: `deno task seed` on its
 * own, and `deno task bootstrap`, which must be sure the catalogue exists *before* it starts
 * downloading 6236 files per edition. One function, one truth — a bootstrap that carried its own copy
 * of the table would drift from the seed within a commit or two.
 *
 * `import.meta.main` is the runner guard, so `deno run seed.ts` works while importing this module from
 * the bootstrap tool does not re-run the seed.
 */

export interface SeedCounts {
  inserted: number;
  updated: number;
}

export interface CatalogueSeedReport {
  reciters: SeedCounts;
  editions: SeedCounts;
  mediaEditions: SeedCounts;
  /** Catalogue rows this run deleted. */
  retired: string[];
  /**
   * `audioFile` rows left pointing at a key that no longer has a catalogue entry. Their bytes are
   * still on disk under `uploads/recitation/<key>/` — deleting gigabytes is not a seed's job, so this
   * only reports the directories so an operator can reclaim them deliberately.
   */
  orphanedMirrorRows: number;
  orphanedPaths: string[];
}

const emptyCounts = (): SeedCounts => ({ inserted: 0, updated: 0 });

const upsertReciter = async (
  seed: ReciterSeed,
): Promise<"inserted" | "updated"> => {
  const doc = { ...seed, isActive: true, updatedAt: new Date() };
  const existing = await reciter.findOne({
    filters: { key: seed.key },
    projection: { _id: 1 },
  });

  if (existing) {
    await reciter.findOneAndUpdate({
      filter: { _id: existing._id },
      update: { $set: doc },
      projection: { _id: 1 },
    });
    return "updated";
  }

  await reciter.insertOne({
    doc: { ...doc, createdAt: new Date() },
    projection: { _id: 1 },
  });
  return "inserted";
};

const upsertEdition = async (
  seed: EditionSeed,
  reciterId: ObjectId,
): Promise<"inserted" | "updated"> => {
  const { reciterKey: _ignored, isDefault, ...rest } = seed;
  const doc = {
    ...rest,
    isDefault: isDefault ?? false,
    fileExtension: "mp3",
    // Plan 04: the chains live in one table rather than in every row, because most of them are a
    // two-way relationship between archives and writing them inline would mean restating the partner
    // on each side and getting one of the two directions wrong.
    fallbackTemplates: [...(FALLBACK_TEMPLATES[seed.key] ?? [])],
    updatedAt: new Date(),
  };

  const existing = await recitationEdition.findOne({
    filters: { key: seed.key },
    projection: { _id: 1 },
  });

  if (existing) {
    await recitationEdition.findOneAndUpdate({
      filter: { _id: existing._id },
      update: { $set: doc },
      projection: { _id: 1 },
    });
    return "updated";
  }

  await recitationEdition.insertOne({
    doc: { ...doc, createdAt: new Date() },
    // The reverse array (`reciter.editions`) is Lesan's job; this is the only place the link is made.
    relations: {
      reciter: { _ids: reciterId, relatedRelations: { editions: true } },
    } as never,
    projection: { _id: 1 },
  });
  return "inserted";
};

const upsertMediaEdition = async (
  seed: MediaEditionSeed,
): Promise<"inserted" | "updated"> => {
  const { isDefault, ...rest } = seed;
  const doc = {
    ...rest,
    isDefault: isDefault ?? false,
    fallbackTemplates: [...(FALLBACK_TEMPLATES[seed.key] ?? [])],
    updatedAt: new Date(),
  };

  const existing = await mediaEdition.findOne({
    filters: { key: seed.key },
    projection: { _id: 1, availability: 1 },
  });

  if (existing) {
    // `availability` is never overwritten once set, so a re-seed cannot disable a source the owner
    // just turned on by hand. Only a row that never had it falls back to the table's value.
    const set = {
      ...doc,
      availability: existing.availability ?? seed.availability,
    };
    await mediaEdition.findOneAndUpdate({
      filter: { _id: existing._id },
      update: { $set: set },
      projection: { _id: 1 },
    });
    return "updated";
  }

  await mediaEdition.insertOne({
    // A raw insert bypasses the model's `defaulted`, so the field must be written explicitly or it
    // lands as `undefined` rather than as the table's value.
    doc: { ...doc, availability: seed.availability, createdAt: new Date() },
    projection: { _id: 1 },
  });
  return "inserted";
};

/**
 * Retire a recitation edition: delete the row, cascading the reverse link on its reciter.
 *
 * Lesan blocks deleting a parent while a reverse array still references it, and the reciter is the
 * parent here — so the link has to go through the model rather than by dropping the document behind
 * its back. `hardCascade` is the supported way. The mirrored *bytes* are left alone on purpose; see
 * [orphanReport].
 */
const retireRecitationEdition = async (key: string): Promise<boolean> => {
  const existing = await recitationEdition.findOne({
    filters: { key },
    projection: { _id: 1 },
  });
  if (!existing) return false;
  await recitationEdition.deleteOne({
    filter: { _id: existing._id },
    hardCascade: true,
  });
  return true;
};

const retireMediaEdition = async (key: string): Promise<boolean> => {
  const existing = await mediaEdition.findOne({
    filters: { key },
    projection: { _id: 1 },
  });
  if (!existing) return false;
  await mediaEdition.deleteOne({ filter: { _id: existing._id } });
  return true;
};

/**
 * Count — and locate — the mirror rows left behind by a retired edition.
 *
 * Reporting rather than deleting is deliberate. `uploads/recitation/<key>/` can hold gigabytes, and a
 * seed that silently reclaims them would be an unrecoverable side effect of a command that reads like
 * metadata maintenance. The operator sees the number and removes the directory deliberately.
 */
const orphanReport = async (
  keys: readonly string[],
): Promise<{ rows: number; paths: string[] }> => {
  if (keys.length === 0) return { rows: 0, paths: [] };
  const rows = await audioFile
    .find({
      filters: { editionKey: { $in: [...keys] } },
      projection: { editionKey: 1, relativePath: 1 },
    })
    .toArray();
  return {
    rows: rows.length,
    // `relativePath` starts with the edition key, so the first segment is the directory to reclaim.
    paths: [
      ...new Set(
        rows.map((row) => (row.relativePath as string).split("/")[0] ?? ""),
      ),
    ].filter(Boolean),
  };
};

export const seedCatalogue = async (
  log: (line: string) => void = () => {},
): Promise<CatalogueSeedReport> => {
  const report: CatalogueSeedReport = {
    reciters: emptyCounts(),
    editions: emptyCounts(),
    mediaEditions: emptyCounts(),
    retired: [],
    orphanedMirrorRows: 0,
    orphanedPaths: [],
  };

  const reciterIdByKey = new Map<string, ObjectId>();

  for (const seed of RECITERS) {
    const outcome = await upsertReciter(seed);
    report.reciters[outcome] += 1;
    const row = await reciter.findOne({
      filters: { key: seed.key },
      projection: { _id: 1 },
    });
    if (!row) throw new Error(`reciter not written: ${seed.key}`);
    reciterIdByKey.set(seed.key, row._id as ObjectId);
    log(`reciter ${outcome}: ${seed.key}`);
  }

  for (const seed of RECITATION_EDITIONS) {
    const reciterId = reciterIdByKey.get(seed.reciterKey);
    if (!reciterId) throw new Error(`unknown reciterKey: ${seed.reciterKey}`);
    const outcome = await upsertEdition(seed, reciterId);
    report.editions[outcome] += 1;
    log(`edition ${outcome}: ${seed.key}`);
  }

  for (const seed of MEDIA_EDITIONS) {
    const outcome = await upsertMediaEdition(seed);
    report.mediaEditions[outcome] += 1;
    log(`media edition ${outcome}: ${seed.key}`);
  }

  for (const key of RETIRED_RECITATION_EDITIONS) {
    if (await retireRecitationEdition(key)) {
      report.retired.push(key);
      log(`edition retired: ${key}`);
    }
  }
  for (const key of RETIRED_MEDIA_EDITIONS) {
    if (await retireMediaEdition(key)) {
      report.retired.push(key);
      log(`media edition retired: ${key}`);
    }
  }

  // Report-only: the bytes stay until someone asks for them back.
  const orphans = await orphanReport(report.retired);
  report.orphanedMirrorRows = orphans.rows;
  report.orphanedPaths = orphans.paths;

  return report;
};
