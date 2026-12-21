# Plan 27 — Guest mode, account-scoped sync and History sync loading

> Owner request (2026-12-18):
> 1. The gate gets an **«ورود بدون حساب»** (Enter without login) button under the login button,
>    visually appealing and consistent with the app theme.
> 2. A guest can use the app; their presets and history live locally and sync to the account on
>    first sign-in/register.
> 3. The person icon in Home's header opens the user page; while not logged in, that page shows
>    the login/register forms.
> 4. On sign-out, local preset and history data is cleared; after re-login it is re-fetched from
>    the server.
> 5. History shows local data immediately while syncing with the server, with an aesthetically
>    pleasing loader.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`)
> syntax for tracking. Repo rule: do **not** commit unless the owner asks.

**Goal:** Let a reader enter the app as a guest without an account, keep guest data local,
upload it on first sign-in, clear account data on sign-out, and show a local-first History with a
wave loader while syncing.

**Architecture:** Guest is a persisted `SettingsRepository` flag read by the shell gate; identity
stays in `AuthRepository`. `AuthRepository` clears the account tables on the sign-out path. Sync
is gated by signed-in state at both the scheduler and worker. `SyncMonitor` exposes WorkManager's
unique immediate-sync state to `HistoryViewModel`.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, Room 2.8.5, DataStore, WorkManager 2.12.0.

**Spec:** `docs/plans/27-guest-mode-account-sync-history-loader.md` (this document, Design section).

## Global Constraints

- No color literals, raw dp/sp, or hardcoded direction outside `ui/theme/`; use `LocalHawraaTokens`,
  `LocalGlassColors`, `LocalHawraaGeometry`, `LocalLayoutDirection`.
- Every user-facing string added or changed in `res/values/strings.xml` (fa),
  `res/values-en/strings.xml`, `res/values-ar/strings.xml` — key-for-key identical.
- Motion animations check `useMotionEnabled()` and substitute the final/rest state when false
  (`rememberWavePhase()` already does this).
- No commits unless explicitly asked; update this plan's progress log after each task.
- Do not add a `reading_sessions` clear; `reading_sessions` is the browsing ledger with no pull.

## Review Focus

- **Guest relaunch:** entering as guest, killing and relaunching stays in the app (no gate flash,
  no gate screen); the guest flag persists in DataStore.
- **Guest → account:** pending guest presets/sittings/coverage upload on first sign-in/register,
  then the account's presets/history are pulled; guest flag is cleared.
- **Sign-out data boundary:** explicit sign-out and a server refusal during `restore()` leave
  `presets`, `preset_sessions`, `preset_ayah_progress` empty before the gate can render; a
  fresh launch with no token keeps guest data; a network failure with a cached session does not
  sign out or clear.
- **History immediacy:** local rows render immediately; a signed-in screen-open enqueues an
  immediate sync; the sync loader appears while WorkManager work is enqueued/running and the
  guest/signed-out never sees it; empty + syncing shows the loader, not the empty line.
- **Signed-out user page:** the shared auth form renders (toggle, fields, submit, errors) inside
  the user page header frame; submitting works and success flips to the profile; the gate's guest
  button is legible and fits in both themes/locales and is absent from the user-page form.

---

## Design

### Approaches

| Decision | Chosen | Rejected |
|---|---|---|
| Guest state | Persisted `guest` flag in `SettingsRepository`; shell gate checks tour → signed-in **or** guest → app. | `AuthState.Guest` (mixes UI preference into identity state machine); separate access flow (redundant). |
| Guest-data sync | Reuse existing push-then-pull on first sign-in; suppress sync while guest. | Separate guest-to-account migration path (duplicates `PresetSync` rules). |
| Sign-out clearing | Clear account tables inside the `AuthRepository` sign-out/refusal path before `SignedOut` is published. | `HawraaApp` observing `SignedIn → SignedOut` (async race with gate/sign-in). |
| History sync state | `SyncMonitor` over WorkManager's unique immediate-sync state. | In-memory flag in `SyncScheduler` (lost on process death; misses queued work). |

### 1. Guest mode

- `SettingsRepository`: `guestMode: Flow<Boolean>` (default false), `setGuestMode(enabled)`.
- `ShellViewModel`: expose `guestMode: StateFlow<Boolean>`.
- `HawraaShell`: gate logic becomes `appShellVisible(authState, guestMode)`:
  `SignedIn` or (`SignedOut` and `guestMode`). `Restoring` stays canvas-only; `SignedOut` with
  guest false shows `AuthScreen`.
- `AuthViewModel.enterGuest()` sets the flag; success in `submit()` clears it before triggering
  sync.

### 2. Sync while guest

- `SyncScheduler.requestImmediate()` no-ops unless signed in (via a `SignedInGate` provided from
  `AuthRepository.state`).
- `SyncWorker.doWork()` returns `Result.success()` immediately unless signed in.
- On first sign-in/register the existing `syncScheduler.requestImmediate()` pushes pending guest
  rows and pulls the account data.

### 3. Sign-out clearing

- `PresetDao.clearAll()`, `PresetSessionDao.clearAll()`, `PresetProgressDao.clearAll()`.
- `AccountLocalData.clearPresetsAndHistory()` clears all three in one Room transaction.
- `AuthRepository`: `publishSignedOutLocked(clearData: Boolean)`; `signOut()` clears. In
  `restore()`, any path that drops an existing token clears; a launch with `token == null` does
  not; a stale-token early return does not.
- `UserViewModel.signOut()` clears the guest flag, then signs out.

### 4. Gate guest button

- Extract `AuthFormPane` from `AuthContent`; gate passes non-null `onGuest`, user page passes
  null. `GuestAction`: full-width glass pill (glass fill, hairline border, accent label,
  `radius.pill`, same vertical padding as primary), `testTag("auth-guest")`.

### 5. User page signed-out forms

- `UserScreen` hosts a second `AuthViewModel`; `UserContent` SignedOut branch renders
  `AuthFormPane` with `testTag("user_auth_form")`. Remove `SignInCard` and `onSignIn`.

### 6. History sync UX

- `SyncMonitor` interface + `WorkManagerSyncMonitor`; `HistoryViewModel` requests immediate sync
  on open when signed in and adds `isSyncing` to `HistoryUiState`.
- `HistoryContent`: while syncing, a slim glass strip with `rememberWavePhase()` + `HairlineWave`
  above the list (`testTag("history_syncing")`); empty + syncing places the same indicator in the
  centered empty slot instead of the empty text.

### 7. Docs / strings / verification

- Strings: add `auth_guest_action`, `history_syncing`; remove unused `user_sign_in`,
  `user_sign_in_hint` in fa/en/ar.
- `docs/DESIGN.md` §10.3, §10.8, §10.12 updated.
- `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`; screenshots in both themes/locales.

## File Structure

- Modify: `app/src/main/kotlin/ir/hawraa/quran/data/repository/SettingsRepository.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/ui/ShellViewModel.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/ui/HawraaShell.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/ui/screens/auth/AuthScreen.kt` (extract `AuthFormPane`, add `GuestAction`)
- Modify: `app/src/main/kotlin/ir/hawraa/quran/ui/screens/auth/AuthViewModel.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/ui/screens/user/UserScreen.kt`, `UserViewModel.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/ui/navigation/HawraaNavHost.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/data/local/{PresetDao,PresetSessionDao,PresetProgressDao}.kt`
- Create: `app/src/main/kotlin/ir/hawraa/quran/data/local/AccountLocalData.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/data/repository/AuthRepository.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/data/sync/{SyncScheduler,SyncWorker}.kt`
- Create: `app/src/main/kotlin/ir/hawraa/quran/data/sync/SyncMonitor.kt`
- Modify: `app/src/main/kotlin/ir/hawraa/quran/di/AppModule.kt` (bind `SignedInGate` and `SyncMonitor`)
- Modify: `app/src/main/kotlin/ir/hawraa/quran/ui/screens/history/{HistoryViewModel,HistoryScreen}.kt`
- Modify: `app/src/main/res/{values,values-en,values-ar}/strings.xml`
- Modify: `docs/DESIGN.md`
- Tests: `SettingsRepositoryTest`, new `GuestModeTest`, `AuthViewModelTest`, `AuthScreenshotTest`,
  `AuthGateLaunchTest`, `UserScreenshotTest`, `AuthRepositoryTest`, `PresetSyncPullTest`,
  `InstantPlaybackTest`, new `SyncSchedulerTest`, `HistoryScreenshotTest`

---

## Tasks

### Task 1: Guest flag and shell gate decision

**Files:**
- Modify: `data/repository/SettingsRepository.kt`
- Modify: `ui/ShellViewModel.kt`
- Modify: `ui/HawraaShell.kt`
- Test: `SettingsRepositoryTest.kt`, new `GuestModeTest.kt`

**Interfaces:**
- Produces: `SettingsRepository.guestMode: Flow<Boolean>`,
  `SettingsRepository.setGuestMode(enabled: Boolean)`,
  `ShellViewModel.guestMode: StateFlow<Boolean>`,
  `internal fun appShellVisible(authState: AuthState, guestMode: Boolean): Boolean`.

- [x] **Step 1: Write failing tests**

In `SettingsRepositoryTest.kt`:

```kotlin
@Test
fun guest_mode_defaults_to_false_and_round_trips() = runBlocking {
    val repository = repository()
    assertFalse(repository.guestMode.first())
    repository.setGuestMode(true)
    assertTrue(repository.guestMode.first())
    repository.setGuestMode(false)
    assertFalse(repository.guestMode.first())
}
```

Add `import org.junit.Assert.assertFalse`.

New `GuestModeTest.kt` in `app/src/test/kotlin/ir/hawraa/quran/`:

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class GuestModeTest {
    private val account = Account(userId = "u", email = "a@b.co", displayName = null)

    @Test fun restoring_never_opens_the_app() {
        assertFalse(appShellVisible(AuthState.Restoring, guestMode = true))
        assertFalse(appShellVisible(AuthState.Restoring, guestMode = false))
    }

    @Test fun signed_out_opens_only_as_guest() {
        assertFalse(appShellVisible(AuthState.SignedOut, guestMode = false))
        assertTrue(appShellVisible(AuthState.SignedOut, guestMode = true))
    }

    @Test fun signed_in_always_opens() {
        assertTrue(appShellVisible(AuthState.SignedIn(account), guestMode = false))
        assertTrue(appShellVisible(AuthState.SignedIn(account), guestMode = true))
    }
}
```

