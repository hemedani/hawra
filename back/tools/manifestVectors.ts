/**
 * Emits the manifest contract as a JSON fixture the **mobile** fallback builder is tested against.
 *
 * ```sh
 * deno task manifest-vectors > ../mobile/android/app/src/test/resources/manifest-vectors.json
 * ```
 *
 * ## Why this exists
 *
 * Plan 04 lets the app build a download manifest locally when this backend is unreachable. That means
 * two implementations of one rule — `buildManifest.ts` here, `LocalManifestFactory.kt` there — and the
 * cost of them disagreeing is silent and expensive: the Room primary key is `(editionKey, fileKey)` and
 * the storage path is `relativePath`, so a divergent client produces rows the server's manifest will
 * never match. Every already-downloaded verse would look undownloaded and be fetched again.
 *
 * A prose note saying "keep these in sync" is what drifts. A checked-in fixture generated from the real
 * function is what fails the build.
 *
 * ## What is emitted
 *
 * Per vector: the edition's identity and shape, the scope, and the resulting file list with the fields
 * the client must reproduce — `key`, `relativePath`, and the resolved `url` for each template in the
 * chain. Deliberately **not** emitted: `bytes` and `mirrorPath`. Those come from the server's disk and
 * the client cannot know them offline — which is exactly why `expectedBytes` is nullable.
 */
import {
  buildManifest,
  type ManifestScopeInput,
  resolveScope,
} from "../src/recitationEditions/buildManifest.ts";
import { FALLBACK_TEMPLATES } from "../src/catalogue/sources.ts";

interface Vector {
  editionKey: string;
  granularity: "ayah" | "surah" | "juz";
  urlTemplate: string;
  fallbackTemplates: string[];
  scope: ManifestScopeInput;
  ayahCount: number;
  files: Array<Record<string, unknown>>;
}

/**
 * A deliberately narrow set: the two padding schemes (`{ayah}` global vs `{surah3}{ayah3}`), a scope
 * that crosses a surah boundary (where in-surah numbering restarts at 1 — the classic off-by-one), the
 * last ayah of the mushaf, and one edition with a real fallback chain so the client is tested against
 * a non-empty list.
 */
interface VectorCase {
  key: string;
  granularity: "ayah" | "surah" | "juz";
  urlTemplate: string;
  fileExtension: string;
}

const CASES: Array<[VectorCase, ManifestScopeInput[]]> = [
  [
    {
      key: "parhizgar-murattal-ayah-48",
      granularity: "ayah",
      urlTemplate:
        "https://cdn.islamic.network/quran/audio/48/ar.parhizgar/{ayah}.mp3",
      fileExtension: "mp3",
    },
    [
      { scope: "ayah", surah: 1, ayah: 1 },
      { scope: "surah", surah: 1 },
      // 1:7 → 2:1 is the boundary: global numbering continues, in-surah restarts.
      { scope: "range", fromSurah: 1, fromAyah: 6, toSurah: 2, toAyah: 2 },
    ],
  ],
  [
    {
      key: "shakernejad-murattal-ayah-1014",
      granularity: "ayah",
      urlTemplate:
        "https://apiquran.inoor.ir/File/Sound/Recitation/1014/{surah3}{ayah3}.mp3",
      fileExtension: "mp3",
    },
    [
      { scope: "range", fromSurah: 1, fromAyah: 1, toSurah: 2, toAyah: 29 },
      { scope: "ayah", surah: 114, ayah: 6 },
    ],
  ],
  [
    {
      key: "sudais-tartil-ayah-inoor",
      granularity: "ayah",
      urlTemplate:
        "https://apiquran.inoor.ir/File/Sound/Recitation/0001/{surah3}{ayah3}.mp3",
      fileExtension: "mp3",
    },
    [{ scope: "surah", surah: 112 }],
  ],
  [
    {
      key: "ansarian-guya-ayah-mobin",
      granularity: "ayah",
      urlTemplate:
        "https://asset.nasimrezvan.com/data/ansarian/{surah3}{ayah3}.mp3",
      fileExtension: "mp3",
    },
    [{ scope: "range", fromSurah: 2, fromAyah: 28, toSurah: 2, toAyah: 29 }],
  ],
];

const vectors: Vector[] = [];

for (const [edition, scopes] of CASES) {
  for (const scope of scopes) {
    const ayahs = resolveScope(scope);
    if (!ayahs || ayahs.length === 0) {
      console.error(
        `✗ scope produced no ayahs for ${edition.key}: ${
          JSON.stringify(scope)
        }`,
      );
      Deno.exit(1);
    }
    const files = buildManifest(edition, ayahs);
    vectors.push({
      editionKey: edition.key,
      granularity: edition.granularity,
      urlTemplate: edition.urlTemplate,
      fallbackTemplates: [...(FALLBACK_TEMPLATES[edition.key] ?? [])],
      scope,
      ayahCount: ayahs.length,
      files: files.map((file) => ({
        key: file.key,
        kind: file.kind,
        surah: file.surah ?? null,
        ayah: file.ayah ?? null,
        juz: file.juz ?? null,
        globalAyah: file.globalAyah ?? null,
        url: file.url,
        relativePath: file.relativePath,
      })),
    });
  }
}

console.log(
  JSON.stringify(
    { generatedBy: "back/tools/manifestVectors.ts", vectors },
    null,
    2,
  ),
);
