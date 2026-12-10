# Prompt 21 — The ayah closes on a rule

> Faithful record of the owner's instruction. Companion:
> [`../plans/21-ayah-rule.md`](../plans/21-ayah-rule.md).

## Original brief (2026-12-10, verbatim)

> The Play and Aye number icon on the left side of every Aye in the Quran page is take too much
> space and in the long Aye text the Aye tock almost all of the page, lets create a nice seperator
> line just like what we have for translations and place the ocon horizontali at the end of that
> line just like the translations.
>
> Please follow our design rules principles and create the most attractive and beatifull icons and
> line you can.

## Reading of the brief

The verse-number marker (`MahiMark`) and its play seal (`ReaderPlayControl`) live in a **vertical
column in the verse frame's end gutter**, side-by-side with the Arabic pane (plan 03 D44, D56, D68).
Two consequences the owner is pointing at:

1. The column reserves a fixed band of width (`ornamentSize` + `ornamentGap`) out of every verse, so
   the Arabic text never gets the full page — on a long ayah it reads as "the text took almost the
   whole width and the marker is crowding it."
2. The marker is **vertically centred** against a tall, multi-line Arabic block, so on a long ayah it
   floats in the middle of the page instead of closing the verse.

The fix the owner names explicitly: give the ayah the same furniture a translation already has — a
**horizontal rule** with its marks set at the **end** of the line (`VerseDivider`, round 4 D49 /
round 8 D68) — and move the number marker and the play seal onto that rule, horizontally.

## Standing constraints (this project)

- Follow `docs/DESIGN.md` — no colour literals, no new hue, ornament is gold/hairline only and never
  interactive except the one play seal. Reuse the drawn vocabulary in `ui/quran/Ornament.kt`
  (khatam, hairline, boteh) so the ayah rule cannot drift from the layer rules it is meant to match.
- The whole verse block stays pinned RTL in both locales (D34/D44); the marker keeps its place at the
  block's **end edge** (physically left), which is exactly where a horizontal rule's caption sits —
  so the RTL contract is preserved, only its axis changes from vertical to horizontal.
- The ship gate is zero Kotlin warnings + green `testDebugUnitTest`; a UI change is not done until a
  Robolectric capture proves it, in both themes.

## Decision log (append-only)

### D127 — the ayah number + play seal move from the end-gutter column to a horizontal ayah rule

The verse frame stops carrying a side-by-side gutter. The Arabic pane takes the **full width** of the
frame. Beneath it, a new `AyahRule` (`ui/quran/MushafMarkers.kt`) runs the same ornament a layer rule
runs — **khatam at the start · hairline · the `MahiMark` number · the play seal · boteh at the end** —
so the number and the seal sit **horizontally at the end of the line**, exactly like a translation's
name and seal sit at the end of its rule. The rule lives **inside the verse frame**, so the frame
still wraps the Arabic and its number as one unit (D58-rev), and the number still closes the verse at
the end edge (physically left) in both locales (D44).

The rule is placed **below** the Arabic, not above it: a translation's rule labels the pane *under*
it, but an ayah number *closes* the ayah it follows — mushaf convention, and it makes the rule the
divider between the scripture and its layers. It reuses `layerRuleHeight` (44 dp), the height a
labelled layer rule already grows to for the seal's touch target, so no new geometry token is minted.
No new colour, no new font, no new motif — the "attractive line" is the existing Iranian khatam↔boteh
rule, applied one rank up to the ayah itself.

### D128 — the ayah rule sits **above** the Arabic, not below (owner review, supersedes D127's placement)

On the owner's first look they asked to move the rule to the **top** of the verse frame, above the
Arabic pane, "just like the translations." D127 had put it below on a mushaf-convention argument (a
number closes the ayah it follows); the owner's product call is that the ayah should read with the
same anatomy as every layer beneath it — **rule first, then the text it names** — so the whole verse
block is one repeated rhythm (ayah rule → Arabic → layer rule → translation → layer rule → …) rather
than the ayah being the one element whose rule hangs below. The horizontal layout of the rule itself
(khatam · hairline · `MahiMark` · play seal · boteh), its `layerRuleHeight`, its inset matching the
Arabic text, and its RTL end-edge placement are all unchanged — only its position flips from below the
pane to above it, and the frame's `verseFramePaddingV` air moves with it (top on the rule, bottom on
the pane).
