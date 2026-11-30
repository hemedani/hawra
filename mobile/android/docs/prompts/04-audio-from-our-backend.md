# Prompt 04 — Audio From Our Own Backend

> **Purpose of this folder:** a faithful record of the user's instructions and intent, so any agent
> can recover the *why* behind the code without re-asking. Prompts are historical record — they are
> not edited to match later changes; later decisions are appended as new dated entries.
>
> The same brief opened the backend's
> [`back/docs/prompts/02-audio-bootstrap.md`](../../../../back/docs/prompts/02-audio-bootstrap.md);
> this file records the half that lands in `mobile/android/`.

---

## 1. Original brief (2026-11-30, verbatim intent)

> Please look at this source: `https://ketabmobin.com/`
>
> You need to prepare all the audio resources — including recitations and translations — for the
> project's backend **and mobile app**. The goal is to ensure that when the backend is deployed to the
> server for the first time, a single bootstrap process makes all these resources **accessible via our
> own backend**.
>
> Additionally, **we only require the verse-by-verse section**; the juz-by-juz, surah-by-surah, or any
> other organizational structures are not needed.

## 2. Clarifying answers (same session)

- All 13 sources in the catalogue; **locally only the first 5 mushaf pages**; on the VPS everything via
  one function.
- The bootstrap is an **explicit command**, not a boot hook.
- **Retire** the non-verse-by-verse editions; **keep** Shakernejad's Inoor per-ayah edition.
- Prove it with a small live batch per source.

## 3. What that means for this sector

1. **Our backend is the origin the app streams from.** Bundled recitation templates and the media
   catalogue's `mirrorTemplate` both point at `/uploads/recitation/…`. This is a deliberate trade and
   it is stated as such: if the server has not run `deno task bootstrap`, a verse it does not hold
   will not stream. Running the bootstrap is the fix, and locally the `dev` profile covers exactly the
   content scope the app ships (pages 1–5).
2. **Verse-by-verse only.** The juz voice (`shakernejad-juz`) is deleted along with its retired
   edition. `ReciterGranularity.JUZ` and the whole `buildJuz` branch stay in the code: they are the
   honest answer for any future juz source, and deleting a working branch because one catalogue entry
   went away would be the tail wagging the dog.
3. **Translations too.** "Recitations and translations" is the whole ask. Spoken translation (guya)
   audio now resolves against the mirror as well, which needed a field the backend did not have before.
4. **One entry per reciter, not per edition.** The download path resolves a server edition by
   `reciterKey` + `style`, so a second asset entry for the same person would never match and would
   silently lose auto-cache. Extra renditions of one reciter belong to the catalogue (the downloads
   screen), not to the bundled voice list.
