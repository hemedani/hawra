# Plan 07 — Diagnose malformed request bodies at the parse boundary

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** executed 2026-12-21 — no framework hook exists; client-side debug trace added (BD4).
Drafted 2026-12-21 from the owner's VPS log. Companion prompt:
[`../prompts/07-request-body-diagnostics.md`](../prompts/07-request-body-diagnostics.md).
This plan adds **no act, no field, no migration**. It is about making one class of failure
identifiable instead of anonymous.

---

## 1. Goal

The VPS error log contains:

```
Error decoding body: SyntaxError: Expected ',' or '}' after property value in JSON at position 47 (line 1 column 48)
    at JSON.parse (<anonymous>)
    at decodeJsonBody (jsr:@hemedani/lesan/0.2.4/src/core/utils/checkWants.ts:47:14)
    ...
```

That line is emitted by the **external** Lesan framework
(`jsr:@hemedani/lesan@^0.2.4`, `checkWants.ts:140`). It logs only the `SyntaxError` — never the
raw body, a correlation id, or the `model`/`act` — and it happens **before** act dispatch, so none
of this repository's validators or acts ever see the request. The owner cannot tell whether the
bad body came from the app, an old build, or a playground call.

**Goal:** when a request body cannot be parsed, log enough bounded, redacted context to name the
caller and the payload shape, so a recurrence can be traced in one step. No wire or act change.

## 2. Decisions

| ID | Decision | Why |
|---|---|---|
| BD1 | The app's current client cannot emit an unescaped string: every body is a `@Serializable` `LesanRequest` encoded by kotlinx.serialization. The malformed body is therefore **not explained** by the shipped client. | Do not "fix" a client that is not broken; find out who sent it first. |
| BD2 | Instrument at the **HTTP boundary**, before `JSON.parse` — not in acts, validators or preActs. | Parsing fails before any of those run. |
| BD3 | Log a **bounded, redacted** body (first N chars, token/password/email masked) plus a correlation id, method/path and a timestamp. | A raw body would write credentials and Quran-user data to disk logs on a public VPS. |
| BD4 | Prefer an extension point on the Lesan server if one exists; if none exists, keep the backend unchanged and add the equivalent **client-side outgoing-body log** in debug builds as the primary diagnostic, and record that choice here. | `coreApp.runServer` owns the Deno handler; wrapping it may not be supported. |
| BD5 | Leave the `Error decoding body` behaviour as-is (no custom 400 body with the offending text). | Changing framework error responses is out of this repository's control and could leak payloads. |

## 3. Tasks

- [x] **1.** Read Lesan 0.2.4's `runServer` / `serveLesan` / `parsedBody` source and determine whether a pre-parse hook or handler wrapper is exposed. **Finding: none.** `lesanServer` (`src/server/mod.ts`) builds a private handler and passes it to `http.serve({ port }, handler)`; the body is parsed inside `parsBody` (`src/core/utils/checkWants.ts`) via `JSON.parse(await req.text())`. The package exports only `./mod.ts`, and `lesan()` exposes `runServer` with no pre-parse or handler-wrapper option (`serveLesan`, `lesanFns` and `parsBody` are not reachable through the public export).
- [x] **2.** If exposed: add a thin logger in `back/mod.ts` … → **not applicable** (no hook exposed; BD4 fallback taken).
- [x] **3.** If not exposed: add client-side debug logging of the exact serialized request body (with the same redaction) in `LesanClient`, and record the decision here — no backend code change. Done in `mobile/android`: `LesanClient` now encodes the request once as `LesanJson`, sends those exact bytes, and on a failed call logs them through `RequestTrace.failedCall` (`BuildConfig.DEBUG` only, `HawraaWire` tag). `redactBody` masks `token` / `password` / `email`, then bounds the body to 512 chars. Backend code unchanged.
- [x] **4.** Add a test/demo of the redaction function with a body containing `token`, `password` and `email`. `mobile/android/app/src/test/kotlin/ir/hawraa/quran/RequestTraceTest.kt` (5 tests: masking, nested `set.token`, escaped quotes, redact-before-truncate, verbatim short body).
- [x] **5.** Verify `deno check mod.ts && deno lint && deno fmt --check`; update `docs/summary.md` with the finding. All green; backend unchanged, `deno test` also green.

## 4. Progress log

- 2026-12-21 — Plan drafted. Diagnosis: body parsing happens in the external framework's `checkWants.ts` before act dispatch, so the current VPS log cannot identify the caller. Client wire bodies are produced by kotlinx.serialization and cannot contain an unescaped quote; NaN/Infinity would give a different SyntaxError, so neither mechanism explains position 47. BD4 keeps the plan honest about the framework boundary.
- 2026-12-21 — Task 1 complete. Inspected `jsr:@hemedani/lesan@0.2.4`: `runServer` owns a private handler and calls `http.serve({ port }, handler)`; `parsBody` parses the body with `JSON.parse(await req.text())` inside `checkWants.ts`. The package has a single export (`./mod.ts`) and `lesan()` returns only `{ schemas, acts, odm, runServer, contextFns, generateSchemTypes }`. No pre-parse hook, middleware slot or handler wrapper is exposed. Monkeypatching `Deno.serve` was considered and rejected as unsupported and fragile. BD4 fallback applies; task 2 is not applicable and no backend file changed.
- 2026-12-21 — Task 3 complete (mobile/android). `LesanClient` now serialises the request with `LesanJson` (`explicitNulls = false`) and sends those exact bytes; on a thrown call or a `success: false` envelope it calls `RequestTrace.failedCall`, which logs at `BuildConfig.DEBUG` only (`HawraaWire`) with the model/act-bearing prefix, reason, byte count and `redactBody` output. `redactBody` masks `token`/`password`/`email`, then bounds the output to 512 chars (redaction runs before the cut). Ruling: log on failed calls rather than every call — a parse failure always fails, and logging every sync batch would drown logcat. Cost if wrong: a request that fails only upstream (none observed) would not have a preceding body line. HTTP status non-2xx still decodes the Lesan envelope, so the server's parse-error `message` reaches `failedCall` through `LesanException`.
- 2026-12-21 — Task 4 complete. Added `RequestTraceTest` (5 tests) in `mobile/android/app/src/test/kotlin/ir/hawraa/quran/RequestTraceTest.kt`; observed RED (unresolved `redactBody`), then GREEN. Covers token/password/email masking, nested `set.token`, escaped quotes in a secret, truncation after redaction, and a short body returned verbatim.
- 2026-12-21 — Task 5 complete. Backend unchanged: `deno check mod.ts`, `deno lint`, `deno fmt --check` and `deno test --allow-all content/ src/` all pass. Mobile: targeted `RequestTraceTest` green and debug APK builds. Updated `docs/summary.md` §10 with the boundary finding. The original `Done when` (server log carries the context) cannot be met without a framework hook; the client trace is the documented substitute (BD4).
