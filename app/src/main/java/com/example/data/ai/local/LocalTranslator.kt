package com.example.data.ai.local

/**
 * Offline bidirectional Arabic <-> English dictionary & everyday phrase translator.
 */
object LocalTranslator {

    private val enToAr: List<Pair<String, String>> = listOf(
        // Greetings & polite phrases
        "hello" to "مرحباً",
        "hi" to "أهلاً / هاي",
        "hey" to "هلا",
        "good morning" to "صباح الخير",
        "good afternoon" to "مساء الخير",
        "good evening" to "مساء الخير",
        "good night" to "تصبح على خير",
        "how are you" to "كيف حالك؟",
        "i am fine" to "أنا بخير",
        "i'm fine" to "أنا بخير",
        "thank you" to "شكراً لك",
        "thanks" to "شكراً",
        "you are welcome" to "العفو / على الرحب والسعة",
        "please" to "من فضلك / لو سمحت",
        "excuse me" to "عذراً / لو سمحت",
        "sorry" to "آسف",
        "i am sorry" to "أنا آسف",
        "goodbye" to "مع السلامة / إلى اللقاء",
        "bye" to "مع السلامة / باي",
        "see you later" to "أراك لاحقاً",
        "welcome" to "أهلاً وسهلاً",
        "nice to meet you" to "تشرفت بمعرفتك",
        "what is your name" to "ما اسمك؟",
        "my name is" to "اسمي هو",
        "i love you" to "أحبك",
        "i like it" to "أعجبني",
        "i miss you" to "أشتاق إليك",
        "no problem" to "لا مشكلة / ولا يهمك",
        "of course" to "بالطبع",
        "maybe" to "ربما",
        "yes" to "نعم",
        "no" to "لا",
        "okay" to "حسناً / تمام",
        "help me" to "ساعدني",
        "i need help" to "أحتاج مساعدة",
        "i don't know" to "لا أعرف",
        "i understand" to "فهمت",
        "i don't understand" to "لم أفهم",
        "wait" to "انتظر",
        "stop" to "توقف",
        "hurry up" to "أسرع",
        "congratulations" to "مبروك / تهانينا",
        "happy birthday" to "عيد ميلاد سعيد",
        "good luck" to "بالتوفيق / حظاً موفقاً",
        "take care" to "اعتنِ بنفسك",
        "god bless you" to "بارك الله فيك",
        "peace be upon you" to "السلام عليكم",
        // Everyday questions
        "what" to "ماذا / ما",
        "where" to "أين",
        "when" to "متى",
        "why" to "لماذا",
        "who" to "من",
        "how" to "كيف",
        "how much" to "كم السعر / كم؟",
        "where are you from" to "من أين أنت؟",
        "what time is it" to "كم الساعة؟",
        // Core words
        "love" to "حب",
        "peace" to "سلام",
        "friend" to "صديق",
        "friends" to "أصدقاء",
        "family" to "عائلة",
        "mother" to "أم",
        "father" to "أب",
        "brother" to "أخ",
        "sister" to "أخت",
        "son" to "ابن",
        "daughter" to "ابنة",
        "home" to "منزل / بيت",
        "house" to "بيت",
        "school" to "مدرسة",
        "university" to "جامعة",
        "teacher" to "معلم / أستاذ",
        "student" to "طالب",
        "book" to "كتاب",
        "pen" to "قلم",
        "paper" to "ورقة",
        "work" to "عمل / شغل",
        "job" to "وظيفة",
        "money" to "مال / نقود",
        "time" to "وقت",
        "day" to "يوم",
        "night" to "ليل",
        "morning" to "صباح",
        "evening" to "مساء",
        "today" to "اليوم",
        "tomorrow" to "غداً",
        "yesterday" to "أمس / البارحة",
        "week" to "أسبوع",
        "month" to "شهر",
        "year" to "سنة / عام",
        "always" to "دائماً",
        "never" to "أبداً",
        "sometimes" to "أحياناً",
        "now" to "الآن",
        "soon" to "قريباً",
        "here" to "هنا",
        "there" to "هناك",
        "water" to "ماء",
        "food" to "طعام / أكل",
        "bread" to "خبز",
        "milk" to "حليب",
        "coffee" to "قهوة",
        "tea" to "شاي",
        "apple" to "تفاحة",
        "sun" to "شمس",
        "moon" to "قمر",
        "star" to "نجمة",
        "sky" to "سماء",
        "earth" to "الأرض",
        "sea" to "بحر",
        "ocean" to "محيط",
        "river" to "نهر",
        "mountain" to "جبل",
        "desert" to "صحراء",
        "tree" to "شجرة",
        "flower" to "زهرة / وردة",
        "rain" to "مطر",
        "wind" to "رياح",
        "fire" to "نار",
        "air" to "هواء",
        "car" to "سيارة",
        "plane" to "طائرة",
        "phone" to "هاتف / جوال",
        "computer" to "حاسوب / كمبيوتر",
        "internet" to "إنترنت",
        "game" to "لعبة",
        "music" to "موسيقى",
        "movie" to "فيلم",
        "story" to "قصة",
        "dream" to "حلم",
        "hope" to "أمل",
        "truth" to "حقيقة",
        "wisdom" to "حكمة",
        "knowledge" to "معرفة / علم",
        "science" to "علم",
        "history" to "تاريخ",
        "art" to "فن",
        "sport" to "رياضة",
        "football" to "كرة القدم",
        "health" to "صحة",
        "heart" to "قلب",
        "mind" to "عقل",
        "life" to "حياة",
        "world" to "عالم",
        "country" to "دولة / بلد",
        "city" to "مدينة",
        "road" to "طريق",
        "door" to "باب",
        "window" to "نافذة / شباك",
        "table" to "طاولة",
        "chair" to "كرسي",
        "light" to "ضوء / نور",
        "dark" to "مظلم / داكن",
        "power" to "قوة / طاقة",
        "energy" to "طاقة",
        "speed" to "سرعة",
        "memory" to "ذاكرة",
        "future" to "مستقبل",
        "past" to "ماضي",
        "success" to "نجاح",
        "happiness" to "سعادة",
        "freedom" to "حرية",
        "respect" to "احترام",
        "patience" to "صبر",
        "courage" to "شجاعة",
        "trust" to "ثقة",
        "honesty" to "صدق / أمانة",
        "kindness" to "لطف / طيبة",
        "strength" to "قوة",
        "balance" to "توازن",
        "focus" to "تركيز",
        "plan" to "خطة",
        "goal" to "هدف",
        "idea" to "فكرة",
        "problem" to "مشكلة",
        "solution" to "حل",
        "answer" to "إجابة / جواب",
        "question" to "سؤال",
        "example" to "مثال",
        "mistake" to "خطأ",
        "change" to "تغيير",
        "start" to "ابدأ / بداية",
        "end" to "نهاية",
        "fast" to "سريع",
        "slow" to "بطيء",
        "big" to "كبير",
        "small" to "صغير",
        "new" to "جديد",
        "old" to "قديم",
        "good" to "جيد",
        "bad" to "سيء",
        "beautiful" to "جميل",
        "easy" to "سهل",
        "hard" to "صعب",
        "strong" to "قوي",
        "weak" to "ضعيف",
        "happy" to "سعيد",
        "sad" to "حزين",
        "angry" to "غاضب",
        "tired" to "متعب",
        "hungry" to "جائع",
        "thirsty" to "عطشان",
        "hot" to "حار / ساخن",
        "cold" to "بارد",
        "rich" to "غني",
        "poor" to "فقير",
        "smart" to "ذكي",
        "brave" to "شجاع",
        "kind" to "لطيف / طيب",
        "clean" to "نظيف",
        "true" to "صحيح / حقيقي",
        "false" to "خطأ / غير صحيح",
        // Colors
        "white" to "أبيض",
        "black" to "أسود",
        "red" to "أحمر",
        "blue" to "أزرق",
        "green" to "أخضر",
        "yellow" to "أصفر",
        "orange" to "برتقالي",
        "purple" to "بنفسجي",
        "pink" to "وردي",
        "brown" to "بني",
        "gray" to "رمادي",
        "gold" to "ذهبي",
        "silver" to "فضي",
        // Tech terms
        "code" to "كود / شيفرة برمجية",
        "programming" to "برمجة",
        "developer" to "مطور / مبرمج",
        "software" to "برمجيات",
        "hardware" to "عتاد / مكونات مادية",
        "database" to "قاعدة بيانات",
        "algorithm" to "خوارزمية",
        "artificial intelligence" to "ذكاء اصطناعي",
        "network" to "شبكة",
        "server" to "خادم / سيرفر",
        "browser" to "متصفح",
        "password" to "كلمة المرور",
        "security" to "أمان / أمن",
        "privacy" to "خصوصية",
        "file" to "ملف",
        "folder" to "مجلد",
        "update" to "تحديث",
        "download" to "تحميل / تنزيل",
        "upload" to "رفع",
        "settings" to "الإعدادات",
        "button" to "زر",
        "screen" to "شاشة",
        "keyboard" to "لوحة المفاتيح",
        "app" to "تطبيق",
        "website" to "موقع إلكتروني",
        "search" to "بحث",
        "save" to "حفظ",
        "delete" to "حذف",
        "edit" to "تعديل",
        "copy" to "نسخ",
        "share" to "مشاركة",
        // Days & numbers
        "saturday" to "السبت",
        "sunday" to "الأحد",
        "monday" to "الاثنين",
        "tuesday" to "الثلاثاء",
        "wednesday" to "الأربعاء",
        "thursday" to "الخميس",
        "friday" to "الجمعة",
        "zero" to "صفر",
        "one" to "واحد",
        "two" to "اثنان",
        "three" to "ثلاثة",
        "four" to "أربعة",
        "five" to "خمسة",
        "six" to "ستة",
        "seven" to "سبعة",
        "eight" to "ثمانية",
        "nine" to "تسعة",
        "ten" to "عشرة",
        "hundred" to "مئة",
        "thousand" to "ألف",
        "million" to "مليون",
        "billion" to "مليار"
    )