- [x] **Step 2: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.SettingsRepositoryTest" --tests "ir.hawraa.quran.GuestModeTest"`
Expected: compilation failure (missing `guestMode`, `setGuestMode`, `appShellVisible`).

- [x] **Step 3: Implement**

In `SettingsRepository.kt`: add `private val guestModeKey = booleanPreferencesKey("guest_mode")`; add:

```kotlin
val guestMode: Flow<Boolean> = dataStore.data.map { prefs ->
    prefs[guestModeKey] ?: false
}

suspend fun setGuestMode(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[guestModeKey] = enabled }
}
```

In `ShellViewModel.kt`: add:

```kotlin
val guestMode: StateFlow<Boolean> = settingsRepository.guestMode.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = false,
)
```

In `HawraaShell.kt`: add top-level internal function:

```kotlin
internal fun appShellVisible(authState: AuthState, guestMode: Boolean): Boolean =
    authState is AuthState.SignedIn || (authState is AuthState.SignedOut && guestMode)
```

Collect `val guestMode by viewModel.guestMode.collectAsStateWithLifecycle()`. Replace the
`else when (authState)` block with `else when { authState is AuthState.Restoring -> canvas;
appShellVisible(authState, guestMode) -> <existing signed-in app block>; else -> gate }`. Keep
`LaunchedEffect(Unit) { viewModel.supportToast.evaluate() }` gated on
`if (authState is AuthState.SignedIn)`.

