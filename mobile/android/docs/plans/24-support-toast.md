# Plan 24 — Support toast (periodic ask, below the header)

> Owner request (2026-12-13): add a support toast that appears **once every three days**, pinned
> **directly below the app header** so it is visible on **every page**. Its theme and design match the
> header — the way the mini-player attaches to the dock. It carries a **close button**, its **appearance
> and disappearance are animated**, and its text is localised to the app language (Persian / Arabic /
> English). The message: «ما برای ادامه دادن به کمک شما نیاز داریم؛ لطفاً اینجا حمایتمان کنید:
> http://lamahat.ir/support» (and the English/Arabic equivalents).

**Sector:** `mobile/android/` · **Contract:** `docs/DESIGN.md` · **Predecessors:** Plan 02 (glass
shell, header, dock), the `NoticeBanner` / `AudioNoticeHost` recipe (top-floating chrome)

---

## 1. Scope

- A single **support banner** rendered by `ScreenFrame`, directly below the measured header, so it
  appears on all nine screens that use the frame (home, reader, history, settings, guide, glossary,
  presets, preset editor, downloads) without any screen opting in.
- **Cadence:** the banner becomes visible at most once per **three days**. A persisted *last-shown*
  epoch-millis stamp in the settings `DataStore` is the only state: when a signed-in launch finds no
  stamp or a stamp older than three days, it shows and stamps *now*. Dismissing hides it for the rest
  of the process; the three-day clock is measured from when it *appeared*, not from the dismiss.
- **Design:** the header's own glass recipe — `FrostedSurface`, the header's horizontal margin and
  radius family — so it reads as a panel that hangs off the header the way the mini-player hangs off
  the dock. A leading accent disc (the `favorite` glyph), the message, and a trailing close bubble.
- **Motion:** an engaging enter (expand + slide-down from behind the header + fade + a hair of scale
  on the swell easing) and a mirrored exit, both gated by `useMotionEnabled()` — reduced motion takes
  the final value with an instant fade.
- **Action:** tapping the banner opens `http://lamahat.ir/support` in the browser; the close bubble
  dismisses without launching.
- **i18n:** one localised string per locale (`fa` default, `en`, `ar`), key-for-key, carrying the URL
  inline; plus a close content-description.

Non-goals: no new libraries; no colour/size literals outside `ui/theme/`; the banner **overlays** the
top of the body (like `AudioNoticeHost`) rather than pushing content down; nothing committed.

## 2. Architecture

```
data/repository/SettingsRepository.kt   # + supportToastLastShown()/setSupportToastLastShown() (epoch ms)
ui/SupportToastStore.kt                 # @Singleton: cadence decision + visible StateFlow + dismiss()
ui/components/SupportToast.kt           # LocalSupportToast, SupportToast (frosted banner), openSupportUrl()
ui/ShellViewModel.kt                    # exposes the store to the shell
ui/HawraaShell.kt                        # evaluate() on the signed-in launch; provides LocalSupportToast
ui/components/ScreenFrame.kt            # renders the host below the header (outside the body backdrop)
res/values{,-en,-ar}/strings.xml        # support_toast_message, support_toast_close
```

The store lives in the shell (like `NowPlayingStore`) so the cadence runs **once** per process, not
once per screen. `ScreenFrame` only *observes* `LocalSupportToast.visible` and calls `dismiss()`; it
never owns the timer. The banner is a sibling of the header **outside** the body's `backdropSource`,
so its frost samples the page and never itself (the same reason the header and the selection box are
mounted there).

## 3. Decisions

See `docs/prompts/24-support-toast.md` (append-only). Summary: **D1** stamp-on-appearance cadence,
**D2** host in `ScreenFrame` (not the shell) for exact below-header placement on every screen,
**D3** overlay-not-push, **D4** single message string carrying the URL, **D5** tap = open URL,
close bubble = dismiss only.

## 4. Tasks

- [x] T1 — `SettingsRepository`: last-shown epoch-millis read/write (`longPreferencesKey`).
- [x] T2 — `SupportToastStore` (@Singleton): `evaluate()` (three-day gate + stamp), `visible`,
      `dismiss()`; inject `SettingsRepository`, `Clock`, `@ApplicationScope CoroutineScope`.
- [x] T3 — `SupportToast.kt`: `LocalSupportToast`, the frosted banner composable, `openSupportUrl()`.
- [x] T4 — `ShellViewModel` + `HawraaShell`: inject/expose, `evaluate()` on the signed-in branch,
      provide `LocalSupportToast`.
- [x] T5 — `ScreenFrame`: render the host below the measured header, animated.
- [x] T6 — strings fa/en/ar (`support_toast_message`, `support_toast_close`).
- [x] T7 — `DESIGN.md` component note (§9.9) + `summary.md` status row & pitfalls.
- [x] T8 — gate: `./gradlew assembleDebug testDebugUnitTest --no-build-cache`, zero **new** Kotlin warnings.
- [x] T9 — owner follow-up: **debug-only 5-minute cadence** (`BuildConfig.DEBUG`) so the ask is easy to
      trigger while developing; release stays three days.
- [x] T10 — owner follow-up: the URL renders as a **distinct, clickable link** (accent + underline +
      semi-bold via `LinkAnnotation.Clickable`), shared by the ask and the Settings card.
- [x] T11 — owner follow-up: a **persistent donation card** at the end of Settings (`SupportCard`),
      always present, same message + link + a filled `PrimaryButton`.
- [x] T12 — owner follow-up: **header in front, ask tucked under it** (z-order flip + `radius.xl` reveal
      raise + `radius.xl` banner top padding so text clears), new copy, and a
      `SupportToastScreenshotTest` (light/dark × fa/en).
