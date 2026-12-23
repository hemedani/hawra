import { coreApp } from "../../../mod.ts";
import { getDownloadManifestFn } from "./getDownloadManifest.fn.ts";
import { getDownloadManifestValidator } from "./getDownloadManifest.val.ts";

/**
 * No `preAct`: a download manifest is catalogue metadata (file URLs plus mirror coordinates) and
 * must be readable by a guest so offline downloads work without an account.
 */
export const getDownloadManifestSetup = () =>
  coreApp.acts.setAct({
    schema: "recitationEdition",
    actName: "getDownloadManifest",
    validationRunType: "create",
    validator: getDownloadManifestValidator(),
    fn: getDownloadManifestFn,
  });
