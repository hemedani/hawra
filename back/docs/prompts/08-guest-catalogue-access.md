# Prompt 08 — Guest access to catalogue audio

> Faithful record of the user's instruction. Companion:
> [`../plans/08-guest-catalogue-access.md`](../plans/08-guest-catalogue-access.md).

## Original brief (2026-12-21, verbatim)

> I found the main problem:
> When we are not logged in and going to program as guest we can't load any translattions, just verses are reciting.
> If we need to changes anything in backend please create proper plan and prompt MD file here: `/Users/syd/work/Hawraa/back/docs`
> Please make sure all available sound (API and fallback API) are accessible when we are a guest user in the app.

## Context at the time of the report

- The app has a persisted **guest mode** (`SettingsRepository.guestMode`); a guest reaches the shell
  with `AuthState.SignedOut` and no token (`AuthRepository.token()` returns `null`).
- Recitation audio still played for guests because the app falls back to bundled/disk audio and
  because the reciter catalogue call had already been made token-optional on the client — but
  translation audio (guya) could not resolve any edition, so only the verses were recited.
- Two Android catalogue clients (`MediaCatalogueClient`, `DownloadCatalogueClient`) previously
  returned `Result.failure("not signed in")` before making any HTTP call when `auth.token()` was
  null. They now send the `token` header only when signed in and always make the call.
- The backend catalogue acts were still registered with `preAct: [setTokens, setUser]`, which
  rejects a request with no `token` header before the act body runs. `reciters/gets` also had an
  explicit `if (!user?._id) throw new Error("unauthorized")` inside its implementation.

## Requirement

A guest — no account, no token — must be able to resolve and play **every available sound**, using
both the primary API and every fallback API/origin the server advertises, exactly as a signed-in
reader can. The catalogue is read-only reference data; it contains no user rows and no sacred text,
so it is safe to read publicly.

## Done when

- A request with **no `token` header** can read all catalogue and manifest acts
  (`reciter/gets`, `reciter/get`, `recitationEdition/gets`, `recitationEdition/get`,
  `recitationEdition/getDownloadManifest`, `mediaEdition/gets`, `mediaEdition/getDownloadManifest`)
  and receives the same editions, URL templates, mirror templates and fallback templates as a
  signed-in caller.
- Signed-in callers are unaffected (the client still sends its token when it has one; no wire
  shape, act name, field or migration changes).
- User-owned acts (presets, sessions, progress, `user/me`) remain token-gated.
- Backend `deno check mod.ts`, `deno lint`, `deno fmt --check` and `deno test` pass, and the Android
  suite (including the guest audio-access test) is green.