- [x] **Step 4: Run tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.SettingsRepositoryTest" --tests "ir.hawraa.quran.GuestModeTest"`
Expected: PASS.

- [x] **Step 5: Update plan progress log**

Append a dated entry to this file's Progress log.

---

### Task 2: Gate guest button, shared auth form, user-page forms

**Files:**
- Modify: `ui/screens/auth/AuthScreen.kt`, `AuthViewModel.kt`
- Modify: `ui/screens/user/UserScreen.kt`
- Modify: `ui/navigation/HawraaNavHost.kt`
- Modify: `res/{values,values-en,values-ar}/strings.xml` (add `auth_guest_action`)
- Test: `AuthViewModelTest.kt`, `AuthScreenshotTest.kt`, `AuthGateLaunchTest.kt`,
  `UserScreenshotTest.kt`

**Interfaces:**
- Consumes: `SettingsRepository.setGuestMode` (Task 1), `appShellVisible` (Task 1)
- Produces: `AuthFormPane(form, onMode, onEmail, onPassword, onConfirmPassword, onDisplayName,
  onSubmit, modifier = Modifier, onGuest: (() -> Unit)? = null)`;
  `AuthViewModel.enterGuest()`; `UserContent(..., authForm: AuthFormState = AuthFormState(),
  onAuthMode: (AuthMode) -> Unit = {}, onAuthEmail: (String) -> Unit = {},
  onAuthPassword: (String) -> Unit = {}, onAuthConfirmPassword: (String) -> Unit = {},
  onAuthDisplayName: (String) -> Unit = {}, onAuthSubmit: () -> Unit = {})`.

- [x] **Step 1: Write failing tests**

`AuthViewModelTest.kt`: constructor becomes
`AuthViewModel(repository, SyncScheduler(context), settings)` where
`settings = SettingsRepository(dataStore)`. Add helper `awaitGuest(expected)` polling
`settings.guestMode.first()` for up to 5 s. Add tests:

```kotlin
@Test
fun entering_as_guest_sets_the_guest_flag_without_a_session() = runBlocking {
    viewModel.enterGuest()
    awaitGuest(true)
    assertTrue(viewModel.authState.value is AuthState.SignedOut)
    assertEquals(0, api.loginCalls + api.registerCalls)
}

@Test
fun a_successful_sign_in_clears_guest_mode() = runBlocking {
    viewModel.enterGuest()
    awaitGuest(true)
    api.loginAnswer = Result.success(authSession("t", "u", "a@b.co"))
    submitValid()
    settle()
    awaitGuest(false)
}
```

`AuthScreenshotTest.kt`: add `onGuest = {}` to every `AuthContent(...)` call; assert
`composeRule.onNodeWithTag("auth-guest").assertIsDisplayed()` in the sign-in test; add:

```kotlin
@Test
fun the_guest_action_is_tappable() {
    var clicks = 0
    composeRule.setContent {
        LocalizedApp(AppLanguage.SYSTEM) {
            HawraaTheme(ThemeMode.LIGHT) {
                Frame {
                    AuthContent(
                        form = AuthFormState(),
                        onMode = {}, onEmail = {}, onPassword = {},
                        onConfirmPassword = {}, onDisplayName = {}, onSubmit = {},
                        onGuest = { clicks++ },
                    )
                }
            }
        }
    }
    composeRule.onNodeWithTag("auth-guest").performClick()
    assertEquals(1, clicks)
}
```

`AuthGateLaunchTest.kt`: add:

```kotlin
@Test
fun the_guest_action_enters_the_app_without_an_account() {
    val errors = collectUncaught()
    try {
        awaitText("قلم، اعراب و نشانه‌ها")
        composeRule.onNodeWithTag("onboarding-skip").performClick()
        awaitText("خوش آمدید")
        composeRule.onNodeWithTag("auth-guest").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("خوش آمدید").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        assertTrue(
            "the dock must show once the guest enters",
            composeRule.onAllNodesWithText("تاریخچه").fetchSemanticsNodes().isNotEmpty(),
        )
    } finally {
        restoreHandler()
    }
    assertTrue("the app threw: ${errors.firstOrNull()}", errors.isEmpty())
}
```

