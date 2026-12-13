package ir.hawraa.quran.ui.screens.guide

/**
 * The app guide: every page, every tool, in the reader's own language.
 *
 * This is the guide's **first** topic and the only one that is a manual rather than a reference.
 * The symbols chapter explains what a waqf mark means; this chapter explains the app — what each
 * destination is for, how a recitation preset is put together, and what every rule and ornament on
 * the mushaf page is doing there.
 *
 * Two rules shape it:
 *
 *  - **The picture is part of the sentence.** A [GuideShot] is a real capture of the shipped screen
 *    in the same locale the reader is in, not an illustration. The assets live in
 *    `assets/guide/<lang>/<key>.webp`; `GuideAssetsTest` regenerates them from the screenshot suite
 *    and `GuideAppContentTest` fails if a shot is referenced that has no file in all three
 *    languages.
 *  - **Nothing is promised that does not exist.** The glossary row is documented as «به‌زودی»
 *    because that is what it says, and the four unfinished guide topics are not described here at
 *    all.
 *
 * The copy is kept as `LocalizedText(ar, en, fa)` triples for the same reason the symbols chapter
 * does it: the three versions of one paragraph sit together, so a reviewer can see what each
 * language actually claims without opening three files.
 */
data class GuideShot(
    /** File stem under `assets/guide/<lang>/`; also the screenshot's own name. */
    val key: String,
    val caption: LocalizedText,
)

data class GuideAppItem(
    val title: LocalizedText,
    val body: LocalizedText,
    /** Short second-level facts. A list, not prose: these are the things a reader scans for. */
    val bullets: List<LocalizedText> = emptyList(),
    val shot: GuideShot? = null,
)

data class GuideAppCategory(
    val key: String,
    val icon: String,
    val title: LocalizedText,
    val intro: LocalizedText,
    val items: List<GuideAppItem>,
)

object GuideAppContent {

    val title = LocalizedText(
        ar = "دليل التطبيق",
        en = "App guide",
        fa = "راهنمای برنامه",
    )

    val subtitle = LocalizedText(
        ar = "كل صفحة وكل أداة في التطبيق، بالصورة والشرح — من الغلاف إلى التفاصيل الصغيرة على صفحة المصحف.",
        en = "Every page and every tool in the app, pictured and explained — from the front door to the smallest mark on the mushaf page.",
        fa = "هر صفحه و هر ابزار برنامه، با تصویر و توضیح — از درِ ورودی تا کوچک‌ترین نشانه روی صفحهٔ مصحف.",
    )

    /** The chapters, in the order a reader meets the app. Declared last: it reads the chapters. */
    val categories: List<GuideAppCategory>
        get() = listOf(
            gettingStarted,
            quranPage,
            presets,
            movingAround,
            history,
            audioAndDownloads,
            settings,
        )

    /** Every shot the chapter shows, deduplicated — the asset check walks this list. */
    val shots: List<GuideShot>
        get() = categories
            .flatMap { category -> category.items }
            .mapNotNull { it.shot }
            .distinctBy { it.key }

    // ── 1. Getting started ────────────────────────────────────────────────────────────────

