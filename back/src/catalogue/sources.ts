/**
 * The recitation / translation **source registry** — data only, no I/O.
 *
 * Everything the catalogue seed writes lives here, as plain tables. Keeping it a module rather than
 * a script is what lets both `deno task seed` and `deno task bootstrap` read the same truth, and it
 * is what lets a test assert the invariants of the table (one default per reciter, `{ayah3}` present
 * wherever `granularity: "ayah"` is claimed) without a database.
 *
 * ## The KetabMobin / Nasim Rezvan archive
 *
 * `ketabmobin.com` publishes its audio verse by verse from a static archive:
 *
 * ```
 * https://asset.nasimrezvan.com/data/<directory>/{surah3}{ayah3}.mp3
 * ```
 *
 * `{surah3}` and `{ayah3}` are **zero-padded, in-surah** numbers, so Baqarah 255 is `002255.mp3` and
 * an-Nas 114:6 is `114006.mp3`. That is the `{surah3}{ayah3}` shape `buildManifest` already
 * understands — the same scheme Inoor uses for Shakernejad's verse-by-verse edition.
 *
 * Verified 2026-11-30 by ranged GET across the mushaf (1:1, 2:1, 2:255, 2:286, 3:200, 36:30, 55:60,
 * 67:30, 112:4, 114:6 — every directory answered `206` with `content-type: audio/mpeg`, a real
 * `content-length` and `accept-ranges: bytes`). Bitrates came from decoding a sample file per
 * directory with `ffprobe`; the full-Quran byte estimates in
 * [`docs/plans/02-audio-bootstrap.md`](../../docs/plans/02-audio-bootstrap.md) §2 are a 40-ayah
 * random sample per source, extrapolated.
 *
 * **The source declares its own gaps.** Its registry reports a handful of files still pending
 * publication (Parhizgar 1, Ghamadi 5, Abdulbasit 1, maleki 4) and two ayahs whose loudness could not
 * be measured (Ghamadi 235, 3314). A full mirror run is therefore *expected* to report a few
 * failures; the bootstrap counts them and keeps going rather than treating them as a crash.
 *
 * ## Scope rule (D2, unchanged)
 *
 * Nothing in this file is sacred text or written translation. It is a name, a URL template, a
 * bitrate and an attribution line. Guya rows carry the **key** of the text they speak, never the text.
 */

export interface ReciterSeed {
  key: string;
  nameFa: string;
  nameEn: string;
  nameAr: string;
  countryCode: string;
  sortOrder: number;
  bioFa?: string;
  bioEn?: string;
}

export interface EditionSeed {
  key: string;
  reciterKey: string;
  labelFa: string;
  labelEn: string;
  style: "murattal" | "mujawwad" | "tartil" | "muallim" | "tahqig" | "tahdir";
  granularity: "ayah" | "surah" | "juz";
  urlTemplate: string;
  /** Attached at seed time from [FALLBACK_TEMPLATES]; not written per row. */
  fallbackTemplates?: string[];
  bitrateKbps: number;
  totalFiles: number;
  availability: "verified" | "unverified" | "blocked";
  sourceName: string;
  sourceUrl?: string;
  licenseNote?: string;
  verifiedAt?: string;
  notesFa?: string;
  notesEn?: string;
  isDefault?: boolean;
}

export interface MediaEditionSeed {
  key: string;
  contentType: "recitation" | "translation" | "tafsir" | "video" | "image";
  labelFa: string;
  labelEn: string;
  granularity: "ayah" | "surah" | "juz";
  urlTemplate: string;
  /** Where the app streams it from once this server holds a copy — see `models/mediaEdition.ts`. */
  mirrorTemplate?: string;
  /** Attached at seed time from [FALLBACK_TEMPLATES]; not written per row. */
  fallbackTemplates?: string[];
  fileExtension: string;
  language?: string;
  textKey?: string;
  narrator?: string;
  bitrateKbps?: number;
  totalFiles: number;
  availability: "verified" | "unverified" | "blocked";
  sourceName: string;
  licenseNote?: string;
  verifiedAt?: string;
  notesFa?: string;
  notesEn?: string;
  isDefault?: boolean;
}

/** The one host that serves every verse-by-verse file this catalogue knows about. */
const MOBIN = "https://asset.nasimrezvan.com/data";

/** Canonical Inoor archive base — see `docs/plans/03-audio-from-inoor.md` §2. */
const INOOR = "https://apiquran.inoor.ir/File/Sound/Recitation";
const MOBIN_ATTRIBUTION =
  "KetabMobin / Nasim Rezvan Quran archive (asset.nasimrezvan.com) — verse-by-verse audio.";
const MOBIN_LICENSE =
  "Audio served by the KetabMobin archive. Recitations and narrated translations are public religious recordings, kept for listening and study; attribution is shown in Settings.";

// --------------------------------------------------------------------------------------------
// Reciters
//
// One row per **person**. `key` is the stable handle the app stores in presets and download rows, so
// it never changes and is never derived from the name. Persian reciters sort first (the app's
// primary audience), then the Arabic ones.
// --------------------------------------------------------------------------------------------

