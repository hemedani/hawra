import { coreApp } from "../../../mod.ts";
import { getsFn } from "./gets.fn.ts";
import { getsValidator } from "./gets.val.ts";

/**
 * No `preAct`: catalogue reads are public reference data — a guest must be able to resolve the
 * recitation and translation editions (and their fallback origins) without an account.
 */
export const getsSetup = () =>
  coreApp.acts.setAct({
    schema: "recitationEdition",
    actName: "gets",
    validationRunType: "create",
    validator: getsValidator(),
    fn: getsFn,
  });
