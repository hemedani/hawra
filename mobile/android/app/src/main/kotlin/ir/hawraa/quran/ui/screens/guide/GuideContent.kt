package ir.hawraa.quran.ui.screens.guide

import ir.hawraa.quran.domain.quran.WaqfHint

/**
 * The guide follows the app language; it has no language control of its own.
 *
 * Keeping the three copies here (rather than splitting the guide into three resources) lets a
 * symbol's Arabic name, English explanation and Persian explanation stay on one card, which is
 * what makes translation review possible without losing the mark being described.
 */
enum class GuideLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en"),
    PERSIAN("fa"),
    ;

    fun text(value: LocalizedText): String = when (this) {
        ARABIC -> value.ar
        ENGLISH -> value.en
        PERSIAN -> value.fa
    }

    companion object {
        /** Maps the resolved app locale to the guide copy; unknown locales read Persian. */
        fun fromLocale(languageTag: String): GuideLanguage = when (languageTag.lowercase()) {
            "ar" -> ARABIC
            "en" -> ENGLISH
            else -> PERSIAN
        }
    }
}

data class LocalizedText(val ar: String, val en: String, val fa: String)

/** Convenience for screens that already hold a guide language. */
fun LocalizedText.text(language: GuideLanguage): String = language.text(this)

enum class GuideTopic(
    val key: String,
    val icon: String,
    val title: LocalizedText,
    val subtitle: LocalizedText,
) {
    /**
     * The manual, and the first thing on the page: a reader who has just installed the app needs to
     * know what the screens are before they need to know what a waqf mark means.
     */
    APP(
        key = "app",
        icon = "help",
        title = LocalizedText("دليل التطبيق", "App guide", "راهنمای برنامه"),
        subtitle = LocalizedText(
            "كل صفحة وكل أداة، بالصورة والشرح",
            "Every page and every tool, pictured and explained",
            "هر صفحه و هر ابزار، با تصویر و توضیح",
        ),
    ),
    SYMBOLS(
        key = "symbols",
        icon = "book",
        title = LocalizedText(
            "دليل العلامات القرآنية",
            "Quranic symbols",
            "راهنمای علائم قرآن",
        ),
        subtitle = LocalizedText(
            "الوقف، الإعراب، ورسم النص — بالأمثلة والألوان",
            "Waqf, vowels and orthography — with examples and colour keys",
            "وقف، اعراب و رسم الخط — همراه با مثال و راهنمای رنگ",
        ),
    ),
    RECITATION(
        key = "recitation",
        icon = "mic",
        title = LocalizedText("دليل التلاوة", "Recitation guide", "راهنمای تلاوت"),
        subtitle = LocalizedText("قريباً", "Coming soon", "به‌زودی"),
    ),
    MEMORIZATION(
        key = "memorization",
        icon = "favorite",
        title = LocalizedText("دليل الحفظ", "Memorisation guide", "راهنمای حفظ"),
        subtitle = LocalizedText("قريباً", "Coming soon", "به‌زودی"),
    ),
    TAJWEED(
        key = "tajweed",
        icon = "tune",
        title = LocalizedText("أحكام التجويد", "Tajweed guide", "راهنمای تجوید"),
        subtitle = LocalizedText("قريباً", "Coming soon", "به‌زودی"),
    ),
    DAILY_PLAN(
        key = "daily-plan",
        icon = "schedule",
        title = LocalizedText("خطة يومية", "Daily plan", "برنامهٔ روزانه"),
        subtitle = LocalizedText("قريباً", "Coming soon", "به‌زودی"),
    ),
    ;

    fun title(language: GuideLanguage): String = language.text(title)
    fun subtitle(language: GuideLanguage): String = language.text(subtitle)
}

/** Which of the three bundled ink layers draws a guide glyph. */
enum class GuideGlyphLayer { WAQF, MARKS, LETTERS }

/** One illustrated card in the symbols reference. */
data class SymbolGuideItem(
    val id: String,
    val glyph: String,
    val layer: GuideGlyphLayer = GuideGlyphLayer.MARKS,
    val title: LocalizedText,
    val meaning: LocalizedText,
    val detail: LocalizedText,
    val reference: String? = null,
    val example: String? = null,
    val hint: WaqfHint? = null,
    val codepoint: String? = null,
)

