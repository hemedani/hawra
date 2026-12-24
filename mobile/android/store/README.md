# Store assets

Everything needed to publish Hawraa (حوراء) on app stores. The full process — signing key,
release checklist, tokens, per-store differences — is in [`../docs/RELEASE.md`](../docs/RELEASE.md).

```
cafebazaar/
  icon-512.png              512×512 store icon (same artwork as the launcher icon)
  screenshots/01..11.png    1080×1920 (9:16) store screenshots, Persian captions
  listing/
    listing.json            machine-readable bundle (package, names, category, contacts, assets)
    short-description-fa.txt / -en.txt   ≤ 60 / ≤ 80 chars
    description-fa.txt / -en.txt         ≤ 800 chars
    release-notes-fa.txt / -en.txt       changelog for the first release
    developer-note-fa.txt                note for the CafeBazaar review team (guest entry)
tools/
  make_store_assets.py      rebuild icon + screenshots from app/build/screenshots/
  publish_cafebazaar.py     Pishkhan API client (status, create-app, release)
```

Regenerate the images after UI changes (run the screenshot tests first):

```sh
./gradlew testDebugUnitTest
python3 store/tools/make_store_assets.py
```
