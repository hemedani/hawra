# Prompt 04 — Upstream Fallback When Our Backend Is Down

> Faithful record of the user's instruction. Companion:
> [`../plans/04-upstream-fallback.md`](../plans/04-upstream-fallback.md).

## Original brief (2026-11-30, verbatim intent)

> Oh, one very important point: I want to have an API fallback for the mobile app — meaning that if my
> own server is unavailable, it should fetch the audio files from other servers (Quran-e Noor and
> Ketab-e Mobin).

## Clarifying answers (same session)

| Question | Answer |
|---|---|
| Which paths must survive the backend being unavailable | **Streaming and downloads.** |
| How the app decides to fall back | **Fail over on error, per verse** — not a coarse health probe. |
| Should the reader see it | **A subtle indicator**, with attribution of which archive served it. |
| Which upstream, in what order | **The voice's own archive first, then the other one.** |

## What this changes about plans 02/03

Plans 02 and 03 made our backend the audio origin and documented the consequence plainly: *"if the
server has not run `deno task bootstrap`, a verse it does not hold will not stream."* This brief
removes that consequence. The mirror stays the **preferred** origin — it is still the point of the
bootstrap, and nothing about the catalogue or the mirror layout changes — but it stops being the only
one.

## The rule this reverses

`back/AGENTS.md` §5.4 and the mobile plan 01 record: *"the app stores the URL it was given and never
builds one."* That rule existed so the client could not drift from `buildManifest.ts`. Serving
downloads while the backend is unreachable requires building the ayah list on the device, so the rule
is now **scoped rather than deleted**: the server's manifest still wins whenever it answers, and the
client-side builder is a fallback that must be pinned to the server's arithmetic by a shared test
vector. The drift risk the rule was guarding against is handled by the test, not by the prohibition.
