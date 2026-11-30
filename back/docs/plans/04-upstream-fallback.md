# Plan 04 — Upstream Fallback (backend side)

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagrees, **the code is right and this file is a bug.**

**Status:** backend half complete and verified 2026-11-30. Authored 2026-11-30. Mobile half:
[`mobile/android/docs/plans/06-audio-origin-fallback.md`](../../../mobile/android/docs/plans/06-audio-origin-fallback.md).

---

## 1. Goal

Give the app everything it needs to keep playing and downloading when this backend is unreachable —
without a release, and without the client inventing URLs the server has never heard of.

Two things are needed and only one of them is data:

1. **The chains must be knowable offline.** A client-side fallback cannot ask the server for the
   fallback, so the ordered upstream templates must travel *with* the catalogue the app already caches.
2. **The manifest arithmetic must be reproducible.** `buildManifest.ts` is the only place the file
   layout is defined today. If the client reimplements it, the two must be pinned together by a shared
   vector, or the Room primary key `(editionKey, fileKey)` silently forks and every file re-downloads.

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| FD1 | Add `fallbackTemplates: array(string())` to `recitationEdition` and `mediaEdition` — **ordered, other archives only** | `urlTemplate` is already "the voice's own archive" and `mirrorTemplate` is "ours". A separate ordered list keeps the chain explicit and auditable instead of inferred from a name match | pending |
| FD2 | The mirror stays first in the client's chain; `fallbackTemplates` never contains a `/uploads/` path | If a fallback pointed at our own server, a fallback run would fail exactly as fast as the primary. Enforced by a test | pending |
| FD3 | Only the eight voices that genuinely exist on more than one archive get a non-empty chain | Sudais is not on KetabMobin and Jafarpour is not on Inoor. Inventing a cross-archive fallback would produce a 404 chain, which is worse than a short one | pending |
| FD4 | `getDownloadManifest` gains nothing; the client builds the fallback manifest itself | The endpoint cannot answer when the server is down, by definition. Its output becomes the **reference** the client-side builder is tested against | pending |
| FD5 | Export a machine-readable contract vector from the backend | `buildManifest.ts` is pure and DB-free, so `deno task manifest-vectors` can emit `{edition, scope, files[]}` fixtures that `LocalManifestFactoryTest` asserts against. One source of truth, enforced in CI rather than in prose | pending |

## 3. The chains

Derived from plans 02 and 03 — a voice is on two archives only when both publish it verse by verse.

| Reciter | Editions we hold | Other archives available |
|---|---|---|
| parhizgar | `-48` (CDN), `-mobin`, `-inoor`(0030) | all three, ordered by style match |
| husary | `-128` (CDN), `-mobin`, `-inoor`(0022), `-tahqig`(0010), `-muallim`(1022) | same person, same style first |
| minshawi | `-128` (CDN), `-mobin`, `-inoor`(0026), `-tahqig`(0002) | as above |
| minshawi mujawwad | `-mobin` | none (Inoor has no mujawwad Minshawi) |
| alghamadi | `-mobin` (Ghamadi), `-inoor`(0007 Sa'd) | one |
| motaz | `-mobin`, `-tahdir-inoor`(1007) | one |
| abdulbasit | `-mobin`, `-inoor`(0020), `-tahqig`(0005) | two |
| almuiqly | `-mobin`, `-inoor`(1006) | one |
| makarem guya | `-mobin` (Kabiri), `-inoor`(1008 Qaderpanah) | one |
| everyone else | — | empty chain, mirror → own archive only |

**Note on identity.** `alghamadi` is a deliberate collision: KetabMobin publishes «غامدی» with no given
name and Inoor publishes سعد الغامدی. They are very likely the same person, but the sources do not say
so. FD3 says only real overlaps get a chain, so this one is included **with a note in the seed** rather
than silently treated as certain.

## 4. Tasks

- [x] **1.** `models/recitationEdition.ts` + `models/mediaEdition.ts`: `fallbackTemplates` array field
  with the doc that explains the ordering and the no-`/uploads/` rule.
- [x] **2.** `src/catalogue/sources.ts`: author the chains for the eight voices; leave the rest empty.
- [x] **3.** `sources_test.ts`: no fallback is a mirror path; every fallback carries a placeholder its
  granularity requires; every fallback host is one the plan verified.
- [x] **4.** `tools/manifestVectors.ts` + `deno task manifest-vectors`: emit the fixture the mobile
  fallback builder is tested against.
- [x] **5.** Gates: `deno check`/`lint`/`fmt --check`/`test`; re-seed; confirm `gets` returns the field.
- [x] **6.** `AGENTS.md` §5.4 (the reversed rule) + `docs/summary.md`.

## 5. Progress log

- **2026-11-30** — `fallbackTemplates` added to both edition models (`defaulted(array(string()), [])`,
  so an old row reads as an empty chain rather than `undefined`), and the chains authored in one table
  (`FALLBACK_TEMPLATES` in `sources.ts`) rather than inline: most are a two-way relationship between
  archives, and writing each side separately is how you end up with a chain that only works one way.
  Seven tests pin the rules — no `/uploads/` fallback, no self-reference, a placeholder in every
  template, only verified hosts, **no cross-style substitution** (`mujawwad`/`tahqig`/`tahdir`/
  `muallim` are different performances and never stand in for another), and symmetry between partners.
  Result: **15 recitation + 2 media editions carry a chain**, the rest correctly have none (Sudais is
  Inoor-only; Jafarpour is KetabMobin-only; al-Afasy has no second archive at all).
  `tools/manifestVectors.ts` + `deno task manifest-vectors` emit the fixture for the client builder —
  7 vectors including the 1:6→2:2 case, where global numbering continues and in-surah numbering
  restarts, which is where a reimplementation goes wrong.
  **Verified:** `deno check`/`lint`/`fmt --check` clean, **74/74** tests; re-seed idempotent; the DB
  holds the chains and `recitationEdition/gets` returns them.
  Mobile half landed the same day (plan 06) and was checked against the live server: **71 of 71 origin
  URLs** across the 31 bundled voices answered `206 audio/mpeg` with real MP3/WAV magic, and all 9 guya
  chains (including `makarem-guya-ayah-inoor`'s three-step mirror → Inoor → KetabMobin path) resolved.
  One backend-side gap the mobile work exposed and closed here: `AyahUrl.fillAll` initially kept any
  template whose *verse* placeholder was filled, so a `{juz}` template survived into a per-verse chain —
  the filter is now "no leftover `{` at all". Nothing on this side needed to change for it, but it is
  the reason `FALLBACK_TEMPLATES` must never contain a non-verse-addressed template, now stated in the
  table's own doc comment.

## 6. Done when

A client that has never reached this server can still, from cached/bundled data alone, build the same
file list the server would have returned, and play or download every verse from an upstream archive.
