import { coreApp } from "../../../mod.ts";
import { requireGhost, setTokens, setUser } from "@lib";
import { getDownloadedAudioReportFn } from "./getDownloadedAudioReport.fn.ts";
import { getDownloadedAudioReportValidator } from "./getDownloadedAudioReport.val.ts";

export const getDownloadedAudioReportSetup = () =>
  coreApp.acts.setAct({
    schema: "audioFile",
    actName: "getDownloadedAudioReport",
    validationRunType: "create",
    preAct: [setTokens, setUser, requireGhost],
    validator: getDownloadedAudioReportValidator(),
    fn: getDownloadedAudioReportFn,
  });
