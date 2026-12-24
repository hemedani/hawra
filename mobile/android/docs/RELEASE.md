# Release & store publishing — Hawraa (حوراء)

This document is the contract for shipping Hawraa: the signing key, how a build is produced,
what goes on each store, and the steps that must be repeated for every release. It is written
for **all** stores (CafeBazaar first, then Myket, Google Play, …) because the parts that must
stay identical across them — package name, signing key, version code — are the parts that are
impossible to change later.

---

## 1. Identity (never changes)

| Field | Value |
|---|---|
| Package name | `ir.hawraa.quran` |
| App name (fa / ar) | `حوراء` |
| App name (en) | `Hawraa` |
| Launcher label | comes from `@string/app_name` — must match the store name |
| minSdk / targetSdk / compileSdk | 29 / 36 / 37 |
| Locales | `fa` (default), `en`, `ar` |
| Category | Religion (مذهبی) |
| Version | `versionCode` 4, `versionName` `0.4.0` (`app/build.gradle.kts`) |

The package name is the permanent identity on every store. It is already `ir.hawraa.quran` in
the manifest; do not change it. **Bump `versionCode` by 1 for every upload to any store** — it
must be strictly increasing everywhere, and the same code should be used for the same build on
all stores.

---

## 2. The signing key — the one irreplaceable thing

All stores verify that an update is signed by the same key as the first release. If the key is
lost, no store will accept another update under `ir.hawraa.quran` (the only escape is Google
Play's "upload key reset" and store-specific account recovery, which CafeBazaar/Myket do not
offer in the same way). If the key leaks, someone else can sign updates.

| | |
|---|---|
| Keystore | `~/.hawraa/keys/hawraa-release.jks` (PKCS12, **outside the repo**) |
| Alias | `hawraa` |
| Algorithm | RSA 4096, SHA384withRSA |
| Validity | until 2056-12-13 (30 years; Play requires expiry after 2033-10-22) |
| Certificate DN | `CN=Hawraa, OU=Android, O=Hawraa, L=Tehran, ST=Tehran, C=IR` |
| Certificate SHA-1 | `90:D8:82:8B:E2:82:8E:AD:DD:C4:21:A7:84:F5:94:58:F0:F8:DF:D7` |
| Certificate SHA-256 | `DB:65:7F:FC:EF:78:E4:97:84:34:50:75:95:98:38:0C:41:10:B2:C7:F8:9B:85:CB:5B:89:65:23:A1:23:FB:D8` |
| Public key SHA-256 | `f67003856a6bd83e59b8c527c800a40ef50c95568d925efa51f073a08595789f` |
| Passwords | `~/.hawraa/keys/keystore.properties` (chmod 600) and repo `keystore.properties` (chmod 600, **gitignored**) |

**Back it up now, before the first upload:**

1. Copy `hawraa-release.jks` and its passwords into a password manager (1Password/Bitwarden
   secure note) or an encrypted archive.
2. Keep one offline copy (encrypted USB / printed recovery sheet in a safe).
3. Never commit the keystore, `keystore.properties`, or passwords. Never paste them into CI logs
   or chat. `.gitignore` already blocks `*.jks`, `*.keystore`, `keystore.properties`.
4. For CI, use secrets: `HAWRAA_KEYSTORE_FILE` (path or base64-decoded file in the job),
   `HAWRAA_KEYSTORE_PASSWORD`, `HAWRAA_KEY_ALIAS`, `HAWRAA_KEY_PASSWORD`.

`app/build.gradle.kts` reads the credentials from environment variables first, then
`keystore.properties`. If neither is present the release APK is left **unsigned** and
`./build_release.sh` exits with an error — it never falls back to the debug key.

### One key for every store

- CafeBazaar, Myket and Google Play all receive builds signed by **this** keystore.
- On Google Play, enroll in **Play App Signing** with this keystore as the **upload key**;
  Google then holds the app-signing key. Do not use the Play-generated key for other stores —
  keep this one as the single upload key everywhere.
- Fingerprints to register where a store/service asks (Google Play Console, Firebase, OAuth):
  use the SHA-1 / SHA-256 above (Play may also show the app-signing SHA-1 after enrollment).
- After the first upload, record the certificate SHA-256 in the store consoles and check every
  later build prints the same digest.

---

## 3. Building a release

```sh
./build_release.sh              # R8 + resource shrinking, signed, verified
# → ./app_release.apk
```

The script picks JDK 21, writes `sdk.dir` if needed, builds `assembleRelease`, copies the APK to
`app_release.apk`, and **verifies the signature** with `apksigner`, printing the signer DN and
SHA-256. A build without credentials fails here.

Manual checks before uploading:

