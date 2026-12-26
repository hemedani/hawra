import { type ActFn, ObjectId } from "lesan";
import { coreApp, preset, presetAyahProgress } from "../../../mod.ts";
import type { MyContext } from "@lib";
import { TOTAL_AYAHS } from "../../../content/quranIndex.ts";
import {
  foldStatistics,
  type PerAyahAggregate,
  type PerPresetAggregate,
  type PresetMeta,
} from "../statistics.ts";

/**
 * Whole-Quran repeat statistics for the caller.
 *
 * Two small aggregations keep raw ledger rows out of Deno memory: one groups by `globalAyah`
 * (bounded by the 6,236-verse mushaf) and one groups by `preset._id` (bounded by the user's
 * preset count). The pure `foldStatistics` then applies the same formulas as the Android
 * `PresetStatisticsCalculator`.
 */
export const getMyStatisticsFn: ActFn = async () => {
  const { user }: MyContext = coreApp.contextFns.getContextModel() as MyContext;
  const userId = new ObjectId(user._id);

  const perAyah = (await presetAyahProgress
    .aggregation({
      pipeline: [
        {
          $match: {
            "user._id": userId,
            globalAyah: { $gte: 1, $lte: TOTAL_AYAHS },
          },
        },
        {
          $group: {
            _id: "$globalAyah",
            plays: {
              $sum: { $cond: [{ $gt: ["$plays", 1] }, "$plays", 1] },
            },
            listenedSec: {
              $sum: {
                $cond: [{ $gt: ["$listenedSec", 0] }, "$listenedSec", 0],
              },
            },
            firstAt: {
              $min: {
                $cond: [{ $gt: ["$firstAt", 0] }, "$firstAt", null],
              },
            },
            lastAt: {
              $max: {
                $cond: [{ $gt: ["$lastAt", 0] }, "$lastAt", null],
              },
            },
          },
        },
      ],
    })
    .toArray()) as unknown as PerAyahAggregate[];

  const perPreset = (await presetAyahProgress
    .aggregation({
      pipeline: [
        {
          $match: {
            "user._id": userId,
            globalAyah: { $gte: 1, $lte: TOTAL_AYAHS },
          },
        },
        {
          $group: {
            _id: "$preset._id",
            clientId: { $first: "$preset.clientId" },
            coveredAyahs: { $sum: 1 },
            repeatedAyahs: {
              $sum: { $cond: [{ $gte: ["$plays", 2] }, 1, 0] },
            },
            totalPlays: {
              $sum: { $cond: [{ $gt: ["$plays", 1] }, "$plays", 1] },
            },
            listenedSec: {
              $sum: {
                $cond: [{ $gt: ["$listenedSec", 0] }, "$listenedSec", 0],
              },
            },
            firstAt: {
              $min: {
                $cond: [{ $gt: ["$firstAt", 0] }, "$firstAt", null],
              },
            },
            lastAt: {
              $max: {
                $cond: [{ $gt: ["$lastAt", 0] }, "$lastAt", null],
              },
            },
          },
        },
      ],
    })
    .toArray()) as unknown as PerPresetAggregate[];

  const presets = (await preset.find({
    filters: { "user._id": userId },
    projection: { _id: 1, clientId: 1, name: 1, mode: 1, isArchived: 1 },
  }).toArray()) as unknown as PresetMeta[];

  return foldStatistics(perAyah, perPreset, presets);
};