    private val gettingStarted = GuideAppCategory(
        key = "start",
        icon = "home",
        title = LocalizedText(
            ar = "البداية",
            en = "Getting started",
            fa = "شروع",
        ),
        intro = LocalizedText(
            ar = "أربع وجهات، وباب واحد إلى كل واحدة. التطبيق مبني حول القراءة، لا حول القوائم.",
            en = "Four destinations, one door into each. The app is built around reading, not around menus.",
            fa = "چهار مقصد، و یک در به هر کدام. برنامه گردِ خواندن ساخته شده، نه گردِ فهرست‌ها.",
        ),
        items = listOf(
            GuideAppItem(
                title = LocalizedText(ar = "الرئيسية", en = "Home", fa = "خانه"),
                body = LocalizedText(
                    ar = "الرئيسية هي الباب، لا لوحة إحصاءات. في الأعلى الترويسة: اسم الصفحة وزرّ الإعدادات. تحتها زرّ الدليل، ثم شعار التطبيق «حوراء» بزخرفته الذهبية، ثم خط «متابعة» الذي يفتح أنماطك.",
                    en = "Home is the front door, not a dashboard. The header names the page and holds Settings; the guide sits just under it; then the mark — «حوراء» under its gold headpiece — with room around it; then the «Continue» rule, which opens your presets.",
                    fa = "خانه درِ ورودی برنامه است، نه داشبورد. سرصفحه نام صفحه و تنظیمات را دارد، دکمهٔ راهنما درست زیر آن است، و نشان برنامه — «حوراء» با سرلوحهٔ طلاکوب — با فاصله و آرامش در میان صفحه می‌آید؛ سپس خط «ادامه» که الگوهای شما را باز می‌کند.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "كل بطاقة نمط تحمل آخر آية أو آيتين بلغتها به؛ اضغط الآية لتفتح سجلّ تلك الجلسة وتكمل من هناك.",
                        en = "Each preset card carries the last one or two verses you reached with it; tap a verse to open that sitting's record and resume from there.",
                        fa = "هر کارت الگو، آخرین یک یا دو آیه‌ای را دارد که با آن خوانده‌اید؛ با زدن آیه، کارنامهٔ همان نشست باز می‌شود و از همان‌جا ادامه می‌دهید.",
                    ),
                    LocalizedText(
                        ar = "«آية اليوم» آية واحدة لليوم كلّه، ولا تُختار لها آية سجدة واجبة أبدًا.",
                        en = "«Verse of the day» is one verse for the whole day, and a prostration verse is never chosen.",
                        fa = "«آیهٔ روز» یک آیه برای تمام روز است و آیهٔ سجدهٔ واجب هرگز انتخاب نمی‌شود.",
                    ),
                    LocalizedText(
                        ar = "صفّ «المعجم» يفتح صفحة تقول «قريبًا» بصراحة، ولا يدّعي محتوى غير موجود.",
                        en = "The glossary row opens a page that says «coming soon» plainly, and claims no content that does not exist.",
                        fa = "ردیف «واژه‌نامه» صفحه‌ای را باز می‌کند که صادقانه «به‌زودی» می‌گوید و محتوایی را که نیست ادعا نمی‌کند.",
                    ),
                ),
                shot = GuideShot(
                    key = "home",
                    caption = LocalizedText(
                        ar = "الرئيسية: الشعار في الوسط، وخطّ «متابعة»، ثم بطاقات الأنماط.",
                        en = "Home: the mark in the middle, the «Continue» rule, then the preset cards.",
                        fa = "خانه: نشان در میانه، خط «ادامه»، و سپس کارت‌های الگو.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الشريط السفلي", en = "The dock", fa = "نوار پایین"),
                body = LocalizedText(
                    ar = "أربع وجهات بترتيب القراءة: الرئيسية، القراءة، السجل، الإعدادات. وعندما يعمل الصوت يجلس صفّ المشغّل فوق الشريط، وسحبُه يفتح المشغّل الكامل.",
                    en = "Four destinations in reading order: Home, Read, History, Settings. While audio plays, the player row sits above the dock, and pulling it opens the full player.",
                    fa = "چهار مقصد در ترتیب خواندن: خانه، خواندن، تاریخچه، تنظیمات. وقتی صدا پخش می‌شود، ردیف پخش‌کننده بالای نوار می‌نشیند و کشیدنش پخش‌کنندهٔ کامل را باز می‌کند.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الدليل", en = "The guide", fa = "راهنما"),
                body = LocalizedText(
                    ar = "هذه الصفحة نفسها. تُفتح من زرّ «؟» تحت الترويسة في الرئيسية، ومن قسم الدليل في الإعدادات. لغة الدليل هي لغة التطبيق: لا مفتاح لغة ثانٍ هنا.",
                    en = "This page. It opens from the «?» bubble under Home's header and from the guide section in Settings. Its language is the app's language: there is no second language control here.",
                    fa = "همین صفحه. از دکمهٔ «؟» زیر سرصفحهٔ خانه و از بخش راهنما در تنظیمات باز می‌شود. زبانش زبان برنامه است؛ کلید زبان جدا ندارد.",
                ),
            ),
        ),
    )

    // ── 2. The Quran page ────────────────────────────────────────────────────────────────

