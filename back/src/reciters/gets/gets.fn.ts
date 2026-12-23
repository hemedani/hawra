import { type ActFn, type Document } from "lesan";
import { reciter } from "../../../mod.ts";
import { projectionOrPure } from "@lib";

/**
 * The reciter catalogue, with each reciter's editions embedded.
 *
 * Read-only reference data: it is seeded from the deploy, not created by users, so there is
 * no `add` act. A new reciter is a data change (see `docs/plans`), not a release.
 *
 * Public: no `preAct`, and no `user` check — guests resolve recitation and translation audio
 * without an account (plan 08).
 */
export const getsFn: ActFn = async (body) => {
  const { set: { key, includeInactive }, get } = body.details;

  const match: Document = {};
  if (key) match.key = key;
  if (!includeInactive) match.isActive = true;

  return await reciter
    .aggregation({
      pipeline: [
        { $match: match },
        { $sort: { sortOrder: 1, "nameEn": 1 } },
      ],
      projection: projectionOrPure(get, "reciter"),
    })
    .toArray();
};
