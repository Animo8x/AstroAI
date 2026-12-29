package com.example.data.ai

import com.example.data.ai.local.LocalConversationBrain
import com.example.data.ai.local.LocalKnowledgeBase
import com.example.data.ai.local.LocalMathAndUnitEngine
import com.example.data.ai.local.LocalTextNormalizer
import com.example.data.ai.local.LocalTranslator
import com.example.data.local.CachedMessageEntity
import com.example.data.local.MemoryEntity
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import kotlin.math.abs

/**
 * Powerful modular on-device offline AI assistant used when Local Fallback AI is enabled
 * in Settings -> Gemini API (e.g., when API quota is exhausted or offline).
 *
 * Orchestrates:
 * - LocalTextNormalizer (Arabic diacritics/digits/stemming/fuzzy matching + Arabizi)
 * - LocalTranslator (bidirectional Arabic <-> English offline dictionary & phrase translator)
 * - LocalMathAndUnitEngine (scientific calculator, %, discounts, primes, base conversion,
 *   unit/temp conversions, Hijri/Gregorian clock, age calc, coin/dice/RPS/passwords/BMI/stats)
 * - LocalConversationBrain (MSA + Gulf/Egyptian/Levantine/Maghrebi + Arabizi + English chat,
 *   empathy, follow-up context, jokes, paired riddles, stories, quotes, writing templates)
 * - LocalKnowledgeBase (58+ world capitals/countries, science, space, heritage, history,
 *   programming snippets, geometry formulas, study/sleep/CV productivity guides)
 * - Local Memory & cross-conversation search
 *
 * Stays 100% honest offline: never fakes web browsing, live news/weather/prices,
 * image generation, or HTML Studio project creation.
 */
object LocalFallbackAi {

