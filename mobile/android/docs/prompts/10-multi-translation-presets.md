# Prompt 10 — Multiple translations on the page, built-in presets, downloads

> The owner's brief, verbatim intent. This file is the "why"; it is append-only.

One of the most important features of this app isn't working correctly. The app should allow
**multiple translations to be displayed simultaneously** on the Quran page. Currently only one
translation is available, and it isn't behaving as it should.

- Include **two translations by default**: **Ansarian** (انصاریان) and **Maleki** (ملکی). Both also
  have **audio**; the audio should either download automatically when playback starts, or be
  downloadable manually from the Downloads page.
- Two **default presets**: a **single-translation** preset (Ansarian only) and a **dual-translation**
  preset (both at once). The **dual-translation preset is the default active setting**.
- These presets live on a dedicated **Presets page**, are editable there, and the **Quran page stays
  synced** with them.
- When configuring a preset, if a chosen translation's **text** is not on the device yet, offer to
  **download its text right there on the Presets page**. (Audio can still be fetched verse-by-verse
  during playback.)
- The **Downloads page** must let the user download the **text** and the **audio** for a translation
  **separately**.
- Implement any other features that seem necessary.

## Clarifications (owner, 2026-12-03)

- **Maleki text source:** check `https://quran.inoor.ir/` and the CRCIS/Noor Quran
  (`https://cafebazaar.ir/app/org.crcis.quran`); if not available there, do what the agent
  recommends. **Both Ansarian and Maleki must be available in the app upon installation.**
- **Delivery:** **bundle** both Ansarian and Maleki (not download-only).
- **Spoken-translation audio:** **yes** — close the download-then-play gap: **auto-cache + manual**.

## Agent findings that shaped the plan

- The reader already renders N layers from the **active layout preset** (`VerseBlock`/`PageLayout`);
  the reason only one shows is that there are **no seeded presets** and the bare default shows only
  the first translation.
- **Maleki** here is the **ترجمهٔ خواندنی قرآن by علی ملکی (Ali Maleki)**. Its **guya audio** is
  already verified in the backend (`maleki-guya-ayah-mobin`, `textKey = fa.maleki`); its **text** is
  explicitly *not* bundled yet.
- **Tanzil does not host `fa.maleki`** (`https://tanzil.net/trans/fa.maleki` → "File not found"),
  and neither Inoor nor the qurantr.com WooCommerce site expose a licensed bulk-text endpoint the
  project's "never scrape unlicensed scripture" rule can use. **Recommendation adopted: the
  drop-file contract** — `fa.maleki` is wired as a second **bundled** translation whose text the
  owner supplies at `tools/content/fa.maleki.txt` (same `sura|aya|text` shape as the tafsir drop
  files), then `python3 tools/build-quran-assets.py` bakes it into the APK. Until the file is dropped
  the whole pipeline degrades to Ansarian and never crashes.
