# Prompt 03 — Estedad, RTL fidelity, full-bleed mushaf, layout presets, preset v2, mushaf demarcation

> The original user brief (2026-11-28), lightly split into numbered items for traceability.
> This file is append-only; the roadmap and work record is
> [`../plans/03-estedad-layout-presets.md`](../plans/03-estedad-layout-presets.md).

## Brief

1. **RTL must survive the English locale.** "When we select English language for app the Quran ||
   persian translate or any RTL thing also changes to LTR, please make sure the RTL things keep
   RTL layout."

2. **Estedad font.** "I want to set Estedad font (https://github.com/aminabedi68/Estedad) for
   Persian text and Aye numbers on the right. Also I want to keep the Aye symbol on the left even
   in RTL language."

3. **Full-screen mushaf.** "I want the Quran to be full screen in Quran page and scroll it under
   the page header."

4. **Custom page-layout preset, synced with the audio preset.** "I want to have a custom preset
   for the Quran page layout, sync with audio preset. multiple translation and Tafsir with Aye at
   the same time. I would also like to have a narrow margin to the left of the translations and
   commentaries, where the name of the translation or commentary is displayed vertically,
   accompanied by a few icons — for instance, an icon indicating whether the translation is
   audio-based or text-based, etc."

5. **Playback follows the arranged page.** "I want it so that when the page layout has been
   manually arranged — and we click on a verse and press the play button — the playback follows
   that exact layout (including playing any available audio translations or commentaries)."

6. **Audio preset v2 — explicit voices, repeats, pauses.** "To configure an audio preset, one must
   specify exactly which reciter's voice should be used when adding a verse; the same applies when
   adding a translation or commentary — one must select which specific audio version (translation
   or commentary) should be played. Furthermore, it should be possible to include verses,
   translations, and commentaries multiple times. For example:
   - Verse (recited by Hamed Shakernejad) — repeated 2 times
   - Translation (by Ostad Ansarian) — repeated 1 time
   - Pause
   - Commentary (Al-Mizan) — repeated 1 time
   - Pause
   - Verse (recited by Shahriar Parhikar) — repeated 1 time
   - Translation (by Maleki) — repeated 1 time

   The duration of the pauses should be approximately equal to the length of the *tartil*
   (recitation) of the verse itself."

7. **Mushaf demarcation + dynamic header.** "The Quran text page should contain comprehensive
   information. The page number — rendered in the Uthman Taha script — as well as the start and
   end points of each *Hizb* and *Juz'*, should be clearly demarcated (much like in a translation).
   I also want this information to appear in the page header and update dynamically."

## What the brief changes about standing rules

- The "no page numbers, no page furniture" non-negotiable (AGENTS.md / DESIGN.md §16) is
  **overridden by item 7**: page/hizb/juz demarcation now belongs in the continuous scroll. The
  scroll stays continuous — the markers are inline bands/badges, not a pager.
- "The page floats" (DESIGN.md §1.1) is **overridden by item 3** for the reader only: the mushaf
  surface is full-bleed and scrolls under the floating header.
- The Vazirmatn UI-face decision (plan 01/02) is **superseded by item 2**: Estedad becomes the
  Persian face (chrome, translation/commentary content, ayah numerals).

---

## Round 2 (appended 2026-11-29)

1. "The Setting icon and the last icon (which I don't know what it is at all, because it just
   blured the entire page!) on page header on Quran page should be remove, lets also delete
   download btn, because it don't do anything, So. just keep layout btn."

2. "The verse number and its associated symbol (the *shamsa* — the decorative element surrounding
   the number) are positioned in reverse; the verse number is on the right, while the *shamsa* is
   on the left. I would like both the *shamsa* and the verse number to be on the left — in both
   RTL and LTR modes."

3. "I would like the information regarding the Quran's pages, *juz's* (sections), and *hizb's*
   (sub-sections) to be indicated using a horizontal line, featuring a very clean design and an
   attractive frame surrounding the text."

4. "The icons we've used aren't great; I'd like you to find an icon pack with a soft, appealing
   design — please search online. I want the names of the translations and commentaries to appear
   vertically next to their respective icons. Also, this narrow strip — containing the icons and
   the names — should always be positioned below the verse numbers on the left-hand side."

5. "I would like a slim yet attractive horizontal separator — featuring an Iranian-Islamic design
   — to distinguish between verses, translations, and commentaries. (It should be centered, rather
   than spanning the full width of the mobile screen.) Additionally, I need a separator for the
   *Juz'*, page, and *Hizb* divisions, also in an Iranian-Islamic style; this one should be
   slightly larger than the verse separator and span the entire width of the screen."

### What Round 2 supersedes

- D33/D34's "number at the start (physically right)" is superseded by item 2: the number returns
  **inside the shamsa**, and the pair sits at the **left** in both locales.
- D40's rail (Material glyphs, beside each pane) is superseded by item 4: Phosphor duotone icons,
  the vertical name beside/below the icon, the strip living in the **left gutter under the
  number**.
- D39's `PageRosette`/`BoundaryBand` rendering is restyled per items 3 + 5 (framed labels on
  full-width Iranian separators); the marker *data* rules are unchanged.

---

## Round 3 (appended 2026-11-29)

1. "New icons is not shown, I think it's not installed properly."
2. "The Page, Hezb and Juz separator is not good enough, please write Page 1 || Page 2, I want
   complete details, The text is not aligend with horizontal line, please use Estedad font for
   it. please draw a nice and simple Iraian art border around the text."
3. "The Aye seperator is not good enough, please make it wider and use a diffrent Iranian art
   symbol for the start and the end of seperator."

### What Round 3 supersedes

- D39's "page number rendered in Uthman Taha script" is superseded by round-3 item 2: the page
  separator carries a full Estedad label («صفحۀ ۱ ‖ صفحۀ ۲ · جزء ۱ · حزب ۱»); the
  `toArabicIndicDigits` helper and the rosette numeral are retired.
- D45's separator renderings are restyled: the verse divider is now wide with a khatam at the
  start and a boteh at the end (separate row members so RTL mirrors them correctly), and the
  boundary label is Estedad, centred ON the hairline inside a simple double-rule cartouche with
  diamond corner knots.
- The rails appear under the number **even in the default arrangement** (the shown translation's
  strip), and the rail icons grew to 20 dp — together the fix for "new icons is not shown".