    /**
     * Deterministic on-device fact extractor used when Memory is enabled.
     * Captures clear Arabic and English personal facts and explicit "remember" instructions.
     */
    fun extractCandidateMemories(userText: String): List<String> {
        val text = userText.trim()
        if (text.length < 4 || text.length > 500) return emptyList()
        val found = mutableListOf<String>()

        val arPatterns = listOf(
            Regex("(?:تذكر أن|تذكر ان|احفظ في ذاكرتك|احفظ عندك|لا تنسَ أن|لا تنسى أن|سجل عندك)[:\\s]+(.+)", RegexOption.IGNORE_CASE),
            Regex("(?:اسمي|أنا اسمي|انا اسمي|نادني|ناديني)\\s+([^\\n,.،!?]{2,40})"),
            Regex("(?:أعيش في|اعيش في|أسكن في|اسكن في|من دولة|أنا من|انا من)\\s+([^\\n,.،!?]{2,40})"),
            Regex("(?:أعمل|اعمل|وظيفتي|مهنتي|أدرس|ادرس|تخصصي)\\s+([^\\n,.،!?]{2,60})"),
            Regex("(?:أحب|احب|أفضل|افضل|هوايتي|مفضلي)\\s+([^\\n,.،!?]{2,60})"),
            Regex("(?:عمري|سني)\\s+([^\\n,.،!?]{1,20})")
        )
        val enPatterns = listOf(
            Regex("(?:remember that|save to memory|don't forget that|note that)[:\\s]+(.+)", RegexOption.IGNORE_CASE),
            Regex("(?:my name is|call me)\\s+([^\\n,.!?]{2,40})", RegexOption.IGNORE_CASE),
            Regex("(?:i live in|i am from|i'm from)\\s+([^\\n,.!?]{2,40})", RegexOption.IGNORE_CASE),
            Regex("(?:i work as|my job is|i study|my major is)\\s+([^\\n,.!?]{2,60})", RegexOption.IGNORE_CASE),
            Regex("(?:i like|i love|i prefer|my hobby is|my favorite)\\s+([^\\n,.!?]{2,60})", RegexOption.IGNORE_CASE),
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
        val norm = LocalTextNormalizer.normalize(raw)
        val tokens = LocalTextNormalizer.tokenize(norm)
        val tokenSet = tokens.toSet()
        val stems = LocalTextNormalizer.stemSet(tokens)
        val name = profile?.preferredName?.trim()?.takeIf { it.isNotBlank() }
        val helloName = if (name != null) " $name" else ""
        val turnSeed = abs(history.size + raw.hashCode())
        val replyArabic = LocalTextNormalizer.detectArabic(raw, isArabic)

        // 1. Honest offline guardrails: Image Generation & HTML Studio require online AI
        val asksImage = LocalTextNormalizer.hasAny(
            norm,
            phrases = listOf("ارسم", "انشئ صوره", "سوي صوره", "صمم صوره", "ولد صوره", "generate image", "create image", "make an image", "draw me", "draw a ")
        )
        val asksHtml = LocalTextNormalizer.hasAny(
            norm,
            phrases = listOf("كود موقع", "اصنع لعبه", "سوي لعبه", "سوي موقع", "صمم موقع", "ابني موقع", "build a game", "create a website", "make a website", "html studio")
        )
        if (asksImage) {
            return if (replyArabic) {
                "🎨 يمكنك إنشاء الصور مباشرة الآن! اضغط قائمة **ثلاث نقاط (⋮)** ← **إنشاء صورة** واكتب وصفك وسيتم تنفيذ طلبك فوراً (عند توفر الإنترنت)."
            } else {
                "🎨 You can generate images right now! Tap the **3-dots (⋮)** menu → **Generate Image** and describe what you want (when online)."
            }
        }
        if (asksHtml) {
            return if (replyArabic) {
                "🧩 مشاريع **HTML Studio** تحتاج الوضع السحابي.\nيمكنك التبديل من: **الإعدادات ← مزود الذكاء الاصطناعي ومفاتيح API**."
            } else {
                "🧩 **HTML Studio** requires online AI.\nSwitch anytime in **Settings → AI Providers & API Keys**."
            }
        }

        // 2. Date / Time / Hijri / Age calculator
        LocalMathAndUnitEngine.tryHandleDateTime(norm, replyArabic)?.let { return it }

        // 3. Explicit memory save & personal introductions (before generic chat)
        val extracted = extractCandidateMemories(raw)
        val explicitRemember = norm.contains("تذكر") || norm.contains("احفظ") || norm.contains("سجل عندك") ||
            norm.contains("remember") || norm.contains("save to memory")
        val asksQuestion = raw.contains("؟") || raw.contains("?") ||
            norm.startsWith("ما ") || norm.startsWith("ايش ") || norm.startsWith("شو ") || norm.startsWith("وش ") ||
            norm.startsWith("what ") || norm.startsWith("who ")

        if (extracted.isNotEmpty() && !asksQuestion && (explicitRemember || extracted.isNotEmpty())) {
            return if (memoryEnabled) {
                if (replyArabic) {
                    "تمام$helloName! 🧠 حفظت هذا في ذاكرتك المحلية:\n- **${extracted.joinToString("**\n- **")}**\n\nسأتذكره معك في كل المحادثات!"
                } else {
                    "Got it$helloName! 🧠 Saved to your local memory:\n- **${extracted.joinToString("**\n- **")}**\n\nI'll remember it across chats!"
                }
            } else if (explicitRemember) {
                if (replyArabic) {
                    "ميزة **الذاكرة** غير مفعّلة الآن. فعّلها من **الإعدادات ← الذاكرة** حتى أحفظ معلوماتك وأتذكرها لك."
                } else {
                    "**Memory** is currently off. Enable it in **Settings → Memory** so I can remember this permanently."
                }
            } else {
                if (replyArabic) {
                    "تشرفت بك$helloName! 👋 (لتفعيل حفظ معلوماتك في الذاكرة افتح **الإعدادات ← الذاكرة**)."
                } else {
                    "Nice to know$helloName! 👋 (Enable **Settings → Memory** so I can save this permanently)."
                }
            }
        }

        // 4. Greetings, dialects, Arabizi, empathy, games, riddles, writing templates & follow-ups
        LocalConversationBrain.tryReply(raw, norm, tokens, stems, history, name, replyArabic, turnSeed)?.let { return it }

        // 5. Honest offline guardrail: Live Web / Browsing / News / Weather / Real-time prices
        val asksLiveWeb = LocalTextNormalizer.hasAny(
            norm,
            words = setOf("الطقس", "الاخبار", "اخبار", "جوجل", "تصفح", "روابط", "رابط", "مباراه", "مباريات", "طقس", "news", "weather", "browse", "google", "bitcoin", "stock"),
            phrases = listOf(
                "حاله الجو", "سعر الدولار", "سعر الذهب", "سعر البيتكوين", "سعر اليوم", "كم سعر",
                "ابحث في جوجل", "ابحث في النت", "اخر الاخبار", "مواقع تواصل", "اعطيني مواقع", "روابط مواقع",
                "latest news", "stock price", "live score", "exchange rate", "search the web", "social media links"
            )
        )
        if (asksLiveWeb) {
            return if (replyArabic) {
                "🌐 أنا الآن في **الذكاء الاصطناعي المحلي (بدون إنترنت)**، لذلك **التصفح المباشر والأخبار والطقس والأسعار الحالية** لا تعمل في هذا الوضع.\n\nلكن بدون نت أستطيع مساعدتك في: الدردشة، الترجمة، الحسابات العلمية وتحويل الوحدات، الموسوعة (العواصم والعلوم والبرمجة والتاريخ)، النكت والألغاز، وقوالب الكتابة!\n*(للتصفح المباشر بدّل من: **الإعدادات ← إعداد Gemini API**)*."
            } else {
                "🌐 I'm in **Local Offline AI** mode (no internet), so **live browsing, news, weather, and real-time prices** aren't available here.\n\nOffline I can still help with chat, Arabic↔English translation, scientific math & unit conversion, world capitals, science/coding knowledge, jokes, riddles, and writing templates!\n*(Switch back in **Settings → Gemini API Setup** for live web access.)*"
            }
        }

        // 6. Offline Bidirectional Translator (Arabic <-> English)
        LocalTranslator.tryTranslate(raw, replyArabic)?.let { return it }

        // 7. Random, Password, Text Stats, Reverse & BMI Utilities
        LocalMathAndUnitEngine.tryHandleUtility(raw, norm, replyArabic)?.let { return it }

        // 8. Scientific Math, Percentages, Discounts, Primes, Binary/Hex & Unit/Temp Converter
        LocalMathAndUnitEngine.trySolveMathOrConvert(raw, norm, replyArabic)?.let { return it }

        // 9. Explicit Memory & Past Conversation Recall
        val asksMemory = LocalTextNormalizer.hasAny(
            norm,
            words = setOf("الذاكره", "ذاكرتك"),
            phrases = listOf(
                "ماذا تعرف عني", "شو تعرف عني", "ايش تعرف عني", "وش تعرف عني", "ماذا تتذكر",
                "ما اسمي", "اسمي ايش", "وش اسمي", "المحادثات السابقه", "ماذا قلت لك",
                "what do you remember", "what do you know about me", "my name", "my memories", "past chats"
            )
        )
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
                    appendLine("🧠 **ما أتذكره عنك محلياً:**")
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

        // 10. Offline Encyclopedia & World Capitals (fuzzy + stemmed matching)
        LocalKnowledgeBase.tryAnswer(raw, norm, tokens, stems, replyArabic)?.let { return it }

        // 11. Fuzzy search across local Memories & previous conversations
        val searchTokens = tokens.filter { it.length >= 3 }
        if (searchTokens.isNotEmpty() && memoryEnabled) {
            val matchedMemories = memories.filter { mem ->
                val ml = LocalTextNormalizer.normalize(mem.content)
                searchTokens.any { st -> ml.contains(st) || ml.split(' ').any { LocalTextNormalizer.isFuzzyMatch(it, st) } }
            }.take(3)
            val matchedMessages = (history.map { it.text } + recentCrossMessages.map { it.text })
                .distinct()
                .filter { msg ->
                    val ml = LocalTextNormalizer.normalize(msg)
                    ml != norm && searchTokens.any { st -> ml.contains(st) }
                }
                .take(3)

            if (matchedMemories.isNotEmpty() || matchedMessages.isNotEmpty()) {
                return buildString {
                    if (replyArabic) {
                        appendLine("🔎 وجدت شيئاً متعلقاً بسؤالك في الذاكرة المحلية:")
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

        // 12. Smart, helpful conversational fallback
        val hintsAr = listOf(
            "سمعتك$helloName! 😊 هذا السؤال غير موجود في موسوعتي المحلية حالياً (الوضع بدون إنترنت)، لكنني أقدر أساعدك في:\n- **الترجمة:** *ترجم success*\n- **الحسابات والتحويل:** *15% من 250* أو *حول 10 كم إلى ميل* أو *sqrt(144)*\n- **المعرفة العامة:** *ما عاصمة اليابان؟* أو *اشرح بايثون* أو *الكواكب*\n- **المرح والأدوات:** *لغز*، *نكتة*، *قصة*، *اكتب إيميل*، *ولد كلمة سر*",
            "سؤال رائع$helloName! لكن للإجابة المفتوحة الدقيقة عن كل المواضيع الحديثة أو التصفح المباشر تحتاج تفعيل الوضع السحابي من **الإعدادات ← إعداد Gemini API**.\n\nوحالياً بدون إنترنت جرّب: **اكتب رسالة تهنئة**، **كم هجري اليوم**، **هل 29 عدد أولي**، أو **حجر ورقة مقص**!"
        )
        val hintsEn = listOf(
            "I hear you$helloName! 😊 That topic isn't in my offline knowledge base right now, though I can help offline with:\n- **Translation:** *translate سلام* or *meaning of courage*\n- **Math & Conversions:** *15% of 250*, *10 km to miles*, *sqrt(144)*\n- **Encyclopedia:** *capital of Japan*, *explain Python*, *planets*\n- **Fun & Tools:** *riddle*, *joke*, *story*, *write an email*, *generate password*",
            "Good question$helloName! For deep open-ended topics or live web info, switch to online AI in **Settings → Gemini API Setup**.\n\nOffline, try: **is 29 prime**, **hijri date**, **bmi 75 180**, **flip a coin**, or **rock paper scissors**!"
        )
        return if (replyArabic) hintsAr[turnSeed % hintsAr.size] else hintsEn[turnSeed % hintsEn.size]
    }
}
