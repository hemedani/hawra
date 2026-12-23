import { coreApp } from "../../../mod.ts";
import { getsFn } from "./gets.fn.ts";
import { getsValidator } from "./gets.val.ts";

/**
 * No `preAct`: the media catalogue (guya translation/tafsir audio) is public reference data — a
 * guest must be able to resolve translation audio and its fallback origins without an account.
 */
export const getsSetup = () =>
  coreApp.acts.setAct({
    schema: "mediaEdition",
    actName: "gets",
    validationRunType: "create",
    validator: getsValidator(),
    fn: getsFn,
  });
