# Prompt 06 — Audio Origin Fallback (mobile)

> Faithful record of the user's instruction. Companion:
> [`../plans/06-audio-origin-fallback.md`](../plans/06-audio-origin-fallback.md).

## Original brief (2026-11-30, verbatim intent)

> Oh, one very important point: I want to have an API fallback for the mobile app — meaning that if my
> own server is unavailable, it should fetch the audio files from other servers (Quran-e Noor and
> Ketab-e Mobin).

## Clarifying answers (same session)

| Question | Answer |
|---|---|
| Which paths must survive an unavailable backend | **Streaming and downloads.** |
| How to decide to fall back | **Fail over on error, per verse** — not a coarse health probe. |
| Visible to the reader? | **A subtle indicator**, naming which archive served the audio. |
| Which upstream, in what order | **The voice's own archive first, then the other one.** |

## What this changes about plans 04/05

Those plans made our backend the audio origin and stated the consequence as a known trade: *"if the
server has not run `deno task bootstrap`, a verse it does not hold will not stream."* This brief removes
the consequence. The mirror stays **first** — the bootstrap is still the point — but it stops being the
only source, so an unbootstrapped or unreachable server becomes an inconvenience instead of silence.

## The rule this bends

`AGENTS.md` has held two principles this now qualifies:

- *"the app stores the URL it was given and never builds one."* Downloads cannot survive an offline
  server under that rule. It becomes **scoped**: the server's manifest still wins whenever it answers,
  and `LocalManifestFactory` runs only when it did not.
- *"no user-facing string outside resources"* is untouched; the indicator is three new strings in both
  locales.

The drift risk the first rule guarded against is handled the way this repo handles every such risk — a
test vector generated from the real backend function, not a comment asking people to be careful.
