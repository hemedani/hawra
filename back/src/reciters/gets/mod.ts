import { coreApp } from "../../../mod.ts";
import { getsFn } from "./gets.fn.ts";
import { getsValidator } from "./gets.val.ts";

/**
 * No `preAct`: the reciter catalogue is public reference data — a guest must be able to resolve
 * recitation and translation audio without an account.
 */
export const getsSetup = () =>
  coreApp.acts.setAct({
    schema: "reciter",
    actName: "gets",
    validationRunType: "create",
    validator: getsValidator(),
    fn: getsFn,
  });
