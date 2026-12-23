# Plan 29 — Offline Quran search engine

**Goal:** A fully offline, pure-Kotlin Quran search engine inside Hawraa — Arabic-aware normalization with
lossless offset mapping, an expressive query language, safe regex, fuzzy matching, reference parsing,
translation/surah-name scopes, ranking, highlighted results and a glass-native search screen reached
from the Home and reader headers.

**Architecture:**

- `domain/search/` — no Android imports. `ArabicNormalizer` (profiles + original-offset map),
  `SearchTokenizer`, `SearchQuery` AST + `SearchParser`, `QuranReferenceParser`, `SearchIndex`
  (in-memory inverted index built from `QuranContent`), `SearchEngine` (evaluator + ranking),
  `RegexMatcher` (RE2/J, bounded), `FuzzyMatcher` (bounded Damerau-Levenshtein), `SearchModels`.
- `data/search/SearchRepository` — owns the lazily built index (off main thread), loads
  `QuranContentRepository`, runs searches with cancellation, exposes scope/layer metadata.
- `data/search/SearchHistoryStore` — own DataStore (`hawraa_search`) for recent + saved queries.
- `ui/screens/search/` — `SearchScreen`, `SearchViewModel`, `SearchResultCard`, `QueryBuilderSheet`,
  `SurahDistribution` (Canvas bars).
- Navigation: `Routes.SEARCH`; Home header and reader header each gain a `search` bubble.
- No Room schema change. No new Quran content. Only new dependency: `com.google.re2j:re2j` (linear-time
  regex, ~150 KB, justified by ReDoS safety).

**Indexing strategy:** The corpus is fixed and small (6 236 verses, ~700 KB Uthmani; 2 bundled
translations). An in-memory inverted index built once per process from the already-parsed
`QuranContent` is faster than SQLite FTS to open, needs no schema/migration, supports per-profile
normalization and exact offset mapping, and keeps translations lazily indexed per layer so installed
content packs join without a rebuild of the base. Expected cold build well under a second on device.

**Normalization profiles:** `STRICT` (as written), `DIACRITICS` (strip harakat, Quranic annotation
marks, tatweel, small rasm letters), `ORTHOGRAPHIC` (default: + alef/hamza/ya/kaf/ta-marbuta
equivalences), `EXTENDED` (+ presentation forms, standalone hamza dropped). Every transformation keeps
a per-character original start/end map, so highlights always land on the original Uthmani text.

**Query language:** `AND`, `OR`, `NOT`/`!`, parentheses, implicit AND, `"exact phrase"`, wildcards
`*`/`?`, fuzzy `~N`, proximity `NEAR/N`, fields `surah:`/`juz:`/`page:`/`hizb:`/`ayah:` (numbers,
names, ranges, lists), `/regex/`. Parser returns typed errors with character positions.

**Phases:**

1. Engine core: normalization, tokenizer, reference parser, AST/parser, index, matcher, regex, fuzzy,
   ranking, highlighting.
2. Data layer: repository + history store + Hilt wiring.
3. UI: search screen, modes/options/builder, results with highlights, distribution, navigation; search
   icons on Home and reader headers; fa/en/ar strings.
4. Tests: normalization/offset tests, parser, regex safety, fuzzy, reference, real-corpus accuracy,
   benchmarks; screenshot test.
5. Docs: DESIGN.md §10.14, AGENTS.md header rule, summary.md, this plan.

## Global constraints
- Never mutate Quran text; highlights map back to original offsets.
- No colour/dp literals outside `ui/theme/`; reuse `GlassSurface`, `LocalHawraaTokens`, `LocalHawraaGeometry`, Estedad.
- Every user-facing string in `values/`, `values-en/`, `values-ar/` key-for-key.
- Search runs off the main thread and is cancellable; no network.
- No commits unless asked; update this plan after every small task.

## Progress log
- 2026-12-23 — Plan written after investigating content models, reader/nav, theme tokens and tests.
- 2026-12-23 — Phase 1: engine core under `domain/search/` (normalizer with 4 profiles + `CharSpan`
  original-offset map, tokenizer, reference parser, AST/parser with typed errors and positions,
  RE2/J regex matcher with caps, Damerau-Levenshtein fuzzy matcher, `SearchIndex`, ranked
  `SearchEngine` with cancellation, suggestions). 65 engine tests green across
  `ArabicNormalizerTest`, `SearchParserTest`, `QuranReferenceTest`, `FuzzyRegexTest`,
  `SearchEngineTest`.
- 2026-12-23 — Phase 2: `data/search/` — `SearchRepository` (cached index keyed to content identity,
  rebuilt when packs change, off-main-thread, cancellable, `SearchCancelledException` →
  `CancellationException`), `SearchHistoryStore` (DataStore "hawraa_search": recent 30, saved 50
  named queries with full option snapshot), Hilt `@Named("search")` DataStore in `AppModule`.
  `SearchHistoryStoreTest` (8) + `SearchRepositoryTest` (7) green against the real asset.
