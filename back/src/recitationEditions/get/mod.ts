import { coreApp } from "../../../mod.ts";
import { getFn } from "./get.fn.ts";
import { getValidator } from "./get.val.ts";

/** No `preAct`: public reference data (see `recitationEditions/gets`). */
export const getSetup = () =>
  coreApp.acts.setAct({
    schema: "recitationEdition",
    actName: "get",
    validationRunType: "create",
    validator: getValidator(),
    fn: getFn,
  });