export const RECITERS: readonly ReciterSeed[] = [
  {
    key: "shakernejad",
    nameFa: "حامد شاکرنژاد",
    nameEn: "Hamed Shakernejad",
    nameAr: "حامد شاكرنژاد",
    countryCode: "IR",
    sortOrder: 10,
    bioFa:
      "قاری بین‌المللی ایرانی، متولد مشهد. ترتیل آیه‌به‌آیه او در این برنامه پیش‌گزیده است.",
    bioEn:
      "Iranian international reciter, born in Mashhad. His verse-by-verse tartil is this app's default voice.",
  },
  {
    key: "parhizgar",
    nameFa: "شهریار پرهیزگار",
    nameEn: "Shahriar Parhizgar",
    nameAr: "شهريار پرهيزگار",
    countryCode: "IR",
    sortOrder: 20,
    bioFa: "قاری و حافظ کل قرآن، ترتیل آیه‌به‌آیه.",
    bioEn: "Iranian reciter and hafiz; verse-by-verse murattal.",
  },
  {
    key: "minshawi",
    nameFa: "محمد صدیق منشاوی",
    nameEn: "Mohamed Siddiq al-Minshawi",
    nameAr: "محمد صديق المنشاوي",
    countryCode: "EG",
    sortOrder: 30,
    bioFa: "قاری نامدار مصری، ترتیل و مجود.",
    bioEn: "Celebrated Egyptian reciter; murattal and mujawwad.",
  },
  {
    key: "alafasy",
    nameFa: "مشاری راشد العفاسی",
    nameEn: "Mishary Rashid al-Afasy",
    nameAr: "مشاري راشد العفاسي",
    countryCode: "KW",
    sortOrder: 40,
  },
  {
    key: "husary",
    nameFa: "محمود خلیل الحصری",
    nameEn: "Mahmoud Khalil al-Husary",
    nameAr: "محمود خليل الحصري",
    countryCode: "EG",
    sortOrder: 50,
  },
  {
    key: "jafarpour",
    nameFa: "محمدجواد جعفرپور",
    nameEn: "Mohammad Javad Jafarpour",
    nameAr: "محمدجواد جعفرپور",
    countryCode: "IR",
    sortOrder: 60,
    bioFa: "قاری ایرانی با قرائت ترتیل آیه‌به‌آیه.",
    bioEn: "Iranian reciter; verse-by-verse murattal.",
  },
  {
    key: "motaz",
    nameFa: "معتز آقایی",
    nameEn: "Mu'taz Aghaei",
    nameAr: "معتز آقائي",
    countryCode: "IR",
    sortOrder: 70,
    bioFa: "قاری ایرانی-عرب با قرائت ساده و آیه‌به‌آیه.",
    bioEn: "Iranian-Arab reciter; simple verse-by-verse murattal.",
  },
  {
    key: "alghamadi",
    nameFa: "غامدی",
    nameEn: "Al-Ghamidi",
    nameAr: "الغامدي",
    countryCode: "SA",
    sortOrder: 80,
    bioFa: "قرّای عربی با قرائت آیه‌به‌آیه.",
    bioEn: "Arab reciter; verse-by-verse murattal.",
  },
  {
    key: "abdulbasit",
    nameFa: "عبدالباسط عبدالصمد",
    nameEn: "Abdul Basit Abdulsamad",
    nameAr: "عبدالباسط عبدالصمد",
    countryCode: "EG",
    sortOrder: 90,
    bioFa: "قاری مصری، از مشهورترین قاریان جهان اسلام.",
    bioEn: "Egyptian reciter, among the most widely known in the Muslim world.",
  },
  {
    key: "almuiqly",
    nameFa: "ماهر المعیقلی",
    nameEn: "Maher al-Muaiqly",
    nameAr: "ماهر المعيقلي",
    countryCode: "SA",
    sortOrder: 100,
    bioFa: "امام و قاری حرم مکه.",
    bioEn: "Imam and reciter of the Masjid al-Haram.",
  },
  {
    key: "sudais",
    nameFa: "عبدالرحمن سديس",
    nameEn: "Abdul Rahman Sudais",
    nameAr: "عبد الرحمن السديس",
    countryCode: "SA",
    sortOrder: 110,
  },
  {
    key: "mansouri",
    nameFa: "کریم منصوری",
    nameEn: "Karim Mansouri",
    nameAr: "كريم منصوري",
    countryCode: "IR",
    sortOrder: 120,
  },
  {
    key: "hudhayfi",
    nameFa: "علی عبدالرحمن حذیفی",
    nameEn: "Ali Abdulrahman Al-Hudhayfi",
    nameAr: "علي عبدالرحمن الحذيفي",
    countryCode: "SA",
    sortOrder: 130,
  },
  {
    key: "dabbagh",
    nameFa: "احمد دباغ",
    nameEn: "Ahmad Dabbagh",
    nameAr: "أحمد الدباغ",
    countryCode: "SA",
    sortOrder: 140,
  },
  {
    key: "shatiri",
    nameFa: "ابوبکر شاطری",
    nameEn: "Abu Bakr Al-Shatiri",
    nameAr: "أبوبكر الشاطري",
    countryCode: "SA",
    sortOrder: 150,
  },
  {
    key: "shahhat",
    nameFa: "محمد انور شحات",
    nameEn: "Muhammad Anwar Shahhat",
    nameAr: "محمد أنور شحات",
    countryCode: "EG",
    sortOrder: 160,
  },
  {
    key: "ayyoub",
    nameFa: "محمد ایوب",
    nameEn: "Muhammad Ayyoub",
    nameAr: "محمد أيوب",
    countryCode: "EG",
    sortOrder: 170,
  },
  {
    key: "matroud",
    nameFa: "عبدالله مطرود",
    nameEn: "Abdullah Matroud",
    nameAr: "عبدالله مطرود",
    countryCode: "SA",
    sortOrder: 180,
  },
  {
    key: "shuraym",
    nameFa: "سعود شریم",
    nameEn: "Saoud Shuraym",
    nameAr: "سعود الشريم",
    countryCode: "SA",
    sortOrder: 190,
  },
  {
    key: "jibreel",
    nameFa: "محمد جبریل",
    nameEn: "Muhammad Jibreel",
    nameAr: "محمد جبريل",
    countryCode: "EG",
    sortOrder: 200,
  },
  {
    key: "emamjomeh",
    nameFa: "عباس امام جمعه",
    nameEn: "Abbas Emam Jomeh",
    nameAr: "عباس إمام جمعة",
    countryCode: "IR",
    sortOrder: 210,
  },
  {
    key: "saeidian",
    nameFa: "محمدحسین سعیدیان",
    nameEn: "Muhammad Husayn Saeidian",
    nameAr: "محمد حسين سعيديان",
    countryCode: "IR",
    sortOrder: 220,
  },
  {
    key: "dosari",
    nameFa: "یاسر الدوسری",
    nameEn: "Yasser Al-Dosari",
    nameAr: "ياسر الدوسري",
    countryCode: "SA",
    sortOrder: 230,
  },
  {
    key: "albanna",
    nameFa: "محمود علی البنا",
    nameEn: "Mahmoud Ali Al-Banna",
    nameAr: "محمود علي البنا",
    countryCode: "EG",
    sortOrder: 240,
  },
  {
    key: "raziei",
    nameFa: "قاسم رضیعی",
    nameEn: "Qasim Raziei",
    nameAr: "قاسم الرضیعي",
    countryCode: "IR",
    sortOrder: 250,
  },
  {
    key: "mustafaismail",
    nameFa: "مصطفی اسماعیل",
    nameEn: "Mustafa Ismail",
    nameAr: "مصطفى إسماعيل",
    countryCode: "EG",
    sortOrder: 260,
  },
  {
    key: "swaid",
    nameFa: "ایمن سوید",
    nameEn: "Ayman Sweid",
    nameAr: "أيمن سويد",
    countryCode: "EG",
    sortOrder: 270,
  },
  {
    key: "foroughi",
    nameFa: "مهدی فروغی",
    nameEn: "Mahdi Foroughi",
    nameAr: "مهدي فروغي",
    countryCode: "IR",
    sortOrder: 280,
  },
  {
    key: "misbahi",
    nameFa: "احمد المصباحی",
    nameEn: "Ahmad Al-Misbahi",
    nameAr: "أحمد المصباحي",
    countryCode: "EG",
    sortOrder: 290,
  },
  {
    key: "faqih",
    nameFa: "محمد فقیه یمانی",
    nameEn: "Mohammed Faqih Al-Yemeni",
    nameAr: "محمد فقيه الیمني",
    countryCode: "YE",
    sortOrder: 300,
  },
  {
    key: "ossi",
    nameFa: "عبدالرحمن العوسی",
    nameEn: "Abdulrahman Al-Ossi",
    nameAr: "عبدالرحمن العوسي",
    countryCode: "SA",
    sortOrder: 310,
  },
];