```sh
apksigner verify --verbose --print-certs app_release.apk
aapt2 dump badging app_release.apk | head -20     # package, versionCode, label, sdk levels
adb install -r app_release.apk                     # smoke test on a real device
```

What a release build is allowed to do (pinned in `app/src/release/`):

- `network_security_config.xml` permits cleartext **only** to `46.245.98.207` (the production
  backend). Debug builds keep blanket cleartext for local development; release builds never.
- No `android:usesCleartextTraffic` in the main manifest.
- Permissions in the APK: `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`,
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`
  (+ `RECEIVE_BOOT_COMPLETED` merged by WorkManager). No dangerous permissions.

---

## 4. Versioning & release checklist (every release, every store)

1. Bump `versionCode` (always) and `versionName` (semver) in `app/build.gradle.kts`.
2. Update `store/cafebazaar/listing/release-notes-fa.txt` and `release-notes-en.txt`.
3. `./gradlew test` — all unit/screenshot tests green.
4. `./build_release.sh` — verify the signer SHA-256 is unchanged (`DB:65:7F:…`).
5. Install `app_release.apk` on a device, smoke test: guest entry, reader, recitation, downloads,
   settings, sign-in.
6. Publish (see §5 for CafeBazaar; each other store has its own console but the same APK/AAB,
   same versionCode, same key).
7. Tag the commit `vX.Y.Z` and keep the APK for that tag.

---

## 5. CafeBazaar

### 5.1 Account prerequisites (one-time, in the Pishkhan panel — https://pishkhan.cafebazaar.ir)

- Developer contract accepted and **publisher information verified** (national ID / company
  documents). Without verified publisher info the release cannot go live.
- Annual developer subscription paid (400,000 IRR/year). Required to publish; without it the
  release waits, and auto-publish is unavailable.
- Developer title set (the name shown under the app) — listing draft uses «لمحات / Lamahat».
- **Support email** — required field. The draft uses the git author address
  (`hemedani@gmail.com`); change it in the panel if a different public contact is wanted.

### 5.2 Two kinds of token

| Token | Where it comes from | Can do |
|---|---|---|
| **Publisher token** | Pishkhan → «API ناشر» (one per account) | `POST /v1/apps/` — create a **new** app with its first release and submit it for review. Cannot touch existing apps. |
| **App token** | Pishkhan → the app → «API پیشخان بازار» | Release management: create draft, upload APK, commit (publish request), read status. |

Both are sent as the header `CAFEBAZAAR-PISHKHAN-API-SECRET`. Base URL:
`https://api.pishkhan.cafebazaar.ir/v1`.

**The publisher token is a long-lived secret (this one expires in 2126).** It was shared in
chat, so rotate it after publishing: Pishkhan → «API ناشر» → «تولید مجدد توکن», then store the
new value only in a password manager / CI secret. Rotating the publisher token does not affect
an app token already issued for the app.

Token storage used by the script (never in the repo):

```sh
chmod 600 ~/.hawraa/cafebazaar-publisher.token   # or export CAFEBAZAAR_PUBLISHER_TOKEN=…
chmod 600 ~/.hawraa/cafebazaar-app.token         # or export CAFEBAZAAR_APP_TOKEN=…
```

### 5.3 Publishing with the script

```sh
# 1) Create the app + first release + submit for review (publisher token)
python3 store/tools/publish_cafebazaar.py create-app            # dry run: prints fields/files
python3 store/tools/publish_cafebazaar.py create-app --confirm

# 2) Later releases (app token saved from step 1)
python3 store/tools/publish_cafebazaar.py status
python3 store/tools/publish_cafebazaar.py release --auto-publish --rollout 100
```

`create-app` sends the listing metadata from `store/cafebazaar/listing/listing.json` together
with `app_release.apk`, `icon-512.png` and the eight screenshots as multipart form data.
`POST /v1/apps/` requires exactly `apk`, `category_id`, `name_fa`, `description_fa`,
`short_description_fa`, `email`, `icon`, `screenshots` — a `400` names anything missing.
`category_id` comes from the panel's `GET /api/categories/`: **مذهبی / religious = 42**
(`listing.json` → `category_id`). Optional fields sent: `name_en`, `short_description_en`,
`description_en`, `website`, `issue_api_agent=true`. On success the server answers `201` with
`review_state: "in_review"`, `auto_publish: true`, the public `app_url` and the issued
`api_agent.token` (saved to `~/.hawraa/cafebazaar-app.token`).

**Size limit:** every screenshot and the icon must be **≤ 1 MB** — a larger file fails with
`400 bad_screenshot` «Image file too large (Maximum 1MB)». `make_store_assets.py` saves the
slides as dithered 256-colour PNGs (~140–300 KB) and refuses to finish if one exceeds 1 MB.

