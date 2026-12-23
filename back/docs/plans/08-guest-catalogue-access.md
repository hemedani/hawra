# Plan 08 — Make catalogue audio readable by guests

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** executed 2026-12-21 — catalogue reads are public; guest playback verified end-to-end.
Drafted 2026-12-21 from the owner's guest-mode report. Companion prompt:
[`../prompts/08-guest-catalogue-access.md`](../prompts/08-guest-catalogue-access.md).
This plan adds **no act, no field, no migration, no wire-format change**. It removes an
authentication requirement from read-only reference data and records the client-side half.

---

## 1. Problem

When the reader enters the app as a guest (no account, no token):

- **Verses play** — recitation audio resolves from bundled/disk files and the recitation catalogue.
- **Translations do not play** — guya audio resolves through `MediaGuyaAudioSource` →
  `MediaCatalogueRepository.editionFor(...)` → `mediaEdition/gets` and its download manifest, and
  those calls fail before the network for two separate reasons:
  1. **Client:** `MediaCatalogueClient` and `DownloadCatalogueClient` returned
     `Result.failure("not signed in")` when `auth.token()` was `null`, so no request was sent.
  2. **Server:** every catalogue act is registered with `preAct: [setTokens, setUser]`. With no
     `token` header, `setTokens` throws
     `you should send your token with the \`token\` header key` before the act body runs. In
     addition, `reciters/gets` had an explicit `if (!user?._id) throw new Error("unauthorized")`
     inside its implementation.

The result was a guest hearing only the verses, with no translation audio and no fallback origins
ever fetched.

The catalogue is **read-only reference data** — reciter names, edition keys, granularities, and URL
templates (`urlTemplate`, `mirrorTemplate`, `fallbackTemplates`). It contains no user rows, no
personal data and no sacred text (D2 in `AGENTS.md`). Gating it behind an account was never a
privacy decision; it was simply the default `preAct` copied onto every act.

## 2. Decisions

| ID | Decision | Why |
|---|---|---|
| GD1 | The seven catalogue reads become **public** (no `preAct`): `reciter/gets`, `reciter/get`, `recitationEdition/gets`, `recitationEdition/get`, `recitationEdition/getDownloadManifest`, `mediaEdition/gets`, `mediaEdition/getDownloadManifest`. | They are public reference metadata; a guest must be able to resolve editions and manifests to reach the audio API and its fallback APIs. |
| GD2 | Remove the explicit `if (!user?._id) throw new Error("unauthorized")` from `reciters/gets` and the now-unused auth imports. The other catalogue fns never read `user`. | With `preAct` removed the check would be the only thing left rejecting guests; it is redundant with the old auth chain. |
| GD3 | Keep the wire format, act names, validators and response shapes **unchanged**. Signed-in clients still send `token` when they have one; Lesan ignores it on acts without `preAct`. | No client migration and no new release gate; old and new builds both work. |
| GD4 | User-owned acts — `presets/*`, `presetSessions/*`, `presetProgress/*`, `sessions/*`, `user/me` — keep `preAct: [setTokens, setUser]`. | Guest access is scoped to the catalogue; account data stays gated. |
| GD5 | Fallback APIs are covered by making the same catalogue/manifest reads public: the edition rows still advertise `urlTemplate`, `mirrorTemplate` and `fallbackTemplates`, and manifests still carry `url`/`mirrorPath`/`bytes`. No backend fallback logic changes. | The app already resolves disk → mirror → upstream → fallback; it only needs the metadata and manifests to be reachable without a token. |
| GD6 | The Android client half (`MediaCatalogueClient`, `DownloadCatalogueClient` send `token` only when signed in; `GuestAudioAccessTest`) is recorded here as the companion change in `mobile/android`. | The fix is two-sided; the backend alone would still fail if the client short-circuited on `not signed in`. |

## 3. Tasks