// --------------------------------------------------------------------------------------------
// Recitation editions — verse-by-verse only.
//
// `granularity: "surah"` and `"juz"` are deliberately absent from this table: the owner asked for
// the verse-by-verse section only, and the two non-ayah editions that used to be here were retired
// (see RETIRED_RECITATION_EDITIONS).
// --------------------------------------------------------------------------------------------

export const RECITATION_EDITIONS: readonly EditionSeed[] = [
  // ---- kept: already live before plan 02 ---------------------------------------------------
  {
    key: "shakernejad-murattal-ayah-1014",
    reciterKey: "shakernejad",
    labelFa: "ترتیل — آیه‌به‌آیه (اینور)",
    labelEn: "Murattal — verse by verse (Inoor)",
    style: "murattal",
    granularity: "ayah",
    // Inoor (قرآن اینور) publishes Shakernejad verse-by-verse, keyed by the in-surah ayah. This is
    // the only origin that carries him per-ayah, which is why he stays on it after plan 02.
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1014/{surah3}{ayah3}.mp3",
    bitrateKbps: 64,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran (apiquran.inoor.ir), recitor 1014",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse tartil of Hamed Shakernejad, served by the Inoor Quran platform (CRCIS).",
    verifiedAt: "2026-11-16",
    isDefault: true,
  },
  {
    key: "parhizgar-murattal-ayah-48",
    reciterKey: "parhizgar",
    labelFa: "ترتیل — آیه‌به‌آیه (۴۸ کیلوبیت)",
    labelEn: "Murattal — verse by verse (48 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate:
      "https://cdn.islamic.network/quran/audio/48/ar.parhizgar/{ayah}.mp3",
    bitrateKbps: 48,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "AlQuran Cloud verse-by-verse CDN",
    sourceUrl: "https://alquran.cloud/api",
    licenseNote: "Streamed from the AlQuran Cloud CDN (islamic.network).",
    verifiedAt: "2026-11-15",
    isDefault: true,
  },
  {
    key: "minshawi-murattal-ayah-128",
    reciterKey: "minshawi",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۲۸ کیلوبیت)",
    labelEn: "Murattal — verse by verse (128 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate:
      "https://cdn.islamic.network/quran/audio/128/ar.minshawi/{ayah}.mp3",
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "AlQuran Cloud verse-by-verse CDN",
    sourceUrl: "https://alquran.cloud/api",
    licenseNote: "Streamed from the AlQuran Cloud CDN (islamic.network).",
    verifiedAt: "2026-11-15",
    isDefault: true,
  },
  {
    key: "alafasy-murattal-ayah-128",
    reciterKey: "alafasy",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۲۸ کیلوبیت)",
    labelEn: "Murattal — verse by verse (128 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate:
      "https://cdn.islamic.network/quran/audio/128/ar.alafasy/{ayah}.mp3",
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "AlQuran Cloud verse-by-verse CDN",
    sourceUrl: "https://alquran.cloud/api",
    verifiedAt: "2026-11-15",
    isDefault: true,
  },
  {
    key: "husary-murattal-ayah-128",
    reciterKey: "husary",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۲۸ کیلوبیت)",
    labelEn: "Murattal — verse by verse (128 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate:
      "https://cdn.islamic.network/quran/audio/128/ar.husary/{ayah}.mp3",
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "AlQuran Cloud verse-by-verse CDN",
    sourceUrl: "https://alquran.cloud/api",
    verifiedAt: "2026-11-15",
    isDefault: true,
  },

  // ---- added by plan 02: the KetabMobin archive --------------------------------------------
  // A second copy of Parhizgar / Husary / Minshawi-murattal exists on purpose: the owner asked for
  // all thirteen sources. The CDN edition stays the preselect (`isDefault`), so the picker shows one
  // obvious choice per reciter and the archive copy is still downloadable from our own backend.
  {
    key: "jafarpour-murattal-ayah-mobin",
    reciterKey: "jafarpour",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۲۸ کیلوبیت)",
    labelEn: "Murattal — verse by verse (128 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/JafarPour/{surah3}{ayah3}.mp3`,
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa: "در منبع با نام کوتاه «جعفرپور» آمده است.",
    notesEn: "Listed by the source under the short name «جعفرپور».",
    isDefault: true,
  },
  {
    key: "motaz-murattal-ayah-mobin",
    reciterKey: "motaz",
    labelFa: "ترتیل — آیه‌به‌آیه (۲۴ کیلوبیت)",
    labelEn: "Murattal — verse by verse (24 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Motaz/{surah3}{ayah3}.mp3`,
    bitrateKbps: 24,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa: "سبک‌ترین نسخهٔ آیه‌به‌آیه؛ مناسب اتصال ضعیف.",
    notesEn: "The lightest verse-by-verse edition; good on a weak connection.",
    isDefault: true,
  },
  {
    key: "alghamadi-murattal-ayah-mobin",
    reciterKey: "alghamadi",
    labelFa: "ترتیل — آیه‌به‌آیه (۴۰ کیلوبیت)",
    labelEn: "Murattal — verse by verse (40 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Ghamadi/{surah3}{ayah3}.mp3`,
    bitrateKbps: 40,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa:
      "منبع تنها نام خانوادگی «غامدی» را می‌دهد؛ دو آیه (۲۳۵ و ۳۳۱۴) در فهرست منبع بی‌صداست.",
    notesEn:
      "The source names only the surname «Ghamadi»; two ayahs (235, 3314) are listed by it as unmeasurable.",
    isDefault: true,
  },
  {
    key: "abdulbasit-murattal-ayah-mobin",
    reciterKey: "abdulbasit",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۲۸ کیلوبیت)",
    labelEn: "Murattal — verse by verse (128 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Abdulbasit/{surah3}{ayah3}.mp3`,
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa: "بزرگ‌ترین نسخه از نظر حجم (≈ ۶.۳ گیگابایت برای کل قرآن).",
    notesEn: "The largest edition by size (≈ 6.3 GB for the whole Quran).",
    isDefault: true,
  },
  {
    key: "almuiqly-murattal-ayah-mobin",
    reciterKey: "almuiqly",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۲۸ کیلوبیت)",
    labelEn: "Murattal — verse by verse (128 kbps)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/AlMuiqly/{surah3}{ayah3}.mp3`,
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "minshawi-mujawwad-ayah-mobin",
    reciterKey: "minshawi",
    labelFa: "مجوّد — آیه‌به‌آیه (۱۲۸ کیلوبیت)",
    labelEn: "Mujawwad — verse by verse (128 kbps)",
    style: "mujawwad",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Minshawy_Mujawwad/{surah3}{ayah3}.mp3`,
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa:
      "همان قاری، روایتی دیگر؛ مجود آیه‌به‌آیه. بزرگ‌ترین حجم (≈ ۶.۳ گیگابایت).",
    notesEn:
      "The same reciter, a different rendition; verse-by-verse mujawwad. The largest source (≈ 6.3 GB).",
  },
  {
    key: "parhizgar-murattal-ayah-mobin",
    reciterKey: "parhizgar",
    labelFa: "ترتیل — آیه‌به‌آیه (آرشیو کتاب‌مبین)",
    labelEn: "Murattal — verse by verse (KetabMobin archive)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Parhizgar/{surah3}{ayah3}.mp3`,
    bitrateKbps: 48,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa: "روایت دوم از همان قاری؛ نسخهٔ CDN پیش‌گزیده مانده است.",
    notesEn:
      "A second rendition of the same reciter; the CDN edition stays preselected.",
  },
  {
    key: "husary-murattal-ayah-mobin",
    reciterKey: "husary",
    labelFa: "ترتیل — آیه‌به‌آیه (آرشیو کتاب‌مبین)",
    labelEn: "Murattal — verse by verse (KetabMobin archive)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Husary/{surah3}{ayah3}.mp3`,
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa: "روایت دوم از همان قاری؛ نسخهٔ CDN پیش‌گزیده مانده است.",
    notesEn:
      "A second rendition of the same reciter; the CDN edition stays preselected.",
  },
  {
    key: "minshawi-murattal-ayah-mobin",
    reciterKey: "minshawi",
    labelFa: "ترتیل — آیه‌به‌آیه (آرشیو کتاب‌مبین)",
    labelEn: "Murattal — verse by verse (KetabMobin archive)",
    style: "murattal",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Minshawy_Murattal/{surah3}{ayah3}.mp3`,
    bitrateKbps: 128,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    sourceUrl: "https://ketabmobin.com/",
    licenseNote: MOBIN_LICENSE,
    verifiedAt: "2026-11-30",
    notesFa: "روایت دوم از همان قاری؛ نسخهٔ CDN پیش‌گزیده مانده است.",
    notesEn:
      "A second rendition of the same reciter; the CDN edition stays preselected.",
  },
  // --------------------------------------------------------------------------------------------
  // Added by plan 03: the **Inoor / CRCIS (قرآن نور)** archive.
  //
  // Scheme taken from the app's own package (`org.crcis.quran`): `libapp.so` carries the filename
  // regex `^(\d{3})(\d{3})\.mp3$` and `resource_info38.db` carries a `UrlPrefix` per reciter. Those
  // prefixes come in two shapes — a bare directory (`/File/Sound/Recitation/1014/`) and a legacy stem
  // (`/File/Sound/Recitation/1-AbdeAlrahmaanSudis/sudis`) that the server **302-redirects** to the
  // canonical `/File/Sound/Recitation/<id4>/<surah3><ayah3>.mp3`. Every edition below uses the
  // canonical form: one hop instead of two, and no redirect that could be served as an HTML page.
  //
  // `bitrateKbps` and the size sample are not probes — they are computed from the app's own
  // `SurahRecitationProperties` table, which states `TotalSize` and `TotalDuration` for all 114 surahs
  // of each reciter. Where that table has no rows (1057, added after the table was cut) the estimate is
  // omitted rather than guessed.
  //
  // **Rate limit, measured 2026-11-30:** `apiquran.inoor.ir` answers `404` for most requests, and
  // occasionally `200` with a 1245-byte `<!DOCTYPE html>` page, once it is asked for too much too fast.
  // A 24-request burst returned 4 files and 20 error pages; a spaced single request always succeeded.
  // Keep `--concurrency` low for these editions and expect to re-run — the mirror records the HTML as
  // a failure instead of storing it, so a throttled run loses nothing.
  // --------------------------------------------------------------------------------------------

  {
    key: "sudais-tartil-ayah-inoor",
    reciterKey: "sudais",
    labelFa: "ترتیل — آیه‌به‌آیه (۴۰ کیلوبیت)",
    labelEn: "Tartil — verse by verse (40 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0001/{surah3}{ayah3}.mp3",
    bitrateKbps: 40,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "minshawi-tahqig-ayah-inoor",
    reciterKey: "minshawi",
    labelFa: "تحقیق — آیه‌به‌آیه",
    labelEn: "Tahqig — verse by verse",
    style: "tahqig",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0002/{surah3}{ayah3}.mp3",
    bitrateKbps: 37,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 2",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "mansouri-tahqig-ayah-inoor",
    reciterKey: "mansouri",
    labelFa: "تحقیق — آیه‌به‌آیه (۱۲۶ کیلوبیت)",
    labelEn: "Tahqig — verse by verse (126 kbps)",
    style: "tahqig",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0004/{surah3}{ayah3}.mp3",
    bitrateKbps: 126,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 4",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "abdulbasit-tahqig-ayah-inoor",
    reciterKey: "abdulbasit",
    labelFa: "تحقیق — آیه‌به‌آیه",
    labelEn: "Tahqig — verse by verse",
    style: "tahqig",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0005/{surah3}{ayah3}.mp3",
    bitrateKbps: 35,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 5",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "alghamadi-tartil-ayah-inoor",
    reciterKey: "alghamadi",
    labelFa: "ترتیل — آیه‌به‌آیه (نور)",
    labelEn: "Tartil — verse by verse (Noor)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0007/{surah3}{ayah3}.mp3",
    bitrateKbps: 138,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 7",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "hudhayfi-tartil-ayah-inoor",
    reciterKey: "hudhayfi",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۱۶ کیلوبیت)",
    labelEn: "Tartil — verse by verse (116 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0008/{surah3}{ayah3}.mp3",
    bitrateKbps: 116,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 8",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "dabbagh-tartil-ayah-inoor",
    reciterKey: "dabbagh",
    labelFa: "ترتیل — آیه‌به‌آیه (۳۸ کیلوبیت)",
    labelEn: "Tartil — verse by verse (38 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0009/{surah3}{ayah3}.mp3",
    bitrateKbps: 38,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 9",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "husary-tahqig-ayah-inoor",
    reciterKey: "husary",
    labelFa: "تحقیق — آیه‌به‌آیه",
    labelEn: "Tahqig — verse by verse",
    style: "tahqig",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0010/{surah3}{ayah3}.mp3",
    bitrateKbps: 36,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 10",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "shatiri-tahdir-ayah-inoor",
    reciterKey: "shatiri",
    labelFa: "تحذیر — آیه‌به‌آیه (۷۵ کیلوبیت)",
    labelEn: "Tahdir — verse by verse (75 kbps)",
    style: "tahdir",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0011/{surah3}{ayah3}.mp3",
    bitrateKbps: 75,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 11",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "shatiri-tartil-ayah-inoor",
    reciterKey: "shatiri",
    labelFa: "ترتیل — آیه‌به‌آیه",
    labelEn: "Tartil — verse by verse",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0013/{surah3}{ayah3}.mp3",
    bitrateKbps: 117,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 13",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "shahhat-tartil-ayah-inoor",
    reciterKey: "shahhat",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۰۰ کیلوبیت)",
    labelEn: "Tartil — verse by verse (100 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0014/{surah3}{ayah3}.mp3",
    bitrateKbps: 100,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 14",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "ayyoub-tartil-ayah-inoor",
    reciterKey: "ayyoub",
    labelFa: "ترتیل — آیه‌به‌آیه (۹۴ کیلوبیت)",
    labelEn: "Tartil — verse by verse (94 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0015/{surah3}{ayah3}.mp3",
    bitrateKbps: 94,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 15",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "matroud-tartil-ayah-inoor",
    reciterKey: "matroud",
    labelFa: "ترتیل — آیه‌به‌آیه (۳۹ کیلوبیت)",
    labelEn: "Tartil — verse by verse (39 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0017/{surah3}{ayah3}.mp3",
    bitrateKbps: 39,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 17",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "shuraym-tartil-ayah-inoor",
    reciterKey: "shuraym",
    labelFa: "ترتیل — آیه‌به‌آیه (۱۳۳ کیلوبیت)",
    labelEn: "Tartil — verse by verse (133 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0018/{surah3}{ayah3}.mp3",
    bitrateKbps: 133,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 18",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "abdulbasit-tartil-ayah-inoor",
    reciterKey: "abdulbasit",
    labelFa: "ترتیل — آیه‌به‌آیه",
    labelEn: "Tartil — verse by verse",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0020/{surah3}{ayah3}.mp3",
    bitrateKbps: 120,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 20",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "husary-tartil-ayah-inoor",
    reciterKey: "husary",
    labelFa: "ترتیل — آیه‌به‌آیه (نور)",
    labelEn: "Tartil — verse by verse (Noor)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0022/{surah3}{ayah3}.mp3",
    bitrateKbps: 118,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 22",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "jibreel-tartil-ayah-inoor",
    reciterKey: "jibreel",
    labelFa: "ترتیل — آیه‌به‌آیه (۴۴ کیلوبیت)",
    labelEn: "Tartil — verse by verse (44 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0024/{surah3}{ayah3}.mp3",
    bitrateKbps: 44,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 24",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "emamjomeh-tartil-ayah-inoor",
    reciterKey: "emamjomeh",
    labelFa: "ترتیل — آیه‌به‌آیه (۴۸ کیلوبیت)",
    labelEn: "Tartil — verse by verse (48 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0025/{surah3}{ayah3}.mp3",
    bitrateKbps: 48,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 25",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "minshawi-tartil-ayah-inoor",
    reciterKey: "minshawi",
    labelFa: "ترتیل — آیه‌به‌آیه (نور)",
    labelEn: "Tartil — verse by verse (Noor)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0026/{surah3}{ayah3}.mp3",
    bitrateKbps: 136,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 26",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "mustafaismail-tartil-ayah-inoor",
    reciterKey: "mustafaismail",
    labelFa: "ترتیل — آیه‌به‌آیه (۹۰ کیلوبیت)",
    labelEn: "Tartil — verse by verse (90 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0028/{surah3}{ayah3}.mp3",
    bitrateKbps: 90,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 28",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "parhizgar-tartil-ayah-inoor",
    reciterKey: "parhizgar",
    labelFa: "ترتیل — آیه‌به‌آیه (نور)",
    labelEn: "Tartil — verse by verse (Noor)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0030/{surah3}{ayah3}.mp3",
    bitrateKbps: 83,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 30",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "saeidian-tartil-ayah-inoor",
    reciterKey: "saeidian",
    labelFa: "ترتیل — آیه‌به‌آیه (۸۶ کیلوبیت)",
    labelEn: "Tartil — verse by verse (86 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/0031/{surah3}{ayah3}.mp3",
    bitrateKbps: 86,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 31",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "almuiqly-tartil-ayah-inoor",
    reciterKey: "almuiqly",
    labelFa: "ترتیل — آیه‌به‌آیه (نور)",
    labelEn: "Tartil — verse by verse (Noor)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1006/{surah3}{ayah3}.mp3",
    bitrateKbps: 92,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1006",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "motaz-tahdir-ayah-inoor",
    reciterKey: "motaz",
    labelFa: "تحذیر — آیه‌به‌آیه",
    labelEn: "Tahdir — verse by verse",
    style: "tahdir",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1007/{surah3}{ayah3}.mp3",
    bitrateKbps: 82,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1007",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "dabbagh-tahdir-ayah-inoor",
    reciterKey: "dabbagh",
    labelFa: "تحذیر — آیه‌به‌آیه",
    labelEn: "Tahdir — verse by verse",
    style: "tahdir",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1010/{surah3}{ayah3}.mp3",
    bitrateKbps: 94,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1010",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "dosari-tartil-ayah-inoor",
    reciterKey: "dosari",
    labelFa: "ترتیل — آیه‌به‌آیه (۷۹ کیلوبیت)",
    labelEn: "Tartil — verse by verse (79 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1011/{surah3}{ayah3}.mp3",
    bitrateKbps: 79,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1011",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "albanna-tartil-ayah-inoor",
    reciterKey: "albanna",
    labelFa: "ترتیل — آیه‌به‌آیه (۷۳ کیلوبیت)",
    labelEn: "Tartil — verse by verse (73 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1012/{surah3}{ayah3}.mp3",
    bitrateKbps: 73,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1012",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "raziei-tartil-ayah-inoor",
    reciterKey: "raziei",
    labelFa: "ترتیل — آیه‌به‌آیه (۶۱ کیلوبیت)",
    labelEn: "Tartil — verse by verse (61 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1017/{surah3}{ayah3}.mp3",
    bitrateKbps: 61,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1017",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "mustafaismail-tahqig-ayah-inoor",
    reciterKey: "mustafaismail",
    labelFa: "تحقیق — آیه‌به‌آیه",
    labelEn: "Tahqig — verse by verse",
    style: "tahqig",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1021/{surah3}{ayah3}.mp3",
    bitrateKbps: 51,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1021",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "husary-muallim-ayah-inoor",
    reciterKey: "husary",
    labelFa: "آموزشی — آیه‌به‌آیه",
    labelEn: "Educational — verse by verse",
    style: "muallim",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1022/{surah3}{ayah3}.mp3",
    bitrateKbps: 36,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1022",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "swaid-muallim-ayah-inoor",
    reciterKey: "swaid",
    labelFa: "آموزشی — آیه‌به‌آیه (۳۷ کیلوبیت)",
    labelEn: "Educational — verse by verse (37 kbps)",
    style: "muallim",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1023/{surah3}{ayah3}.mp3",
    bitrateKbps: 37,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1023",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "foroughi-tartil-ayah-inoor",
    reciterKey: "foroughi",
    labelFa: "ترتیل — آیه‌به‌آیه (۶۲ کیلوبیت)",
    labelEn: "Tartil — verse by verse (62 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1053/{surah3}{ayah3}.mp3",
    bitrateKbps: 62,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1053",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "misbahi-tartil-ayah-inoor",
    reciterKey: "misbahi",
    labelFa: "ترتیل — آیه‌به‌آیه (۵۷ کیلوبیت)",
    labelEn: "Tartil — verse by verse (57 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1054/{surah3}{ayah3}.mp3",
    bitrateKbps: 57,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1054",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "faqih-tartil-ayah-inoor",
    reciterKey: "faqih",
    labelFa: "ترتیل — آیه‌به‌آیه (۵۲ کیلوبیت)",
    labelEn: "Tartil — verse by verse (52 kbps)",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1055/{surah3}{ayah3}.mp3",
    bitrateKbps: 52,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1055",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "ossi-tartil-ayah-inoor",
    reciterKey: "ossi",
    labelFa: "ترتیل — آیه‌به‌آیه",
    labelEn: "Tartil — verse by verse",
    style: "tartil",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1057/{surah3}{ayah3}.mp3",
    bitrateKbps: 64,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1057",
    sourceUrl: "https://quran.inoor.ir/fa/home",
    licenseNote:
      "Verse-by-verse recitation published by the Computerized Research Centre for Islamic Sciences (Noor).",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
];

// --------------------------------------------------------------------------------------------
// Verse-tied media that is not a reciter's tilāwa — the spoken translations (ترجمه‌گویا).
//
// These used to be `unverified` placeholders waiting on a drop-file contract. The archive now
// carries all four verse by verse, so they are seeded `verified` and the bootstrap mirrors them
// through the same engine as recitation. Narrators are the source's own attribution.
// --------------------------------------------------------------------------------------------

export const MEDIA_EDITIONS: readonly MediaEditionSeed[] = [
  {
    key: "ansarian-guya-ayah-mobin",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — انصاریان (آیه‌به‌آیه)",
    labelEn: "Spoken translation — Ansarian (verse by verse)",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/ansarian/{surah3}{ayah3}.mp3`,
    mirrorTemplate:
      `/uploads/recitation/ansarian-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3`,
    fileExtension: "mp3",
    language: "fa",
    textKey: "fa.ansarian",
    narrator:
      "رضا خضرایی و سعید بارانی / Reza Khazraee & Saeed Barani (IranSeda)",
    bitrateKbps: 64,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    licenseNote:
      "Recorded narration of the Ansarian Persian translation, produced by IranSeda.",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "fooladvand-guya-ayah-mobin",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — فولادوند (آیه‌به‌آیه)",
    labelEn: "Spoken translation — Fooladvand (verse by verse)",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Fooladvand_Hedayatfar/{surah3}{ayah3}.mp3`,
    mirrorTemplate:
      `/uploads/recitation/fooladvand-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3`,
    fileExtension: "mp3",
    language: "fa",
    textKey: "fa.fooladvand",
    narrator: "رضا هدایت‌فر / Reza Hedayatfar",
    bitrateKbps: 40,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    licenseNote: "Recorded narration of the Fooladvand Persian translation.",
    verifiedAt: "2026-11-30",
  },
  {
    key: "maleki-guya-ayah-mobin",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — ملکی (آیه‌به‌آیه)",
    labelEn: "Spoken translation — Maleki (verse by verse)",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/maleki/{surah3}{ayah3}.mp3`,
    mirrorTemplate:
      `/uploads/recitation/maleki-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3`,
    fileExtension: "mp3",
    language: "fa",
    textKey: "fa.maleki",
    narrator: "مومیوند / Moomivand (IranSeda)",
    bitrateKbps: 90,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    licenseNote:
      "Recorded narration of the Maleki Persian translation, produced by IranSeda.",
    verifiedAt: "2026-11-30",
    notesFa:
      "متن ملکی هنوز در بستهٔ محتوایی برنامه نیست؛ صدا از همین‌جا پخش می‌شود.",
    notesEn:
      "The Maleki *text* is not in the bundled content yet; the audio is served regardless.",
  },
  {
    key: "makarem-guya-ayah-mobin",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — مکارم شیرازی (آیه‌به‌آیه)",
    labelEn: "Spoken translation — Makarem Shirazi (verse by verse)",
    granularity: "ayah",
    urlTemplate: `${MOBIN}/Makarem_Kabiri/{surah3}{ayah3}.mp3`,
    mirrorTemplate:
      `/uploads/recitation/makarem-guya-ayah-mobin/ayah/{surah3}/{ayah3}.mp3`,
    fileExtension: "mp3",
    language: "fa",
    textKey: "fa.makarem",
    narrator: "محمدرضا کبیری / Mohammadreza Kabiri",
    bitrateKbps: 16,
    totalFiles: 6236,
    availability: "verified",
    sourceName: MOBIN_ATTRIBUTION,
    licenseNote:
      "Recorded narration of the Makarem Shirazi Persian translation.",
    verifiedAt: "2026-11-30",
    notesFa:
      "متن مکارم هنوز در بستهٔ محتوایی برنامه نیست؛ صدا از همین‌جا پخش می‌شود.",
    notesEn:
      "The Makarem *text* is not in the bundled content yet; the audio is served regardless.",
  },
  {
    // No tafsir audio exists on this source (checked 2026-11-30: its registry has nine recitations
    // and four translations, nothing else). This row keeps the original drop-file contract alive for
    // Tafsir-e Guya rather than pretending a source exists.
    key: "tafsir-guya-qaraati-ayah",
    contentType: "tafsir",
    labelFa: "تفسیرگویا — قرائتی (آیه‌به‌آیه)",
    labelEn: "Spoken tafsir — Qara'ati (verse by verse)",
    granularity: "ayah",
    urlTemplate: "/uploads/recitation/tafsir-guya-qaraati-ayah/ayah/{ayah}.mp3",
    fileExtension: "mp3",
    language: "fa",
    textKey: "tafsir-guya",
    narrator: "محمدرضا قرائتی / Mohammadreza Qaraati",
    bitrateKbps: 64,
    totalFiles: 6236,
    availability: "unverified",
    sourceName: "Owner-supplied tafsir audio (drop-file contract)",
    licenseNote: "Recorded verse-by-verse exegesis (Tafsir-e Guya).",
    notesFa:
      "جای‌نگهدار؛ این منبع تفسیر صوتی ندارد. فایل‌ها را بگذارید و verified کنید تا در برنامه فعال شود.",
    notesEn:
      "Placeholder: this source publishes no tafsir audio. Drop the per-ayah mp3s and mark verified to enable it.",
  },
  // Guya (spoken translation) narrations from the same archive. `ResourceId` in the app's
  // `resource_info38.db` names the translation each one speaks, so the textKey below is the source's own
  // mapping rather than a guess. 1009 is deliberately absent: it is Ali Hemmat Moomivand reading the
  // Maleki translation, which is what `maleki-guya-ayah-mobin` already is (the KetabMobin archive credits
  // the same IranSeda recording to «آقای مومیوند»). Seeding it twice would give one textKey two
  // indistinguishable editions.

  {
    key: "makarem-guya-ayah-inoor",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — مکارم (قادرپناه)",
    labelEn: "Spoken translation — Makarem (Qaderpanah)",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1008/{surah3}{ayah3}.mp3",
    mirrorTemplate:
      "/uploads/recitation/makarem-guya-ayah-inoor/ayah/{surah3}/{ayah3}.mp3",
    fileExtension: "mp3",
    language: "fa",
    textKey: "fa.makarem",
    narrator: "اسماعیل قادرپناه / Ismail Qaderpanah",
    bitrateKbps: 57,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1008",
    licenseNote:
      "Recorded narration of a Persian translation, published by the Noor (CRCIS) Quran platform.",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "haddadadel-guya-ayah-inoor",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — حداد عادل",
    labelEn: "Spoken translation — Haddad Adel",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1013/{surah3}{ayah3}.mp3",
    mirrorTemplate:
      "/uploads/recitation/haddadadel-guya-ayah-inoor/ayah/{surah3}/{ayah3}.mp3",
    fileExtension: "mp3",
    language: "fa",
    textKey: "fa.haddadadel",
    narrator: "غلامعلی حداد عادل / Haddad Adel",
    bitrateKbps: 54,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1013",
    licenseNote:
      "Recorded narration of a Persian translation, published by the Noor (CRCIS) Quran platform.",
    verifiedAt: "2026-11-30",
    isDefault: false,
  },
  {
    key: "pickthall-guya-ayah-inoor",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — پیکتال (انگلیسی)",
    labelEn: "Spoken translation — Pickthall (English)",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1016/{surah3}{ayah3}.mp3",
    mirrorTemplate:
      "/uploads/recitation/pickthall-guya-ayah-inoor/ayah/{surah3}/{ayah3}.mp3",
    fileExtension: "mp3",
    language: "en",
    textKey: "en.pickthall",
    narrator: "نعیم سلطان / Naeem Sultan",
    bitrateKbps: 59,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1016",
    licenseNote:
      "Recorded narration of a Persian translation, published by the Noor (CRCIS) Quran platform.",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "riaei-guya-ayah-inoor",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — ریاعی (رضوی)",
    labelEn: "Spoken translation — Riaei (Razavi)",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1018/{surah3}{ayah3}.mp3",
    mirrorTemplate:
      "/uploads/recitation/riaei-guya-ayah-inoor/ayah/{surah3}/{ayah3}.mp3",
    fileExtension: "mp3",
    language: "fa",
    textKey: "fa.riaei",
    narrator: "بهروز رضوی / Behrouz Razavi",
    bitrateKbps: 44,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1018",
    licenseNote:
      "Recorded narration of a Persian translation, published by the Noor (CRCIS) Quran platform.",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
  {
    key: "ghadri-guya-ayah-inoor",
    contentType: "translation",
    labelFa: "ترجمه‌گویا — چلیک (ترکی)",
    labelEn: "Spoken translation — Chilik (Turkish)",
    granularity: "ayah",
    urlTemplate:
      "https://apiquran.inoor.ir/File/Sound/Recitation/1052/{surah3}{ayah3}.mp3",
    mirrorTemplate:
      "/uploads/recitation/ghadri-guya-ayah-inoor/ayah/{surah3}/{ayah3}.mp3",
    fileExtension: "mp3",
    language: "tr",
    textKey: "tr.ghadri",
    narrator: "قدری چلیک / Ghadri Chilik",
    bitrateKbps: 42,
    totalFiles: 6236,
    availability: "verified",
    sourceName: "Inoor Quran / CRCIS (apiquran.inoor.ir), recitor 1052",
    licenseNote:
      "Recorded narration of a Persian translation, published by the Noor (CRCIS) Quran platform.",
    verifiedAt: "2026-11-30",
    isDefault: true,
  },
];

