import { coreApp } from "../../../mod.ts";
import { requireGhost, setTokens, setUser } from "@lib";
import { bootstrapAudioFn } from "./bootstrapAudio.fn.ts";
import { bootstrapAudioValidator } from "./bootstrapAudio.val.ts";

/**
 * Bootstrap is infrastructure: it writes to the server's disk and reads its mirror accounting.
 * `requireGhost` (after `setTokens` + `setUser`) is the whole authorisation story — no ADMIN_TOKEN
 * env needed, so the act works on a VPS where only the Ghost account exists.
 */
export const bootstrapAudioSetup = () =>
  coreApp.acts.setAct({
    schema: "audioFile",
    actName: "bootstrapAudio",
    validationRunType: "create",
    preAct: [setTokens, setUser, requireGhost],
    validator: bootstrapAudioValidator(),
    fn: bootstrapAudioFn,
  });
