# Plan 05 — Inoor Voices (mobile)

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** complete and verified 2026-11-30. Companion:
[`back/docs/plans/03-audio-from-inoor.md`](../../../../back/docs/plans/03-audio-from-inoor.md),
and this sector's plan [`04-audio-from-our-backend.md`](04-audio-from-our-backend.md) for the mechanism.

---

## 1. Goal

Expose the Inoor (قرآن نور / CRCIS) recitations and spoken translations that plan 03 added to the
catalogue, on the same rules as plan 04: one bundled entry per reciter, server-relative templates, our
backend as the origin.

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| AD8 | The bundled voice list is **generated from the backend's default edition per reciter**, not hand-written | 31 voices × (key, nameFa, nameEn, style, bitrate, editionKey) is exactly the kind of table that drifts. Querying `recitationEdition` where `isDefault` and writing the array from the result makes the asset a projection of the catalogue | resolved 2026-11-30 |
| AD9 | `tahqig` and `tahdir` need **no client change** | `Reciter.style` and `EditionDto.style` are plain strings; the client only compares them. The enum lives on the backend model | resolved 2026-11-30 |
| AD10 | New Inoor renditions of an existing reciter (Minshawi tahqig, Husary tahqig/muallim, …) get **no extra asset entry** | AD2 still applies: one entry per reciter. They remain reachable from the downloads screen, where the server catalogue drives the edition chips | resolved 2026-11-30 |
| AD11 | `schemaVersion` → 4 | The voice list changed shape in content (31 entries, two new styles). Nothing parses the number, but it is the only marker that a cached asset is older than the build | resolved 2026-11-30 |

## 3. Tasks

- [x] **1.** Regenerate `assets/quran/recitations-v1.json` from the seeded catalogue: 31 voices, all
  server-relative, `sources.inoor` documented.
- [x] **2.** Confirm no Kotlin change is needed for the new `style` values.
- [x] **3.** Gates: `assembleDebug testDebugUnitTest --no-build-cache` → **zero Kotlin warnings,
  486/486**; `verify-recitation-audio.py` → **31/31 reciters ok** against a backend that had run the
  plan-03 dev bootstrap.
- [x] **4.** `../summary.md` status + doc map.

## 4. Verification

```sh
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug testDebugUnitTest --no-build-cache
python3 tools/verify-recitation-audio.py --base http://localhost:1407
```

On-device playback in both themes and both locales remains the owner's check — and with 31 voices the
reciter picker row is now long enough to be worth eyeballing for wrapping.

## Progress log

- **2026-11-30** — 21 new voices (Sudais, Sudais-level staples: Shuraym, Al-Hudhayfi, Al-Muaiqly,
  Al-Misbahi, Faqih Al-Yemeni, Al-Ossi, Dabbagh ×2 styles, Shatiri ×2, Shahhat, Ayyoub, Matroud,
  Jibreel, Emam Jomeh, Saeidian, Dosari, Al-Banna, Raziei, Mustafa Ismail ×2, Mansouri, Sweid,
  Foroughi) on top of plan 04's ten. The asset was **generated from the database** rather than typed,
  which is what kept 31 entries and 49 editions consistent.
  Notable: the Inoor `style` values `tahqig` and `tahdir` flow through the client untouched —
  `Reciter.style` is a string and `LocalAudioIndex.stylesMatch` only compares, so a new recitation
  style costs a backend enum entry and a seed row, nothing in Kotlin.
  **Verified:** zero Kotlin warnings, **486/486**, `verify-recitation-audio.py` **31/31 ok**.
