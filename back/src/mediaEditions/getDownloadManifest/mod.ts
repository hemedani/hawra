import { coreApp } from "../../../mod.ts";
import { getDownloadManifestFn } from "./getDownloadManifest.fn.ts";
import { getDownloadManifestValidator } from "./getDownloadManifest.val.ts";

/** No `preAct`: public catalogue metadata (see `mediaEditions/gets`). */
export const getDownloadManifestSetup = () =>
  coreApp.acts.setAct({
    schema: "mediaEdition",
    actName: "getDownloadManifest",
    validationRunType: "create",
    validator: getDownloadManifestValidator(),
    fn: getDownloadManifestFn,
  });
