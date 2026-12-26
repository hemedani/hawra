import { type ActFn, ObjectId } from "lesan";
import { coreApp, presetAyahProgress } from "../../../mod.ts";
import type { MyContext } from "@lib";
import { requirePreset } from "../../presets/shared.ts";

const DEFAULT_LIMIT = 500;
const MAX_LIMIT = 1000;

interface PulledRow {
  surah: number;
  ayah: number;
  globalAyah: number;
  page?: number;
  plays: number;
  listenedSec: number;
  firstAt: number;
  lastAt: number;
  lastKind?: string;
  updatedAt?: Date | string | number;
}

/**
 * Pulls the caller's coverage ledger for one preset, ascending by `globalAyah`.
 *
 * Keyset paging (`globalAyah > afterGlobalAyah`) is stable while the ledger is being written,
 * unlike skip paging. The client's merge is the same high-water rule as `syncProgress`, so
 * re-pulling any subset is harmless. Archived presets remain pullable: coverage survives
 * archive.
 */
export const pullProgressFn: ActFn = async (body) => {
  const { user }: MyContext = coreApp.contextFns.getContextModel() as MyContext;
  const { set: { presetClientId, afterGlobalAyah, limit } } = body.details;
  const userId = new ObjectId(user._id);

  const target = await requirePreset(userId, presetClientId);
  const presetId = target._id as ObjectId;

  const requested = limit ?? DEFAULT_LIMIT;
  const pageSize = Math.min(Math.max(Math.trunc(requested), 1), MAX_LIMIT);
  const after = afterGlobalAyah ?? 0;

  const fetched = (await presetAyahProgress
    .aggregation({
      pipeline: [
        {
          $match: {
            "user._id": userId,
            "preset._id": presetId,
            globalAyah: { $gt: after },
          },
        },
        { $sort: { globalAyah: 1 } },
        { $limit: pageSize + 1 },
        {
          $project: {
            _id: 0,
            surah: 1,
            ayah: 1,
            globalAyah: 1,
            page: 1,
            plays: 1,
            listenedSec: 1,
            firstAt: 1,
            lastAt: 1,
            lastKind: 1,
            updatedAt: 1,
          },
        },
      ],
    })
    .toArray()) as unknown as PulledRow[];

  const hasMore = fetched.length > pageSize;
  const page = hasMore ? fetched.slice(0, pageSize) : fetched;
  const rows = page.map((row) => ({
    ...row,
    updatedAt: row.updatedAt === undefined || row.updatedAt === null
      ? null
      : new Date(row.updatedAt).getTime(),
  }));
  const nextAfterGlobalAyah = hasMore && rows.length > 0
    ? Number(rows[rows.length - 1].globalAyah)
    : null;

  return {
    presetClientId,
    rows,
    nextAfterGlobalAyah,
  };
};