/**
 * Ordered upstream fallbacks per edition key — plan 04.
 *
 * When this backend cannot serve a file, the app walks `mirrorTemplate` → `urlTemplate` → this list.
 * Three rules, all pinned by `sources_test.ts`:
 *
 * 1. **Never a `/uploads/` path.** Falling back to the origin that just failed is not a fallback.
 * 2. **Never the edition's own `urlTemplate`.** That is already step two of the chain; repeating it
 *    here would burn a request on a known-dead URL.
 * 3. **Only a genuine cross-archive overlap, and only a substitutable performance.** Sudais is not on
 *    the KetabMobin archive and Jafarpour is not on Inoor, so they get an empty chain — a 404 ladder
 *    makes the working source look broken.
 *
 * **Which styles may substitute.** `tartil` and `murattal` are the same measured recitation under
 * two archive conventions — Inoor labels everything non-mujawwad "Tartil", AlQuran Cloud labels it
 * "murattal" — so they chain to each other. `mujawwad`, `tahqig`, `tahdir` and `muallim` are
 * genuinely different performances (Minshawi's tahqig is roughly 60 h of the mushaf against 35 h of
 * his tartil), and substituting one for another would play the listener a recitation they did not ask
 * for. Those editions therefore get no cross-style fallback even for the same reciter.
 *
 * Guya is judged by translation, not by narrator: Qaderpanah's Makarem may stand in for Kabiri's,
 * because what the listener is missing is the meaning of the verse.
 *
 * **Every entry must be verse-addressed.** The client fills these with the same placeholder set as
 * `urlTemplate` and drops any template that still contains a `{` afterwards — so a `{juz}` or `{surah}`
 * form here would silently vanish from the chain rather than fail loudly. Keep them per-ayah.
 */
