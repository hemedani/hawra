# Prompt 02 — Audio Bootstrap from KetabMobin

> **Purpose of this folder:** a faithful record of the user's instructions and intent, so any agent
> can recover the *why* behind the code without re-asking. Prompts are historical record — they are
> not edited to match later changes; later decisions are appended as new dated entries.
>
> Companion: [`../summary.md`](../summary.md) (what exists),
> [`../plans/02-audio-bootstrap.md`](../plans/02-audio-bootstrap.md) (what's next).

---

## 1. Original brief (2026-11-30, verbatim intent)

> Please look at this source: `https://ketabmobin.com/`
>
> You need to prepare all the audio resources — including recitations and translations — for the
> project's backend and mobile app. The goal is to ensure that when the backend is deployed to the
> server for the first time, **a single bootstrap process makes all these resources accessible via
> our own backend**.
>
> Additionally, **we only require the verse-by-verse section**; the juz-by-juz (part-by-part),
> surah-by-surah (chapter-by-chapter), or any other organizational structures are **not needed**.

## 2. Clarifying answers (same session)

Asked because four choices materially changed the deliverable — the source carries ~25.6 GB of audio
and the app already had juz/surah editions in its catalogue.

| Question | The user's answer |
|---|---|
| Which sources to mirror | **All 13 sources.** For local development, download only the **first 5 pages of the Quran**. But configure the server so that **one function** pulls everything onto the production VPS. |
| How the bootstrap runs on first deploy | **An explicit command, run once after deploy** (not automatic at boot). |
| Existing non-verse-by-verse editions | **Retire** them (juz / surah editions). **Keep Shakernejad's Inoor per-ayah edition.** |
| Prove it live now | **Yes — a small live batch per source.** |

## 3. What this means for the design

1. **Verse-by-verse only.** `granularity: "ayah"` is the only shape the bootstrap touches. The juz
   and surah editions that existed in the catalogue are removed rather than left to rot, because a
   catalogue entry the app can offer and the bootstrap will never fill is a worse outcome than no
   entry at all.
2. **Two profiles, one command.** Development wants 36 ayahs (mushaf pages 1–5 = 1:1–2:29, the scope
   pinned by root `AGENTS.md` invariant 8); production wants all 6236. Same code path, one flag.
3. **Our backend becomes the origin.** The mobile app's bundled streaming templates point at
   `/uploads/recitation/…`, i.e. at the mirror, not at the third-party host. Upstream stays in the
   database as the manifest's fallback and as provenance. This is the direct reading of "accessible
   via our own backend", and it is what makes the bootstrap load-bearing rather than cosmetic.
4. **Shakernejad stays.** He is not on this source, and he is the app's default reciter; his Inoor
   per-ayah edition is kept and is mirrored by the same bootstrap.

## 4. Constraint carried forward

D2 still holds: the server stores **references, coordinates and audio files** — never the written
Quran text, never a written translation. Guya audio is a recording that speaks a translation; the
catalogue stores the audio plus the `textKey` of what it narrates, not the text.
