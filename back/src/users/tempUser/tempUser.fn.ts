import type { ActFn } from "lesan";
import { user } from "../../../mod.ts";
import {
  hashPassword,
  looksLikeEmail,
  MIN_PASSWORD_LENGTH,
  normalizeEmail,
  throwError,
} from "@lib";
import { sessionResponse } from "../shared.ts";

/**
 * Creates the one `Ghost` account — the credential the bootstrap acts require.
 *
 * Adapted from the owner's ziwound `tempUser`: the account is inserted with `level: "Ghost"` and
 * the act returns a session (token + user) so the operator can immediately call
 * `audioFile/bootstrapAudio` without a second login round trip.
 *
 * One deliberate difference from ziwound: the one-shot guard counts **Ghost** users, not users at
 * all. ziwound refuses when *any* user exists, which works on an empty database; this server may
 * already have ordinary reader accounts (and does), so "no user at all" would make the act
 * uncallable exactly where it is needed. Refusing once a Ghost exists keeps the same property that
 * matters — the privilege can be minted only once, first caller wins.
 */
export const tempUserFn: ActFn = async (body) => {
  const { set, get } = body.details;

  const existingGhost = await user.findOne({
    filters: { level: "Ghost" },
    projection: { _id: 1 },
  });
  if (existingGhost) throwError("Can not do this Action!!");

  const email = normalizeEmail(set.email);
  if (!looksLikeEmail(email)) {
    throwError("that email address does not look valid");
  }
  if (set.password.length < MIN_PASSWORD_LENGTH) {
    throwError(
      `the password must be at least ${MIN_PASSWORD_LENGTH} characters`,
    );
  }

  const taken = await user.findOne({
    filters: { email },
    projection: { _id: 1 },
  });
  if (taken) throwError("an account with this email already exists");

  const { hash, salt, iterations } = await hashPassword(set.password);

  let insertedId;
  try {
    const inserted = await user.insertOne({
      doc: {
        email,
        ...(set.displayName ? { displayName: set.displayName.trim() } : {}),
        passwordHash: hash,
        passwordSalt: salt,
        passwordIterations: iterations,
        role: "user",
        level: "Ghost",
        status: "active",
        lastLoginAt: new Date(),
        createdAt: new Date(),
        updatedAt: new Date(),
      },
      projection: { _id: 1 },
    });
    insertedId = inserted?._id;
  } catch (error) {
    // Two concurrent calls racing the Ghost check: the unique index on `email` is not the guard
    // here, so re-check the level and answer with the same sentence as the loser of the check.
    const message = error instanceof Error ? error.message : String(error);
    if (
      message.includes("E11000") || message.toLowerCase().includes("duplicate")
    ) {
      throwError("Can not do this Action!!");
    }
    throw error;
  }

  if (!insertedId) throwError("the account was not created");

  return sessionResponse(insertedId, get?.user);
};