export const FALLBACK_TEMPLATES: Readonly<Record<string, readonly string[]>> =
  (() => {
    const cdn = (bitrate: number, slug: string) =>
      `https://cdn.islamic.network/quran/audio/${bitrate}/ar.${slug}/{ayah}.mp3`;
    const mobin = (dir: string) => `${MOBIN}/${dir}/{surah3}{ayah3}.mp3`;
    const inoor = (id: number) =>
      `${INOOR}/${String(id).padStart(4, "0")}/{surah3}{ayah3}.mp3`;

    return {
      // ---- Parhizgar: CDN murattal · KetabMobin murattal · Inoor tartil (id 30) ----------------
      "parhizgar-murattal-ayah-48": [mobin("Parhizgar"), inoor(30)],
      "parhizgar-murattal-ayah-mobin": [cdn(48, "parhizgar"), inoor(30)],
      "parhizgar-tartil-ayah-inoor": [mobin("Parhizgar"), cdn(48, "parhizgar")],

      // ---- Husary: CDN murattal · KetabMobin murattal · Inoor tartil (id 22) -------------------
      // His Inoor tahqig (10) and muallim (1022) are deliberately left out of every chain.
      "husary-murattal-ayah-128": [mobin("Husary"), inoor(22)],
      "husary-murattal-ayah-mobin": [cdn(128, "husary"), inoor(22)],
      "husary-tartil-ayah-inoor": [mobin("Husary"), cdn(128, "husary")],

      // ---- Minshawi: CDN murattal · KetabMobin murattal · Inoor tartil (id 26) -----------------
      // The Inoor tahqig (2) and the KetabMobin mujawwad are separate performances, not fallbacks.
      "minshawi-murattal-ayah-128": [mobin("Minshawy_Murattal"), inoor(26)],
      "minshawi-murattal-ayah-mobin": [cdn(128, "minshawi"), inoor(26)],
      "minshawi-tartil-ayah-inoor": [
        mobin("Minshawy_Murattal"),
        cdn(128, "minshawi"),
      ],

      // ---- One cross-archive partner each ------------------------------------------------------
      // al-Ghamidi: KetabMobin publishes only «غامدی»; Inoor only سعد الغامدی. Almost certainly the
      // same man, but neither source says so, so the chain is the only place that commitment lives.
      "alghamadi-murattal-ayah-mobin": [inoor(7)],
      "alghamadi-tartil-ayah-inoor": [mobin("Ghamadi")],
      "abdulbasit-murattal-ayah-mobin": [inoor(20)],
      "abdulbasit-tartil-ayah-inoor": [mobin("Abdulbasit")],
      "almuiqly-murattal-ayah-mobin": [inoor(1006)],
      "almuiqly-tartil-ayah-inoor": [mobin("AlMuiqly")],

      // ---- Guya, matched by translation ------------------------------------------------------
      "makarem-guya-ayah-mobin": [inoor(1008)],
      "makarem-guya-ayah-inoor": [mobin("Makarem_Kabiri")],
    };
  })();

