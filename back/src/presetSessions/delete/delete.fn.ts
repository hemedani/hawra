import { type ActFn, ObjectId } from "lesan";
import { coreApp, presetSession } from "../../../mod.ts";
import { type MyContext, throwError } from "@lib";

/**
 * Hard-deletes one of the caller's sittings (plan 05 BD8).
 *
 * The row is minted and owned by one device and is never shared, so a tombstone would add a
 * merge rule and a filter on every read for a row nobody else can see. Ownership is part of the
 * filter — a forged `clientId` cannot reach another user's row, and a miss is indistinguishable
 * from "not yours". The `user` reverse array is cleaned by Lesan when the child is deleted; the
 * session has no children of its own, so no cascade is needed.
 */
export const deleteFn: ActFn = async (body) => {
  const { user }: MyContext = coreApp.contextFns.getContextModel() as MyContext;
  const { set } = body.details;
  const userId = new ObjectId(user._id);

  const existing = await presetSession.findOne({
    filters: { "user._id": userId, clientId: set.clientId },
    projection: { _id: 1 },
  });
  if (!existing) throwError(`preset session ${set.clientId} was not found`);

  await presetSession.deleteOne({
    filter: { _id: existing._id, "user._id": userId },
  });

  return { deleted: true, clientId: set.clientId };
};