- [x] T13 — owner follow-up: a little air above the ask's **text** (row top padding `radius.xl +
      spacing.md`), corners still tucked; re-verified in the capture.
- [x] T14 — owner follow-up: **revert the debug cadence** — D7's `BuildConfig.DEBUG` 5-minute override and
      `DEV_INTERVAL_MILLIS` removed; three days again in every build (D12).
- [x] T15 — owner follow-up: **evaluate for guests too** — `HawraaShell` no longer gates `evaluate()`
      behind `AuthState.SignedIn`; the shell branch evaluates for signed-in and guest readers alike
      (D13). New `SupportToastStoreTest` (cadence) + guest launch assertion in `AuthGateLaunchTest`.

## 5. Progress log

- 2026-12-13 — Plan opened. Baseline `assembleDebug` kicked off in the background to surface
  pre-existing warnings before the change.
- 2026-12-13 — T1–T8 done. `assembleDebug testDebugUnitTest --no-build-cache` → **BUILD SUCCESSFUL**,
  tests green. A forced full recompile (`--rerun-tasks`) surfaced exactly one Kotlin warning, in
  `Icon.kt:403` (`Icons.Rounded.HelpOutline` deprecation) — **pre-existing**, in a file this change does
  not touch. Attempted the recommended `Icons.AutoMirrored.Rounded.HelpOutline` replacement; it does not
  exist in this icon set (compile fails), so the clean is not behaviour-preserving and was reverted.
  The feature itself adds zero warnings. Left uncommitted; **owner: on-device light/dark × fa/en/ar
  check + the three-day cadence** (fastest way to see it: clear app data, or set the stamp back >3 d).
- 2026-12-13 — Owner follow-up (D6): the ask now **slides out from beneath the header and back under it**
  instead of expanding in place, with **square top corners** so it reads as tucked under the header's
  shadow. `ScreenFrame` wraps the host in a `clipToBounds()` box at the capsule's bottom edge
  (`headerHeight − header.margin`); `SupportToast` drops `expandVertically`/`shrinkVertically` for a pure
  `slideIn/OutVertically { -it }` on a gentle spring, and switches to
  `RoundedCornerShape(0, 0, radius.xl, radius.xl)`. `DESIGN.md` §9.9 updated to match. Re-ran the gate.
- 2026-12-13 — Owner follow-up (D7, D8, D9): three changes. **D7** debug cadence — `SupportToastStore`
  now uses a 5-minute window under `BuildConfig.DEBUG` (release stays three days) so the ask is easy to
  trigger while developing. **D8** the URL is a **distinct clickable link** — `SupportMessageText` renders
  `support_message` (the sentence, no baked-in URL) then appends `SUPPORT_URL` through a
  `LinkAnnotation.Clickable` styled with `TextLinkStyles(SpanStyle(accent, underline, semi-bold))`; the
  ask banner is no longer broadly clickable, the link is the single CTA. **D9** a **persistent donation
  card** (`SupportCard`) sits at the end of Settings — always present, reusing `SupportMessageText` plus a
  filled `PrimaryButton`. Strings renamed `support_toast_message → support_message` and added
  `support_title` / `support_action` across fa/en/ar (key-for-key). Compose 1.12.1 specifics: the link
  style type is `TextLinkStyles` (not `LinkStyle`) and the click param is `linkInteractionListener` (not
  `onClick`). Gate: `assembleDebug testDebugUnitTest --no-build-cache` → **BUILD SUCCESSFUL**, zero
  warnings (one transient mirror 502 on a Robolectric transitive jar, cleared on retry).
- 2026-12-13 — Owner follow-up (D10): on device the ask read as **on top of** the header with square
  corners sticking out. Flipped the z-order in `ScreenFrame` (banner mounted **before** the header), raised
  the clip/reveal line by `radius.xl` above the capsule bottom, and set the banner's **top padding to
  `radius.xl`** so the empty strip tucks behind the header while the first text line clears the capsule.
  New copy (fa/en/ar). Added `SupportToastScreenshotTest` (light/dark × fa/en) — the model read all four
  as header-in-front, corners hidden, text fully visible. Gate: `assembleDebug testDebugUnitTest
  --no-build-cache` → **BUILD SUCCESSFUL**, zero warnings, 848+ tests green.
- 2026-12-13 — Owner follow-up (D11): the ask's **text** now has `spacing.md` of air below the header
  (row top padding `radius.xl + spacing.md`); the card's outer top stays at the tuck line so corners stay
  hidden. Re-rendered `support-toast-*.png` — gap present, corners tucked, text readable. Gate green.
- 2026-12-14 — Owner follow-up (D12): removed the debug 5-minute cadence (D7) — `BuildConfig.DEBUG` branch,
  `DEV_INTERVAL_MILLIS` and `intervalMillis()` deleted, `evaluate()` uses `INTERVAL_MILLIS` (three days)
  directly. Gate: `assembleDebug testDebugUnitTest --no-build-cache` → **BUILD SUCCESSFUL**, zero warnings.
- 2026-12-23 — Owner follow-up (D13): guests now see the ask. `HawraaShell` evaluates `supportToast` on the
  shell branch unconditionally (the `AuthState.SignedIn` guard was the bug); the three-day stamp cadence is
  unchanged. Added `SupportToastStoreTest` (3 tests: first-launch stamp, dismiss + repeat evaluate no-op,
  stays away at 2 days and returns at 3 days) and a real-activity guest assertion in `AuthGateLaunchTest`.
  Also in this change: tapping a page boundary in the reader opens quick-move on its `PAGES` tab
  (`BoundarySeparator(onClick)`; `ReaderPageBoundaryTest`).