    private val quranPage = GuideAppCategory(
        key = "page",
        icon = "book",
        title = LocalizedText(ar = "صفحة القرآن", en = "The Quran page", fa = "صفحهٔ قرآن"),
        intro = LocalizedText(
            ar = "كل خطّ وكل زخرفة على صفحة المصحف، ولماذا هي هناك. لا شيء منها للزينة وحدها.",
            en = "Every rule and every ornament on the mushaf page, and why it is there. None of it is decoration for its own sake.",
            fa = "هر خط و هر آرایه‌ای روی صفحهٔ مصحف، و دلیلِ بودنش. هیچ‌کدام فقط تزیین نیست.",
        ),
        items = listOf(
            GuideAppItem(
                title = LocalizedText(ar = "الصفحة", en = "The page", fa = "صفحه"),
                body = LocalizedText(
                    ar = "المصحف طومار متّصل: لا تقليب صفحات، ولا شريط تنقّل. الصفحة المعتمة تأخذ العرض كلّه، والنصّ يمشي تحت الترويسة الزجاجية العائمة. وحول الصفحة إطار جدول مزدوج ثابت.",
                    en = "The mushaf is one continuous scroll: no page turning, no navigation bar. The opaque page takes the full width and the text runs under the floating glass header. A fixed double jadval frame wraps the page.",
                    fa = "مصحف یک طومار پیوسته است: نه ورق زدن، نه نوار صفحه. صفحهٔ مات تمام عرض را می‌گیرد و متن زیر سرصفحهٔ شیشه‌ای شناور می‌رود. دور صفحه یک جفت جدول ثابت است.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "لا يُرسم نصّ قرآني على الزجاج أبدًا: النصّ دائمًا على ورق معتم.",
                        en = "Scripture is never painted on glass: the text always sits on opaque paper.",
                        fa = "هیچ نوشتار قرآنی روی شیشه نمی‌نشیند: متن همیشه روی کاغذ مات است.",
                    ),
                    LocalizedText(
                        ar = "حجم الخطّ وارتفاع السطر من «التنسيق»؛ الخطّ نفسه من الإعدادات ← العرض.",
                        en = "Type size and line height come from Layout; the face itself from Settings → Appearance.",
                        fa = "اندازهٔ قلم و ارتفاع سطر از «چیدمان»؛ خودِ قلم از تنظیمات ← نمایش.",
                    ),
                ),
                shot = GuideShot(
                    key = "reader",
                    caption = LocalizedText(
                        ar = "صفحة المصحف: الجدول، عنوان السورة، وخطوط الطبقات.",
                        en = "The mushaf page: the frame, the surah cartouche, and the layer rules.",
                        fa = "صفحهٔ مصحف: جدول، کتیبهٔ سوره، و خط‌های لایه.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "عنوان السورة", en = "The surah heading", fa = "سرلوحهٔ سوره"),
                body = LocalizedText(
                    ar = "بداية كل سورة كتيبة تذهيب، لا شريط ملوّن: اسم السورة ورقمها ومكان نزولها. ولا تُوضع لوحة سورة عند حدود الصفحات، لأن الحدّ ليس بداية سورة.",
                    en = "Each surah opens on a tazhib cartouche, not a tinted band: the name, its number and where it was revealed. No surah plate is ever drawn at a page boundary, because a boundary is not a beginning.",
                    fa = "سرآغاز هر سوره یک کتیبهٔ تذهیب است، نه نواری رنگی: نام سوره، شماره و مکی یا مدنی بودنش. هیچ لوح سوره‌ای روی مرز صفحه‌ها کشیده نمی‌شود، چون مرز، آغاز سوره نیست.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "خطّ الطبقة", en = "The layer rule", fa = "خط لایه"),
                body = LocalizedText(
                    ar = "فوق كل طبقة خطّ يبدأ بشمسة وينتهي ببته، ويحمل اسم تلك الطبقة في آخر السطر — لأن الاسم يجب أن يقف مع النصّ الذي يسمّيه، لا في هامش مُدار.",
                    en = "Above every layer a rule starts at a khatam and ends at a boteh, carrying that layer's name at the end of the line — the name must stand with the text it names, not in a rotated margin strip.",
                    fa = "بالای هر لایه، خطی از یک شمسه آغاز می‌شود و به یک بته می‌رسد و نام همان لایه را در انتهای خط با خود دارد — نام باید کنار متنی بایستد که نامش را می‌برد، نه در حاشیه‌ای چرخیده.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "ختمُ الطبع بجانب الاسم يقرأ تلك الطبقة وحدها.",
                        en = "The play seal beside the name hears that layer alone.",
                        fa = "مُهر پخش کنار نام، فقط همان لایه را می‌خواند.",
                    ),
                    LocalizedText(
                        ar = "الاسم مُحاذٍ لنصّه، لأن الاثنين يأخذان الهامش نفسه.",
                        en = "The label is aligned with its own text, because both take the same padding.",
                        fa = "نام با متن زیرینش هم‌تراز است، چون هر دو یک حاشیه دارند.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الحدود", en = "Boundaries", fa = "مرزها"),
                body = LocalizedText(
                    ar = "حدود الصفحة والجزء والحزب: خطّ بعرض الصفحة، وبرچسبه مُثبَّت فوق خطّي شعر مزدوجين داخل كتيبة مدبّبة — الشكل الذي تكتب به المخطوطات الفارسية عنوانًا.",
                    en = "Page, juz and hizb boundaries are full-width rules whose label sits centred on a double hairline inside a pointed cartouche — the form a Persian manuscript sets a heading in.",
                    fa = "مرز صفحه، جزء و حزب: خطی تمام‌عرض که برچسبش روی یک جفت موی‌خط، داخل یک کتیبهٔ نوک‌تیز، وسط‌چین نشسته است — همان شکلی که نسخه‌های فارسی عنوان را در آن می‌نویسند.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "رأس السهم المرسوم على الخطّ يدلّ على الجهة التي يستمرّ إليها القراءة.",
                        en = "The chevron head drawn on the rule points the way the reading carries on.",
                        fa = "سر پیکانی که روی خط کشیده می‌شود، سمتی را نشان می‌دهد که خواندن ادامه دارد.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "خطّ الآية", en = "The ayah rule", fa = "خط آیه"),
                body = LocalizedText(
                    ar = "تُختم كل آية بخطّ يحمل رقمها (ماهي) وختم التشغيل، أفقيًّا في آخر السطر. الرقم يبقى عند حافة النهاية في كل اللغات، لأن موضعه من النصّ لا من الواجهة.",
                    en = "Every verse closes on a rule carrying its number (the Mahi mark) and a play seal, set horizontally at the end of the line. The number stays at the block's end edge in every locale, because its place belongs to the text, not to the chrome.",
                    fa = "هر آیه با خطی بسته می‌شود که شمارهٔ آیه (ماهی) و مُهر پخش را افقی در انتهای سطر دارد. شماره در هر زبانی در لبهٔ پایانی می‌ماند، چون جایش از متن می‌آید نه از رابط.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الزخرفة", en = "Ornament", fa = "تذهیب"),
                body = LocalizedText(
                    ar = "الشمسة والبته واللوزي: كلّها بالذهب وخطّ الشعر. الذهب في هذا التطبيق هو «قلم المذهّب»، ولا يكون تفاعليًّا أبدًا — ما يلمع ليس زرًّا.",
                    en = "Khatam, boteh and diamond are drawn in gold and hairline only. Gold here is the illuminator's hand and is never interactive — what glitters is not a button.",
                    fa = "شمسه، بته و لوزی، همه با طلا و موی‌خط کشیده می‌شوند. طلا در این برنامه «قلم تذهیب‌گر» است و هرگز تعاملی نیست — هرچه می‌درخشد دکمه نیست.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الترويسة العائمة", en = "The floating header", fa = "سرصفحهٔ شناور"),
                body = LocalizedText(
                    ar = "الترويسة تسمّي ما تراه الآن — صفحة أو جزءًا أو حزبًا — وتتغيّر مع مرورك. وفيها إجراﺀان فقط: الانتقال السريع، والتنسيق. لا إعدادات ولا مشغّل هنا.",
                    en = "The header names what you are looking at now — page, juz or hizb — and follows you as you scroll. It carries exactly two actions: quick move and layout. No settings, no player.",
                    fa = "سرصفحه نام آن چیزی را می‌گوید که همین حالا می‌بینید — صفحه، جزء یا حزب — و با شما جلو می‌آید. دو کار دارد و نه بیشتر: انتقال سریع و چیدمان. نه تنظیمات، نه پخش‌کننده.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الخطوط", en = "The faces", fa = "قلم‌ها"),
                body = LocalizedText(
                    ar = "ستّة خطوط عثمانية مرفقة بالتطبيق، كلّها بوزن واحد — لذلك لا يوجد تحكّم في سماكة الحرف. اختر الخطّ من الإعدادات ← العرض، والقياس من التنسيق.",
                    en = "Six Uthmani faces ship with the app, all single-weight — which is why there is no letter-weight control. Pick the face in Settings → Appearance, the size in Layout.",
                    fa = "شش قلم عثمانی همراه برنامه است و همه یک‌وزن‌اند — به همین دلیل کنترل ضخامت حرف وجود ندارد. قلم را از تنظیمات ← نمایش، و اندازه را از چیدمان انتخاب کنید.",
                ),
            ),
        ),
    )

    // ── 3. Recitation presets ───────────────────────────────────────────────────────────

    private val presets = GuideAppCategory(
        key = "presets",
        icon = "presetAuto",
        title = LocalizedText(ar = "أنماط التلاوة", en = "Recitation presets", fa = "الگوهای تلاوت"),
        intro = LocalizedText(
            ar = "النمط جوابٌ محفوظ لسؤال واحد: بأيّ صوت، وبأيّ سرعة، وبأيّ ترتيب أقرأ؟ — حتى لا تختار ذلك كل مرّة.",
            en = "A preset is a saved answer to one question — with which voice, at what pace, in what order? — so you do not answer it again every time.",
            fa = "الگو، پاسخِ ذخیره‌شدهٔ یک پرسش است: با چه صدایی، با چه سرعتی، با چه ترتیبی بخوانم؟ — تا هر بار از نو پاسخش ندهید.",
        ),
        items = listOf(
            GuideAppItem(
                title = LocalizedText(ar = "ما هو النمط", en = "What a preset is", fa = "الگو چیست"),
                body = LocalizedText(
                    ar = "النمط «وصفة قراءة»: القارئ، السرعة، الخلفية الصوتية، مستوى الصوت، منحنى تحسين الصوت، وما تعرضه الصفحة. تجدها في الإعدادات ← أنماط التلاوة، ومع كل نمط مقدار ما قرأته به.",
                    en = "A preset is a recitation recipe: the reciter, the pace, the ambient bed, the volume, the enhancer curve, and what the page shows. They live in Settings → Recitation presets, each with the amount of the book you have read with it.",
                    fa = "الگو یک «دستور خواندن» است: قاری، سرعت، بستر صوتی، بلندی صدا، منحنی بهبود صدا، و اینکه صفحه چه نشان دهد. جای‌شان تنظیمات ← الگوهای تلاوت است، و با هر الگو مقدار خوانده‌شده با آن هم دیده می‌شود.",
                ),
                shot = GuideShot(
                    key = "presets",
                    caption = LocalizedText(
                        ar = "قائمة الأنماط: كل صفّ يصف وصفته ومقدار ما قرأته به.",
                        en = "The preset list: each row states its recipe and how much of the book it covers.",
                        fa = "فهرست الگوها: هر ردیف دستور خود و مقدار پوشش‌اش را می‌گوید.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "وضعان", en = "Two modes", fa = "دو حالت"),
                body = LocalizedText(
                    ar = "النمط التلقائي يمشي وحده: آية، ترجمة، تفسير، ثم الآية التالية. والنمط اليدوي ينتظرك: جلسة بشريط، تتحرّك بإصبعك، وزرّ تعليم يسجّل ما قرأته.",
                    en = "An automatic preset walks by itself: verse, translation, tafsir, then the next verse. A manual one waits for you: a session with a bar, moved by your finger, and a mark button that records what you recited.",
                    fa = "الگوی خودکار خودش پیش می‌رود: آیه، ترجمه، تفسیر، و بعد آیهٔ بعد. الگوی دستی منتظر شما می‌ماند: نشستی با یک نوار، حرکت با انگشت، و دکمهٔ نشان‌گذاری که آنچه خوانده‌اید را ثبت می‌کند.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "تلقائي = تشغيل متّصل بوصفة؛ يدوي = جلسة تقودها أنت.",
                        en = "Automatic = continuous playback from a recipe; manual = a session you steer.",
                        fa = "خودکار = پخش پیوسته با یک دستور؛ دستی = نشستی که شما هدایتش می‌کنید.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الحقول", en = "The fields", fa = "فیلدها"),
                body = LocalizedText(
                    ar = "للحالتين نصفٌ مشترك: الاسم، الملاحظة، الوضع، الصوت (القارئ)، السرعة، الخلفية الصوتية، مستوى الصوت ومنحنى التحسين. والاختلاف يبدأ حيث يحتاج التلقائي «وصفة» ويحتاج اليدوي «تنسيقًا».",
                    en = "Both modes share one half: name, note, mode, voice (reciter), speed, ambient bed, volume and enhancer curve. They part where the automatic one needs a recipe and the manual one needs an arrangement.",
                    fa = "هر دو حالت یک نیمهٔ مشترک دارند: نام، یادداشت، حالت، صدا (قاری)، سرعت، بستر صوتی، بلندی صدا و منحنی بهبود. تفاوت از آنجا شروع می‌شود که خودکار «دستور» می‌خواهد و دستی «چیدمان».",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "وصفة التلقائي تُبنى من خطوات: آية، ترجمة، تفسير — بأيّ ترتيب شئت.",
                        en = "An automatic recipe is built from steps: verse, translation, tafsir — in whatever order you want.",
                        fa = "دستور خودکار از گام‌ها ساخته می‌شود: آیه، ترجمه، تفسیر — به هر ترتیبی که بخواهید.",
                    ),
                    LocalizedText(
                        ar = "تنسيق اليدوي هو الطبقات التي تعرضها الصفحة.",
                        en = "A manual arrangement is the set of layers the page shows.",
                        fa = "چیدمان دستی، همان لایه‌هایی است که صفحه نشان می‌دهد.",
                    ),
                ),
                shot = GuideShot(
                    key = "preset_editor",
                    caption = LocalizedText(
                        ar = "محرّر النمط: الحقول المشتركة أوّلًا، ثم خطوات الوصفة.",
                        en = "The preset editor: the shared fields first, then the recipe steps.",
                        fa = "ویرایشگر الگو: اول فیلدهای مشترک، بعد گام‌های دستور.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الأنماط الأخيرة", en = "Recent presets", fa = "الگوهای اخیر"),
                body = LocalizedText(
                    ar = "تعرض الإعدادات أحدث ثلاثة أنماط، مع إمكانية الإضافة في المكان نفسه، ورابط إلى صفحة الأنماط الكاملة. الغرض أن تصل إلى نمطك المعتاد دون مغادرة الإعدادات.",
                    en = "Settings shows the three most recent presets, with an in-place add sheet and a link to the full presets page — so the one you use most is reachable without leaving Settings.",
                    fa = "تنظیمات سه الگوی آخر را نشان می‌دهد، با امکان افزودن در همان‌جا و پیوندی به صفحهٔ کامل الگوها — تا الگوی همیشگی‌تان را بدون ترک تنظیمات بردارید.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "في صفحة القراءة", en = "In the reader", fa = "در صفحهٔ خواندن"),
                body = LocalizedText(
                    ar = "تختار النمط من صندوق الإجراءات. النمط اليدوي يفتح جلسة بشريط؛ وزرّ التعليم يسجّل الآيات التي قطعتها، فتظهر في السجل.",
                    en = "You pick the preset from the action box. A manual preset opens a session with a bar; the mark button records the verses you covered, and they appear in History.",
                    fa = "الگو را از جعبهٔ کارها انتخاب می‌کنید. الگوی دستی نشستی با نوار باز می‌کند؛ دکمهٔ نشان‌گذاری آیه‌هایی را که پشت سر گذاشته‌اید ثبت می‌کند و در تاریخچه می‌آید.",
                ),
            ),
        ),
    )

    // ── 4. Moving through the book ───────────────────────────────────────────────────────

    private val movingAround = GuideAppCategory(
        key = "move",
        icon = "quickMove",
        title = LocalizedText(ar = "التنقّل في المصحف", en = "Moving through the book", fa = "حرکت در مصحف"),
        intro = LocalizedText(
            ar = "الكتاب كلّه على خريطة واحدة، والوصول إلى آية بعينها بكتابة ما تعرفه عنها.",
            en = "The whole book on one map, and a way to any verse by writing what you already know about it.",
            fa = "تمام کتاب روی یک نقشه، و راهی به هر آیه با نوشتن آنچه از آن می‌دانید.",
        ),
        items = listOf(
            GuideAppItem(
                title = LocalizedText(ar = "الأطلس", en = "The atlas", fa = "اطلس"),
                body = LocalizedText(
                    ar = "خريطة للكتاب لا قائمة اختيار: ثلاث شرائط بمقياس واحد (السور، الأجزاء، الأحزاب)، ومسطرة صفحات بإبرة ماسية، وشريط آيات، وأربع إحداثيات حيّة. خريطة، لا عجلة ولا شبكة.",
                    en = "A map of the book rather than a picker: three true-scale bands (surahs, juz, hizb), a page ruler with a diamond-pinned needle, a scoped ayah ribbon and four live coordinates. A map — never a wheel, a grid or a set of dropdowns.",
                    fa = "نقشه‌ای از کتاب، نه یک فهرست انتخابی: سه نوار هم‌مقیاس (سوره‌ها، جزءها، حزب‌ها)، خط‌کش صفحه با سوزنی لوزی، روبان آیه، و چهار مختصات زنده. نقشه — نه چرخ، نه شبکه، نه چند کشویی.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "الشرائط بمقياسها الحقيقي، فطول كل سورة هو ما هي عليه فعلًا.",
                        en = "The bands are true to scale, so a surah's length is the length it actually is.",
                        fa = "نوارها به مقیاس واقعی‌اند، پس بلندی هر سوره همان چیزی است که هست.",
                    ),
                ),
                shot = GuideShot(
                    key = "quickmove",
                    caption = LocalizedText(
                        ar = "الأطلس: الشرائط الثلاث، مسطرة الصفحات، وشريط الآيات.",
                        en = "The atlas: three bands, the page ruler and the ayah ribbon.",
                        fa = "اطلس: سه نوار، خط‌کش صفحه، و روبان آیه.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "ماذا تكتب", en = "What to type", fa = "چه بنویسیم"),
                body = LocalizedText(
                    ar = "رقم صفحة (١١٥)، «النجم ١٢»، «٥٣:١٢»، «الكهف»، «الجزء ٥»، «الآية ٥» — وما بين ذلك. والرقم وحده صفحةٌ تعرض قراءاتها الأخرى كأقراص، لا تخمينًا صامتًا.",
                    en = "A page number (115), «النجم ۱۲», «53:12», «کهف», «juz 5», «ayah 5» — and anything in between. A bare number is a page that offers its other readings as pills, never a silent guess.",
                    fa = "شمارهٔ صفحه (۱۱۵)، «نجم ۱۲»، «۵۳:۱۲»، «کهف»، «جزء ۵»، «آیه ۵» — و هر چیزی میان این‌ها. عددِ تنها یک صفحه است و خوانش‌های دیگرش را به شکل قرص پیشنهاد می‌دهد، نه حدسِ خاموش.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "التنسيق", en = "Layout", fa = "چیدمان"),
                body = LocalizedText(
                    ar = "الإجراء الثاني في الترويسة: أيّ الطبقات تُعرض (الآية، الترجمة، التفسير)، وبأيّ خطّ وأيّ قياس. هذا تنسيق الصفحة، لا نمط تلاوة — الأول عن الشكل، والثاني عن الصوت.",
                    en = "The header's second action: which layers are shown (verse, translation, tafsir) and at what face and size. This is the page's arrangement, not a recitation preset — one is about shape, the other about sound.",
                    fa = "کار دوم سرصفحه: کدام لایه‌ها دیده شوند (آیه، ترجمه، تفسیر)، با چه قلمی و چه اندازه‌ای. این چیدمان صفحه است نه الگوی تلاوت — یکی از شکل می‌گوید، دیگری از صدا.",
                ),
            ),
        ),
    )

    // ── 5. History ───────────────────────────────────────────────────────────────────────

    private val history = GuideAppCategory(
        key = "history",
        icon = "history",
        title = LocalizedText(ar = "السجل", en = "History", fa = "تاریخچه"),
        intro = LocalizedText(
            ar = "ما يُسجَّل، وما لا يُسجَّل — وكيف تعود إلى الآية التي وقفت عندها.",
            en = "What is recorded, what is not, and how you get back to the verse you stopped on.",
            fa = "چه چیزی ثبت می‌شود، چه چیزی نه — و چگونه به آیه‌ای برگردید که در آن ایستاده بودید.",
        ),
        items = listOf(
            GuideAppItem(
                title = LocalizedText(ar = "ما يُسجَّل", en = "What is recorded", fa = "چه ثبت می‌شود"),
                body = LocalizedText(
                    ar = "التلاوة بنمط فقط. تقليب المصحف «تنقّل» لا تلاوة، ولا يصنع صفًّا أبدًا. والصفّ يوجد حيث استُخدم النمط إلى آخره: وصفة تلقائية أُكملت، أو جلسة يدوية أُغلقت بتعليم فيه آية كاملة على الأقل.",
                    en = "Recitation with a preset, only. Browsing the mushaf is *looking*, not reciting, and never creates a row. A row exists where a preset was used to its end — an automatic recipe that played through, or a manual session closed on a mark with at least one whole verse behind it.",
                    fa = "فقط تلاوت با الگو. ورق زدن مصحف «گشتن» است نه خواندن، و هرگز ردیفی نمی‌سازد. ردیف آنجا هست که الگو تا انتها به کار رفته باشد: دستور خودکاری که تمام شده، یا نشست دستی‌ای که با نشانه‌ای دارای دست‌کم یک آیهٔ کامل بسته شده باشد.",
                ),
                shot = GuideShot(
                    key = "history",
                    caption = LocalizedText(
                        ar = "السجل: ريل الأنماط في الأعلى، ثم أيامٌ وصفوف.",
                        en = "History: the preset rail on top, then days and rows.",
                        fa = "تاریخچه: ریل الگوها در بالا، سپس روزها و ردیف‌ها.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الريل", en = "The rail", fa = "ریل"),
                body = LocalizedText(
                    ar = "الريل اختيارٌ لا مرشّح: مقسّم حسب النمط، ولا يظهر فيه إلا ما له سجلّ فعلًا، الأحدث استعمالًا أوّلًا، و«الكل» يتصدّره. والنمط المحذوف يحفظ اسمه من لقطة الجلسة، فلا يفقد السجل القدرة على تسمية ما يعرضه.",
                    en = "The rail is a choice, not a filter: segmented by preset, showing only presets that actually have history, newest-used first, with «All» leading. A deleted preset keeps its snapshot name, so History never loses the ability to name what it is showing.",
                    fa = "ریل یک انتخاب است نه فیلتر: بر حسب الگو بخش‌بندی می‌شود، فقط الگوهایی که تاریخچه دارند، تازه‌ترین اول، و «همه» در آغاز. الگوی حذف‌شده نامش را از حافظهٔ نشست نگه می‌دارد، تا تاریخچه هرگز نتواند نگوید چه چیزی را نشان می‌دهد.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "سجلّ الجلسة", en = "The record sheet", fa = "کارنامهٔ نشست"),
                body = LocalizedText(
                    ar = "كل صفّ له سجلّ: النمط، وضعه، الزمن المسموع، السرعة، القارئ، الخلفية، مستوى الصوت، منحنى التحسين والحالة — وكلّها القيم التي سُمعت بها فعلًا، لا قيم النمط اليوم.",
                    en = "Every row has a record: preset, its mode, listened time, speed, reciter, ambient bed, volume, enhancer curve and status — and every value is the one it was actually heard with, not the preset's value today.",
                    fa = "هر ردیف یک کارنامه دارد: الگو، حالتش، زمان شنیده‌شده، سرعت، قاری، بستر، بلندی صدا، منحنی بهبود و وضعیت — و همه همان مقادیری که واقعاً با آن‌ها شنیده شده، نه مقدار امروز الگو.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "في السجلّ: متابعة، وحذف، و«من البداية» بوصفه إجراﺀً هادئًا.",
                        en = "In the sheet: resume, delete, and «from the start» as a quiet text action.",
                        fa = "در همان کارنامه: ادامه، حذف، و «از ابتدا» به‌شکل یک کار متنی آرام.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "المتابعة", en = "Resuming", fa = "ادامه دادن"),
                body = LocalizedText(
                    ar = "المتابعة تعيد ذلك الصوت، وتهبط على الآية، وتبدأ النمط — كجلسة جديدة. الصفّ القديم لا يُعاد كتابته أبدًا، وهو نفس القانون الذي يمنع التشغيل والإيقاف من إنشاء صفوف.",
                    en = "Resume restores that sound, lands on the verse and starts the preset — as a *new* sitting. The old row is never rewritten, which is the same rule that keeps play/pause from creating rows.",
                    fa = "ادامه همان صدا را برمی‌گرداند، روی همان آیه می‌نشیند و الگو را از نو آغاز می‌کند — به‌شکل نشستی تازه. ردیف قدیمی هرگز بازنویسی نمی‌شود؛ همان قانونی که نمی‌گذارد پخش و توقف ردیف بسازند.",
                ),
            ),
        ),
    )

    // ── 6. Audio and downloads ───────────────────────────────────────────────────────────

    private val audioAndDownloads = GuideAppCategory(
        key = "audio",
        icon = "volume",
        title = LocalizedText(ar = "الصوت والتنزيلات", en = "Audio and downloads", fa = "صدا و دانلود"),
        intro = LocalizedText(
            ar = "الاستماع، والخلفية الصوتية، وما يُحفظ على الجهاز لتقرأ بلا شبكة.",
            en = "Listening, the ambient bed, and what is kept on the device so you can read without a network.",
            fa = "شنیدن، بستر صوتی، و آنچه روی دستگاه می‌ماند تا بی‌شبکه بخوانید.",
        ),
        items = listOf(
            GuideAppItem(
                title = LocalizedText(ar = "المشغّل", en = "The player", fa = "پخش‌کننده"),
                body = LocalizedText(
                    ar = "صفّ المشغّل الصغير فوق الشريط يُسحب فيصير مشغّلًا كاملًا: القارئ، السرعة، الخلفية الصوتية، منحنى التحسين، ووضع «الزن» الذي يترك الآية وحدها على الشاشة.",
                    en = "The mini row above the dock pulls up into the full player: reciter, speed, ambient bed, enhancer curve, and a zen mode that leaves the verse alone on the screen.",
                    fa = "ردیف کوچک بالای نوار با کشیدن، پخش‌کنندهٔ کامل می‌شود: قاری، سرعت، بستر صوتی، منحنی بهبود، و حالت «ذن» که تنها آیه را روی صفحه می‌گذارد.",
                ),
                shot = GuideShot(
                    key = "player",
                    caption = LocalizedText(
                        ar = "المشغّل الكامل: هوية الآية، ثم أدوات الصوت.",
                        en = "The full player: the verse's identity, then the sound tools.",
                        fa = "پخش‌کنندهٔ کامل: هویت آیه، سپس ابزارهای صدا.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "التنزيلات", en = "Downloads", fa = "دانلودها"),
                body = LocalizedText(
                    ar = "مكتبة القرّاء والترجمات، مع الحجم المشغول وطابور التنزيل. وكل ما تشغّله يُحفظ تلقائيًّا، فتقرأه في المرّة القادمة بلا شبكة.",
                    en = "The library of reciters and translations, with the space used and the download queue. Everything you play is cached automatically, so the next time it reads without a network.",
                    fa = "کتابخانهٔ قاریان و ترجمه‌ها، با حجم اشغال‌شده و صف دانلود. هرچه پخش کنید خودبه‌خود نگه داشته می‌شود تا بار بعد بی‌شبکه بخوانید.",
                ),
                shot = GuideShot(
                    key = "downloads",
                    caption = LocalizedText(
                        ar = "التنزيلات: المكتبة، الحجم، والطابور.",
                        en = "Downloads: the library, the space used, and the queue.",
                        fa = "دانلودها: کتابخانه، حجم، و صف.",
                    ),
                ),
            ),
        ),
    )

    // ── 7. Settings ──────────────────────────────────────────────────────────────────────

    private val settings = GuideAppCategory(
        key = "settings",
        icon = "settings",
        title = LocalizedText(ar = "الإعدادات", en = "Settings", fa = "تنظیمات"),
        intro = LocalizedText(
            ar = "المكان الوحيد لضبط كل شيء: المظهر، اللغة، والافتراضات.",
            en = "The one place to tune everything: appearance, language and defaults.",
            fa = "تنها جای تنظیم همه‌چیز: نمایش، زبان، و پیش‌فرض‌ها.",
        ),
        items = listOf(
            GuideAppItem(
                title = LocalizedText(ar = "المظهر", en = "Appearance", fa = "نمایش"),
                body = LocalizedText(
                    ar = "السمة (فاتحة/داكنة/النظام)، خلفية البحر الحيّة، الحركة، وخطوط القرآن. ولو خفّضت «الحركة» توقّفت حركات الواجهة وتحرّك الشعار معها — لأن من طلب سكونًا طلبه لكل شيء.",
                    en = "Theme (light/dark/system), the live sea background, motion, and the Quran faces. Lowering «Motion» stills the interface's animation and the mark's parallax with it — a reader who asked things to stop asked this to stop too.",
                    fa = "پوسته (روشن/تاریک/سیستم)، زمینهٔ زندهٔ دریا، حرکت، و قلم‌های قرآن. اگر «حرکت» را کم کنید، انیمیشن‌های رابط و پارالاکس نشان هم می‌ایستند — کسی که خواسته چیزها بایستند، این را هم خواسته است.",
                ),
                bullets = listOf(
                    LocalizedText(
                        ar = "خلفية البحر الحيّة تختلف عن الشعار: إطفاؤها يزيل منظرًا من خلف البطاقات، ولا يُسكِت الشعار.",
                        en = "The live background is not the same switch as the mark: turning it off removes the scene behind the cards and does not still the mark.",
                        fa = "زمینهٔ زنده با نشان یکی نیست: خاموش‌کردنش منظرِ پشت کارت‌ها را برمی‌دارد و نشان را ساکن نمی‌کند.",
                    ),
                ),
                shot = GuideShot(
                    key = "settings",
                    caption = LocalizedText(
                        ar = "الإعدادات: كل قسم بعنوانه وأيقونته.",
                        en = "Settings: every section carries its glyph and its name.",
                        fa = "تنظیمات: هر بخش با نشان و نام خودش.",
                    ),
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "اللغة", en = "Language", fa = "زبان"),
                body = LocalizedText(
                    ar = "لغة واحدة للتطبيق كلّه: الفارسية، الإنجليزية أو العربية. والدليل يقرأ اللغة نفسها، ولا يملك مفتاحًا خاصًّا به — لأن مفتاحين يمكن أن يتناقضا.",
                    en = "One language for the whole app: Persian, English or Arabic. The guide reads the same language and has no control of its own — two controls can disagree, and then a reader is looking at an Arabic guide inside an English app.",
                    fa = "یک زبان برای تمام برنامه: فارسی، انگلیسی یا عربی. راهنما هم همان زبان را می‌خواند و کلید خودش را ندارد — دو کلید می‌توانند با هم ناسازگار شوند.",
                ),
            ),
            GuideAppItem(
                title = LocalizedText(ar = "الافتراضات", en = "Defaults", fa = "پیش‌فرض‌ها"),
                body = LocalizedText(
                    ar = "النمط الافتراضي، وإعدادات التلاوة، وصفحة الأنماط الكاملة — كلّها تُدار من هنا، في مكان واحد بدلًا من أن تتناثر.",
                    en = "The default preset, the recitation settings and the full presets page are all managed here, in one place instead of scattered.",
                    fa = "الگوی پیش‌فرض، تنظیمات تلاوت، و صفحهٔ کامل الگوها — همه از همین‌جا مدیریت می‌شوند، در یک جا و نه پراکنده.",
                ),
            ),
        ),
    )
}