**Known gap:** the first release's `changelog_fa` is `null` — `POST /v1/apps/` takes no
changelog, and `changelog_fa/en` is only accepted at `POST /apps/releases/commit/`. Release
notes from the next release onward are set by `commit` (see `release-notes-*.txt`).

**Status (2026-12-22):** app `ir.hawraa.quran` created with **v0.2.0 / versionCode 2**;
release committed, `release_publish_state: "waiting"`, `review_state: "in_review"`,
`auto_publish: true`. Public page https://cafebazaar.ir/app/ir.hawraa.quran/ stays `404` until
review passes (up to 5 working days; Thu/Fri are holidays), then goes live automatically.
The app token from that call is in `~/.hawraa/cafebazaar-app.token`.

**Next release prepared (2026-12-23):** **v0.3.0 / versionCode 3** — guests can play recitation
and spoken translations without an account; refreshed built-in presets (automatic Shakernejad →
Maleki → Ansarian; manual with the page arranged Ansarian → Maleki); the bare Default layout row
is retired. Release notes are in `release-notes-fa.txt` / `release-notes-en.txt` and
`listing.json` (`changelog_fa` / `changelog_en`). After building `app_release.apk`, publish with
`python3 store/tools/publish_cafebazaar.py release --auto-publish --rollout 100`.

**Next release prepared (2026-12-24):** **v0.4.0 / versionCode 4** — offline Quran search engine
(verses, words, phrases, ayah numbers and advanced patterns, with an in-screen manual and search
bubbles in the Home and reader headers); the Voyage reading-stats page inside History (hand-drawn
charts of sessions and khatm progress); saved presets now listed before the built-ins; page edges
open quick move; a user bubble in the History and Settings headers. Release notes are in
`release-notes-fa.txt` / `release-notes-en.txt` and `listing.json` (`changelog_fa` /
`changelog_en`). Build `app_release.apk` and upload **manually** to CafeBazaar and Myket.

If the API is unreachable from the current network (it answered `403 Access is Denied` from a
non-Iranian egress during preparation; it worked again on 2026-12-22 with a freshly issued
publisher token), either run the same command from an Iranian connection, or do the first
creation in the panel (§5.4) and use the app token afterwards for releases.

### 5.4 Or create the app in the panel

1. Pishkhan → «برنامه‌ها» → «برنامه جدید» (New app), category **مذهبی / Religion**.
2. Upload `app_release.apk` (or the AAB if you build one).
3. Basic information — paste from `store/cafebazaar/listing/`:
   - نام فارسی: `قرآن حوراء` · نام انگلیسی: `Hawraa Quran`
   - توضیح کوتاه فارسی (≤۶۰): `short-description-fa.txt`
   - توضیح کوتاه انگلیسی: `short-description-en.txt`
   - توضیحات فارسی (≤۸۰۰): `description-fa.txt` (780 visible characters, 794 with line breaks)
   - توضیحات انگلیسی: `description-en.txt`
   - دسته‌بندی: مذهبی (Religion) · قیمت: رایگان · بدون تبلیغات · بدون خرید درون‌برنامه‌ای
4. تصاویر: آیکون `icon-512.png` (۵۱۲×۵۱۲) و نه اسکرین‌شات `screenshots/01…09.png` (۱۰۸۰×۱۹۲۰،
   ۹:۱۶) به همین ترتیب.
5. اطلاعات پشتیبانی: ایمیل، وب‌سایت `https://lamahat.ir`، پشتیبانی `https://lamahat.ir/support`.
6. رهانش: فایل APK، توضیحات نسخه (`release-notes-fa.txt` / `release-notes-en.txt`) و یادداشت
   توسعه‌دهنده برای تیم بررسی (`developer-note-fa.txt` — explains the «ورود بدون حساب» guest
   button so reviewers can enter without an account).
7. «ارسال درخواست بررسی» (or via API `commit`). Review takes up to 5 working days
   (Thu/Fri are holidays). With `auto_publish=true` the app goes live on approval; otherwise
   press «انتشار رهانش» in the panel afterwards.

**Editing an existing app's listing (panel API, needs a panel session — the v1 Pishkhan API
cannot edit a listing):**

- Login: `POST https://pishkhan.cafebazaar.ir/api/sessions/?lang=fa` with
  `{"email","password"}` and header `login-source: PISHKHAN` → `sms_code_required: true` and a
  5-minute temp `access_token`; the SMS code is verified at
  `POST /api/sessions/sms/verify/?lang=fa` with `Authorization: Bearer <temp>` and `{"code"}`.
  The returned `access_token` is the panel session (~24 h).
- Basic info: `PUT /api/apps/{package}/basic-info/?lang=fa` with
  `{category, name_fa, name_en, description_fa, description_en, short_description_fa,
  short_description_en}`. **Descriptions are HTML** (`<p>…</p>` per line) — the panel is a
  contenteditable editor; plain `\n` is collapsed to spaces by the server. Send paragraphs.
