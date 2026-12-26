import { coreApp } from "../../../mod.ts";
import { setTokens, setUser } from "@lib";
import { getMyStatisticsFn } from "./getMyStatistics.fn.ts";
import { getMyStatisticsValidator } from "./getMyStatistics.val.ts";

export const getMyStatisticsSetup = () =>
  coreApp.acts.setAct({
    schema: "presetAyahProgress",
    actName: "getMyStatistics",
    validationRunType: "create",
    validator: getMyStatisticsValidator(),
    preAct: [setTokens, setUser],
    fn: getMyStatisticsFn,
  });
