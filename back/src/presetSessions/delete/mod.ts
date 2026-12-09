import { coreApp } from "../../../mod.ts";
import { deleteFn } from "./delete.fn.ts";
import { deleteValidator } from "./delete.val.ts";
import { setTokens, setUser } from "@lib";

/**
 * `presetSession/delete` — the device's own history delete (plan 05 BD8).
 *
 * Registered under the real model (`presetSession`), authenticated with the standard chain,
 * and scoped inside the act to the caller.
 */
export const deleteSetup = () =>
  coreApp.acts.setAct({
    schema: "presetSession",
    actName: "delete",
    validationRunType: "create",
    validator: deleteValidator(),
    preAct: [setTokens, setUser],
    fn: deleteFn,
  });
