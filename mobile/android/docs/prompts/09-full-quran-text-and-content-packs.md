# Prompt 09 — Full Quran text, Ansarian by default, the rest on demand (mobile)

> Faithful record of the user's instruction. Companion:
> [`../plans/09-full-quran-text-and-content-packs.md`](../plans/09-full-quran-text-and-content-packs.md).

## Original brief (2026-11-30)

> Complete the text of the Quran, meaning that the application will have the full text of the Quran,
> and the translation text of Professor Ansarian will also be available by default. But the rest of
> the translations and commentaries, both text and audio, will only be available when downloaded.

## What this actually asks for

Today the app bundles **five mushaf pages** and every layer it knows about inline — three Persian
translations and one Arabic tafsir. The brief changes the **default** and the **acquisition model**:

1. **Read the whole Quran offline, first launch.** Full Uthmani text (604 pages / 6236 verses) ships
   in the APK, exactly as Tanzil publishes it, never fetched at read time.
2. **Ansarian is the default written translation.** A fresh install reads text **and** Ansarian with
   no setup and no account beyond the existing gate.
3. **Everything else is opt-in.** The remaining text translations (Fooladvand, Khorramshahi, …) and
   the commentaries/tafsir (Muyassar, owner drop-file tafsirs) are **downloaded**, then read, then
   removable. Spoken translations and spoken tafsir (ترجمه‌گویا / تفسیرگویا) stay download-only as
   they already are after plan 08.
4. **Downloaded layers are first-class once installed** — present in the reader's layer rail and
   usable by presets, indistinguishable from a bundled layer except that they can be removed.

## Why (the owner's intent, reconstructed)

- **Offline-first is the product.** A reader should be able to open the Quran and read it with its
  translation anywhere, with no network, on first launch. That argues for text + one translation in
  the APK.
- **The APK and the device must not carry what the reader did not choose.** Every extra translation
  and every tafsir is real bytes; shipping them all is dead weight for most readers and memory the
  reader pays for. So the rest is acquired deliberately.
- **One place to get content.** Recitation voices, spoken translations, written translations and
  tafsirs are all "things I can download"; the plan folds the written ones into the same surface
  (the MEDIA tab) rather than inventing another screen.
- **Audio is unchanged in spirit.** Spoken layers were already download-only; this plan does not
  make them automatic or streamed-in-silence. (Recitation's play-time auto-cache is separate and
  stays.)

## Clarifying answers (to confirm before Task 1)

| Question | Proposed answer (owner to confirm) |
|---|---|
| Where do downloaded text packs live? | **Static files under `/uploads/content/` on our backend**, served by the same static handler as audio; the DB stores no text (D2 stands: models hold references, files are bytes). |
| Which layers are bundled by default? | **Uthmani text + Ansarian only.** Fooladvand, Khorramshahi, Muyassar and drop-file tafsirs are downloadable. |
| Where does the reader install/remove them? | The existing **MEDIA** tab, now "spoken + written content", with one row per layer and an install/progress/installed/remove state. |
| Does installing a translation change what is shown? | **No.** Defaults stay Ansarian; installing adds a layer the reader may then select in the rail or a preset. |
| Does this touch the Uthmani text? | **Never.** The builder copies Tanzil verbatim; it only selects which layers are inline and which become packs. |

## Acceptance criteria

- A fresh install opens any of the 604 pages offline and shows Uthmani text and Ansarian.
- No other translation or tafsir text is present in the APK; they appear only after a verified,
  checksummed download.
- A downloaded translation/tafsir shows in the reader's rail and renders per verse; removing it
  removes the layer (and a preset using it degrades, never crashes).
- A corrupted or partial download is refused; a valid pack is verified by sha256 before it is used.
- The MEDIA tab shows each optional written layer with its size and state; spoken audio rows still
  work as in plan 08.
- Cold start stays within the plan's measured budget, or the base is sharded behind the same façade.
- `./gradlew assembleDebug testDebugUnitTest --no-build-cache` is green; screenshots cover the MEDIA
  tab in fa/en × light/dark.

## Standing constraints this works under

- `docs/DESIGN.md` is the UI contract: tokens only, one accent, chip = filter / segments = choice, no
  colour literal, no hardcoded string, every visual change proven by a Robolectric capture in both
  themes and both locales.
- **Sacred text integrity**: the builder copies Tanzil verbatim, asserts 6236 verses / 114 surahs /
  604 pages, and records source checksums. No runtime fetch of the *bundled* scripture.
- **Backend D2**: Lesan models store references and coordinates, never the sacred text or a
  translation's written content; text packs are static files, like recitation audio.
- The wire keeps its download scopes; pack downloads are simple whole-file fetches, not per-verse.
