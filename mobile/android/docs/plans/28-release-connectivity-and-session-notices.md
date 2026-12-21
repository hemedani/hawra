# Plan 28 — Release connectivity, reinstall identity and session notices

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Make the release APK reach the HTTP backend, force a fresh login after uninstall/reinstall without losing settings, and show a top-of-screen toast for token/server failures with a way back to login.

**Architecture:** (1) A release-only `networkSecurityConfig` whitelists the backend origin while debug keeps its blanket cleartext. (2) Identity keys move to their own DataStore file excluded from Android Auto Backup; settings stay backed up. (3) A shell-scoped `AppNotices` channel feeds a frosted top banner alongside the existing audio notice pattern.

**Tech Stack:** Kotlin, Compose, Hilt, DataStore, Android network security config, WorkManager (unchanged).

**Spec:** the owner's 2026-12-21 report in this conversation; backend diagnostic docs `back/docs/plans/07-request-body-diagnostics.md`.

## Global Constraints
- No colour/dp literals outside `ui/theme/`; reuse `FrostedSurface`, `LocalHawraaTokens`, `LocalHawraaGeometry`, Estedad.
- Every user-facing string in `values/`, `values-en/`, `values-ar/` key-for-key.
- `allowBackup` stays on; never exclude the settings DataStore from backup.
- Only a server answer may sign a reader out (`AuthRepository.restore()` rule unchanged).
- No commits unless asked; update this plan after every small task.

## Review Focus
- Release build against plain HTTP (verified via merged manifest, not debug).
- Reinstall restores language/theme/layout but not token/account.
- Legacy token keys in a restored settings file must not sign anyone in.
- Token refusal must be visible as a toast, not silently signed out.
- Guest must never see session-expired notices.

---

### Task 1: Release can reach the HTTP backend
- Modify: `app/src/release/AndroidManifest.xml` (create), `app/src/release/res/xml/network_security_config.xml` (create).
- [ ] Add release-only `android:networkSecurityConfig` with cleartext permitted for `46.245.98.207`, `10.0.2.2`, `192.168.200.10`.
- [ ] Verify merged release manifest has the config and debug still has `usesCleartextTraffic="true"`.

### Task 2: Identity is not restored on reinstall
- Modify: `di/AppModule.kt`, `data/repository/IdentityRepository.kt`, `app/src/main/AndroidManifest.xml`; create `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`.
- [ ] Add `@Named("identity")` DataStore on file `hawraa_identity`; inject it into `IdentityRepository`.
- [ ] Exclude `files/datastore/hawraa_identity.preferences_pb` in both backup rule files; link both manifest attributes.
- [ ] Add `BackupRulesTest` asserting the exclusion path is present in both XML resources.

### Task 3: Session/server notices
- Create `core/AppNotices.kt`, `ui/components/AppNoticeHost.kt`; modify `ShellViewModel.kt`, `HawraaShell.kt`, `AuthRepository.kt`, `AuthViewModel.kt`, all three strings files.
- [ ] `AppNotices.post(kind, action)` → `SharedFlow<AppNotice>`; `AppNoticeHost` renders a frosted top card with title/body/action and 4 s drain.
- [ ] Publish `SESSION_EXPIRED` on `LesanException` in `restore()`; publish `SERVER_UNAVAILABLE` on `AuthError.NETWORK` in `AuthViewModel.submit()`.
- [ ] Mount host in `HawraaShell` root so it shows on the gate and in the app. Add strings fa/en/ar and a screenshot/test for the notice card.

## Progress log
- 2026-12-21 — Approved by owner; plan written.
- 2026-12-21 — Task 1 done: release-only `networkSecurityConfig` whitelists the three backend origins; merged release manifest carries it, debug still has blanket cleartext; `aapt2 dump resources` confirms the config survived R8 and resource shrinking.
- 2026-12-21 — Task 2 done: identity moved to `@Named("identity")` DataStore on `hawraa_identity`, excluded in both `backup_rules.xml` and `data_extraction_rules.xml`; `BackupRulesTest` pins both paths.
- 2026-12-21 — Task 3 done: `AppNotices`/`AppNoticeHost` shell toast with fa/en/ar copy; session-expired notice on `LesanException` in `restore()` (with a sign-in action), server-unavailable notice on `AuthError.NETWORK`. `AuthRepositoryTest`/`AuthViewModelTest` pin both publishes; four `app-notice-*` screenshots prove light/dark × fa/en.
- 2026-12-21 — Verified `assembleDebug testDebugUnitTest` (1031 tests, 0 failures) and `./build_release.sh` green; signed APK at `app_release.apk`.