/**
 * Editions removed from the catalogue by the seed, not merely hidden.
 *
 * The owner's scope for plan 02 is the verse-by-verse section only. A juz or surah row that the
 * bootstrap will never fill is worse than no row: the app offers it, the manifest builds, and the
 * download fails. Deleting on seed is what makes an existing database converge to the new shape.
 */
export const RETIRED_RECITATION_EDITIONS: readonly string[] = [
  // juz-granularity tartil of Shakernejad (meshkatsound) — **retired**: he is published verse by
  // verse by Inoor, and `shakernejad-murattal-ayah-1014` is the only edition of him that is kept.
  // Do not reintroduce a juz edition for him.
  "shakernejad-tartil-juz-24",
  // surah-granularity murattal of Minshawi (mp3quran). `minshawi-murattal-ayah-128` is kept.
  "minshawi-murattal-surah-128",
];

/** Superseded media placeholders, deleted by the seed once their real source lands. */
export const RETIRED_MEDIA_EDITIONS: readonly string[] = [
  // The `fa.ansarian` guya placeholder. `ansarian-guya-ayah-mobin` is the real thing; leaving both
  // would make `chooseMediaEdition("translation","fa.ansarian")` a coin flip.
  "tarjomeh-guya-ansarian-ayah",
];

/**
 * Measured mean bytes per ayah, per edition key — **tooling data, not a model field**.
 *
 * `deno task bootstrap --dry-run` uses it to answer the only question that matters before a 25 GB
 * pull on a VPS: *will this fit on my disk?* The numbers are the mean `content-length` of 40 randomly
 * chosen ayahs per source, sampled on 2026-11-30 — rounded to kilobytes, because a sample of 40 does
 * not earn byte precision. Storing this on `recitationEdition` would mean a new column, a regenerated
 * declaration and a client field nothing renders, so it lives beside the table it measures.
 *
 * Absent for the editions this plan did not sample (the AlQuran Cloud and Inoor ones); the CLI then
 * says "unknown" instead of inventing a figure.
 */
