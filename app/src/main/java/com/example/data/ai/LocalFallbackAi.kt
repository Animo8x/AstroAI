package com.example.data.ai

import com.example.data.local.CachedMessageEntity
import com.example.data.local.MemoryEntity
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

/**
 * Friendly on-device offline fallback assistant used when the user enables Local Fallback AI
 * in Settings -> Gemini API (e.g., when API quota is exhausted or offline).
 *
 * Handles simple everyday conversations, greetings, Arabic/English small talk, math,
 * device date/time, text stats, and local Memory/past-chat recall.
 * Honestly stays offline: no internet access, no HTML Studio generation, and no image generation.
 */
object LocalFallbackAi {

    /**
     * Normalizes Arabic & English text for forgiving keyword matching:
     * strips diacritics, tatweel, punctuation, normalizes Alef/Ya/Ta-Marbuta,
     * and collapses stretched characters (e.g., "هاااي" -> "هاي", "hellooo" -> "hello").
     */
    private fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        var lastChar = '\u0000'
        for (c in raw.lowercase(Locale.ROOT)) {
            // Skip Arabic diacritics (tashkeel) and tatweel
            if (c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u0640') continue
            val mapped = when (c) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                in 'a'..'z', in '0'..'9', in '\u0621'..'\u064A' -> c
                else -> ' '
            }
            if (mapped == ' ') {
                if (sb.isNotEmpty() && sb.last() != ' ') sb.append(' ')
                lastChar = ' '
            } else if (mapped != lastChar) {
                sb.append(mapped)
                lastChar = mapped
            }
        }
        return sb.toString().trim()
    }

    private fun hasAnyPhrase(normalized: String, words: Set<String>, phrases: List<String>): Boolean {
        if (normalized in phrases) return true
        if (phrases.any { normalized.contains(it) }) return true
        val tokens = normalized.split(' ').filter { it.isNotBlank() }.toSet()
        return words.any { it in tokens }
    }

    /**
     * Deterministic on-device fact extractor used when Memory is enabled.
     * Captures clear Arabic and English personal facts and explicit "remember" instructions.
     */
    fun extractCandidateMemories(userText: String): List<String> {
        val text = userText.trim()
        if (text.length < 4 || text.length > 500) return emptyList()
        val found = mutableListOf<String>()

        val arPatterns = listOf(
            Regex("(?:تذكر أن|تذكر ان|احفظ في ذاكرتك|لا تنسَ أن|لا تنسى أن|سجل عندك)[:\\s]+(.+)", RegexOption.IGNORE_CASE),
            Regex("(?:اسمي|أنا اسمي|انا اسمي)\\s+([^\\n,.،!?]{2,40})"),
            Regex("(?:أعيش في|اعيش في|أسكن في|اسكن في|من دولة|أنا من|انا من)\\s+([^\\n,.،!?]{2,40})"),
            Regex("(?:أعمل|اعمل|وظيفتي|مهنتي|أدرس|ادرس)\\s+([^\\n,.،!?]{2,60})"),
            Regex("(?:أحب|احب|أفضل|افضل|هوايتي)\\s+([^\\n,.،!?]{2,60})"),
            Regex("(?:عمري|سني)\\s+([^\\n,.،!?]{1,20})")
        )
        val enPatterns = listOf(
            Regex("(?:remember that|save to memory|don't forget that|note that)[:\\s]+(.+)", RegexOption.IGNORE_CASE),
            Regex("(?:my name is|call me)\\s+([^\\n,.!?]{2,40})", RegexOption.IGNORE_CASE),
            Regex("(?:i live in|i am from|i'm from)\\s+([^\\n,.!?]{2,40})", RegexOption.IGNORE_CASE),
            Regex("(?:i work as|my job is|i study)\\s+([^\\n,.!?]{2,60})", RegexOption.IGNORE_CASE),
            Regex("(?:i like|i love|i prefer|my hobby is)\\s+([^\\n,.!?]{2,60})", RegexOption.IGNORE_CASE),
            Regex("(?:i am|i'm)\\s+(\\d{1,3}\\s*(?:years old|yo))", RegexOption.IGNORE_CASE)
        )

        arPatterns.first().find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 3 }?.let {
            found.add(it.take(180))
            return found
        }
        enPatterns.first().find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 3 }?.let {
            found.add(it.take(180))
            return found
        }

        val matchedPersonal = arPatterns.drop(1).any { it.containsMatchIn(text) } ||
            enPatterns.drop(1).any { it.containsMatchIn(text) }
        if (matchedPersonal && !text.contains("؟") && !text.contains("?")) {
            found.add(text.take(180))
        }
        return found.distinct()
    }

    fun reply(
        userPrompt: String,
        history: List<ChatMessage>,
        memories: List<MemoryEntity>,
        recentConversations: List<Conversation>,
        recentCrossMessages: List<CachedMessageEntity>,
        memoryEnabled: Boolean,
        profile: UserProfile?,
        isArabic: Boolean
    ): String {
        val raw = userPrompt.trim()
        val lower = raw.lowercase(Locale.getDefault())
        val norm = normalize(raw)
        val tokens = norm.split(' ').filter { it.isNotBlank() }
        val name = profile?.preferredName?.trim()?.takeIf { it.isNotBlank() }
        val helloName = if (name != null) " $name" else ""
        val turnSeed = abs(history.size + raw.hashCode())

        // Detect Arabic input so the assistant naturally answers in the user's language
        val replyArabic = if (raw.any { it in '\u0600'..'\u06FF' }) true
        else if (raw.any { it in 'a'..'z' || it in 'A'..'Z' }) false
        else isArabic

        // 1. Check for image / HTML Studio requests honestly
        val asksImage = listOf("ارسم", "انشئ صوره", "سوي صوره", "صمم صوره", "generate image", "create image", "draw ")
            .any { norm.contains(it) }
        val asksHtml = listOf("html", "كود موقع", "اصنع لعبه", "سوي موقع", "build a game", "create a website")
            .any { norm.contains(it) }
        if (asksImage || asksHtml) {
            return if (replyArabic) {
                "إنشاء الصور وHTML Studio يحتاجان الوضع السحابي.\nحالياً أنا في **الذكاء الاصطناعي المحلي الاحتياطي** (بدون إنترنت). يمكنك التبديل من: **الإعدادات ← إعداد Gemini API**."
            } else {
                "Image generation and HTML Studio require online AI.\nI'm currently in **Local Fallback AI** (offline). You can switch modes in **Settings → Gemini API Setup**."
            }
        }

        // 2. Date & Time (real device clock)
        if (hasAnyPhrase(
                norm,
                words = setOf("الساعه", "ساعه", "التاريخ"),
                phrases = listOf("كم الساعه", "كم الوقت", "ايش التاريخ", "تاريخ اليوم", "what time", "today date", "current date", "what day")
            )
        ) {
            val now = Date()
            val locale = if (replyArabic) Locale("ar") else Locale.US
            val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(now)
            val timeStr = SimpleDateFormat("HH:mm", locale).format(now)
            return if (replyArabic) {
                "📅 اليوم: **$dateStr**\n⏰ الساعة الآن: **$timeStr**"
            } else {
                "📅 Today is **$dateStr**\n⏰ Device time: **$timeStr**"
            }
        }

        // 3. Explicit memory save & personal intro detection (before generic small talk)
        val extracted = extractCandidateMemories(raw)
        val explicitRemember = norm.contains("تذكر") || norm.contains("احفظ") || norm.contains("سجل عندك") ||
            norm.contains("remember") || norm.contains("save to memory")
        val asksQuestion = raw.contains("؟") || raw.contains("?") ||
            norm.startsWith("ما ") || norm.startsWith("ايش ") || norm.startsWith("شو ") || norm.startsWith("وش ") ||
            norm.startsWith("what ") || norm.startsWith("who ")

        if (extracted.isNotEmpty() && !asksQuestion && (explicitRemember || extracted.isNotEmpty())) {
            return if (memoryEnabled) {
                if (replyArabic) {
                    "تمام$helloName! حفظت هذا في ذاكرتك المحلية:\n- **${extracted.joinToString("**\n- **")}**\n\nسأتذكره معك دائماً."
                } else {
                    "Got it$helloName! Saved to your local memory:\n- **${extracted.joinToString("**\n- **")}**\n\nI'll remember it!"
                }
            } else if (explicitRemember) {
                if (replyArabic) {
                    "ميزة **الذاكرة** غير مفعّلة الآن. فعّلها من **الإعدادات ← الذاكرة** حتى أحفظ معلوماتك وأتذكرها لك."
                } else {
                    "**Memory** is currently off. Enable it in **Settings → Memory** so I can save and remember this."
                }
            } else {
                if (replyArabic) {
                    "تشرفت بك$helloName! 👋 (لتفعيل حفظ معلوماتك في الذاكرة افتح **الإعدادات ← الذاكرة**)."
                } else {
                    "Nice to know$helloName! 👋 (Enable **Settings → Memory** so I can remember this permanently)."
                }
            }
        }

        // 4. Greetings & How Are You (CHECK BEFORE live-web so "اخبارك" isn't treated as "news"!)
        val isGreeting = hasAnyPhrase(
            norm,
            words = setOf(
                "hi", "hello", "hey", "yo", "sup", "hola",
                "هاي", "هااي", "هلا", "هلو", "مرحبا", "اهلا", "سلام", "سلاام"
            ),
            phrases = listOf(
                "السلام عليكم", "سلام عليكم", "يا هلا", "اهلين", "اهلا وسهلا", "مرحبا بك",
                "hi there", "hello there", "hey astro", "good to see"
            )
        )
        val isHowAreYou = hasAnyPhrase(
            norm,
            words = setOf("كيفك", "شخبارك", "اخبارك", "شلونك", "ازيك", "علومك"),
            phrases = listOf(
                "كيف حالك", "كيف الحال", "ايش اخبارك", "وش اخبارك", "شو اخبارك",
                "عامل ايه", "كيف امورك", "كيف صحتك",
                "how are you", "how r u", "whats up", "what is up", "how is it going", "how do you do"
            )
        )
        val isGoodMorning = norm.contains("صباح الخير") || norm.contains("صباح النور") || norm.contains("good morning")
        val isGoodEvening = norm.contains("مساء الخير") || norm.contains("مساء النور") || norm.contains("good evening")
        val isGoodNight = norm.contains("تصبح علي خير") || norm.contains("تصبحون علي خير") || norm.contains("good night") || norm.contains("goodnight")

        if (isGoodMorning) {
            return if (replyArabic) "صباح النور$helloName! ☀️ كيف حالك اليوم؟ أنا جاهز لأي سؤال بسيط أو عملية حسابية."
            else "Good morning$helloName! ☀️ How are you doing today? Ready to chat or help with math!"
        }
        if (isGoodEvening) {
            return if (replyArabic) "مساء النور$helloName! 🌙 أهلاً بك، كيف يمكنني مساعدتك؟"
            else "Good evening$helloName! 🌙 How can I help you tonight?"
        }
        if (isGoodNight) {
            return if (replyArabic) "تصبح على خير$helloName! 😴 أحلام سعيدة وأراك قريباً."
            else "Good night$helloName! 😴 Sleep well and talk soon."
        }
        if (isGreeting && isHowAreYou) {
            return if (replyArabic) {
                "أهلاً$helloName! 😊 أنا بخير والحمد لله، كيف حالك أنت؟ كيف أساعدك اليوم؟"
            } else {
                "Hey$helloName! 😊 I'm doing great, thanks for asking! How are you doing?"
            }
        }
        if (isHowAreYou) {
            val optionsAr = listOf(
                "الحمد لله أنا بخير وجاهز للمساعدة$helloName! 😊 كيف حالك أنت؟",
                "تمام التمام! أعمل معك هنا بهدوء بدون إنترنت. أنت كيف يومك؟",
                "بخير والحمد لله! 😄 أخبرني، بماذا تحب أن نبدأ؟"
            )
            val optionsEn = listOf(
                "I'm doing great$helloName! 😊 How are you?",
                "All good on my end, running offline smoothly. How's your day going?",
                "Feeling helpful today! 😄 What's on your mind?"
            )
            return if (replyArabic) optionsAr[turnSeed % optionsAr.size] else optionsEn[turnSeed % optionsEn.size]
        }
        if (isGreeting) {
            val optionsAr = listOf(
                "هاي$helloName! 👋 أهلاً بك، كيف حالك؟",
                "أهلاً وسهلاً$helloName! 😊 أنا Astro، كيف أساعدك؟",
                "هلا والله$helloName! 👋 موجود وجاهز، قول لي ايش تحتاج؟"
            )
            val optionsEn = listOf(
                "Hey$helloName! 👋 Nice to talk to you! How's it going?",
                "Hi$helloName! 😊 I'm Astro. What can I help you with?",
                "Hello$helloName! 👋 I'm here and ready to chat."
            )
            return if (replyArabic) optionsAr[turnSeed % optionsAr.size] else optionsEn[turnSeed % optionsEn.size]
        }

        // 5. Simple replies: doing good, thanks, bye, yes/no/ok, bored, jokes, quotes
        if (hasAnyPhrase(
                norm,
                words = setOf("تمام", "بخير", "كويس", "ممتاز", "الحمدلله", "طيبه", "طيب"),
                phrases = listOf("الحمد لله", "انا بخير", "انا تمام", "im good", "i am good", "im fine", "i am fine", "doing great", "doing well")
            ) && tokens.size <= 5
        ) {
            return if (replyArabic) "دوم إن شاء الله! 😊 إذا أردت أي مساعدة في حساب أو تذكّر ملاحظة أو دردشة بسيطة، أنا هنا."
            else "Glad to hear that! 😊 If you want to chat, solve math, or save a quick note, I'm right here."
        }

        if (hasAnyPhrase(
                norm,
                words = setOf("شكرا", "مشكور", "يسلمو", "تسلم", "يعطيك", "thanks", "thank", "thx", "ty"),
                phrases = listOf("يعطيك العافيه", "الله يعافيك", "جزاك الله", "thank you", "appreciate it")
            )
        ) {
            return if (replyArabic) "العفو$helloName! 😊 يسعدني مساعدتك دائماً."
            else "You're very welcome$helloName! 😊 Always happy to help."
        }

        if (hasAnyPhrase(
                norm,
                words = setOf("باي", "وداعا", "سلامه", "bye", "goodbye", "cya", "farewell"),
                phrases = listOf("مع السلامه", "الي اللقاء", "see you", "talk later")
            )
        ) {
            return if (replyArabic) "مع السلامة$helloName! 👋 أراك في أي وقت."
            else "Goodbye$helloName! 👋 Catch you later."
        }

        if (hasAnyPhrase(
                norm,
                words = setOf("نعم", "ايوه", "ايه", "اوك", "اوكي", "ماشي", "حسنا", "ok", "okay", "yes", "yeah", "yep", "sure"),
                phrases = listOf("خلاص تمام", "طيب تمام", "sounds good")
            ) && tokens.size <= 3
        ) {
            return if (replyArabic) "ممتاز 👍 أنا مستمع لك، أخبرني بما تريد."
            else "Sounds good! 👍 Let me know what you'd like to do next."
        }

        if (norm in setOf("لا", "نو", "no", "nope", "nah")) {
            return if (replyArabic) "ولا يهمك! إذا احتجت شيئاً أنا موجود."
            else "No problem! I'm here whenever you need me."
        }

        if (hasAnyPhrase(
                norm,
                words = setOf("نكته", "اضحكني", "joke", "funny"),
                phrases = listOf("قول نكته", "اعطني نكته", "tell me a joke", "make me laugh")
            )
        ) {
            val jokesAr = listOf(
                "😄 مبرمج راح يشتري حليب، قالت له زوجته: جيب علبة حليب وإذا فيه بيض جيب ستة.\nرجع بـ **6 علب حليب**… قال: كان فيه بيض!",
                "😄 ليش الكمبيوتر ما يمرض؟\nلأنه عنده **أنتي فايروس**!",
                "😄 طالب سأل أستاذه: أستاذ تعاقبني على شي ما سويته؟ قال لا. قال: الحمد لله ما سويت الواجب!"
            )
            val jokesEn = listOf(
                "😄 Why do programmers prefer dark mode?\nBecause light attracts bugs!",
                "😄 Why did the smartphone need glasses?\nIt lost its contacts!",
                "😄 I told my computer I needed a break… and now it won't stop sending me Kit-Kat ads."
            )
            return if (replyArabic) jokesAr[turnSeed % jokesAr.size] else jokesEn[turnSeed % jokesEn.size]
        }

        if (hasAnyPhrase(
                norm,
                words = setOf("حكمه", "نصيحه", "اقتباس", "quote", "wisdom", "advice"),
                phrases = listOf("معلومه", "tell me a fact", "fun fact", "daily quote")
            )
        ) {
            val quotesAr = listOf(
                "💡 *الخطوات الصغيرة اليومية تصنع فرقاً كبيراً مع الوقت.*",
                "💡 *كل خبير كان يوماً ما مبتدئاً لم يتوقف عن المحاولة.*",
                "💡 معلومة سريعة: العسل الطبيعي لا يفسد تقريباً ويمكن أن يبقى صالحاً لسنوات طويلة إذا حُفظ مغلقاً!"
            )
            val quotesEn = listOf(
                "💡 *Small daily steps add up to big results over time.*",
                "💡 *Every expert was once a beginner who refused to quit.*",
                "💡 Quick fact: Honey naturally resists spoilage and can last for years when stored sealed!"
            )
            return if (replyArabic) quotesAr[turnSeed % quotesAr.size] else quotesEn[turnSeed % quotesEn.size]
        }

        if (hasAnyPhrase(
                norm,
                words = setOf("ملل", "زهقان", "طفشان", "bored"),
                phrases = listOf("فيني ملل", "اشعر بالملل", "im bored", "i am bored")
            )
        ) {
            return if (replyArabic) "ولا يهمك! 😄 تقدر تطلب مني **نكتة** أو **حكمة** أو تحدّاني بمسألة حسابية صعبة!"
            else "Let's fix that! 😄 Ask me for a **joke**, a **fun fact**, or challenge me with a tricky math problem!"
        }

        if (hasAnyPhrase(
                norm,
                words = setOf("تسوي", "بتعمل", "تقدر", "مساعده", "help"),
                phrases = listOf(
                    "من انت", "مين انت", "ايش اسمك", "شو اسمك", "وش اسمك", "اسمك ايه",
                    "ايش تسوي", "شو بتعمل", "وش تسوي", "كيف تستخدم", "مين صنعك",
                    "who are you", "what is your name", "whats your name", "what can you do"
                )
            )
        ) {
            return if (replyArabic) {
                "أنا **Astro**! 🤖 أعمل حالياً في **الوضع المحلي الاحتياطي** (بدون إنترنت أو رصيد API).\n\nأستطيع:\n- الدردشة البسيطة والتحية والنكت والحكم\n- حل المسائل الحسابية (مثل `15 * 8 + 4`)\n- معرفة التاريخ والوقت الحاليين\n- تذكّر ملاحظاتك والبحث في محادثاتك المحلية\n\nوللقدرات السحابية (الإنترنت والتصفح والصور وHTML Studio)، بدّل الوضع من **الإعدادات ← إعداد Gemini API**."
            } else {
                "I'm **Astro**! 🤖 Currently running in **Local Fallback AI mode** (offline, zero API quota).\n\nI can:\n- Have simple chats, greetings, jokes & quotes\n- Solve math expressions (e.g. `15 * 8 + 4`)\n- Tell your device's date & time\n- Recall local memories & past conversations\n\nFor web browsing, images, or HTML Studio, switch back in **Settings → Gemini API Setup**."
            }
        }

        // 6. Live web questions (after greeting/how-are-you checks so "أخبارك" never triggers this)
        val asksLiveWeb = listOf(
            "الطقس", "حاله الجو", "سعر ", "الدولار", "البيتكوين", "مباراه", "ابحث في جوجل",
            "تصفح", "اخر الاخبار", "الاخبار", "weather", "latest news", "stock price", "live score", "browse"
        ).any { norm.contains(it) } || tokens.any { it == "اخبار" || it == "news" }
        if (asksLiveWeb) {
            return if (replyArabic) {
                "🌐 أنا الآن في **الوضع المحلي الاحتياطي (بدون إنترنت)**، لذلك لا أستطيع جلب معلومات مباشرة من الإنترنت.\nلكن يمكنني الدردشة البسيطة، أو حل الحسابات، أو تذكّر ملاحظاتك المحلية!"
            } else {
                "🌐 I'm currently in **Local Fallback AI (offline)**, so I can't fetch live web info.\nI can still chat simply, solve math, check the date/time, or recall local notes!"
            }
        }

        // 7. Memory & past conversation recall
        val asksMemory = listOf(
            "ماذا تعرف عني", "شو تعرف عني", "ايش تعرف عني", "وش تعرف عني", "ماذا تتذكر",
            "الذاكره", "ذاكرتك", "ما اسمي", "اسمي ايش", "وش اسمي", "المحادثات السابقه", "ماذا قلت لك",
            "what do you remember", "what do you know about me", "my name", "my memories", "past chats"
        ).any { norm.contains(it) }
        if (asksMemory) {
            if (!memoryEnabled) {
                return if (replyArabic) {
                    "ميزة **الذاكرة** غير مفعّلة الآن.\nفعّلها من **الإعدادات ← الذاكرة** حتى أتذكر معلوماتك ومحادثاتك السابقة."
                } else {
                    "**Memory** is currently turned off.\nEnable it in **Settings → Memory** so I can recall your details and past chats."
                }
            }
            return buildString {
                if (replyArabic) {
                    appendLine("🧠 **ما أتذكره عنك:**")
                    if (name != null) appendLine("- اسمك: **$name**")
                    if (memories.isEmpty()) {
                        appendLine("- لا توجد ذكريات بعد. جرّب: *تذكر أنني أحب البرمجة*.")
                    } else {
                        memories.take(15).forEach { appendLine("- ${it.content}") }
                    }
                    if (recentConversations.isNotEmpty()) {
                        appendLine()
                        appendLine("💬 **أحدث محادثاتك:**")
                        recentConversations.take(5).forEach { appendLine("- ${it.title}") }
                    }
                } else {
                    appendLine("🧠 **What I remember locally:**")
                    if (name != null) appendLine("- Name: **$name**")
                    if (memories.isEmpty()) {
                        appendLine("- No memories saved yet. Try: *Remember that I love Kotlin*.")
                    } else {
                        memories.take(15).forEach { appendLine("- ${it.content}") }
                    }
                    if (recentConversations.isNotEmpty()) {
                        appendLine()
                        appendLine("💬 **Recent chats:**")
                        recentConversations.take(5).forEach { appendLine("- ${it.title}") }
                    }
                }
            }.trim()
        }

        // 8. Math expression evaluator
        val mathResult = trySolveMath(raw, replyArabic)
        if (mathResult != null) return mathResult

        // 9. Text utilities: word/char count
        if (lower.startsWith("احسب عدد") || lower.startsWith("عد ") || lower.startsWith("count words") || lower.startsWith("word count")) {
            val target = raw.substringAfter(":", raw.substringAfter("\n", "")).trim()
            if (target.isNotBlank()) {
                val words = target.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                val chars = target.length
                return if (replyArabic) {
                    "📊 تحليل النص:\n- الكلمات: **$words**\n- الأحرف: **$chars**"
                } else {
                    "📊 Text stats:\n- Words: **$words**\n- Characters: **$chars**"
                }
            }
        }

        // 10. Keyword search across local memories & previous conversations
        val searchTokens = tokens.filter { it.length >= 3 }
        if (searchTokens.isNotEmpty() && memoryEnabled) {
            val matchedMemories = memories.filter { mem ->
                val ml = normalize(mem.content)
                searchTokens.any { ml.contains(it) }
            }.take(3)
            val matchedMessages = (history.map { it.text } + recentCrossMessages.map { it.text })
                .distinct()
                .filter { msg ->
                    val ml = normalize(msg)
                    ml != norm && searchTokens.any { ml.contains(it) }
                }
                .take(3)

            if (matchedMemories.isNotEmpty() || matchedMessages.isNotEmpty()) {
                return buildString {
                    if (replyArabic) {
                        appendLine("🔎 وجدت شيئاً متعلقاً بكلامك في الذاكرة المحلية:")
                        matchedMemories.forEach { appendLine("- 🧠 ${it.content}") }
                        matchedMessages.forEach { appendLine("- 💬 ${it.take(160)}") }
                    } else {
                        appendLine("🔎 Found something related in your local memory:")
                        matchedMemories.forEach { appendLine("- 🧠 ${it.content}") }
                        matchedMessages.forEach { appendLine("- 💬 ${it.take(160)}") }
                    }
                }.trim()
            }
        }

        // 11. Warm, concise conversational fallback (never a confusing wall of error text)
        return if (replyArabic) {
            val lines = listOf(
                "سمعتك$helloName! 😊 أنا الآن في **الوضع المحلي البسيط** (بدون إنترنت)، لذلك قد لا أفهم كل التفاصيل، لكن أقدر أسولف معك ببساطة أو أحل لك مسائل حسابية مثل `12 * 5` أو أقولك الوقت أو نكتة!",
                "فكرت في كلامك لكن قدراتي في **الوضع المحلي** بسيطة ومحدودة بدون إنترنت.\nجرّب تقول: **كيفك**، **نكتة**، **كم الساعة**، أو `25 + 75` — وللإجابات الكاملة بدّل للوضع السحابي من الإعدادات."
            )
            lines[turnSeed % lines.size]
        } else {
            val lines = listOf(
                "I heard you$helloName! 😊 I'm in **simple offline mode**, so my answers are basic — but we can chat, solve math like `12 * 5`, check the time, or tell a joke!",
                "That's a bit beyond my offline abilities right now. Try saying **how are you**, **joke**, **what time is it**, or `25 + 75` — or switch back to online AI in Settings."
            )
            lines[turnSeed % lines.size]
        }
    }

    private fun trySolveMath(input: String, isArabic: Boolean): String? {
        val cleaned = input
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(Regex("^(?:احسب|كم يساوي|حل|calculate|solve|what is)\\s+", RegexOption.IGNORE_CASE), "")
            .replace("=", "")
            .replace("؟", "")
            .replace("?", "")
            .trim()
        if (!Regex("^[0-9.+\\-*/^()\\s]+$").matches(cleaned)) return null
        if (!Regex("[+\\-*/^]").containsMatchIn(cleaned) || cleaned.length > 80) return null

        return try {
            val result = evalExpression(cleaned)
            val formatted = if (result % 1.0 == 0.0 && abs(result) < 1e15) {
                result.toLong().toString()
            } else {
                String.format(Locale.US, "%.6f", result).trimEnd('0').trimEnd('.')
            }
            if (isArabic) {
                "🧮 النتيجة: **`$cleaned = $formatted`**"
            } else {
                "🧮 Result: **`$cleaned = $formatted`**"
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun evalExpression(expr: String): Double {
        return object {
            var pos = -1
            var ch = 0
            fun nextChar() { ch = if (++pos < expr.length) expr[pos].code else -1 }
            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) { nextChar(); return true }
                return false
            }
            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < expr.length) throw IllegalArgumentException("Unexpected char")
                return x
            }
            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    x = when {
                        eat('+'.code) -> x + parseTerm()
                        eat('-'.code) -> x - parseTerm()
                        else -> return x
                    }
                }
            }
            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    x = when {
                        eat('*'.code) -> x * parseFactor()
                        eat('/'.code) -> x / parseFactor()
                        else -> return x
                    }
                }
            }
            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                var x: Double
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    if (!eat(')'.code)) throw IllegalArgumentException("Missing )")
                } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                    while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                    x = expr.substring(startPos, pos).toDouble()
                } else {
                    throw IllegalArgumentException("Invalid token")
                }
                if (eat('^'.code)) x = x.pow(parseFactor())
                return x
            }
        }.parse()
    }
}