data class SymbolGuideSection(
    val title: LocalizedText,
    val body: LocalizedText,
    val items: List<SymbolGuideItem>,
)

data class ColorKeyEntry(
    val hint: WaqfHint,
    val glyph: String,
    val title: LocalizedText,
    val meaning: LocalizedText,
)

data class PracticeStep(
    val number: String,
    val title: LocalizedText,
    val body: LocalizedText,
)

object GuideContent {

    val title = LocalizedText("الدليل", "Guide", "راهنما")
    val subtitle = LocalizedText(
        "تعلّم رموز المصحف خطوة بخطوة",
        "Learn the mushaf one mark at a time",
        "نشانه‌های مصحف را یکی‌یکی بیاموزید",
    )
    const val COMING_SOON_TITLE_AR = "قريباً"
    const val COMING_SOON_TITLE_EN = "Coming soon"
    const val COMING_SOON_TITLE_FA = "به‌زودی"
    val comingSoon = LocalizedText(
        "هذا القسم قيد الإعداد. اختر «دليل العلامات القرآنية» للبدء الآن.",
        "This section is being prepared. Choose “Quranic symbols” to start learning now.",
        "این بخش در حال آماده شدن است. همین حالا «راهنمای علائم قرآن» را انتخاب کنید.",
    )
    val exampleLabel = LocalizedText("مثال من المصحف", "Example from the mushaf", "نمونه از مصحف")
    val codeLabel = LocalizedText("الرمز", "Code", "کد")
    val notInMushaf = LocalizedText(
        "غير مستخدم في هذه النسخة المدنية",
        "Not used in this Madinah mushaf",
        "در نسخهٔ مدینه به کار نرفته است",
    )
    val colorKeyTitle = LocalizedText("مفتاح الألوان", "The colour key", "راهنمای رنگ")
    val colorKeyBody = LocalizedText(
        "أربعة أحبار، وأربع تعليمات. اللون يخبرك بما تفعله قبل أن تقرأ شكل العلامة.",
        "Four inks, four instructions. The colour tells you what to do before you read the sign's shape.",
        "چهار رنگ، چهار دستور. رنگ پیش از آنکه شکل نشانه را بخوانید می‌گوید چه باید بکنید.",
    )
    val symbolsIntroTitle = LocalizedText(
        "كيف تقرأ العلامات؟",
        "How to read the marks",
        "چگونه علائم را بخوانیم؟",
    )
    val symbolsIntroBody = LocalizedText(
        "نص المصحف يحمل ثلاثة أنواع من العلامات: علامات الوقف تخبرك أين تقف، والإعراب يضبط النطق، ورسم الخط يحفظ الحروف التي تُكتب ولا تُنطق. كل مثال أدناه مأخوذ من النص نفسه الذي تقرأه، ويُرسم بالخط الذي اخترته.",
        "The mushaf carries three families of marks: waqf signs tell you where to stop, vowels govern pronunciation, and orthographic marks preserve letters that are written but not spoken. Every example below comes from the same text you read and is drawn in your chosen typeface.",
        "متن مصحف سه خانوادهٔ نشانه دارد: نشانه‌های وقف می‌گویند کجا بایستید، اعراب تلفظ را می‌سازد، و نشانه‌های رسم‌الخط حروفی را نگه می‌دارند که نوشته می‌شوند اما خوانده نمی‌شوند. هر نمونه در زیر از همان متنی گرفته شده که می‌خوانید و با قلم انتخابی خودتان کشیده می‌شود.",
    )
    val practiceTitle = LocalizedText("تمرین عملي", "Practise with the page", "با صفحه تمرین کنید")
    val practiceBody = LocalizedText(
        "اقرأ الآية أولاً باللون، ثم بالشكل، ثم قارن بين مثالين. تكرار هذه الخطوات الثلاث يحوّل العلامات من زينة إلى تعليمات.",
        "Read a verse first by colour, then by shape, then compare two examples. Repeating those three steps turns the marks from decoration into instructions.",
        "آیه را نخست با رنگ بخوانید، بعد با شکل، و در پایان دو نمونه را با هم بسنجید. تکرار همین سه گام است که نشانه‌ها را از تزئین به دستور تبدیل می‌کند.",
    )

