import { enums, object, optional, string } from "lesan";
import { selectStruct } from "../../../mod.ts";

/**
 * Same shape as `register`: the caller chooses only their email, password and display name. `level`
 * is **not** an input — the act sets it to `Ghost` itself, so there is no request body that can ask
 * for a different level.
 */
export const tempUserValidator = () =>
  object({
    set: object({
      email: string(),
      password: string(),
      displayName: optional(string()),
    }),
    get: optional(
      object({
        token: optional(enums([0, 1])),
        user: optional(selectStruct("user", 1)),
      }),
    ),
  });
