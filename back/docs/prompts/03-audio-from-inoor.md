# Prompt 03 — Inoor (قرآن نور) Sources

> **Purpose of this folder:** a faithful record of the user's instructions and intent. Prompts are
> historical record — not edited to match later changes; later decisions are appended as dated entries.
>
> Companion: [`../summary.md`](../summary.md),
> [`../plans/03-audio-from-inoor.md`](../plans/03-audio-from-inoor.md).
> Plan 02 ([`02-audio-bootstrap.md`](02-audio-bootstrap.md)) is the mechanism this prompt reuses.

---

## 1. Original brief (2026-11-30, verbatim intent)

> After the above task is completed, please check this source:
> `https://cafebazaar.ir/app/org.crcis.quran` || `https://quran.inoor.ir/fa/home`
>
> Please also add the resources we have here — **which were not present in the previous location** —
> following **the same rules** we applied to the audio files on the previous website.

## 2. Reading of the instruction

- **"The same rules"** = plan 02's rules, unchanged: verse-by-verse only, catalogue rows in
  `src/catalogue/sources.ts`, mirrored onto this backend by `deno task bootstrap`, dev profile = mushaf
  pages 1–5, our backend as the origin the app streams from.
- **"Not present in the previous location"** = edition-level, not person-level. A different *rendition*
  of a reciter we already carry (Minshawi's tahqig against his tartil) is a resource the previous
  archive does not have, so it is in scope. A **byte-identical** recording is not, and is skipped with
  the reason recorded.
- Both URLs are the same product: `org.crcis.quran` is **قرآن نور** by the Computerized Research Centre
  for Islamic Sciences (Noor / CRCIS), whose web app is `quran.inoor.ir` and whose audio host is
  `apiquran.inoor.ir`.

## 3. What the source actually offers

Established from the app package itself rather than from its marketing copy — see the plan §2.
43 sources resolve verse-by-verse; 42 of them are complete across all 114 surahs.