`UserScreenshotTest.kt`: remove `onSignIn` from helper and calls; give signed-out screenshots
`UserUiState(auth = AuthState.SignedOut)` (default empty `authForm`). Replace the sign-in click
test with:

```kotlin
@Test
fun a_signed_out_page_shows_the_auth_form() {
    var picked: AuthMode? = null
    stage(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        UserUiState(auth = AuthState.SignedOut),
        "user-auth-form.png",
        onAuthMode = { picked = it },
    )
    composeRule.onNodeWithTag("user_auth_form").assertIsDisplayed()
    composeRule.onNodeWithTag("auth-email").assertIsDisplayed()
    composeRule.onNodeWithTag("auth-password").assertIsDisplayed()
    composeRule.onNodeWithTag("auth-mode-register").performClick()
    assertEquals(AuthMode.REGISTER, picked)
}
```

Add `onAuthMode: (AuthMode) -> Unit = {}` to `stage`, pass it to `UserContent`.

- [x] **Step 2: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.AuthViewModelTest" --tests "ir.hawraa.quran.AuthScreenshotTest" --tests "ir.hawraa.quran.UserScreenshotTest"`
Expected: compilation failure (`enterGuest`, `auth-guest`, `user_auth_form` absent).

- [x] **Step 3: Implement**

1. Add strings in all three `strings.xml`:
   - fa: `<string name="auth_guest_action">ورود بدون حساب</string>`
   - en: `<string name="auth_guest_action">Enter without login</string>`
   - ar: `<string name="auth_guest_action">الدخول بدون حساب</string>`
2. `AuthScreen.kt`: move the `GlassSurface` + title/subtitle/`GlassSegments` + fields + error line
   + `PrimaryAction` (including the local `revealPassword`/`revealConfirm`/focusers/`register`
   logic) out of `AuthContent` into
   `internal fun AuthFormPane(..., modifier: Modifier = Modifier, onGuest: (() -> Unit)? = null)`
   with `.testTag("auth_form")`; apply `modifier` on the `GlassSurface`. After `PrimaryAction`,
   when `onGuest != null`:

   ```kotlin
   Spacer(Modifier.height(geometry.spacing.sm))
   GuestAction(
       label = stringResource(R.string.auth_guest_action),
       onClick = onGuest,
   )
   ```

   `GuestAction` is a full-width pill: `RoundedCornerShape(geometry.radius.pill)`,
   `.clip(shape).background(glass.glassFill).border(BorderStroke(1.dp, glass.glassBorder), shape)
   .clickable(onClick = onClick).padding(vertical = geometry.spacing.md).testTag("auth-guest")`,
   centred `Text` in `MaterialTheme.typography.labelLarge`, `color = glass.accent`.
   `AuthContent` gains `onGuest: (() -> Unit)? = null` and calls `AuthFormPane(...)` where the
   form was; `AuthScreen` passes `onGuest = viewModel::enterGuest`.
3. `AuthViewModel.kt`: add `private val settings: SettingsRepository`; add
   `fun enterGuest() { viewModelScope.launch { settings.setGuestMode(true) } }`; in the success
   branch of `submit()` call `settings.setGuestMode(false)` before
   `syncScheduler.requestImmediate()`.
4. `UserScreen.kt`: remove `onSignIn` from `UserScreen`/`UserContent` and delete `SignInCard`.
   `UserScreen` gets `authViewModel: AuthViewModel = hiltViewModel()`, collects
   `val authForm by authViewModel.form.collectAsStateWithLifecycle()`, passes `authForm` and
   `authViewModel::setMode/setEmail/setPassword/setConfirmPassword/setDisplayName/submit` into
   `UserContent`. In `UserContent`'s `AuthState.SignedOut` branch render:

   ```kotlin
   AuthFormPane(
       form = authForm,
       onMode = onAuthMode,
       onEmail = onAuthEmail,
       onPassword = onAuthPassword,
       onConfirmPassword = onAuthConfirmPassword,
       onDisplayName = onAuthDisplayName,
       onSubmit = onAuthSubmit,
       onGuest = null,
       modifier = Modifier.oceanEntrance(0).testTag("user_auth_form"),
   )
   ```

5. `HawraaNavHost.kt`: call `UserScreen(onBack = { navController.popBackStack() })` without
   `onSignIn`.

- [x] **Step 4: Run tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.AuthViewModelTest" --tests "ir.hawraa.quran.AuthScreenshotTest" --tests "ir.hawraa.quran.AuthGateLaunchTest" --tests "ir.hawraa.quran.UserScreenshotTest"`
Expected: PASS (screenshots written to `app/build/screenshots/`).

- [x] **Step 5: Update plan progress log**

---

### Task 3: Sign-out clears account preset data; guest flag cleared on sign-out

**Files:**
- Modify: `data/local/{PresetDao,PresetSessionDao,PresetProgressDao}.kt`
- Create: `data/local/AccountLocalData.kt`
- Modify: `data/repository/AuthRepository.kt`, `ui/screens/user/UserViewModel.kt`,
  `ui/navigation/HawraaNavHost.kt` (no change if Task 2 done)
