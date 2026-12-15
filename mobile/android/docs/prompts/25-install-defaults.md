# Prompts 25 — Install defaults (decision log, append-only)

## Owner brief (2026-12-13)

Set as defaults: ambient = jungle (forest) sound; recitation = Hamed Shakernejad; default Persian
translation = Ansarian; theme = dark; font = واضح (Vazeh), shown first in the Settings font section. Ship
at least two Persian presets — one automatic and one manual — both `Shakernejad → Ansarian → Maleki`.

---

## D1 — Only the font was actually missing; the rest is the round-16 default, re-pinned

Five of the six asks were already true from round 16 (dark theme, forest bed at 25, Shakernejad via the
catalogue default with no pinned reciter, Ansarian as the first bundled translation + the dual default
layout, and the auto `dual` + `manual` presets). Rather than re-assert them in code, this plan **documents
and pins** them and changes only the genuinely-different one.

## D2 — Vazeh becomes the default face and leads the gallery

`QuranFace.DEFAULT = VAZEH` and the enum is reordered so `VAZEH`/`VAZEH2` come first. The Settings face
gallery iterates `QuranFace.entries`, so declaration order **is** display order — putting Vazeh first both
makes it the default and lists it first, with no separate ordering table to drift. Keys are untouched, so
a reader's saved face still resolves; `QuranFaceTest` (set-based + self-consistent `DEFAULT`) and
`QuranInkScreenshotTest` (uses `entries.first()`) follow without change.

## D3 — Defaults are for a fresh install, not a forced migration

A changed default reaches a device whose DataStore key is **absent**. A returning device keeps what it
chose (and `allowBackup` restores it) — that is the intended behavior, unlike the ambient bed which needed
a one-shot migration because its *default itself* moved. The font default is a new-build value, so no
migration; the owner clears app data to see it. The `a_fresh_install_opens_on_the_owner_defaults` test now
covers the face too, so the whole list is guarded together.
