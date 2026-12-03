# tools/content — owner-supplied text (drop-file contract)

This folder holds **licensed text the project must not scrape**. The build script
(`tools/build-quran-assets.py`) reads optional bundled translations and tafsirs from here. Nothing in
this folder is shipped as code; the builder bakes the text into `app/src/main/assets/quran/pages-v2.json`
(a bundled layer) and the committed source is the script's output, never a runtime download.

Each file is one layer, UTF-8, **`surah|ayah|text`** per line (the same shape Tanzil publishes), with
optional `#` comment lines. The builder asserts exactly **6236 verses** and refuses to emit a partial
layer, so sacred text is never half-written. It is never edited — only read verbatim.

## `fa.maleki.txt` — ترجمهٔ خواندنی قرآن (علی ملکی / Ali Maleki)

**Status: not present → Maleki is not bundled yet.**

`fa.maleki` is wired as a second **bundled** translation (plan 10 MD1): the reader, the dual preset,
and the downloads card all reference it and degrade to Ansarian-only until this file lands. It is not
on Tanzil (`https://tanzil.net/trans/fa.maleki` → "File not found"), and neither Inoor nor the
official qurantr.com site exposes a licensed bulk-text endpoint the project's "never scrape scripture"
rule can use — so the licensed text arrives here, by hand, from the owner.

To bundle Maleki on install:

1. Place the licensed full text at `tools/content/fa.maleki.txt` as `surah|ayah|text` (6236 lines).
2. Rebuild:

   ```sh
   cd mobile/android
   python3 tools/build-quran-assets.py            # or --offline once the cache is warm
   ```

3. The script prints `fa.maleki: 6236 verses`, bundles it into `pages-v2.json` (registry lists
   Ansarian then Maleki, every verse carries both), and the dual preset then renders two translations.

Until step 1, the build logs `fa.maleki: drop file … not present — skipped (optional bundle)` and
bundles Ansarian only — the app still builds and runs, the dual preset shows Ansarian, and nothing
crashes. The Maleki **guya audio** (`fa.maleki`, mirrored by the backend) plays regardless of the text.

> This is the same contract the tafsir drop files use (`DROP_TAFSIRS` in the build script). Keep the
> file's provenance and licence on record alongside it if redistribution requires it.