- 2026-12-23 — Phase 3: `ui/screens/search/` — `SearchViewModel` (240 ms debounce, request-snapshot
  guard, cancel-previous, records history on explicit submit/apply only, typed error → string map),
  `SearchComponents` (field, option chips, status row, error notice, summary card + 114-bar
  `SurahDistribution`, match badge, result card with `QuranText(highlights = …)` + translation
  block, highlighted text, suggestion chips, initial content with examples/recent/saved),
  `SearchSheets` (options, visual query builder with live preview, save), `SearchScreen`. `QuranText`
  gained a behind-the-ink highlight wash (scripture string untouched); `SearchGeometry` tokens added;
  ~115 `search_*` keys in fa/en/ar. `Routes.SEARCH` wired; search bubble added to Home and reader
  headers. `SearchQueryBuilderTest` (10), `SearchScreenTest` (9), `SearchScreenshotTest` (8 captures)
  green.
- 2026-12-23 — Phase 4: `SearchBenchmarkTest` on the real corpus (6236 verses) — fresh index median
  18.5 ms; per-profile Arabic index build 202–246 ms; translation layer build 243 ms; warm query
  medians: exact word 2.09 ms, phrase 0.29 ms, `surah:` filter 3.86 ms, proximity 23.97 ms, prefix
  wildcard 1.98 ms, fuzzy ~1 4.80 ms, regex 74.85 ms, reference 0.09 ms, translation scope 1.53 ms,
  surah-name scope 0.04 ms; cancellation 2.75 ms; ~5.2 MB retained. Report written to
  `app/build/benchmarks/search-benchmark.txt`.
- 2026-12-23 — Phase 5: docs updated — `docs/DESIGN.md` §10.1 (reader header three actions),
  §10.2 (Home header four actions), new §10.14 (search screen + tokens + highlights), Do/Don't;
  `AGENTS.md` header rule + package layout (`data/search`, `domain/search`, `ui/screens/search`);
  `docs/summary.md` status table + file map.
- Deferred by design: morphology/root/lemma exploration (no trustworthy offline root/lemma dataset is
  bundled, so no heuristic will be presented as fact; `domain/search` leaves room for a future
  data-backed analyser), research export (text/JSON/CSV), concordance / word-statistics views,
  search-within-results, comparison view, surah-grouped sort.
- 2026-12-23 (follow-up) — Release-build polish, new intro copy, more examples and the in-screen manual:
  - `ui/components/Icon.kt`: the `help` glyph now maps to `Icons.AutoMirrored.Rounded.HelpOutline`
    — the only Kotlin warning in the release build (`HelpOutline` was deprecated). The
    `Unable to strip … libandroidx.graphics.path.so, libdatastore_shared_counter.so` lines are
    informational (no NDK strip tool / no symbols to strip); nothing to change.
  - Intro copy: fa `search_empty_title` → «دنبال چی میگردید؟», `search_empty_body` → «آیه، واژه،
    عبارت، شماره آیه یا هر الگوی جستجوی پیشرفته‌ای رو میتونید آفلاین و سریع همینجا جستجو کنید»;
    en/ar equivalents updated to match.
  - Examples: `SearchExamples.SIMPLE` (6 everyday queries) + `SearchExamples.ADVANCED` (6:
    `الله NEAR/2 الرحيم`, `surah:2 إبراهيم`, `surah:2-5 AND إبراهيم`, `جنة AND NOT نار`,
    `(الله OR الرحمن) AND surah:1`, `surah:البقرة AND ayah:255`), rendered as two chip groups on
    the initial state («نمونه‌ها» / «نمونه‌های پیشرفته»). New `SearchExamplesTest` (5) pins that every
    chip and every help example parses and returns hits on the real corpus, that the help sheet
    lists every chip, and a dozen verified totals.
  - Help: new `ui/screens/search/SearchHelpSheet.kt` (`SearchHelpSheet` + `SearchHelpContent`),
    opened from a `help` bubble in the search header (after the contextual save bubble); 76
    `search_help*` keys in fa/en/ar. Sections: intro, four modes, query-language reference (11
    token rows), options & normalization profiles, match-kind badge table (11) + notes on summary,
    opening a hit, empty state and history, the visual builder, limits, and 13 tappable examples
    plus a «فهمیدم» button. Example rows run through `applyExample` in `SearchScreen`, which
    switches `PHRASE`/`REGEX` to `ADVANCED` so an example always parses as written.
  - Tests: `SearchScreenTest` +2 (header help bubble opens; help sheet shows its sections, applies
    an example and dismisses) → 11; `SearchScreenshotTest` +4 captures (`search-help-light-fa`,
    `search-help-dark-en`, `search-help-options-light-fa`, `search-help-examples-light-fa`) → 12.
  - Docs: `docs/DESIGN.md` §10.14 (help bubble in the header sketch, intro copy + two example
    groups + `applyExample` mode rule, «The manual is one tap away»).
