# Prompt 07 — Malformed body on the VPS

> Faithful record of the user's instruction. Companion:
> [`../plans/07-request-body-diagnostics.md`](../plans/07-request-body-diagnostics.md).

## Original brief (2026-12-21, verbatim)

> Of course, there are some errors like this in the log in VPS, if we need to do anything in backend
> please create plan and prompt here `/Users/syd/work/Hawraa/back/docs`:
>
> ```
> Error decoding body: SyntaxError: Expected ',' or '}' after property value in JSON at position 47 (line 1 column 48)
>     at JSON.parse (<anonymous>)
>     at decodeJsonBody (https://jsr.io/@hemedani/lesan/0.2.4/src/core/utils/checkWants.ts:47:14)
>     at decodeBody (https://jsr.io/@hemedani/lesan/0.2.4/src/core/utils/checkWants.ts:113:14)
>     ...
> ```

## Standing constraint (same session)

> If we need to do anything in the backend, please just create a proper plan and prompt `.md` files
> here `/Users/syd/work/Hawraa/back/docs`.

So this repository gets **documents, not code**, for its half of the round.

## What the log actually says

- The stack is entirely inside `jsr:@hemedani/lesan@0.2.4` — `checkWants.ts` `decodeJsonBody` →
  `decodeBody` → `parsedBody` → `serveLesan`. None of this repository's code is on the stack.
- The framework logs only the `SyntaxError` (`checkWants.ts:140`), so the raw body, headers, model,
  act and caller are all discarded. Parsing happens before `setAct` dispatch, so no validator or
  preAct can identify the request either.
- The mobile client builds every body as a `@Serializable LesanRequest` via kotlinx.serialization;
  it cannot emit an unescaped quote. A non-finite float would produce a different message
  (`Unexpected token 'N'`), so the shipped client does not explain `position 47`. An older build or
  a playground request remains possible.

## The one decision the backend has to make

Is there a supported pre-parse hook on `coreApp.runServer`?

- **Yes** → add a bounded, redacted parse-failure logger at that boundary (correlation id + path +
  body prefix with `token`/`password`/`email` masked). No act or model change.
- **No** → leave backend code untouched, add the equivalent outgoing-body log in the Android debug
  build, and record that the server offers no hook.

Either way: **no new act, no schema field, no migration, no change to error responses.**

## Done when

A future `Error decoding body` line carries enough context to name the caller and the shape of the
body, and `deno check mod.ts && deno lint && deno fmt --check` stay green.
