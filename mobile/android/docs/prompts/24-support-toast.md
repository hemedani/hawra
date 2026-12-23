# Prompts 24 — Support toast (decision log, append-only)

> The "why" behind plan 24. Append new numbered `D`-entries; never rewrite an existing one — supersede
> it by adding a later entry.

## Owner brief (2026-12-13)

Add a support toast shown **every 3 days**, text: *"We need your help to keep going; please support us
here: http://lamahat.ir/support"*. Positioned **directly below the app header** (visible on all pages),
themed to match the header (like the mini-player attaches to the dock), with a **close button**, an
**engaging appearance/disappearance animation**, and the text localised to **Persian / Arabic /
English** per the in-app language.

---

## D1 — Cadence is stamped on *appearance*, not on dismiss

One persisted epoch-millis stamp (`support_toast_last_shown`). A signed-in launch shows the banner when
the stamp is absent or older than three days, and writes *now* at that moment. Dismissing only hides it
for the running process. Consequence: the ask recurs on a clean three-day rhythm whether or not the
reader closes it, and a reader who leaves it open is not nagged again on the next launch inside the
window. Chosen over a separate "dismissed at" stamp because two clocks can disagree; one cannot.

## D2 — Hosted in `ScreenFrame`, not the shell

The header is drawn per-screen inside `ScreenFrame`, which already measures the header's real height.
Rendering the banner there puts it **exactly below the header on every screen** for free, and keeps it
outside the body's `backdropSource` so the frost samples the page. A shell-level banner would have to
re-derive a per-screen header height it cannot see. The mini-player analogy holds at the *design* level
(same glass, attached to the chrome), not the mount point; the cadence still lives once in the shell
store, so the animation runs once per process, not once per screen.

## D3 — Overlay, do not push content

Like `AudioNoticeHost`, the banner floats over the top of the body instead of growing `contentTopInset`.
Pushing content would reflow every list the instant the ask appears or is dismissed. A periodic,
dismissible ask should not move the page under the reader.

## D4 — One message string carrying the URL inline

`support_toast_message` holds the whole sentence including `http://lamahat.ir/support`, so the reader
sees exactly where the tap goes in their own language. The tappable action still uses the `SUPPORT_URL`
constant (never re-parsed from the string) so a translation cannot silently change the destination.

## D5 — Tap opens the URL; the close bubble only dismisses

The whole banner is a button (opens the browser via `ACTION_VIEW`, guarded against no-handler); the
trailing close bubble consumes its own click and hides the banner without launching. This matches the
header's search row, where the field and its clear/close bubbles have independent targets.

## D6 — Slide from *beneath* the header, square top (owner follow-up, 2026-12-13)

The owner asked for the card to **slide out from under the header and slide back under it**, with **no
rounded top edges** so it reads as sitting beneath the header's shadow. Supersedes the original
`expandVertically` reveal in D2's host:

- **Clip, don't overlap.** The header's frost is translucent, so a card merely painted behind it would
  show *through* the header. `ScreenFrame` instead wraps the host in a `clipToBounds()` box whose top is
  the capsule's bottom edge (`headerHeight − header.margin`); the card starts one full height above that
  line, so the clip is what hides it, not z-order. It can only ever appear below the header.
- **Pure slide, no height-expand.** `expandVertically` grew the card in place — a reveal, not a slide.
  Dropped it: `slideInVertically { -it }` / `slideOutVertically { -it }` move the full-height card down out
  of and back up into the clip. A gentle spring (0.82 / 260 in, 1.0 / 320 out) gives the buoyant settle; a
  short fade only softens the leading edge.
- **Square top, rounded bottom.** `RoundedCornerShape(topStart = 0, topEnd = 0, bottom = radius.xl)` — the
  flat top is the "tucked under the header" cue; the bottom keeps the header's radius family.
- The reveal line sits at the capsule's bottom (not the node's, which includes the header's own bottom
  margin), so the card emerges flush under the header with no dead gap.

## D7 — Debug cadence is five minutes (owner follow-up, 2026-12-13)

The owner could not see the ask, so a debug build shortens the window to `DEV_INTERVAL_MILLIS` (5 min)
via `BuildConfig.DEBUG`; release keeps the three-day product rule. Kept as a function (`intervalMillis()`)
rather than swapping the constant, so the shipped cadence stays the documented one and a debug APK is
never accidentally a nagging one.