- Test: `AuthRepositoryTest.kt`, `PresetSyncPullTest.kt`, `InstantPlaybackTest.kt`,
  `AuthViewModelTest.kt`

**Interfaces:**
- Produces: `PresetDao.clearAll()`, `PresetSessionDao.clearAll()`,
  `PresetProgressDao.clearAll()`, `AccountLocalData.clearPresetsAndHistory()`,
  `AuthRepository(api: AuthApi, identity: IdentityRepository, localData: AccountLocalData)`.

- [x] **Step 1: Write failing tests**

`AuthRepositoryTest.kt`: setup builds
`db = Room.inMemoryDatabaseBuilder(context, HawraaDatabase::class.java).allowMainThreadQueries().build()`
and `repository = AuthRepository(api, identity, AccountLocalData(db))`; close `db` in `@After`.
Add a helper `seedPresetRows()` inserting one `PresetEntity`, one `PresetSessionEntity`, one
`PresetProgressEntity`, and one `ReadingSessionEntity` (use `SyncStatus.PENDING.key`, minimal
required fields; `PresetEntity` requires `clientId`, `name`, `description = null`, `mode =
"automatic"`, `stepsJson = "[]"`, `reciterKey = null`, `autoAdvance = true`, `ayahGapMs = 0`,
`isDefault = true`, `isArchived = false`, `revision = 1`, `updatedAtMs = 1`, `syncStatus =
"synced"`, `createdAt = 1`, `updatedAt = 1`). Add tests:

```kotlin
@Test
fun signing_out_clears_presets_history_and_coverage_but_keeps_the_reading_ledger() = runBlocking {
    seedPresetRows()
    api.loginAnswer = Result.success(authSession("token-1", "user-1", "syd@example.com"))
    repository.signIn("syd@example.com", "password123")
    repository.signOut()
    assertTrue(db.presetDao().all().isEmpty())
    assertTrue(db.presetSessionDao().recent(10).isEmpty())
    assertTrue(db.presetProgressDao().forPreset("p1").isEmpty())
    assertEquals(1, db.readingSessionDao().observeHistory().first().size)
}

@Test
fun a_server_refusal_while_restoring_clears_the_dropped_accounts_data() = runBlocking {
    seedPresetRows()
    identity.storeSession("token-1", "user-1")
    api.meAnswer = Result.failure(LesanException("Invalid or expired token"))
    repository.restore()
    assertEquals(AuthState.SignedOut, repository.state.value)
    assertTrue(db.presetDao().all().isEmpty())
    assertTrue(db.presetSessionDao().recent(10).isEmpty())
    assertTrue(db.presetProgressDao().forPreset("p1").isEmpty())
}

@Test
fun launching_without_a_session_keeps_local_guest_data() = runBlocking {
    seedPresetRows()
    repository.restore()
    assertEquals(1, db.presetDao().all().size)
    assertEquals(1, db.presetSessionDao().recent(10).size)
    assertEquals(1, db.presetProgressDao().forPreset("p1").size)
}
```

Update other `AuthRepository(...)` test constructors:
- `PresetSyncPullTest.kt` (two sites): `AuthRepository(api, IdentityRepository(dataStore), AccountLocalData(db))`
- `InstantPlaybackTest.kt`: `AuthRepository(FakeAuthApi(), IdentityRepository(dataStore), AccountLocalData(db))`
- `AuthViewModelTest.kt`: create an in-memory `HawraaDatabase` in `setUp`, pass
  `AccountLocalData(db)`, close in `@After`.

- [x] **Step 2: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.AuthRepositoryTest"`
Expected: compilation failure (missing `AccountLocalData`, `clearAll`).

- [x] **Step 3: Implement**

1. Add `@Query("DELETE FROM presets") suspend fun clearAll()` to `PresetDao`;
   `@Query("DELETE FROM preset_sessions") suspend fun clearAll()` to `PresetSessionDao`;
   `@Query("DELETE FROM preset_ayah_progress") suspend fun clearAll()` to `PresetProgressDao`.
2. New `data/local/AccountLocalData.kt`:

```kotlin
@Singleton
class AccountLocalData @Inject constructor(
    private val db: HawraaDatabase,
) {
    suspend fun clearPresetsAndHistory() {
        db.withTransaction {
            db.presetDao().clearAll()
            db.presetSessionDao().clearAll()
            db.presetProgressDao().clearAll()
        }
    }
}
```

3. `AuthRepository.kt`: add `private val localData: AccountLocalData` constructor param. Replace
   `publishSignedOutLocked()` with `private suspend fun publishSignedOutLocked(clearData: Boolean)`
   that calls `localData.clearPresetsAndHistory()` when `clearData` is true, then clears identity
   and sets `SignedOut`. `signOut()` calls `publishSignedOutLocked(clearData = true)`. In
   `restore()`: `token == null` passes `false`; the legacy-account, `LesanException`, and
   `cached == null` failure branches pass `true`; the stale-token `return@withLock` does nothing.
4. `UserViewModel.kt`: inject `SettingsRepository`; in `signOut()` launch,
   `settingsRepository.setGuestMode(false)` before `authRepository.signOut()`.

- [x] **Step 4: Run tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.AuthRepositoryTest" --tests "ir.hawraa.quran.PresetSyncPullTest" --tests "ir.hawraa.quran.InstantPlaybackTest" --tests "ir.hawraa.quran.AuthViewModelTest"`
Expected: PASS.

