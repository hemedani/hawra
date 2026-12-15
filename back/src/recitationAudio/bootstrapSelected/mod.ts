import { coreApp } from "../../../mod.ts";
import { requireGhost, setTokens, setUser } from "@lib";
import { bootstrapSelectedFn } from "./bootstrapSelected.fn.ts";
import { bootstrapSelectedValidator } from "./bootstrapSelected.val.ts";

/** Ghost-only: bootstrap writes to the server's disk, so it uses the same `requireGhost` gate. */
export const bootstrapSelectedSetup = () =>
  coreApp.acts.setAct({
    schema: "audioFile",
    actName: "bootstrapSelected",
    validationRunType: "create",
    preAct: [setTokens, setUser, requireGhost],
    validator: bootstrapSelectedValidator(),
    fn: bootstrapSelectedFn,
  });
