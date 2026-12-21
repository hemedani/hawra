# Plan 07 — Diagnose malformed request bodies at the parse boundary

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** drafted 2026-12-21 from the owner's VPS log. Companion prompt:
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

- [ ] **1.** Read Lesan 0.2.4's `runServer` / `serveLesan` / `parsedBody` source and determine whether a pre-parse hook or handler wrapper is exposed.
- [ ] **2.** If exposed: add a thin logger in `back/mod.ts` that assigns a correlation id, logs method/path/remote address and a redacted prefix of the body on parse failure, and passes the request through unchanged.
- [ ] **3.** If not exposed: add client-side debug logging of the exact serialized request body (with the same redaction) in `LesanClient`, and record the decision here — no backend code change.
- [ ] **4.** Add a test/demo of the redaction function with a body containing `token`, `password` and `email`.
- [ ] **5.** Verify `deno check mod.ts && deno lint && deno fmt --check`; update `docs/summary.md` with the finding.

## 4. Progress log

- 2026-12-21 — Plan drafted. Diagnosis: body parsing happens in the external framework's `checkWants.ts` before act dispatch, so the current VPS log cannot identify the caller. Client wire bodies are produced by kotlinx.serialization and cannot contain an unescaped quote; NaN/Infinity would give a different SyntaxError, so neither mechanism explains position 47. BD4 keeps the plan honest about the framework boundary.