    val colorKey = listOf(
        ColorKeyEntry(
            WaqfHint.STOP,
            "\u06D8",
            LocalizedText("وقفة لازمة", "Stop", "وقف لازم"),
            LocalizedText("قف عند الكلمة.", "Stop at the word.", "ایستادن لازم است."),
        ),
        ColorKeyEntry(
            WaqfHint.CONTINUE,
            "\u06D6",
            LocalizedText("الوصل أولى", "Carry on", "وصل بهتر"),
            LocalizedText("أكمل القراءة.", "Continue reading.", "خواندن را ادامه دهید."),
        ),
        ColorKeyEntry(
            WaqfHint.OPEN,
            "\u06DA",
            LocalizedText("جائز", "Either", "جایز"),
            LocalizedText("لك أن تقف أو تصل.", "Stopping or continuing is allowed.", "ایستادن یا ادامه دادن هر دو جایز است."),
        ),
        ColorKeyEntry(
            WaqfHint.PROHIBITED,
            "\u06D9",
            LocalizedText("لا تقف", "Do not stop", "وقف ممنوع"),
            LocalizedText("لا توقف هنا أبداً.", "Never stop here.", "هرگز اینجا متوقف نشوید."),
        ),
    )

    private val waqfSection = SymbolGuideSection(
        title = LocalizedText("علامات الوقف", "Stopping and continuing signs", "علائم وقف و وصل"),
        body = LocalizedText(
            "هذه الحروف الصغيرة فوق الكلمة ليست زخرفاً. كل واحدة منها إرشاد: قف، لا تقف، أو لك الخيار. في هذا التطبيق كل معنى لون مستقل، واللون الأحمر مخصّص للنهي عن الوقف.",
            "The tiny letters above a word are not decoration. Each one is an instruction: stop, do not stop, or either is allowed. Here each meaning has its own ink, and red is reserved for the one you must never miss.",
            "حروف کوچک بالای کلمه تزئین نیستند؛ هر یک دستوری است: بایست، نایست، یا هر دو جایز است. در این برنامه هر معنی رنگ خودش را دارد و سرخ تنها به «وقف ممنوع» داده شده است.",
        ),
        items = listOf(
            SymbolGuideItem(
                id = "sad-lam",
                glyph = "\u06D6",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("صلى", "صلى — carry on", "صلی — وصل"),
                meaning = LocalizedText("الوصل أولى", "Continuing is preferred", "وصل بهتر است"),
                detail = LocalizedText(
                    "تصل ما بعده بما قبله؛ الوقف جائز لكن الوصل أفضل.",
                    "Join what follows to what came before. Stopping is not forbidden, but continuing is preferred.",
                    "بخش بعد از علامت را به بخش پیشین وصل کنید؛ ایستادن جایز است ولی وصل بهتر است.",
                ),
                reference = "2:5",
                example = "عَلَىٰ هُدࣰى مِّن رَّبِّهِمۡۖ",
                hint = WaqfHint.CONTINUE,
                codepoint = "U+06D6",
            ),
            SymbolGuideItem(
                id = "qaf-lam",
                glyph = "\u06D7",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("قلى", "قلى — stop", "قلی — وقف"),
                meaning = LocalizedText("الوقف أولى", "Stopping is preferred", "وقف بهتر است"),
                detail = LocalizedText(
                    "الوقف هنا أفضل من الوصل، بخلاف صلى.",
                    "Stopping here is better than joining; this is the counterpart of صلى.",
                    "ایستادن در اینجا بهتر از وصل است؛ متقابل صلی است.",
                ),
                reference = "2:13",
                example = "كَمَآ ءَامَنَ ٱلسُّفَهَآءُۗ",
                hint = WaqfHint.STOP,
                codepoint = "U+06D7",
            ),
            SymbolGuideItem(
                id = "meem",
                glyph = "\u06D8",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("م", "م — required stop", "م — وقف لازم"),
                meaning = LocalizedText("وقف لازم", "You must stop", "ایستادن لازم است"),
                detail = LocalizedText(
                    "علامة وقف لازم؛ لا توصل ما بعدها بما قبلها.",
                    "A required stop: do not join the words on either side.",
                    "علامت وقف لازم است؛ نباید کلمات دو طرف آن را به هم وصل کرد.",
                ),
                reference = "2:26",
                example = "مَاذَآ أَرَادَ ٱللَّهُ بِهَٰذَا مَثَلࣰاۘ",
                hint = WaqfHint.STOP,
                codepoint = "U+06D8",
            ),
            SymbolGuideItem(
                id = "lam-alef",
                glyph = "\u06D9",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("لا", "لا — do not stop", "لا — وقف ممنوع"),
                meaning = LocalizedText("لا تقف", "Do not stop here", "اینجا نایستید"),
                detail = LocalizedText(
                    "أشدّ تعليمات الوقف: المعنى لا يكتمل قبل الكلمة التالية. لذلك يُرسم بالأحمر.",
                    "The strictest instruction: the meaning is incomplete before the next word. That is why it is printed in red.",
                    "سخت‌گیرانه‌ترین دستور است: معنی پیش از کلمهٔ بعدی کامل نمی‌شود. به همین دلیل سرخ چاپ می‌شود.",
                ),
                reference = "2:262",
                example = "مَنࣰّا وَلَآ أَذࣰىۙ",
                hint = WaqfHint.PROHIBITED,
                codepoint = "U+06D9",
            ),
            SymbolGuideItem(
                id = "jeem",
                glyph = "\u06DA",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("ج", "ج — either", "ج — جایز"),
                meaning = LocalizedText("جائز", "Either is correct", "هر دو جایز است"),
                detail = LocalizedText(
                    "يجوز الوقف والوصل، ولا رجحان لأحدهما.",
                    "Both stopping and continuing are correct; neither is preferred.",
                    "هم ایستادن و هم وصل جایز است و هیچ‌کدام برتری ندارد.",
                ),
                reference = "2:26",
                example = "مَّا بَعُوضَةࣰ فَمَا فَوۡقَهَاۚ",
                hint = WaqfHint.OPEN,
                codepoint = "U+06DA",
            ),
            SymbolGuideItem(
                id = "three-dots",
                glyph = "\u06DB",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("∴", "∴ — mutually exclusive stops", "∴ — وقف متعانق"),
                meaning = LocalizedText("تعانق", "Stop at one, never both", "در یکی بایست، نه هر دو"),
                detail = LocalizedText(
                    "يأتي في موضعين متقابلين: قف عند أحدهما ولا تقف عند الآخر.",
                    "It appears in a pair: stop at one of them, never at both.",
                    "دوتایی می‌آید: در یکی از آن‌ها بایستید، نه در هر دو.",
                ),
                reference = "2:2",
                example = "لَا رَيۡبَۛ فِيهِۛ",
                hint = WaqfHint.STOP,
                codepoint = "U+06DB",
            ),
            SymbolGuideItem(
                id = "seen",
                glyph = "\u06DC",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("س", "س — breathless pause", "س — سکت"),
                meaning = LocalizedText("سكتة", "Pause briefly, then continue", "مکث کوتاه، سپس وصل"),
                detail = LocalizedText(
                    "سكتة بلا تنفّس، ثم توصل القراءة.",
                    "A short pause without taking a breath, then continue.",
                    "مکث کوتاه بدون نفس گرفتن، سپس خواندن را ادامه دهید.",
                ),
                reference = "36:52",
                example = "مَّرۡقَدِنَاۜۗ",
                hint = WaqfHint.CONTINUE,
                codepoint = "U+06DC",
            ),
            SymbolGuideItem(
                id = "mixed-stop",
                glyph = "\u06DC\u06D7",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("علامتان معاً", "Two signs on one word", "دو علامت روی یک کلمه"),
                meaning = LocalizedText("أشدّهما", "The stricter instruction wins", "دستور سخت‌گیرانه‌تر ملاک است"),
                detail = LocalizedText(
                    "في ٣٦:٥٢ تجتمع السكتة مع الوقف. يظهر اللون الأشدّ حتى لا يضيع.",
                    "At 36:52 a breathless pause and a stop share one word. The app paints the stricter meaning over the other one.",
                    "در آیهٔ ۵۲:۳۶ سکت و وقف روی یک کلمه جمع شده‌اند. برنامه معنی سخت‌گیرانه‌تر را روی دیگری می‌کشد.",
                ),
                reference = "36:52",
                example = "مَّرۡقَدِنَاۜۗ",
                hint = WaqfHint.STOP,
            ),
            SymbolGuideItem(
                id = "mixed-prohibited",
                glyph = "\u06D6\u06D9",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("صلى مع لا", "صلى with لا", "صلی همراه با لا"),
                meaning = LocalizedText("النهي مقدَّم", "The prohibition wins", "منع مقدم است"),
                detail = LocalizedText(
                    "في ٧٤:٣١ يجتمع الوصل مع النهي عن الوقف؛ يبقى الحكم الأحمر هو الحاسم.",
                    "At 74:31 ‘carry on’ shares a word with ‘do not stop’; the red prohibition is the one that governs.",
                    "در آیهٔ ۳۱:۷۴ وصل همراه با وقف ممنوع آمده است؛ حکم سرخ ملاک است.",
                ),
                reference = "74:31",
                example = "مَلَٰٓئِكَةࣰۖۙ",
                hint = WaqfHint.PROHIBITED,
            ),
            SymbolGuideItem(
                id = "legacy-tah",
                glyph = "\u0615",
                layer = GuideGlyphLayer.WAQF,
                title = LocalizedText("ط", "ط — legacy stop", "ط — وقف مطلق قدیم"),
                meaning = LocalizedText("وقف مطلق", "Absolute stop", "وقف مطلق"),
                detail = LocalizedText(
                    "علامة قديمة تعني الوقف المطلق، استُبدلت بـ م في النسخة المدنية. الدعم موجود إن قرأت نسخة أخرى.",
                    "An older absolute-stop sign, replaced by م in the Madinah edition. Support remains for other editions.",
                    "علامت قدیمی برای وقف مطلق که در نسخهٔ مدینه با م جایگزین شد. پشتیبانی آن برای نسخه‌های دیگر باقی است.",
                ),
                hint = WaqfHint.STOP,
                codepoint = "U+0615",
            ),
        ),
    )

