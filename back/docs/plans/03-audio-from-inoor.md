# Plan 03 — Audio From Inoor (قرآن نور / CRCIS)

> **This file is both the roadmap and the record.** Take the first unchecked box, do it, tick it,
> append one entry to the [Progress log](#progress-log).
>
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** complete and verified 2026-11-30. Dev profile mirrored live: 58 editions × 36 ayahs =
**2088 files, 1440 new, 0 failed**. Authored 2026-11-30.
**Sector:** `back/` · **Mechanism reused from:** [`02-audio-bootstrap.md`](02-audio-bootstrap.md)

---

## 1. Goal & scope

Add every verse-by-verse audio source Inoor publishes that the catalogue did not already hold, through
the same seed + bootstrap path built in plan 02. No new mechanism, no new act, no schema change beyond
two enum values.

**Out of scope:** the Majlesi style (a different recording format, not per-ayah), the Qaraati lessons
(`/File/Sound/Lesson/…`), the encrypted bundled databases, and any text content (D2).

## 2. The source, as established 2026-11-30

Not scraped from the website — read out of the app package, which is the only place the full registry
lives:

| Artefact | What it gave |
|---|---|
| `lib/arm64-v8a/libapp.so` | the filename contract: the literal regex `^(\d{3})(\d{3})\.mp3$`, plus `UrlPrefix` and `SurahRecitationProperties` as symbols |
| `assets/db/resource_info38.db` → `Reciter` | **74 rows**: `Id`, `UrlPrefix`, `ResourceType`, `RecitationTypeId`, `IsComplete`, `Language`, `ResourceId`, and an `Info` JSON carrying the name in fa/ar/en and `RecitationTypeTitle` |
| `assets/db/resource_info38.db` → `Resource` | 570 rows (154 translations, 416 commentaries) — resolves a guya narrator to the translation he speaks |
| `assets/db/surah_recitation_properties.db` | `SurahRecitationProperties`: **`TotalSize` and `TotalDuration` per (reciter, surah)** — the vendor's own statement of coverage, and the source of every byte figure below |
| `assets/db/surah_recitation_properties.db` → `RecitorTitle` | display titles in three languages |

**The URL scheme.** `UrlPrefix` comes in two shapes:

```
/File/Sound/Recitation/1014/                                  ← a directory
/File/Sound/Recitation/1-AbdeAlrahmaanSudis/sudis             ← a legacy stem
```

The stem form **302-redirects** to the canonical path:

```
GET …/1-AbdeAlrahmaanSudis/sudis036030.mp3
  → 302  location: /File/Sound/Recitation/0001/036030.mp3
```

so the real layout is uniform:

```
https://apiquran.inoor.ir/File/Sound/Recitation/{reciterId:4}/{surah3}{ayah3}.mp3
```

Every seeded `urlTemplate` uses that canonical form: one request instead of two, and no redirect hop
that could answer HTML. Verified — the canonical directory exists exactly for the reciter IDs the
table lists (`0001`, `0002`, `0004`, `0005`, `0007` … `1057` are 200; `0006`, `0012`, `0016`, `0019`,
`0021`, `0023`, `0027`, `0029`, `0033` — IDs the table does not contain — are 404).

**What is and is not verse-by-verse.** `IsComplete` is the discriminator and it was right every time:
all 43 sources with `IsComplete = 1` resolve at 1:1, 36:30 and 114:6; all 31 with `IsComplete = 0`
404. The 404 group is the **Majlesi** style (1019–1051) plus the Qaraati lessons (10000) — different
recordings, not per-ayah files.

**Styles.** `RecitationTypeTitle` in the `Info` JSON names four: ترتیل (Tartil), تحقیق (Tahqig),
تحدیر (Tahdir), آموزشی (Educational). The existing enum had `tartil` and `muallim`; `tahqig` and
`tahdir` were added — see BD9.

**Rate limit — measured, and it changes how you run this.** `apiquran.inoor.ir` throttles. A 24-request
burst returned **4 files and 20 error pages**; some error pages came back as **`200` with a 1245-byte
`<!DOCTYPE html>` body**, others as plain `404`. Spaced single requests always succeeded, and the
actual dev run at `--concurrency=3` completed 1440 files with **0 failures**. Practical consequences:

- the container check from plan 02 (`detectAudioContainer`) is what turns those HTML-200 responses into
  recorded failures instead of corrupt files on disk — it earned its keep on the first Inoor run;
- keep concurrency low against this host;
- a throttled run is not data loss: re-running retries only what is missing.

## 3. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| BD9 | Add `tahqig` and `tahdir` to `recitationEdition.style` | They are distinct published styles, not spellings of `murattal`. Minshawi's tahqig is ~60 h of the mushaf against ~35 h of his tartil — folding them together would make `AudioAutoCache`'s style match pick the wrong recording | resolved 2026-11-30 |
| BD10 | `Educational` (آموزشی) maps to the existing `muallim` value | Same meaning ("teaching"); the enum value existed and was unused. Inventing `educational` would split one concept across two spellings | resolved 2026-11-30 |
| BD11 | Skip Inoor **1014 Shakernejad** | `shakernejad-murattal-ayah-1014` is already seeded against the *same* URL prefix — it is the same files, not a new resource | resolved 2026-11-30 |
| BD12 | Skip Inoor **1009 (Moomivand / Maleki)** | The KetabMobin `maleki` archive credits the identical IranSeda recording to «آقای مومیوند». Same translator, same narrator, same producer — a second `fa.maleki` edition would be indistinguishable noise | resolved 2026-11-30 |
| BD13 | Keep **1008 (Qaderpanah / Makarem)** even though `makarem-guya-ayah-mobin` exists | Different narrator (Qaderpanah vs Kabiri) and the source labels it «مطابق صوت» — narration the translation text was aligned to. `sources_test.ts` enforces one default per (contentType, textKey), so the pair is unambiguous | resolved 2026-11-30 |
| BD14 | Do **not** seed the Qaraati tafsir guya (1015) as verified | It resolves for al-Fatiha and al-Baqarah up to ~2:141 and 404s from 3:1 onward. Partial coverage is exactly what `availability` exists to refuse; the drop-file placeholder stays | resolved 2026-11-30 |
| BD15 | Do not seed the Majlesi (31 rows) or Qaraati lessons | `IsComplete = 0` and 404 at 1:1 — not verse-by-verse, which is the scope rule | resolved 2026-11-30 |
| BD16 | `bitrateKbps` and the size sample come from `SurahRecitationProperties`, not from probes | The app ships the exact `TotalSize`/`TotalDuration` for all 114 surahs of each reciter. Deriving kbps from the vendor's own numbers beats sampling 40 files | resolved 2026-11-30 |
| BD17 | 1057 Al-Ossi keeps `verified` with **no** size estimate | Newly added after the size table was cut, but 1:1, 36:30 and 114:6 all resolve. The CLI says "no size sample" rather than inventing one | resolved 2026-11-30 |

## 4. What landed

21 new reciters, 35 new recitation editions, 5 new media editions. Catalogue now:
**31 reciters · 49 recitation editions · 10 media editions.**

| Inoor id | Edition key | style | kbps | per ayah | whole Quran |
|---|---|---|---|---|---|
| 0001 | `sudais-tartil-ayah-inoor` | tartil | 40 | 61 KB | 0.38 GB |
| 0002 | `minshawi-tahqig-ayah-inoor` | tahqig | 37 | 162 KB | 1.01 GB |
| 0004 | `mansouri-tahqig-ayah-inoor` | tahqig | 126 | 283 KB | 1.76 GB |
| 0005 | `abdulbasit-tahqig-ayah-inoor` | tahqig | 35 | 150 KB | 0.94 GB |
| 0007 | `alghamadi-tartil-ayah-inoor` | tartil | 138 | 250 KB | 1.56 GB |
| 0008 | `hudhayfi-tartil-ayah-inoor` | tartil | 116 | 252 KB | 1.57 GB |
| 0009 | `dabbagh-tartil-ayah-inoor` | tartil | 38 | 79 KB | 0.49 GB |
| 0010 | `husary-tahqig-ayah-inoor` | tahqig | 36 | 112 KB | 0.70 GB |
| 0011 | `shatiri-tahdir-ayah-inoor` | tahdir | 75 | 123 KB | 0.77 GB |
| 0013 | `shatiri-tartil-ayah-inoor` | tartil | 117 | 225 KB | 1.41 GB |
| 0014 | `shahhat-tartil-ayah-inoor` | tartil | 100 | 228 KB | 1.42 GB |
| 0015 | `ayyoub-tartil-ayah-inoor` | tartil | 94 | 220 KB | 1.37 GB |
| 0017 | `matroud-tartil-ayah-inoor` | tartil | 39 | 78 KB | 0.49 GB |
| 0018 | `shuraym-tartil-ayah-inoor` | tartil | 133 | 179 KB | 1.11 GB |
| 0020 | `abdulbasit-tartil-ayah-inoor` | tartil | 120 | 275 KB | 1.72 GB |
| 0022 | `husary-tartil-ayah-inoor` | tartil | 118 | 238 KB | 1.48 GB |
| 0024 | `jibreel-tartil-ayah-inoor` | tartil | 44 | 85 KB | 0.53 GB |
| 0025 | `emamjomeh-tartil-ayah-inoor` | tartil | 48 | 99 KB | 0.62 GB |
| 0026 | `minshawi-tartil-ayah-inoor` | tartil | 136 | 288 KB | 1.80 GB |
| 0028 | `mustafaismail-tartil-ayah-inoor` | tartil | 90 | 196 KB | 1.22 GB |
| 0030 | `parhizgar-tartil-ayah-inoor` | tartil | 83 | 164 KB | 1.02 GB |
| 0031 | `saeidian-tartil-ayah-inoor` | tartil | 86 | 171 KB | 1.07 GB |
| 1006 | `almuiqly-tartil-ayah-inoor` | tartil | 92 | 151 KB | 0.94 GB |
| 1007 | `motaz-tahdir-ayah-inoor` | tahdir | 82 | 100 KB | 0.62 GB |
| 1010 | `dabbagh-tahdir-ayah-inoor` | tahdir | 94 | 120 KB | 0.75 GB |
| 1011 | `dosari-tartil-ayah-inoor` | tartil | 79 | 150 KB | 0.93 GB |
| 1012 | `albanna-tartil-ayah-inoor` | tartil | 73 | 141 KB | 0.88 GB |
| 1017 | `raziei-tartil-ayah-inoor` | tartil | 61 | 127 KB | 0.79 GB |
| 1021 | `mustafaismail-tahqig-ayah-inoor` | tahqig | 51 | 236 KB | 1.47 GB |
| 1022 | `husary-muallim-ayah-inoor` | muallim | 36 | 125 KB | 0.78 GB |
| 1023 | `swaid-muallim-ayah-inoor` | muallim | 37 | 110 KB | 0.68 GB |
| 1053 | `foroughi-tartil-ayah-inoor` | tartil | 62 | 133 KB | 0.83 GB |
| 1054 | `misbahi-tartil-ayah-inoor` | tartil | 57 | 95 KB | 0.59 GB |
| 1055 | `faqih-tartil-ayah-inoor` | tartil | 52 | 84 KB | 0.52 GB |
| 1057 | `ossi-tartil-ayah-inoor` | tartil | 64 | — | not in the size table |

| Inoor id | Media key | speaks | narrator | lang | whole Quran |
|---|---|---|---|---|---|
| 1008 | `makarem-guya-ayah-inoor` | `fa.makarem` (مطابق صوت) | اسماعیل قادرپناه | fa | 0.73 GB |
| 1013 | `haddadadel-guya-ayah-inoor` | `fa.haddadadel` | غلامعلی حداد عادل | fa | 0.64 GB |
| 1016 | `pickthall-guya-ayah-inoor` | `en.pickthall` | نعیم سلطان (Pickthall) | en | 0.44 GB |
| 1018 | `riaei-guya-ayah-inoor` | `fa.riaei` | بهروز رضوی | fa | 0.52 GB |
| 1052 | `ghadri-guya-ayah-inoor` | `tr.ghadri` | قدری چلیک | tr | 0.41 GB |

## 5. Tasks

- [x] **1.** Establish the scheme from the package, not from prose. **Done when:** the file-name rule and
  the canonical path are both confirmed by a live redirect.
- [x] **2.** Extend `recitationEdition.style` with `tahqig` and `tahdir` (BD9/BD10).
- [x] **3.** Add 21 reciters, 35 recitation editions, 5 media editions to `sources.ts` with the exact
  per-ayah byte figures (BD16).
- [x] **4.** Re-seed; confirm the invariants still hold. **Done when:** `deno test` is green and the
  one-default-per-reciter / one-default-per-(contentType, textKey) tests pass with 49 + 10 rows.
- [x] **5.** Run `deno task bootstrap --profile=dev`. **Done when:** every new edition reports 36 stored.
- [x] **6.** Serve proof: `/uploads/recitation/<key>/ayah/<surah3>/<ayah3>.mp3` → `200 audio/mpeg`, and
  `getDownloadManifest` → `mirroredFileCount == fileCount`.
- [x] **7.** Record the production total so the owner sizes the VPS before deploying.
- [x] **8.** `back/AGENTS.md` §5.4 + `docs/summary.md`; correct anything plan 02 left stale.

## 6. Production sizing

```
deno task bootstrap --profile=full --estimate
→ 58 editions · 361,688 files · ≈ 58.3 GB expected
```

The estimate excludes six editions with no sample (the AlQuran Cloud ones and 1057); adding them puts
the real figure around **62–66 GB**. Disk, inodes and egress should be provisioned for that, not for
plan 02's 28 GB.

## Progress log

- **2026-11-30** — Source established from `org.crcis.quran` v6.0.0's own package: the Dart binary
  carries the filename regex `^(\d{3})(\d{3})\.mp3$`, and `resource_info38.db` carries 74 reciter rows
  with `UrlPrefix`, `IsComplete` and a trilingual `Info` JSON. `surah_recitation_properties.db` carries
  per-surah `TotalSize`/`TotalDuration`, which is where every byte and kbps figure above comes from —
  the vendor's own numbers, better than any sample.
  The 302 discovery mattered: the legacy stem prefixes (`…/sudis`) *look* like directories, and a naive
  `prefix + "/" + file` yields 404. Following the redirect gave the canonical
  `/File/Sound/Recitation/<id4>/<surah3><ayah3>.mp3`, which is what is seeded.
  Skips are recorded rather than silent: 1014 (already seeded against the same prefix), 1009 (same
  recording as `maleki-guya-ayah-mobin`), 1015 (tafsir guya stops at ~2:141 — partial, so `verified`
  would be a lie), and the 31 Majlesi/lesson rows (`IsComplete = 0`, 404 at 1:1).
  **Verified:** `deno check`/`lint`/`fmt --check` clean, **67/67** tests with the new tables;
  `deno task bootstrap --profile=dev --concurrency=3` → **58 editions · 2088 files · 1440 stored
  (203.4 MB) · 648 already present · 0 failed**; `getAudioMirrorStatus` reports 59 editions with 58 at
  ≥36 stored; `sudais-tartil-ayah-inoor` over `surah:1` → `fileCount 7, mirroredFileCount 7` with
  `bytes` + `mirrorPath`; eight spot-checked new files serve `200 audio/mpeg` from `/uploads/…`.
  Throttling behaviour (§2) measured, and the plan-02 container check is what keeps an HTML-200 off the
  disk.
