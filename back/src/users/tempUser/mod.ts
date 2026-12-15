import { coreApp } from "../../../mod.ts";
import { tempUserFn } from "./tempUser.fn.ts";
import { tempUserValidator } from "./tempUser.val.ts";

/** No `preAct`: the caller has no account yet — that is the point of the act. */
export const tempUserSetup = () =>
  coreApp.acts.setAct({
    schema: "user",
    actName: "tempUser",
    validationRunType: "create",
    validator: tempUserValidator(),
    fn: tempUserFn,
  });