    private val vowelSection = SymbolGuideSection(
        title = LocalizedText("علامات الإعراب", "Vowels and recitation signs", "اعراب و نشانه‌های تلفظ"),
        body = LocalizedText(
            "الإعراب يضبط حركة الحرف: فتحاً، ضماً، كسراً، سكوناً، أو تشديداً. تُكتب هذه العلامات بلون مستقل عن الحروف، لكنها لا تغيّر موضع الحرف — كل قلم يضعها من تلقاء نفسه.",
            "Vowels set the movement of a letter: fatha, damma, kasra, sukun or shadda. They carry a separate ink from the letters, but their position is never shifted by hand — each typeface places them itself.",
            "اعراب حرکت حرف را تعیین می‌کند: فتحه، ضمه، کسره، سکون یا تشدید. این نشانه‌ها رنگ جداگانه‌ای از حروف دارند، اما جایشان دستی جابه‌جا نمی‌شود؛ هر قلم خودش آن‌ها را می‌نشاند.",
        ),
        items = listOf(
            simple(
                "fatha", "\u064E", "َ",
                "الفتحة", "Fatha", "فتحه",
                "حركة الفتح القصيرة", "The short “a” vowel", "حرکت کوتاه فتحه",
                "تُفتح بها الشفة وتُنطق «أَ» قصيرة، وتبقى قصيرة ما لم يأتِ بعدها ألف أو همزة.",
                "The mouth opens on a short “a”. It stays short unless an alif or a hamza follows.",
                "دهان با فتحه کوتاه باز می‌شود و صدا کوتاه می‌ماند، مگر آن‌که الف یا همزه‌ای در پی آن بیاید.",
                "1:2", "ٱلۡحَمۡدُ",
            ),
            simple(
                "damma", "\u064F", "ُ",
                "الضمة", "Damma", "ضمه",
                "حركة الضم القصيرة", "The short “u” vowel", "حرکت کوتاه ضمه",
                "تُضمّ الشفتان وتُنطق «أُ» قصيرة، ولا تُمَدّ إلا إذا جاء بعدها واو.",
                "The lips round on a short “u”, and it stays short unless a waw follows.",
                "لب‌ها گرد می‌شوند و ضمه کوتاه خوانده می‌شود؛ فقط اگر واوی در پی آن باشد کشیده می‌شود.",
                "1:5", "نَعۡبُدُ",
            ),
            simple(
                "kasra", "\u0650", "ِ",
                "الكسرة", "Kasra", "کسره",
                "حركة الكسر القصيرة", "The short “i” vowel", "حرکت کوتاه کسره",
                "ينخفض الفك السفلي وتُنطق «إِ» قصيرة، كقوله تعالى: لِلَّهِ.",
                "The jaw drops on a short “i”, as in lillāhi.",
                "آرواره پایین می‌آید و کسره کوتاه خوانده می‌شود، مانند «لِلَّهِ».",
                "1:2", "لِلَّهِ",
            ),
            simple(
                "sukun", "\u0652", "ۡ",
                "السكون", "Sukun", "سکون",
                "حرفٌ بلا حركة", "A letter with no vowel", "حرف بی‌حرکت",
                "يُسَدّ الحرف بلا حركة ويُلفظ ساكناً. وحروف القلقلة (قُطْبُ جَدٍّ) تُنطق باندفاع خفيف.",
                "The letter closes with no vowel and is pronounced still. The qalqalah letters — qāf, ṭā, bā, jīm, dāl — take a slight bounce.",
                "حرف بی‌حرکت بسته می‌شود. حروف قلقله (قُطْبُ جَدّ) با اندک جهشی خوانده می‌شوند.",
                "1:1", "بِسۡمِ",
            ),
            simple(
                "shadda", "\u0651", "ّ",
                "الشدة", "Shadda", "تشدید",
                "تضعيف الحرف", "The letter is doubled", "حرف دو برابر می‌شود",
                "يُضَعَّف الحرف فيُنطق مرتين؛ ومع النون أو الميم تُسمّى غنّة.",
                "The letter is doubled and held. With noon or meem it becomes ghunnah, a nasal hum.",
                "حرف دو برابر و کمی نگه داشته می‌شود؛ با نون یا میم، «غنه» پدید می‌آید.",
                "1:1", "ٱللَّهِ",
            ),
            simple(
                "tanwin-fath", "\u08F0", "ࣰ",
                "تنوين بالفتح", "Open tanwin", "تنوین فتح",
                "نونٌ ساكنة زائدة", "An extra silent noon", "نونی ساکن و افزوده",
                "نون ساكنة تُلحق آخر الكلمة وتُنطق «نْ»، فتُقرأ «ـًا».",
                "A silent noon attached to the end of a word, pronounced “an”.",
                "نونی ساکن که به پایان کلمه می‌پیوندد و «ـً» خوانده می‌شود.",
                "2:2", "هُدࣰى",
            ),
            simple(
                "tanwin-damm", "\u08F1", "ࣱ",
                "تنوين بالضم", "Damma tanwin", "تنوین ضم",
                "نونٌ ساكنة بعد ضمة", "A silent noon after damma", "نونی ساکن پس از ضمه",
                "تُنطق «نْ» بعد ضمة، فتُقرأ الكلمة «ـٌ».",
                "Pronounced “un”: a silent noon closes the damma.",
                "پس از ضمه «ن» خوانده می‌شود، یعنی کلمه به «ـٌ» ختم می‌گردد.",
                "2:7", "عَظِيمࣱ",
            ),
            simple(
                "tanwin-kasr", "\u08F2", "ࣲ",
                "تنوين بالكسر", "Kasra tanwin", "تنوین کسر",
                "نونٌ ساكنة بعد كسرة", "A silent noon after kasra", "نونی ساکن پس از کسره",
                "تُنطق «نْ» بعد كسرة، فتُقرأ الكلمة «ـٍ».",
                "Pronounced “in”: a silent noon closes the kasra.",
                "پس از کسره «ن» خوانده می‌شود، یعنی کلمه به «ـٍ» ختم می‌گردد.",
                "2:17", "ظُلُمَٰتࣲ",
            ),
            simple(
                "madd", "\u0653", "ٰ",
                "المدّ", "Madd", "مدّ",
                "إطالة الصوت", "The sound is lengthened", "صدا کشیده می‌شود",
                "تُمَدّ الحركة مقداراً مخصّصاً — حركتان عادةً — قبل حرف المدّ.",
                "A vowel is held for a set count — usually two — before a madd letter.",
                "حرکت پیش از حرف مدّ به اندازه‌ای مشخص — معمولاً دو حرکت — کشیده می‌شود.",
                "2:2", "لَا",
            ),
        ),
    )

