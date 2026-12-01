# Prompt 07 — Downloads as an Audio Asset Manager (mobile)

> Faithful record of the user's instruction. Companion:
> [`../plans/07-downloads-asset-manager.md`](../plans/07-downloads-asset-manager.md).

## Original brief (2026-11-30)

> This is the summary of what we done for available sounds for this app.
>
> Please overhaul the download page, to have a good look (UI UX) for managing the assets we have. We
> want to develop an audio Quran, so we don't need `Tarjome` or `Tafsir` which don't have any sound for
> it.

The attached summary is the record of plans 04/05/06 (mobile) and back plans 02/03/04: the KetabMobin
bootstrap, the Inoor extraction, `detectAudioContainer`, the origin fallback chain, and the catalogue
that ended at **31 reciters · 49 recitation editions · 10 media editions**.

## Clarifying answers (same session)

| Question | Answer |
|---|---|
| What happens to the spoken translation / spoken tafsir rows | **"Drop both entirely."** The page manages recitation voices; guya stays wired for preset playback but is never offered as an asset here. |
| Screen structure | **"Two segments: On device / Browse voices."** Managing what exists and acquiring something new are separate jobs. |
| How much control beyond the current sliders | *"We only have the verse-by-verse option, so we no longer need the part-by-part (segment-by-segment) feature. If a user wants to download a specific range — for example, a span covering several pages, hizbs, juz's, or surahs — we must handle this by downloading it verse by verse."* |

## What the last column changes

It reframes the picker. The unit the reader thinks in (pages, juz's, surahs) stops being a **file
shape** and becomes purely a way of *describing a span of verses*. The edition's granularity is no
longer a UI branch at all — and the measurement in plan 07 §1 shows why that is not a hypothetical
simplification: every one of the 49 verified editions is already `ayah` granularity, so the juz branch
in the old screen was unreachable code that also described the product wrongly.

**Hizb** is the one unit named in the brief that this increment cannot honour: there is no verified
hizb boundary table anywhere in the project (`back/content/quranIndex.ts` carries surah + juz only, and
the bundled `pages-v2.json` holds five pages). Plan 07 AD21 defers it with that reason rather than
approximating sacred boundary data.

## Standing constraints this works under

- `docs/DESIGN.md` is the UI contract: tokens only, one accent, chip = filter / segments = choice, no
  colour literal, no hardcoded string, every visual change proven by a Robolectric capture in both
  themes and both locales.
- The wire keeps its four scopes and **no page scope** — a page range is resolved on the client against
  the bundled mushaf, exactly as before.
- No Room schema change and no backend change: the coverage this screen needs is derived from rows that
  already exist.