- [x] **Step 5: Update plan progress log**

---

### Task 4: Sync gating while guest and `SyncMonitor`

**Files:**
- Modify: `data/sync/SyncScheduler.kt`, `data/sync/SyncWorker.kt`, `di/AppModule.kt`
- Create: `data/sync/SyncMonitor.kt`
- Test: new `SyncSchedulerTest.kt`; update `PresetSittingRepositoryTest`, `PresetSyncPullTest`,
  `PresetSeedTest`, `AuthViewModelTest` if `SyncScheduler` constructor changes.

**Interfaces:**
- Consumes: `AuthRepository.state`
- Produces: `fun interface SignedInGate { fun isSignedIn(): Boolean }`;
  `SyncScheduler(context: Context, signedIn: SignedInGate)` plus secondary
  `constructor(context: Context) : this(context, SignedInGate { true })`;
  `SyncWorker(context, params, sync, presetSync, auth: AuthRepository)`;
  `interface SyncMonitor { val isSyncing: Flow<Boolean> }`;
  `@Singleton class WorkManagerSyncMonitor @Inject constructor(@ApplicationContext context: Context) : SyncMonitor`.

- [x] **Step 1: Write failing test**

New `SyncSchedulerTest.kt`:

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SyncSchedulerTest {
    private lateinit var app: Application

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    private fun immediateWork() = WorkManager.getInstance(app)
        .getWorkInfosForUniqueWork(SyncWorker.UNIQUE_IMMEDIATE_WORK_NAME).get()

    @Test fun a_guest_does_not_enqueue_sync() {
        SyncScheduler(app, SignedInGate { false }).requestImmediate()
        assertTrue(immediateWork().isEmpty())
    }

    @Test fun a_signed_in_reader_enqueues_sync() {
        SyncScheduler(app, SignedInGate { true }).requestImmediate()
        assertEquals(1, immediateWork().size)
    }
}
```

- [x] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.SyncSchedulerTest"`
Expected: compilation failure (missing `SignedInGate` / constructor).

- [x] **Step 3: Implement**

1. In `SyncScheduler.kt` (or a sibling file in `data/sync`):

```kotlin
fun interface SignedInGate {
    fun isSignedIn(): Boolean
}
```

   Add `private val signedIn: SignedInGate` to the `@Inject constructor`, keep the secondary
   `constructor(context: Context) : this(context, SignedInGate { true })`. At the top of
   `requestImmediate()`: `if (!signedIn.isSignedIn()) return`.
2. In `AppModule.kt`: `@Provides @Singleton fun provideSignedInGate(auth: AuthRepository):
   SignedInGate = SignedInGate { auth.state.value is AuthState.SignedIn }`.
3. In `SyncWorker.kt`: add `private val auth: AuthRepository` constructor param; at the start of
   `doWork()`: `if (auth.state.value !is AuthState.SignedIn) return Result.success()`.
4. New `data/sync/SyncMonitor.kt`:

```kotlin
interface SyncMonitor {
    val isSyncing: Flow<Boolean>
}

@Singleton
class WorkManagerSyncMonitor @Inject constructor(
    @ApplicationContext context: Context,
) : SyncMonitor {
    override val isSyncing: Flow<Boolean> = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWorkFlow(SyncWorker.UNIQUE_IMMEDIATE_WORK_NAME)
        .map { infos ->
            infos.any {
                it.state == WorkInfo.State.ENQUEUED ||
                    it.state == WorkInfo.State.RUNNING ||
                    it.state == WorkInfo.State.BLOCKED
            }
        }
        .distinctUntilChanged()
}
```

   In `AppModule.kt`: `@Provides @Singleton fun provideSyncMonitor(
   monitor: WorkManagerSyncMonitor): SyncMonitor = monitor`.

- [x] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.SyncSchedulerTest"`
Expected: PASS. Existing tests using `SyncScheduler(app)` still compile via the secondary
constructor.

- [x] **Step 5: Update plan progress log**

---

### Task 5: History local-first sync state and wave loader

**Files:**
- Modify: `ui/screens/history/HistoryViewModel.kt`, `HistoryScreen.kt`
- Modify: `res/{values,values-en,values-ar}/strings.xml` (add `history_syncing`)
- Test: `HistoryScreenshotTest.kt`, `GuestModeTest.kt` (pure sync-visibility helper)

**Interfaces:**
- Consumes: `SyncMonitor`, `SyncScheduler`, `AuthRepository.state`
- Produces: `HistoryUiState.isSyncing: Boolean = false`;
  `internal fun shouldShowHistorySync(isSyncing: Boolean, auth: AuthState): Boolean`.

- [x] **Step 1: Write failing tests**

In `HistoryScreenshotTest.kt`: update the `state()` helper to accept `isSyncing: Boolean = false`
and pass it into `HistoryUiState`; add:

