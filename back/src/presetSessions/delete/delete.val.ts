import { object, string } from "lesan";

/**
 * Deletes one of the caller's sittings. The device removes a history row locally first and
 * this act is the server-side counterpart (plan 05 BD8): a hard delete scoped to the caller.
 */
export const deleteValidator = () =>
  object({
    set: object({
      /** The sitting the device minted and now wants gone. */
      clientId: string(),
    }),
  });