    private val enToArMap: Map<String, String> by lazy {
        enToAr.associate { (k, v) -> LocalTextNormalizer.normalize(k, collapseRepeats = false) to v }
    }

    private val arToEnMap: Map<String, String> by lazy {
        val map = LinkedHashMap<String, String>()
        for ((en, ar) in enToAr) {
            for (part in ar.split("/")) {
                val key = LocalTextNormalizer.normalize(part)
                if (key.isNotBlank() && key !in map) {
                    map[key] = en
                }
            }
        }
        // Extra common Arabic dialect phrases
        map[LocalTextNormalizer.normalize("كيفك")] = "how are you"
        map[LocalTextNormalizer.normalize("شلونك")] = "how are you"
        map[LocalTextNormalizer.normalize("ازيك")] = "how are you"
        map[LocalTextNormalizer.normalize("ايش اخبارك")] = "what's new / how are you"
        map[LocalTextNormalizer.normalize("الله يعطيك العافيه")] = "may God give you health / thank you"
        map[LocalTextNormalizer.normalize("ان شاء الله")] = "God willing / hopefully"
        map[LocalTextNormalizer.normalize("ما شاء الله")] = "wonderful / God has willed it"
        map[LocalTextNormalizer.normalize("الحمد لله")] = "thank God / praise be to God"
        map[LocalTextNormalizer.normalize("بسم الله")] = "in the name of God"
        map[LocalTextNormalizer.normalize("حبيبي")] = "my dear / my friend"
        map[LocalTextNormalizer.normalize("يلا")] = "let's go / come on"
        map[LocalTextNormalizer.normalize("والله")] = "really / I swear"
        map[LocalTextNormalizer.normalize("خلاص")] = "okay / done / enough"
        map[LocalTextNormalizer.normalize("ماشي")] = "okay / alright"
        map[LocalTextNormalizer.normalize("ابغى")] = "I want"
        map[LocalTextNormalizer.normalize("اريد")] = "I want"
        map[LocalTextNormalizer.normalize("ممتاز")] = "excellent"
        map[LocalTextNormalizer.normalize("رائع")] = "awesome / wonderful"
        map[LocalTextNormalizer.normalize("شكرا جزيلا")] = "thank you very much"
        map
    }