```kotlin
@Test
fun history_syncing_with_rows_light_fa() {
    composeRule.setContent {
        LocalizedApp(AppLanguage.PERSIAN) {
            HawraaTheme(ThemeMode.LIGHT) {
                TestShell(selected = "history") {
                    HistoryContent(state = state(isSyncing = true))
                }
            }
        }
    }
    composeRule.onNodeWithTag("history_syncing").assertIsDisplayed()
    capture("history-syncing-light-fa.png")
}

@Test
fun history_empty_while_syncing_shows_the_loader_not_the_empty_line() {
    composeRule.setContent {
        LocalizedApp(AppLanguage.PERSIAN) {
            HawraaTheme(ThemeMode.LIGHT) {
                TestShell(selected = "history") {
                    HistoryContent(
                        state = HistoryUiState(isLoading = false, isSyncing = true),
                    )
                }
            }
        }
    }
    composeRule.onNodeWithTag("history_syncing").assertIsDisplayed()
    composeRule.onAllNodesWithText("هنوز تاریخچه‌ای ثبت نشده است").assertCountEquals(0)
    capture("history-syncing-empty-fa.png")
}
```

Import `onAllNodesWithText`, `assertCountEquals`. Add a dark/English syncing capture too
(`history-syncing-dark-en.png`) mirroring `stage`.

In `GuestModeTest.kt` (or `HistoryViewModel` test) add:

```kotlin
@Test fun a_guest_never_shows_the_history_sync_loader() {
    assertFalse(shouldShowHistorySync(isSyncing = true, auth = AuthState.SignedOut))
    assertTrue(shouldShowHistorySync(isSyncing = true, auth = AuthState.SignedIn(account)))
    assertFalse(shouldShowHistorySync(isSyncing = false, auth = AuthState.SignedIn(account)))
}
```

- [x] **Step 2: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.HistoryScreenshotTest" --tests "ir.hawraa.quran.GuestModeTest"`
Expected: compilation failure (`isSyncing`, `shouldShowHistorySync` absent).

- [x] **Step 3: Implement**

1. Add `history_syncing` strings:
   - fa: «در حال همگام‌سازی با سرور…»
   - en: "Syncing with the server…"
   - ar: «جارٍ المزامنة مع الخادم…»
2. `HistoryViewModel.kt`: add `val isSyncing: Boolean = false` to `HistoryUiState`, add
   `internal fun shouldShowHistorySync(isSyncing: Boolean, auth: AuthState): Boolean =
   isSyncing && auth is AuthState.SignedIn`. Inject `syncMonitor: SyncMonitor,
   authRepository: AuthRepository, syncScheduler: SyncScheduler`; in `init`:
   `if (authRepository.state.value is AuthState.SignedIn) syncScheduler.requestImmediate()`.
   Change the `state` combine to include `syncMonitor.isSyncing` and `authRepository.state`
   (5-flow combine), setting `isSyncing = shouldShowHistorySync(syncing, auth)`. Keep
   `isLoading = false`.
3. `HistoryScreen.kt`: add `SyncWaveIndicator` using `rememberWavePhase()` (motion-gated) and
   `HairlineWave(color = glass.accent.copy(alpha = 0.75f), phase = phase)` inside a `GlassSurface`
   pill with the `history_syncing` label; root `.testTag("history_syncing")`. In `HistoryContent`:
   - `state.isLoading -> Unit` stays.
   - `state.isEmpty && state.isSyncing ->` centered `SyncWaveIndicator` in the empty Box.
   - `state.isEmpty ->` existing empty text.
   - list branch: if `state.isSyncing`, first `item(key = "syncing") { SyncWaveIndicator(
     modifier = Modifier.oceanEntrance(0)) }` before the summary item.