- Screenshots: `GET /api/apps/{package}/screenshots/` → `POST …/upload-screenshot/` (multipart
  `file`, returns `{id}` UUID) → `PUT …/screenshots/` with `{"screenshots":[{"id","type":"new"}…]}`
  in display order. The list is capped at **12** items, so to replace a full set send the new
  list only (old items are dropped); if you must keep some old items include them as
  `{"id","type":"old"}` and stay within 12.

### 5.5 Listing rules that shaped the copy

- Persian full description **≤ 800 characters**, Persian short description **≤ 60** (the panel
  accepts 126, the guideline says 60 — we stay at 60), app name **≤ 36**.
- No superlatives («بهترین»، «جامع»، «کامل» as a claim), no other app/store names, no promises of
  future features, no review incentives. The copy only states what the build ships.
- Icon = the launcher icon (same artwork); screenshots are real screens from the build.
- Category Religion matches CafeBazaar's own definition («The Quran, Sharia, hadith…»).

### 5.6 Store assets — how they are produced

```sh
python3 store/tools/make_store_assets.py
```

- `icon-512.png`: the adaptive-icon foreground (`drawable-xxxhdpi/ic_launcher_foreground.png`)
  over the launcher background `#0C1324`, resized to 512×512.
- `screenshots/NN-*.png`: 1080×1920 (9:16). The raw captures in `app/build/screenshots/` are
  1233×2673 (≈9:19.5) and are rejected by 9:16-only uploads; each slide places the unmodified
  screen on the app's night canvas with a Persian headline/subline set in Estedad (the app's
  own face, rendered with Raqm shaping). Saved as dithered 256-colour PNGs to stay under
  CafeBazaar's **1 MB per screenshot** limit (~140–300 KB each).
- Re-run the screenshot tests (`./gradlew testDebugUnitTest --tests "*ScreenshotTest"`) before
  `make_store_assets.py` after any UI change, so the slides show the build being shipped.

---

## 6. Other stores — what stays the same, what differs

Same for **all** stores:

- Package `ir.hawraa.quran`, app name, icon, category equivalent (Religion / مذهبی / Books &
  Reference where no Religion category exists), `versionCode` sequence, signing key.
- The same release APK/AAB built by `./build_release.sh` / `./gradlew bundleRelease`.
- The same screenshots (1080×1920) and the same description copy as the base text.

Store-specific:

| Store | Package | Notes |
|---|---|---|
| **CafeBazaar** | APK (AAB optional) | Pishkhan panel/API; annual subscription; review ≤ 5 working days; screenshots 1080×1920. |
| **Myket** | APK | Myket developer console; same keystore; needs icon 512 and screenshots; review usually faster. |
| **Google Play** | **AAB required** (`./gradlew bundleRelease`) | Play App Signing (this keystore = upload key); **privacy policy URL required**; Data safety form (declare account email + reading history synced to backend); account deletion requirement (in-app or web link); target API level requirement (36 is current); 512 icon, 1024×500 feature graphic, 2–8 phone screenshots 16:9/9:16. |

### Before Google Play (and advisable before Bazaar review too)

1. **Move the backend behind a domain + HTTPS.** Today `SERVER_URL` is `http://46.245.98.207:1407`
   (plain HTTP on a raw IP). That is fragile (changing the IP breaks every installed app) and
   looks bad to reviewers. Once it is `https://api.<domain>`, update
   `local.properties`/`-Phawraa.baseUrl`, delete the cleartext exception in
   `app/src/release/res/xml/network_security_config.xml`, rebuild.
2. **Publish a privacy policy** (e.g. `https://lamahat.ir/privacy`) covering: account email,
   reading history and presets synced to the server, local storage, no ads, no third-party
   tracking. Add the URL to the Play listing and the Bazaar panel.
3. **Account deletion path** — the app has accounts; Play requires an in-app or web way to
   delete an account and its data. If not in-app yet, add a web page and link it.
4. **Support email** — confirm which address is public and use it on every store.

---

## 7. Where things live

```
~/.hawraa/keys/hawraa-release.jks        # release keystore (back it up!)
~/.hawraa/keys/keystore.properties       # its passwords (chmod 600)
keystore.properties                      # repo copy, gitignored
build_release.sh                         # build + sign + verify → app_release.apk
store/cafebazaar/icon-512.png            # store icon
store/cafebazaar/screenshots/01..09.png  # 1080×1920 store screenshots
store/cafebazaar/listing/                # descriptions, release notes, developer note, listing.json
store/tools/make_store_assets.py         # regenerate icon + screenshots
store/tools/publish_cafebazaar.py        # Pishkhan API client (status / create-app / release)
```