    private val orthographySection = SymbolGuideSection(
        title = LocalizedText("علامات الرسم", "Letters that are written, not spoken", "رسم الخط و حروف ناخوانده"),
        body = LocalizedText(
            "رسم المصحف يحفظ ألفات وهمزات وحروف وصل تُكتب ولا تُنطق. في هذا التطبيق تُخفَّض هذه الحروف بزخرفة خفيفة تبقيها مرئية دون أن توجّه التلفظ.",
            "The mushaf's orthography preserves alifs, hamzas and connecting letters that are written but not spoken. Here they are drawn at reduced weight: still visible, never mistaken for a recited letter.",
            "رسم‌المصحف الف‌ها، همزه‌ها و حروف وصل را نگه می‌دارد؛ حروفی که نوشته می‌شوند و خوانده نمی‌شوند. در این برنامه کم‌رنگ‌تر از حروف کشیده می‌شوند: دیده می‌شوند، اما با حرف خوانده‌شده اشتباه نمی‌شوند.",
        ),
        items = listOf(
            SymbolGuideItem(
                id = "dagger-alef",
                glyph = "\u0670",
                title = LocalizedText("الألف الخنجرية", "Dagger alef", "الف خنجری"),
                meaning = LocalizedText("ألف تُكتب ولا تُلفظ", "Written, not pronounced", "نوشته می‌شود، خوانده نمی‌شود"),
                detail = LocalizedText(
                    "ألف صغيرة فوق الحرف تُثبت الرسم ولا تغيّر النطق.",
                    "A small alif above the letter preserves the rasm without changing pronunciation.",
                    "الف کوچک بالای حرف، رسم‌الخط را نگه می‌دارد و تلفظ را عوض نمی‌کند.",
                ),
                reference = "1:1",
                example = "ٱلرَّحۡمَٰنِ",
                codepoint = "U+0670",
            ),
            SymbolGuideItem(
                id = "hamza",
                glyph = "ء",
                layer = GuideGlyphLayer.LETTERS,
                title = LocalizedText("الهمزة", "Hamza", "همزه"),
                meaning = LocalizedText("حرف مُلفَظ", "A spoken letter", "حرف خوانده میشود"),
                detail = LocalizedText(
                    "تكتب بأشكال مختلفة حسب موضعها، وتُنطق همزة واضحة.",
                    "It changes shape with its position, but remains a clearly pronounced hamza.",
                    "بسته به جایگاه، شکلش عوض می‌شود، اما همزه روشن تلفظ می‌شود.",
                ),
                reference = "2:3",
                example = "يُؤۡمِنُونَ",
                codepoint = "U+0621",
            ),
            SymbolGuideItem(
                id = "small-yeh",
                glyph = "ـۧ",
                title = LocalizedText("الياء الصغيرة", "Small high yeh", "یای کوچک بالا"),
                meaning = LocalizedText("ياء رسم تُكتب ولا تُلفظ", "An orthographic yeh, not pronounced", "یای رسم‌الخط، خوانده نمی‌شود"),
                detail = LocalizedText(
                    "تُكتب في أواخر بعض الأسماء لإثبات الرسم العثماني، ولا تُلفظ.",
                    "It closes certain names in the Uthmani rasm but is not spoken.",
                    "در پایان برخی نام‌ها طبق رسم عثمانی نوشته می‌شود و خوانده نمی‌شود.",
                ),
                reference = "2:258",
                example = "إِبۡرَٰهِـۧمَ",
                codepoint = "U+06E7",
            ),
            SymbolGuideItem(
                id = "juz-marker",
                glyph = "۞",
                layer = GuideGlyphLayer.LETTERS,
                title = LocalizedText("علامة الجزء", "Juz marker", "علامت جزء"),
                meaning = LocalizedText("بداية جزء جديد، ليست علامة وقف", "Starts a new juz; not a stop sign", "آغاز جزء جدید است، علامت وقف نیست"),
                detail = LocalizedText(
                    "تظهر على الآية التي يبدأ عندها الجزء. لا تغير طريقة الوقف.",
                    "It sits at the verse where a new juz begins and does not change where you stop.",
                    "در آیه‌ای که جزء جدید آغاز می‌شود می‌آید و محل وقف را عوض نمی‌کند.",
                ),
                reference = "2:26",
                example = "۞ إِنَّ ٱللَّهَ",
                codepoint = "U+06DD",
            ),
        ),
    )