- [x] **1.** Create `docs/prompts/08-guest-catalogue-access.md` and this plan.
- [x] **2.** Remove `preAct: [setTokens, setUser]` and the unused `@lib` auth imports from the seven
      catalogue act registrations under `src/reciters/`, `src/recitationEditions/` and
      `src/mediaEditions/`; add a short comment on each registration (or on the domain setup) saying
      catalogue reads are public reference data.
- [x] **3.** Remove the explicit `unauthorized` check and unused `coreApp`/`MyContext` imports from
      `src/reciters/gets/gets.fn.ts`; update its doc comment.
- [x] **4.** Update `docs/summary.md` (Catalogue section currently says "Every catalogue read needs
      a token") and add a note to `AGENTS.md` §4.3 that catalogue reads are public acts.
- [x] **5.** Verify backend: `deno check mod.ts`, `deno lint`, `deno fmt --check`,
      `deno test --allow-all content/ src/`, plus an HTTP smoke call **without a token header** to
      `reciter/gets`, `mediaEdition/gets` and a manifest (when Mongo is available).
- [x] **6.** Verify Android: run the full `./gradlew testDebugUnitTest --no-build-cache`, including
      `GuestAudioAccessTest`, confirming guest resolution of translation audio with mirror + upstream
      + fallback origins and tokenless catalogue/manifest reads.
- [x] **7.** Record the result and close the plan.

## 4. Progress log

- 2026-12-21 — Plan drafted. Root cause confirmed on both sides: Android catalogue clients rejected
  guest calls with `not signed in` before HTTP, and every backend catalogue act was registered with
  `preAct: [setTokens, setUser]` (with an extra explicit `unauthorized` check in `reciters/gets`).
  Inspected all seven catalogue acts; none of the other six implementations reads `user`. Decided
  (GD1–GD6) to make the catalogue reads public and keep every user-owned act token-gated.
- 2026-12-21 — Tasks 1–4 complete. Created prompt/plan 08; removed `preAct` and unused auth imports
  from all seven catalogue act registrations (`reciters/gets`, `reciters/get`,
  `recitationEditions/gets`, `recitationEditions/get`,
  `recitationEditions/getDownloadManifest`, `mediaEditions/gets`,
  `mediaEditions/getDownloadManifest`); removed the `unauthorized` check and unused imports from
  `reciters/gets/gets.fn.ts`; updated `docs/summary.md` (also dropped the non-existent
  `mediaEdition/get` row — code has no such act) and `AGENTS.md` §4.3.
- 2026-12-21 — Task 5 complete. `deno check mod.ts`, `deno lint`, `deno fmt --check` and
  `deno test --allow-all content/ src/` all pass (86 passed, 0 failed). Booted the server on port
  1408 and exercised all seven acts over HTTP with **no `token` header**: `reciter/gets`,
  `reciter/get`, `recitationEdition/gets`, `recitationEdition/get`,
  `recitationEdition/getDownloadManifest`, `mediaEdition/gets` and
  `mediaEdition/getDownloadManifest` all returned `success: true`. Verified the shipped preset
  editions resolve publicly: `fa.maleki` → `maleki-guya-ayah-mobin` (with `mirrorTemplate` and a
  working manifest URL) and `fa.ansarian` → `ansarian-guya-ayah-mobin`; an edition with fallbacks
  (`makarem-guya-ayah-mobin`) still advertises its `fallbackTemplates`. Confirmed a user-owned act
  (`preset/gets`) without a token still fails with
  `you should send your token with the \`token\` header key`.
- 2026-12-21 — Task 6 complete. Full Android suite
  `./gradlew testDebugUnitTest --no-build-cache` → `BUILD SUCCESSFUL` (1041 tests completed),
  including `GuestAudioAccessTest` covering tokenless translation resolution with mirror + upstream
  + fallback origins, tokenless reciter/manifest reads, and the signed-in token path.
- 2026-12-21 — Task 7 complete. Plan closed. No new act, field, migration or wire-format change;
  guest audio now uses the same catalogue and fallback APIs as a signed-in reader.
