import { coreApp } from "../mod.ts";
import {
  array,
  date,
  defaulted,
  enums,
  number,
  object,
  optional,
  string,
} from "lesan";
import { createUpdateAt } from "../utils/createUpdateAt.ts";

/**
 * One **bootstrap run** — what a `lite` / `full` / `dev` bootstrap was asked to do, how far it got,
 * and what went wrong.
 *
 * The mirror itself (`audioFile`) already records each file's outcome; this collection records the
 * *run* around them, because the questions the owner asks after a bootstrap are about the run:
 *
 * - "what took place?" → `editions` (per-edition stored / skipped / failed / bytes) + `totals`
 * - "what went wrong?" → `failures` per edition (capped; `failed` is the true count) + `error`
 * - "can I resume?" → a run is resumable by construction: re-running the same method skips stored
 *   files and retries failed ones. `progress` + `status` say whether the last attempt finished,
 *   failed, or was interrupted (no heartbeat for a while).
 * - "can I go from lite to full?" → `method` is stamped on every stored `audioFile` row
 *   (`bootstrapMethod`), so a `full` run's `reusedFromLite` count says how many files it skipped
 *   because the lite run had already fetched them.
 */

export const bootstrapScope_pure = object({
  scope: string(),
  fromSurah: number(),
  fromAyah: number(),
  toSurah: number(),
  toAyah: number(),
});

export const bootstrapFailure_pure = object({
  fileKey: string(),
  url: string(),
  error: string(),
});

/** Per-edition outcome. `failures` is capped on write; `failed` is always the full count. */
export const bootstrapEditionResult_pure = object({
  key: string(),
  source: enums(["recitation", "media"]),
  ayahCount: number(),
  fileCount: number(),
  stored: number(),
  skipped: number(),
  failed: number(),
  bytes: number(),
  failures: defaulted(array(bootstrapFailure_pure), []),
});

export const bootstrapTotals_pure = object({
  editions: number(),
  files: number(),
  stored: number(),
  skipped: number(),
  failed: number(),
  bytes: number(),
});

export const bootstrapSkippedEdition_pure = object({
  key: string(),
  source: string(),
  reason: string(),
});

export const bootstrapProgress_pure = object({
  /** The edition currently being fetched, absent between editions. */
  editionKey: optional(string()),
  done: number(),
  total: number(),
});

export const bootstrapRun_pure = {
  method: enums(["dev", "lite", "full", "selected"]),
  status: defaulted(
    enums([
      "running",
      "completed",
      "completed_with_errors",
      "failed",
      "interrupted",
    ]),
    "running",
  ),
  scope: bootstrapScope_pure,
  ayahCount: number(),
  /** Selector flags used by a `selected` run (e.g. `["fooladvand"]`) — kept for the resume call. */
  selection: defaulted(array(string()), []),
  /** Resolved edition keys of a `selected` run (the exact set the run covers). */
  selectedEditions: defaulted(array(string()), []),
  editions: defaulted(array(bootstrapEditionResult_pure), []),
  skipped: defaulted(array(bootstrapSkippedEdition_pure), []),
  totals: bootstrapTotals_pure,
  progress: bootstrapProgress_pure,
  /** For a `full` run: stored files that were already there from a `lite` run (skipped). */
  reusedFromLite: defaulted(number(), 0),
  error: optional(string()),
  /** Who started it: the CLI (`deno task bootstrap`) or the Ghost-gated act. */
  trigger: defaulted(enums(["cli", "api"]), "cli"),
  startedAt: date(),
  finishedAt: optional(date()),
  ...createUpdateAt,
};

export const bootstrapRun_relations = {};

export const bootstrapRuns = () =>
  coreApp.odm.newModel(
    "bootstrapRun",
    bootstrapRun_pure,
    bootstrapRun_relations,
    {
      createIndex: {
        indexSpec: { startedAt: -1 },
      },
    },
  );
