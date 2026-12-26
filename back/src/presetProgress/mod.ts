import { getMyStatisticsSetup } from "./getMyStatistics/mod.ts";
import { getPresetPartsSetup } from "./getPresetParts/mod.ts";
import { pullProgressSetup } from "./pullProgress/mod.ts";
import { syncProgressSetup } from "./syncProgress/mod.ts";

export const presetProgressSetup = () => {
  syncProgressSetup();
  getPresetPartsSetup();
  pullProgressSetup();
  getMyStatisticsSetup();
};
