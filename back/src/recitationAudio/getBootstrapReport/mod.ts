import { coreApp } from "../../../mod.ts";
import { requireGhost, setTokens, setUser } from "@lib";
import { getBootstrapReportFn } from "./getBootstrapReport.fn.ts";
import { getBootstrapReportValidator } from "./getBootstrapReport.val.ts";

export const getBootstrapReportSetup = () =>
  coreApp.acts.setAct({
    schema: "audioFile",
    actName: "getBootstrapReport",
    validationRunType: "create",
    preAct: [setTokens, setUser, requireGhost],
    validator: getBootstrapReportValidator(),
    fn: getBootstrapReportFn,
  });