    fun tryTranslate(raw: String, replyArabic: Boolean): String? {
        val normKeep = LocalTextNormalizer.normalize(raw, collapseRepeats = false)
        val triggers = listOf(
            Regex("^(?:ترجم|ترجمه|شو معني|ما معني|ايش معني|وش معني|معني كلمه|معني)\\s+(.+?)(?:\\s+(?:بالانجليزي|بالانكليزي|بالعربي|للعربي|للانجليزي|الي الانجليزيه|الي العربيه))?$"),
            Regex("^(?:translate|meaning of|what does|how do you say)\\s+(.+?)(?:\\s+(?:to arabic|in arabic|to english|in english|mean))?$")
        )

        var target: String? = null
        for (regex in triggers) {
            val match = regex.find(normKeep)
            if (match != null) {
                target = match.groupValues[1].trim()
                break
            }
        }
        if (target.isNullOrBlank()) return null

        val targetNorm = LocalTextNormalizer.normalize(target)
        val hasAr = target.any { it in '\u0600'..'\u06FF' }

        val direct = if (hasAr) {
            arToEnMap[targetNorm]
                ?: arToEnMap[LocalTextNormalizer.stemArabic(targetNorm)]
                ?: arToEnMap.entries.firstOrNull { LocalTextNormalizer.isFuzzyMatch(it.key, targetNorm) }?.value
        } else {
            enToArMap[target]
                ?: enToArMap[targetNorm]
                ?: enToArMap.entries.firstOrNull { LocalTextNormalizer.isFuzzyMatch(it.key, target) }?.value
        }

        if (direct != null) {
            return if (replyArabic) {
                "🌍 **الترجمة:**\n- **$target** ← **$direct**\n\n*(قاموس Astro المحلي بدون إنترنت)*"
            } else {
                "🌍 **Translation:**\n- **$target** → **$direct**\n\n*(Astro offline dictionary)*"
            }
        }

        // Try word-by-word lookup for multi-word phrases
        val words = target.split(' ').filter { it.isNotBlank() }
        if (words.size in 2..8) {
            var hits = 0
            val translated = words.map { w ->
                val wn = LocalTextNormalizer.normalize(w)
                val tr = if (hasAr) {
                    arToEnMap[wn] ?: arToEnMap[LocalTextNormalizer.stemArabic(wn)]
                } else {
                    enToArMap[w] ?: enToArMap[wn]
                }
                if (tr != null) {
                    hits++
                    tr.substringBefore(" /").trim()
                } else {
                    w
                }
            }
            if (hits > 0) {
                val joined = translated.joinToString(" ")
                return if (replyArabic) {
                    "🌍 **ترجمة تقريبية كلمة بكلمة** *(وضع محلي بدون إنترنت)*:\n- **$target** ← **$joined**\n\n*(تمت ترجمة $hits من ${words.size} كلمات — للترجمة الاحترافية للنصوص الطويلة فعّل الوضع السحابي)*."
                } else {
                    "🌍 **Approximate word-by-word translation** *(offline)*:\n- **$target** → **$joined**\n\n*($hits/${words.size} words matched — switch to online AI for full contextual translation)*."
                }
            }
        }

        return if (replyArabic) {
            "🌍 لم أجد **\"$target\"** في القاموس المحلي حالياً (الوضع بدون إنترنت).\nجرّب كلمة أو عبارة شائعة، أو فعّل **الوضع السحابي** من الإعدادات للترجمة الكاملة لأي نص."
        } else {
            "🌍 I couldn't find **\"$target\"** in my offline dictionary.\nTry a common word/phrase, or switch to online AI in **Settings** for full translation."
        }
    }
}