export const ESTIMATED_BYTES_PER_AYAH: Readonly<Record<string, number>> = {
  "jafarpour-murattal-ayah-mobin": 321_000,
  "motaz-murattal-ayah-mobin": 48_000,
  "alghamadi-murattal-ayah-mobin": 86_000,
  "abdulbasit-murattal-ayah-mobin": 1_003_000,
  "almuiqly-murattal-ayah-mobin": 238_000,
  "minshawi-mujawwad-ayah-mobin": 1_012_000,
  "parhizgar-murattal-ayah-mobin": 114_000,
  "husary-murattal-ayah-mobin": 462_000,
  "minshawi-murattal-ayah-mobin": 315_000,
  "ansarian-guya-ayah-mobin": 186_000,
  "fooladvand-guya-ayah-mobin": 88_000,
  "maleki-guya-ayah-mobin": 194_000,
  "makarem-guya-ayah-mobin": 44_000,
  // --- plan 03: Inoor / CRCIS, computed from the app's own SurahRecitationProperties ---
  "sudais-tartil-ayah-inoor": 60952,
  "minshawi-tahqig-ayah-inoor": 161733,
  "mansouri-tahqig-ayah-inoor": 282668,
  "abdulbasit-tahqig-ayah-inoor": 150011,
  "alghamadi-tartil-ayah-inoor": 249971,
  "hudhayfi-tartil-ayah-inoor": 252244,
  "dabbagh-tartil-ayah-inoor": 78693,
  "husary-tahqig-ayah-inoor": 112332,
  "shatiri-tahdir-ayah-inoor": 122927,
  "shatiri-tartil-ayah-inoor": 225351,
  "shahhat-tartil-ayah-inoor": 227666,
  "ayyoub-tartil-ayah-inoor": 220298,
  "matroud-tartil-ayah-inoor": 77909,
  "shuraym-tartil-ayah-inoor": 178666,
  "abdulbasit-tartil-ayah-inoor": 275255,
  "husary-tartil-ayah-inoor": 237734,
  "jibreel-tartil-ayah-inoor": 84582,
  "emamjomeh-tartil-ayah-inoor": 99225,
  "minshawi-tartil-ayah-inoor": 288089,
  "mustafaismail-tartil-ayah-inoor": 196037,
  "parhizgar-tartil-ayah-inoor": 164316,
  "saeidian-tartil-ayah-inoor": 171127,
  "almuiqly-tartil-ayah-inoor": 150795,
  "motaz-tahdir-ayah-inoor": 99861,
  "dabbagh-tahdir-ayah-inoor": 120495,
  "dosari-tartil-ayah-inoor": 149821,
  "albanna-tartil-ayah-inoor": 140834,
  "raziei-tartil-ayah-inoor": 126568,
  "mustafaismail-tahqig-ayah-inoor": 236374,
  "husary-muallim-ayah-inoor": 124959,
  "swaid-muallim-ayah-inoor": 109592,
  "foroughi-tartil-ayah-inoor": 133482,
  "misbahi-tartil-ayah-inoor": 95075,
  "faqih-tartil-ayah-inoor": 84013,
  "makarem-guya-ayah-inoor": 117383,
  "haddadadel-guya-ayah-inoor": 102755,
  "pickthall-guya-ayah-inoor": 70598,
  "riaei-guya-ayah-inoor": 82955,
  "ghadri-guya-ayah-inoor": 65042,
};
