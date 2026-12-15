import { coreApp } from "../mod.ts";
import type { MyContext } from "./context.ts";
import { throwError } from "./throwError.ts";

/**
 * The `Ghost` level is the bootstrap credential (see `models/user.ts` `level`).
 *
 * Modelled on the `tempUser`/`checkGhostUser` pair in the owner's ziwound project: the level is a
 * separate axis from `role`, only `tempUser` can mint one, and infrastructure acts read it off the
 * context that `setUser` populated.
 */
export const isGhost = (level: string | undefined | null): boolean =>
  level === "Ghost";

/**
 * A `preAct` guard: refuses the act unless the authenticated user is `Ghost`.
 *
 * Runs after `setTokens` + `setUser`, so `ctx.user` is the fresh row from the database — a token
 * minted before the level changed cannot carry stale privilege.
 */
export const requireGhost = () => {
  const ctx = coreApp.contextFns.getContextModel() as MyContext;
  if (!isGhost(ctx.user?.level)) {
    throwError("this action is restricted to Ghost users");
  }
};
