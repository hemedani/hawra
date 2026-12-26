import { coreApp } from "../../../mod.ts";
import { setTokens, setUser } from "@lib";
import { pullProgressFn } from "./pullProgress.fn.ts";
import { pullProgressValidator } from "./pullProgress.val.ts";

export const pullProgressSetup = () =>
  coreApp.acts.setAct({
    schema: "presetAyahProgress",
    actName: "pullProgress",
    validationRunType: "create",
    validator: pullProgressValidator(),
    preAct: [setTokens, setUser],
    fn: pullProgressFn,
  });