- [x] **Step 4: Run tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "ir.hawraa.quran.HistoryScreenshotTest" --tests "ir.hawraa.quran.GuestModeTest"`
Expected: PASS (screenshots in `app/build/screenshots/`).

- [x] **Step 5: Update plan progress log**

---

### Task 6: Strings cleanup, DESIGN.md, full gates

**Files:**
- Modify: `res/{values,values-en,values-ar}/strings.xml`
- Modify: `docs/DESIGN.md`

- [x] **Step 1: Remove retired strings**

Remove `user_sign_in` and `user_sign_in_hint` from all three `strings.xml` files (no production
references remain after Task 2).

- [x] **Step 2: Update `docs/DESIGN.md`**

- §10.3 History: local rows render immediately; signed-in open requests an immediate sync; a slim
  glass strip with an animated hairline wave shows while syncing; empty + syncing shows the loader
  instead of the empty line; guest/signed-out shows no sync UI.
- §10.8 Gate: «ورود بدون حساب» glass pill under the primary action in both modes; enters the app
  as a persisted guest; guest data is local and uploads on first sign-in; sync is suppressed while
  guest.
- §10.12 User page: signed-out state shows the shared auth form (mode toggle + fields), not a
  one-button card; sign-in/register flips to the profile; sign-out clears local presets/history
  and returns to the gate (reading ledger untouched).

- [x] **Step 3: Run full build and tests**

Run: `./gradlew assembleDebug testDebugUnitTest`
Expected: BUILD SUCCESSFUL; all tests pass. Check screenshots under `app/build/screenshots/`.

- [x] **Step 4: Update plan progress log**

---

## Progress log

- 2026-12-18 — Plan written and approved by the owner.
- 2026-12-18 — Task 1 complete: guest_mode flag in SettingsRepository/ShellViewModel and appShellVisible gate; SettingsRepositoryTest + GuestModeTest PASS (./gradlew testDebugUnitTest --tests ir.hawraa.quran.SettingsRepositoryTest --tests ir.hawraa.quran.GuestModeTest, exit 0).
- 2026-12-18 — Task 2 complete: gate guest button (auth-guest), shared AuthFormPane, AuthViewModel.enterGuest/clear-on-sign-in, user page signed-out form (user_auth_form), nav cleanup; AuthViewModelTest + AuthScreenshotTest + AuthGateLaunchTest + UserScreenshotTest PASS. Rulings: (a) AuthViewModelTest entering_as_guest calls repository.restore() first because AuthRepository starts Restoring; (b) AuthGateLaunchTest asserts the dock via contentDescription «تاریخچه» because AppDock is icon-only; (c) AuthFormPane wraps GlassSurface in a Box so caller testTag (user_auth_form) and internal auth_form live on separate nodes.
- Task 3 done (2026-12-18): sign-out and server-refusal clear presets/sittings/coverage via AccountLocalData, guest data and reading ledger survive, UserViewModel clears guest flag; AuthRepositoryTest/PresetSyncPullTest/InstantPlaybackTest/AuthViewModelTest pass.
- [x] Task 3: sign-out clears account preset data; guest flag cleared on sign-out
- Task 4 done (2026-12-18): SignedInGate gates SyncScheduler.requestImmediate and SyncWorker.doWork (guest work returns success without pushing); WorkManagerSyncMonitor exposed via SyncMonitor; SyncSchedulerTest PASS.
- Task 5 done (2026-12-18): History local-first sync state (isSyncing / shouldShowHistorySync, immediate sync on signed-in open), SyncWaveIndicator with history_syncing strings in fa/en/ar; HistoryScreenshotTest (sync strips + empty-syncing) and GuestModeTest PASS.
- Task 6 done (2026-12-18): retired user_sign_in/user_sign_in_hint in fa/en/ar, DESIGN.md §10.3/§10.8/§10.12 updated; ./gradlew assembleDebug testDebugUnitTest BUILD SUCCESSFUL, APK at app/build/outputs/apk/debug/app-debug.apk, screenshots in app/build/screenshots (history-syncing-*, user-auth-form).
- 2026-12-18 — Final fresh-context review done; fixed: sign-out vs in-flight sync race (withAccountWrite + token re-checks, regression test), no-cached-account/legacy network-failure no-clear, sync loader only on RUNNING WorkInfo, plus relaunch/user-page/history-sync tests. ./gradlew assembleDebug testDebugUnitTest BUILD SUCCESSFUL (1017 tests, 0 failures; 47 targeted in fix pass). Deferred minors listed in ledger.
- 2026-12-18 — Follow-up fix (owner's real VPS report): legacy server rows lack `completed`, so `pullHistory` skipped all existing history. `PresetSessionPullDto.completed` is now nullable with `isHistory = completed ?: (status == "finalized")` (explicit false stays false); `PresetSyncPullTest` pins legacy-finalized adoption. Backend `getMyPresetHistory` gained the matching `$ifNull` normalization (back plan 05 BD16). Verified app `SERVER_URL` is `http://46.245.98.207:1407` (local.properties + generated BuildConfig); probe calls confirmed VPS wire; PresetSyncPullTest PASS.
2026-12-18 — Owner follow-up on the real device: first History open was still empty with no loader. Root causes: (1) `ReadingSessionSync` sent `set.sessions` as a wrapper object (`{"sessions":[...]}`), refused 501 on every push, so the worker always returned retry and parked in exponential backoff; (2) `SyncScheduler.requestImmediate` used KEEP, so the old build's parked/backoff work item was never replaced by sign-in or History open; (3) `PresetSync.syncPending` returned before the pulls when any push stream failed, so one failed stream could hide history. Fixes: send the sessions array directly (`ReadingSessionSync` now takes `LesanCaller`); make `requestImmediate` suspend and replace a non-running work item (no-op while RUNNING); run every push/pull independently in `PresetSync.syncPending` and return the first failure. Tests added: `ReadingSessionSyncTest` (wire array shape + failed batch), `PresetSyncPullTest.a_failed_push_does_not_block_the_history_pull`, `SyncSchedulerTest.a_new_immediate_request_replaces_a_parked_one` (targeted suites PASS, `./gradlew assembleDebug` PASS). Verified live on the emulator against the VPS: 5/5 reading sessions synced, 8 presets + 9 history rows pulled, immediate WorkManager work SUCCEEDED; owner confirmed on device: first History open shows the loader and pulls all server history, subsequent opens are normal.
2026-12-21 — Owner follow-up: after remove+reinstall the History page still did not pull server rows. Root causes: (1) `SyncScheduler.requestImmediate` skipped enqueueing whenever a `RUNNING` work item was reported — Android Auto Backup restores WorkManager's database, so an immediate work left `RUNNING` by the previous install blocks every new request, including History opens; (2) any batch left in `syncing` by the killed worker is never selected by `pendingForSync`, so it can never be pushed again; (3) the History sync trigger was a one-shot snapshot of auth state, so a reader who signed in while the screen was open was never synced. Fixes: `requestImmediate` now always REPLACEs (history open is an explicit, idempotent sync — the next run requeues stranded rows); all four DAOs gained `requeueSyncing` and `readingSession`/`preset` sync entry points requeue stranded rows at the start of every run; `HistoryViewModel` now observes auth state so each open and every transition to SignedIn requests a sync. Tests: `a_sitting_left_syncing_by_a_killed_sync_is_requeued` (fails before the fix), `SyncSchedulerTest`/`PresetSyncPullTest`/`ReadingSessionSyncTest` green.