## D8 — The URL is a distinct, clickable link, not plain text (owner follow-up, 2026-12-13)

The owner asked for the link to "stand out and be clearly recognizable as clickable." Supersedes the D4
"URL baked into the message string" shape: `support_message` is now the sentence alone (ending in a
colon), and `SupportMessageText` renders it in a `Text` and appends `SUPPORT_URL` as a
`LinkAnnotation.Clickable` styled with `TextLinkStyles(SpanStyle(accent, underline, semi-bold))` — the
universal pressable cue. The ask banner's whole-card click is **removed**: the link is the single CTA, so
there is no ambiguity about what a tap does. (Compose 1.12.1: the type is `TextLinkStyles`, not
`LinkStyle`, and the callback is `linkInteractionListener`, not `onClick`.)

## D9 — A persistent donation card anchors the ask in Settings (owner follow-up, 2026-12-13)

The header toast is periodic and dismissible, so a reader who closes it (or never triggers it) has no
standing path to support. `SupportCard` sits permanently at the **end of Settings** — the page a reader
goes to when they want to act — reusing the same `SupportMessageText` link and adding a filled
`PrimaryButton` (`support_action`). Same glass, same accent-soft identity tile as the other sections, so
it belongs to the page rather than looking bolted on. Deliberately not time-gated: it is the durable
counterpart to the transient ask.

## D10 — Header in front, ask tucked under it (owner follow-up, 2026-12-13)

On device the ask appeared to sit **on top of** the header, and its square top corners stuck out beside
the capsule's rounded bottom ("muffin top"). Supersedes D6's ordering and reveal line:

- **Z-order flipped.** `ScreenFrame` now mounts the banner **before** the header, so the capsule always
  paints in front of the ask.
- **Tuck, don't just clip.** The reveal line is raised by `radius.xl` above the capsule bottom
  (`headerHeight − header.margin − radius.xl`), and the banner's **top padding is `radius.xl`**. The empty
  padded strip hides behind the header's straight sides — so the flat top corners are covered — while the
  first text line sits exactly at the capsule's bottom edge and is never clipped. Verified by
  `SupportToastScreenshotTest` in light/dark × fa/en.
- **Copy changed** to the owner's wording: «این اپ با کمک شما زنده میمونه، کمکمون کنید:» / "This app
  stays alive thanks to you—please help us:" (+ the URL as the styled link), with an Arabic equivalent.

## D11 — A little air above the ask's text (owner follow-up, 2026-12-13)

The owner wanted the text — not the whole card — to breathe below the header. The banner's content row top
padding became `radius.xl + spacing.md`: the `radius.xl` is still the strip that tucks under the capsule
(hiding the flat corners), and `spacing.md` is added visible air between the header's bottom edge and the
first text line. The card's outer top stays at the tuck line; only the content is nudged down, so the
corners remain hidden and the text simply gains a little room.

## D12 — The debug 5-minute cadence is removed; three days again (owner follow-up, 2026-12-14)

Supersedes D7. The `BuildConfig.DEBUG` branch and `DEV_INTERVAL_MILLIS` are gone; `evaluate()` compares
against `INTERVAL_MILLIS` (three days) unconditionally. The dev affordance served its purpose (the ask is
built and verified); leaving a debug-only nag window in the shipped code would be a rule that can drift, so
the cadence is now one constant again. To trigger it while developing, clear app data (no stamp → shows on
the next signed-in launch).

## D13 — The ask is evaluated for guests too (owner follow-up, 2026-12-23)

The owner reported that a **guest** install never saw the ask: `HawraaShell` called
`supportToast.evaluate()` only inside `if (authState is AuthState.SignedIn)`, so a signed-out reader in
guest mode entered the shell but the cadence was never evaluated. The guard is gone — the shell branch
(`appShellVisible`, signed-in **or** guest) now always runs `LaunchedEffect(Unit) { evaluate() }`, and the
store's once-per-process `evaluated` flag still makes navigation a no-op. D1's single stamp is unchanged:
it is written when the ask *appears*, dismissing hides it for the process, and the next launch three days
after that appearance shows it again. Pinned by `SupportToastStoreTest` (cadence with a fake clock and a
temp DataStore) and `AuthGateLaunchTest.a_guest_entering_the_app_sees_the_support_ask_under_the_header`
(real activity, skip the tour, enter as guest, see and dismiss the banner).