    val sections = listOf(waqfSection, vowelSection, orthographySection)

    val practice = listOf(
        PracticeStep(
            number = "١",
            title = LocalizedText("اللون أولاً", "Colour first", "نخست رنگ"),
            body = LocalizedText(
                "انظر إلى لون العلامة وقل: وقف، وصل، خيار، أم منع؟",
                "Look at the ink and say: stop, carry on, either, or do not stop?",
                "به رنگ علامت نگاه کنید و بگویید: وقف، وصل، جایز، یا ممنوع؟",
            ),
        ),
        PracticeStep(
            number = "٢",
            title = LocalizedText("ثم الشكل", "Shape second", "سپس شکل"),
            body = LocalizedText(
                "اقرأ شكل العلامة نفسه: صلى، قلى، م، لا، ج، ∴، س.",
                "Read the sign itself: صلى, قلى, م, لا, ج, ∴, س.",
                "خود علامت را بخوانید: صلی، قلی، م، لا، ج، ∴، س.",
            ),
        ),
        PracticeStep(
            number = "٣",
            title = LocalizedText("ثم قارن", "Compare last", "در پایان مقایسه کنید"),
            body = LocalizedText(
                "اقرأ ٢:٢ ثم ٢:٢٦٢: الأول فيه تعانق، والثاني فيه نهي عن الوقف بالأحمر.",
                "Read 2:2, then 2:262: the first carries a pair of mutually exclusive stops, the second carries the red prohibition.",
                "آیهٔ ۲:۲ و سپس ۲:۲۶۲ را بخوانید: اولی تعانق دارد و دومی منع سرخ وقف.",
            ),
        ),
    )

    /**
     * A vowel card whose [detail] is a real sentence about what the mark does, not a restatement
     * of its name: [meaning] answers "what is it called", [detail] answers "what do I do with it".
     */
    private fun simple(
        id: String,
        codepoint: String,
        glyph: String,
        titleAr: String,
        titleEn: String,
        titleFa: String,
        meaningAr: String,
        meaningEn: String,
        meaningFa: String,
        detailAr: String,
        detailEn: String,
        detailFa: String,
        reference: String,
        example: String,
    ): SymbolGuideItem = SymbolGuideItem(
        id = id,
        glyph = glyph,
        title = LocalizedText(titleAr, titleEn, titleFa),
        meaning = LocalizedText(meaningAr, meaningEn, meaningFa),
        detail = LocalizedText(detailAr, detailEn, detailFa),
        reference = reference,
        example = example,
        codepoint = codepoint,
    )
}
