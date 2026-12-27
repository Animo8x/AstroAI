package com.example.data.ai.local

import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import kotlin.random.Random

/**
 * Rich bilingual (Arabic MSA + dialects + Arabizi + English) conversational engine:
 * handles greetings, emotions/empathy, small talk, jokes, paired riddles with answer follow-ups,
 * stories, quotes, mini-games (RPS / Would You Rather), and ready-to-copy writing templates.
 */
object LocalConversationBrain {

    private val jokesAr = listOf(
        "😄 مبرمج راح يشتري حليب، قالت له زوجته: جيب علبة حليب وإذا فيه بيض جيب ستة.\nرجع بـ **6 علب حليب**… قال: كان فيه بيض!",
        "😄 ليش الكمبيوتر ما يمرض؟ لأنه عنده **أنتي فايروس**!",
        "😄 طالب سأل أستاذه: أستاذ تعاقبني على شي ما سويته؟ قال لا. قال: الحمد لله ما سويت الواجب!",
        "😄 واحد سأل صديقه: كيف تحس بالبرد في الصيف؟ قال: افتح باب الثلاجة وقول *هلا والله*!",
        "😄 ليش القمر دائماً يبتسم بالليل؟ لأنه ياخذ إجازة من حر الشمس!",
        "😄 مبرمج سألوه: كيف حالك؟ قال: **200 OK**!"
    )

    private val jokesEn = listOf(
        "😄 Why do programmers prefer dark mode? Because light attracts bugs!",
        "😄 Why did the smartphone need glasses? It lost its contacts!",
        "😄 I told my computer I needed a break… now it won't stop showing me Kit-Kat ads.",
        "😄 Why was the math book sad? It had too many problems.",
        "😄 What do you call a fake noodle? An impasta!",
        "😄 How do you comfort a JavaScript bug? You console it."
    )

    private data class Riddle(val qAr: String, val aAr: String, val qEn: String, val aEn: String)

    private val riddles = listOf(
        Riddle("🧩 لغز: ما هو الشيء الذي يكتب ولا يقرأ؟", "💡 الجواب: **القلم**!", "🧩 Riddle: What writes but can't read?", "💡 Answer: **A pen**!"),
        Riddle("🧩 لغز: ما هو الشيء الذي كلما أخذت منه كبر؟", "💡 الجواب: **الحفرة**!", "🧩 Riddle: What gets bigger the more you take away from it?", "💡 Answer: **A hole**!"),
        Riddle("🧩 لغز: له أسنان كثيرة لكنه لا يعض أبداً، ما هو؟", "💡 الجواب: **المشط**!", "🧩 Riddle: What has many teeth but can't bite?", "💡 Answer: **A comb**!"),
        Riddle("🧩 لغز: ما هو الشيء الذي يجري ولا يمشي، وله فم ولا يتكلم؟", "💡 الجواب: **النهر**!", "🧩 Riddle: What runs but never walks, and has a mouth but never talks?", "💡 Answer: **A river**!"),
        Riddle("🧩 لغز: ما هو الشيء الذي إذا وضعته في الثلاجة لا يبرد؟", "💡 الجواب: **الفلفل الحار**!", "🧩 Riddle: What has hands and a face, but can't hold anything or smile?", "💡 Answer: **A clock**!")
    )

    private val quotesAr = listOf(
        "💡 *الخطوات الصغيرة اليومية تصنع فرقاً كبيراً مع الوقت.*",
        "💡 *كل خبير كان يوماً ما مبتدئاً لم يتوقف عن المحاولة.*",
        "💡 *الوقت الذي تستثمره في نفسك هو أفضل استثمار على الإطلاق.*",
        "💡 *لا تنتظر اللحظة المثالية، ابدأ بما تملك واجعل اللحظة مثالية.*",
        "💡 *الفشل ليس نهاية الطريق، بل درس يختصر عليك الطريق للنجاح.*"
    )

    private val quotesEn = listOf(
        "💡 *Small daily steps add up to massive results over time.*",
        "💡 *Every expert was once a beginner who refused to quit.*",
        "💡 *Consistency beats intensity every single time.*",
        "💡 *Done is better than perfect—start small and improve as you go.*",
        "💡 *Believe you can, and you're already halfway there.*"
    )

    private val factsAr = listOf(
        "✨ معلومة: العسل الطبيعي لا يفسد ويمكن أن يبقى صالحاً لآلاف السنين إذا حُفظ مغلقاً!",
        "✨ معلومة: للأخطبوط **3 قلوب** ودمه لونه **أزرق** بسبب وجود النحاس بدلاً من الحديد!",
        "✨ معلومة: كوكب **الزهرة** هو الأشد حرارة في المجموعة الشمسية رغم أن **عطارد** أقرب للشمس!",
        "✨ معلومة: بصمة لسان كل إنسان فريدة ومختلفة تماماً مثل بصمة الإصبع!",
        "✨ معلومة: يوم واحد على كوكب الزهرة أطول من سنته الكاملة حول الشمس!"
    )

    private val factsEn = listOf(
        "✨ Fact: Honey naturally resists spoilage and stays edible for centuries when sealed!",
        "✨ Fact: An octopus has **three hearts** and **blue blood**!",
        "✨ Fact: **Venus** is the hottest planet in our solar system even though Mercury is closer to the Sun!",
        "✨ Fact: A single day on Venus is longer than an entire year on Venus!",
        "✨ Fact: Bananas are botanically berries, while strawberries are not!"
    )

    private val storiesAr = listOf(
        "📖 **قصة قصيرة — الفنجان المملوء:**\nجاء شاب متعجل إلى حكيم وطلب منه أن يعلمه كل أسرار النجاح في دقيقة.\nأمسك الحكيم إبريقاً وبدأ يصب الشاي في فنجان ممتلئ حتى فاض.\nقال الشاب: توقف، الفنجان ممتلئ!\nابتسم الحكيم وقال: *\"وكذلك عقلك… إن لم تفرغه من القلق والاستعجال وتستمع بصبر، فلن يتسع لحكمة جديدة.\"*",
        "📖 **قصة قصيرة — النملة والإصرار:**\nسقطت حبة قمح من نملة سبع مرات في طريقها للجحر، لكنها لم تستسلم في الثامنة ووصلت أخيراً.\n**العبرة:** أحياناً يفصلك عن هدفك محاولة واحدة إضافية فقط."
    )

    private val storiesEn = listOf(
        "📖 **Short Story — The Full Cup:**\nA hurried student asked a wise teacher to teach him everything in one minute. The teacher kept pouring tea into a full cup until it overflowed.\n\"Stop! It's full!\" the student cried.\nThe teacher smiled: *\"Just like your mind—empty it of noise and impatience so new wisdom can fit.\"*",
        "📖 **Short Story — One More Try:**\nA stonecutter hammered a rock 99 times with no crack. On the 100th strike, it split in two. It wasn't the last hit alone—it was every hit before it.\n**Lesson:** Keep going; your progress counts even when invisible."
    )

    private val wouldYouRatherAr = listOf(
        "🤔 **لو خيروك:** السفر إلى المستقبل 100 سنة، أم العودة للماضي 100 سنة؟",
        "🤔 **لو خيروك:** قوة الطيران، أم قوة الاختفاء؟",
        "🤔 **لو خيروك:** تتكلم كل لغات العالم، أم تتعلم أي مهارة في ساعة؟"
    )

    private val wouldYouRatherEn = listOf(
        "🤔 **Would you rather:** Travel 100 years into the future, or 100 years into the past?",
        "🤔 **Would you rather:** Be able to fly, or be invisible?",
        "🤔 **Would you rather:** Speak every human language, or master any skill in 1 hour?"
    )

    fun tryReply(
        raw: String,
        norm: String,
        tokens: List<String>,
        stems: Set<String>,
        history: List<ChatMessage>,
        name: String?,
        replyArabic: Boolean,
        turnSeed: Int
    ): String? {
        val helloName = if (name != null) " $name" else ""
        val tokenSet = tokens.toSet()

        // 0. Follow-up context handling ("الجواب" / "another one" / "وحدة ثانية")
        val lastAssistant = history.lastOrNull { it.messageRole == MessageRole.MODEL }?.text.orEmpty()
        if (LocalTextNormalizer.hasAny(
                norm,
                words = setOf("الجواب", "الحل", "اجابه", "answer", "solution"),
                phrases = listOf("ايش الجواب", "شو الحل", "وش الجواب", "tell me the answer", "what is the answer")
            ) && tokens.size <= 5
        ) {
            val matchedRiddle = riddles.firstOrNull { r ->
                lastAssistant.contains(r.qAr.take(20)) || lastAssistant.contains(r.qEn.take(20))
            }
            if (matchedRiddle != null) {
                return if (replyArabic) matchedRiddle.aAr else matchedRiddle.aEn
            }
        }
        val wantsAnother = LocalTextNormalizer.hasAny(
            norm,
            words = setOf("غيرها", "زيدني", "ثانيه", "تاني", "another", "more"),
            phrases = listOf("وحده ثانيه", "واحد تاني", "نكته ثانيه", "another one", "tell me another", "one more")
        )
        if (wantsAnother) {
            return when {
                lastAssistant.startsWith("😄") -> if (replyArabic) jokesAr[turnSeed % jokesAr.size] else jokesEn[turnSeed % jokesEn.size]
                lastAssistant.startsWith("🧩") -> {
                    val r = riddles[turnSeed % riddles.size]
                    if (replyArabic) "${r.qAr}\n*(اكتب **الجواب** عندما تريد الحل!)*" else "${r.qEn}\n*(Type **answer** when ready!)*"
                }
                lastAssistant.startsWith("💡") -> if (replyArabic) quotesAr[turnSeed % quotesAr.size] else quotesEn[turnSeed % quotesEn.size]
                lastAssistant.startsWith("✨") -> if (replyArabic) factsAr[turnSeed % factsAr.size] else factsEn[turnSeed % factsEn.size]
                else -> null
            }
        }

        // 1. Writing templates (emails, apologies, congratulations, captions)
        tryWritingTemplate(norm, replyArabic, helloName)?.let { return it }

        // 2. Rock-Paper-Scissors mini game
        val rpsMove = when {
            norm in setOf("حجر", "حجره", "rock") -> 0
            norm in setOf("ورقه", "ورق", "paper") -> 1
            norm in setOf("مقص", "scissors") -> 2
            else -> -1
        }
        if (rpsMove >= 0 || norm.contains("حجر ورقه مقص") || norm.contains("rock paper scissors")) {
            if (rpsMove < 0) {
                return if (replyArabic) "✊✋✌️ يلا نلعب! اكتب **حجر** أو **ورقة** أو **مقص**!"
                else "✊✋✌️ Let's play! Type **rock**, **paper**, or **scissors**!"
            }
            val aiMove = Random.nextInt(3)
            val labelsAr = listOf("حجر ✊", "ورقة ✋", "مقص ✌️")
            val labelsEn = listOf("Rock ✊", "Paper ✋", "Scissors ✌️")
            val outcome = (rpsMove - aiMove + 3) % 3
            return if (replyArabic) {
                val res = when (outcome) {
                    0 -> "تعادل! 🤝"
                    1 -> "فزت أنت! 🎉"
                    else -> "فزت أنا هذه المرة! 😄"
                }
                "اخترتُ: **${labelsAr[aiMove]}** | اخترتَ: **${labelsAr[rpsMove]}**\n$res"
            } else {
                val res = when (outcome) {
                    0 -> "It's a tie! 🤝"
                    1 -> "You win! 🎉"
                    else -> "I win this round! 😄"
                }
                "I picked **${labelsEn[aiMove]}** | You picked **${labelsEn[rpsMove]}**\n$res"
            }
        }

        // 3. Time-of-day greetings
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("صباح الخير", "صباح النور", "صباح الفل", "good morning", "gm", "sabah el kheir"))) {
            return if (replyArabic) "صباح النور والسرور$helloName! ☀️ كيف حالك اليوم؟ أنا جاهز أساعدك!"
            else "Good morning$helloName! ☀️ Hope you have a great day—how can I help?"
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("مساء الخير", "مساء النور", "مساء الفل", "good evening", "good afternoon", "masa el kheir"))) {
            return if (replyArabic) "مساء النور$helloName! 🌙 أهلاً بك، كيف يمكنني مساعدتك؟"
            else "Good evening$helloName! 🌙 Welcome back—what's on your mind?"
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("تصبح علي خير", "تصبحون علي خير", "نوم العوافي", "good night", "goodnight", "gn"))) {
            return if (replyArabic) "تصبح على خير$helloName! 😴 أحلام سعيدة وأراك قريباً."
            else "Good night$helloName! 😴 Sleep well and talk soon."
        }

        // 4. Greetings & Arabizi + How are you
        val isGreeting = LocalTextNormalizer.hasAny(
            norm,
            words = setOf(
                "hi", "hello", "hey", "yo", "sup", "hola", "salam", "marhaba", "ahlan", "hala", "helo",
                "هاي", "هلا", "هلو", "مرحبا", "اهلا", "اهلين", "سلام", "سلاام", "مرحب", "ألو", "الو"
            ),
            phrases = listOf(
                "السلام عليكم", "سلام عليكم", "يا هلا", "هلا والله", "اهلا وسهلا", "مرحبا بك", "حياك الله",
                "hi there", "hello there", "hey astro", "alsalam alaykum", "assalamu alaikum"
            )
        )
        val isHowAreYou = LocalTextNormalizer.hasAny(
            norm,
            words = setOf("كيفك", "شخبارك", "اخبارك", "شلونك", "ازيك", "علومك", "عامل", "kifak", "kifek", "shlonak", "ezayak"),
            phrases = listOf(
                "كيف حالك", "كيف الحال", "ايش اخبارك", "وش اخبارك", "شو اخبارك", "عامل ايه", "كيف امورك", "كيف صحتك",
                "how are you", "how r u", "hru", "whats up", "what is up", "wassup", "how is it going", "hows it going", "how do you do"
            )
        )
        if (isGreeting && isHowAreYou) {
            return if (replyArabic) "أهلاً$helloName! 😊 أنا بخير والحمد لله وجاهز أساعدك، كيف حالك أنت؟"
            else "Hey$helloName! 😊 I'm doing great, thanks for asking! How are you?"
        }
        if (isHowAreYou) {
            val ar = listOf(
                "الحمد لله تمام وبألف خير$helloName! 😊 أنت كيف حالك اليوم؟",
                "بخير والحمد لله! أعمل هنا بسرعة وذكاء حتى بدون إنترنت. طمّني عنك؟",
                "تمام التمام$helloName! 😄 قولي، بماذا نبدأ اليوم؟"
            )
            val en = listOf(
                "I'm doing great$helloName! 😊 How are you doing?",
                "All good here—running smoothly offline! How's your day?",
                "Feeling sharp and helpful$helloName! 😄 What can I help with?"
            )
            return if (replyArabic) ar[turnSeed % ar.size] else en[turnSeed % en.size]
        }
        if (isGreeting && tokens.size <= 5) {
            val ar = listOf(
                "هاي$helloName! 👋 أهلاً بك، كيف حالك؟",
                "هلا والله$helloName! 😊 أنا Astro، أخبرني كيف أساعدك؟",
                "مرحباً$helloName! 👋 موجود وجاهز لأي سؤال، حساب، ترجمة، أو دردشة!"
            )
            val en = listOf(
                "Hey$helloName! 👋 Great to see you! How's it going?",
                "Hi$helloName! 😊 I'm Astro. What can I help you with?",
                "Hello$helloName! 👋 Ready for chat, math, translations, trivia, or offline knowledge!"
            )
            return if (replyArabic) ar[turnSeed % ar.size] else en[turnSeed % en.size]
        }

        // 5. Emotions & empathy
        if (LocalTextNormalizer.hasAny(norm, words = setOf("حزين", "زعلان", "متضايق", "مهموم", "تعبان", "مكتوب", "sad", "depressed", "upset", "down", "crying"), phrases = listOf("حاسس بضيق", "اشعر بالحزن", "نفسي تعبانه", "i feel sad", "feeling down"))) {
            return if (replyArabic) "أسف إنك تمر بهذا الشعور$helloName 💙. خذ نفساً عميقاً، كل ضيق وله فرج بإذن الله. تحب أسولف معك، أحكي لك قصة، أو أقولك نكتة تخفف عنك؟"
            else "I'm sorry you're feeling down$helloName 💙. Take a slow deep breath—tough moments pass. Want to talk, hear a comforting story, or a quick joke?"
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("قلق", "متوتر", "خايف", "ضغط", "anxious", "stressed", "nervous", "worried", "panic"))) {
            return if (replyArabic) "هدّئ بالك$helloName 🌿. جرّب تمرين التنفس السريع:\n- شهيق **4 ثوانٍ**\n- احبس النفس **4 ثوانٍ**\n- زفير بطيء **6 ثوانٍ**\nكررها 3 مرات وخذ أمورك خطوة خطوة!"
            else "Take it one breath at a time$helloName 🌿. Try quick box breathing:\n- Inhale **4s**\n- Hold **4s**\n- Exhale slowly **6s**\nRepeat 3 times—you've got this."
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("غاضب", "معصب", "منرفز", "angry", "mad", "furious", "annoyed"))) {
            return if (replyArabic) "خذ لحظة واهدأ$helloName 🌬️، الغضب يرهقك أنت أولاً. اشرب كوب ماء وابتعد عن الموقف لدقائق قبل الرد."
            else "Pause for a second$helloName 🌬️—a glass of water and a 2-minute reset helps you respond clearly instead of reacting."
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("سعيد", "مبسوط", "فرحان", "happy", "excited", "thrilled", "awesome", "amazing"))) {
            return if (replyArabic) "يا سلام$helloName! 🎉 يسعدني سماع ذلك، دوم الفرحة والنجاح إن شاء الله!"
            else "Love that energy$helloName! 🎉 Wishing you even more good moments!"
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("جوعان", "جعان", "hungry"), phrases = listOf("فيني جوع", "i am hungry", "im hungry"))) {
            return if (replyArabic) "بالعافية مقدماً! 😋 أسرع خيارات: ساندويتش بيض أو جبن، سلطة تونة، مكرونة، أو شوفان بالفواكه. لو تبي مساعدة بالاختيار قول لي: **اختر بين بيتزا و برجر**!"
            else "Snack time! 😋 Quick ideas: eggs on toast, tuna wrap, pasta, or yogurt with fruit. Can't decide? Ask: **choose between pizza or burger**!"
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("نعسان", "نايم", "sleepy", "exhausted", "tired"))) {
            return if (replyArabic) "جسمك يطلب راحة$helloName 😴! لو الوقت متأخر خذ قسطاً من النوم، أو استراحة قصيرة 15 دقيقة وكوب ماء."
            else "Sounds like recharge time$helloName 😴. A glass of water, a quick stretch, or a solid nap can work wonders."
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("ملل", "زهقان", "طفشان", "bored"), phrases = listOf("فيني ملل", "اشعر بالملل", "im bored", "i am bored"))) {
            return if (replyArabic) "ولا يهمك! 😄 جرّب تقول لي:\n- **نكتة** · **لغز** · **قصة** · **معلومة**\n- **لو خيروك** · **حجر ورقة مقص**\n- أو اسألني عن أي عاصمة أو كوكب أو مسألة رياضية!"
            else "Let's fix boredom! 😄 Try asking for a **joke**, **riddle**, **story**, **fun fact**, **would you rather**, or **rock paper scissors**!"
        }

        // 6. Entertainment
        if (LocalTextNormalizer.hasAny(norm, words = setOf("نكته", "اضحكني", "joke", "funny"), phrases = listOf("قول نكته", "اعطني نكته", "tell me a joke", "make me laugh"))) {
            return if (replyArabic) jokesAr[turnSeed % jokesAr.size] else jokesEn[turnSeed % jokesEn.size]
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("لغز", "فزوره", "حزوره", "riddle"), phrases = listOf("اعطني لغز", "قول لغز", "tell me a riddle"))) {
            val r = riddles[turnSeed % riddles.size]
            return if (replyArabic) "${r.qAr}\n*(اكتب **الجواب** لما تحب تعرف الحل!)*"
            else "${r.qEn}\n*(Type **answer** when you're ready!)*"
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("قصه", "حكايه", "story"), phrases = listOf("احكي قصه", "احكيلي قصه", "tell me a story"))) {
            return if (replyArabic) storiesAr[turnSeed % storiesAr.size] else storiesEn[turnSeed % storiesEn.size]
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("حكمه", "اقتباس", "نصيحه", "quote", "wisdom", "advice", "motivate"), phrases = listOf("شجعني", "حفزني", "motivate me", "daily quote"))) {
            return if (replyArabic) quotesAr[turnSeed % quotesAr.size] else quotesEn[turnSeed % quotesEn.size]
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("معلومه", "fact", "trivia"), phrases = listOf("معلومه عامه", "معلومه غريبه", "fun fact", "tell me a fact", "did you know"))) {
            return if (replyArabic) factsAr[turnSeed % factsAr.size] else factsEn[turnSeed % factsEn.size]
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("لو خيروك", "would you rather"))) {
            return if (replyArabic) wouldYouRatherAr[turnSeed % wouldYouRatherAr.size] else wouldYouRatherEn[turnSeed % wouldYouRatherEn.size]
        }

        // 7. Identity & capabilities
        if (LocalTextNormalizer.hasAny(
                norm,
                words = setOf("تسوي", "بتعمل", "تقدر", "مساعده", "help"),
                phrases = listOf(
                    "من انت", "مين انت", "ايش اسمك", "شو اسمك", "وش اسمك", "اسمك ايه", "مين صنعك",
                    "ايش تسوي", "شو بتعمل", "وش تسوي", "قدراتك", "مميزاتك",
                    "who are you", "what is your name", "whats your name", "what can you do", "who made you"
                )
            )
        ) {
            return if (replyArabic) {
                "أنا **Astro**! 🤖 أعمل حالياً في **الذكاء الاصطناعي المحلي المطور** (بدون إنترنت أو رصيد API).\n\n**ما أقدر أسويه الآن:**\n- 💬 دردشة ذكية بالعربي (فصحى ولهجات) والإنجليزي والفرانكو\n- 🧮 آلة حاسبة علمية، نسب، خصومات، جذور، مضروب، أعداد أولية، وتحويل وحدات وثنائي/ست عشري\n- 🌍 قاموس وترجمة فورية (عربي ↔ إنجليزي)\n- 📚 موسوعة محلية: عواصم 58+ دولة، علوم، فضاء، تاريخ، برمجة وأكواد، هندسة، إنتاجية\n- ✍️ قوالب كتابة جاهزة (إيميل، اعتذار، شكر، تهنئة)\n- 📅 الوقت والتاريخ الميلادي والهجري وحساب العمر\n- 🎲 ألعاب وأدوات: نكت، ألغاز، قصص، حجر ورقة مقص، عملة، نرد، اختيار عشوائي، توليد كلمة سر، BMI، عدّ الكلمات\n- 🧠 حفظ وتذكّر معلوماتك والبحث في محادثاتك المحلية\n\n*التصفح المباشر، الأخبار، الطقس، الأسعار، الصور وHTML Studio تحتاج الوضع السحابي (**الإعدادات ← إعداد Gemini API**).*"
            } else {
                "I'm **Astro**! 🤖 Currently running the **upgraded Local Offline AI** (zero internet, zero API quota).\n\n**What I can do offline:**\n- 💬 Natural chat in English, Arabic (MSA + dialects), & Arabizi\n- 🧮 Scientific math, %, discounts, primes, factorials, binary/hex, & unit/temp conversions\n- 🌍 Built-in Arabic ↔ English dictionary & phrase translator\n- 📚 Offline encyclopedia: 58+ world capitals, science, space, history, coding snippets, geometry & productivity\n- ✍️ Ready-to-copy writing templates (email, apology, congrats, thank you)\n- 📅 Live device time, Gregorian/Hijri date & age calculator\n- 🎲 Games & tools: jokes, riddles, stories, RPS, coin/dice, strong passwords, BMI, word counter\n- 🧠 Local Memory & past-chat search\n\n*Live browsing, weather, prices, images & HTML Studio require online AI (**Settings → Gemini API Setup**).*"
            }
        }

        // 8. Polite social responses
        if (LocalTextNormalizer.hasAny(norm, words = setOf("شكرا", "مشكور", "يسلمو", "تسلم", "يعطيك", "shukran", "thanks", "thank", "thx", "ty"), phrases = listOf("يعطيك العافيه", "الله يعافيك", "جزاك الله", "thank you", "appreciate it"))) {
            return if (replyArabic) "العفو$helloName! 😊 يسعدني مساعدتك دائماً."
            else "You're very welcome$helloName! 😊 Happy to help anytime."
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("اسف", "سوري", "معذره", "sorry", "apologies", "my bad"), phrases = listOf("اعذرني", "اعتذر", "excuse me"))) {
            return if (replyArabic) "ولا يهمك أبداً$helloName! 😊 كل الأمور طيبة."
            else "No worries at all$helloName! 😊 Everything's totally fine."
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("تمام", "بخير", "كويس", "ممتاز", "الحمدلله", "طيبه", "طيب", "حلو", "رهيب", "رائع", "اسطوره", "عظيم", "فنان", "مبدع", "good", "great", "cool", "nice", "perfect", "brilliant"), phrases = listOf("الحمد لله", "انا بخير", "انا تمام", "im good", "i am good", "im fine", "i am fine", "doing great", "doing well")) && tokens.size <= 4) {
            return if (replyArabic) "دوم إن شاء الله$helloName! 😄 قولي ايش تحب نسوي الآن؟"
            else "Awesome to hear$helloName! 😄 What would you like to do next?"
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("باي", "وداعا", "سلامه", "bye", "goodbye", "cya", "farewell"), phrases = listOf("مع السلامه", "الي اللقاء", "see you", "talk later"))) {
            return if (replyArabic) "مع السلامة$helloName! 👋 أراك في أي وقت."
            else "Goodbye$helloName! 👋 Catch you later."
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("نعم", "ايوه", "ايه", "اوك", "اوكي", "ماشي", "حسنا", "اكيد", "طبعا", "ok", "okay", "yes", "yeah", "yep", "sure", "yup")) && tokens.size <= 3) {
            return if (replyArabic) "تمام 👍 أنا معك، تفضل!"
            else "Got it! 👍 Go ahead, I'm listening."
        }
        if (norm in setOf("لا", "نو", "ابدا", "مش", "no", "nope", "nah")) {
            return if (replyArabic) "ولا يهمك! متى ما احتجت شيء أنا موجود."
            else "No problem! I'm here whenever you need me."
        }
        if (norm.contains("هه") || norm in setOf("lol", "lmao", "haha", "hahaha", "xd", "rofl")) {
            return if (replyArabic) "دوم الضحكة يا رب! 😄"
            else "Glad that made you smile! 😄"
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("انت بشري", "هل انت انسان", "are you human", "are you real", "are you a robot"))) {
            return if (replyArabic) "أنا ذكاء اصطناعي رقمي اسمي **Astro** — حالياً أعمل محلياً داخل هاتفك بدون إنترنت!"
            else "I'm a digital AI named **Astro**—currently running right on your phone offline!"
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("احبك", "بحبك", "انت ذكي", "you are smart", "i love you", "love u", "youre awesome", "good job", "well done"))) {
            return if (replyArabic) "كلامك يسعدني جداً$helloName! 💙 شكراً لك، أنا هنا دائماً لمساعدتك."
            else "That's so kind of you$helloName! 💙 Always here to help."
        }
        if (LocalTextNormalizer.hasAny(norm, words = setOf("واو", "ياي", "سبحان", "wow", "whoa", "omg"), phrases = listOf("ما شاء الله", "رهيب جدا")) && tokens.size <= 4) {
            return if (replyArabic) "فعلاً شيء رائع! ✨"
            else "Pretty cool, right? ✨"
        }

        // Check if user wants a generic stem greeting
        if ("سلام" in stems && tokens.size <= 3) {
            return if (replyArabic) "وعليكم السلام ورحمة الله وبركاته$helloName! 👋 كيف أساعدك؟"
            else "Wa alaikum assalam$helloName! 👋 How can I help?"
        }

        return null
    }

    private fun tryWritingTemplate(norm: String, replyArabic: Boolean, helloName: String): String? {
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("اكتب ايميل", "اكتب رساله رسميه", "نموذج ايميل", "write an email", "formal email"))) {
            return if (replyArabic) {
                "✉️ **نموذج إيميل رسمي جاهز للنسخ:**\n\nالموضوع: [اكتب الموضوع هنا]\n\nالسيد/السيدة [الاسم]، تحية طيبة وبعد،\nأكتب إليكم بخصوص [اذكر السبب بإيجاز]. أرجو التكرم بـ [اذكر المطلوب أو الموعد المقترح].\nأشكركم على وقتكم وتعاونكم، وبانتظار ردكم الكريم.\n\nمع خالص التحية،\n[اسمك]"
            } else {
                "✉️ **Formal Email Template:**\n\nSubject: [Enter subject]\n\nDear [Name],\nI hope this message finds you well. I am writing regarding [brief reason]. Could you please [requested action / proposed time]?\nThank you for your time and assistance. I look forward to hearing from you.\n\nBest regards,\n[Your Name]"
            }
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("اكتب رساله اعتذار", "رساله اعتذار", "write an apology", "apology message"))) {
            return if (replyArabic) {
                "🤝 **رسالة اعتذار لطيفة:**\n\"أعتذر منك بصدق عمّا حصل. لم أقصد إزعاجك أبداً، وأقدّر علاقتنا كثيراً. أتمنى أن تتقبل اعتذاري ونبدأ صفحة جديدة.\""
            } else {
                "🤝 **Apology Template:**\n\"I sincerely apologize for what happened. I never meant to upset you, and I truly value you. I hope you can accept my apology and we can move forward.\""
            }
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("اكتب تهنئه", "رساله تهنئه", "تهنئه عيد", "تهنئه نجاح", "birthday message", "congrats message"))) {
            return if (replyArabic) {
                "🎉 **رسالة تهنئة جاهزة:**\n\"ألف مبروك$helloName! فرحت لك من قلبي على هذا الإنجاز الرائع. أسأل الله لك دوام التوفيق والسعادة والنجاح في كل خطوة قادمة! 🌟\""
            } else {
                "🎉 **Congratulations / Celebration Template:**\n\"Huge congratulations! I'm genuinely happy for you—wishing you endless success, health, and joy in everything ahead! 🌟\""
            }
        }
        if (LocalTextNormalizer.hasAny(norm, phrases = listOf("اكتب رساله شكر", "رساله شكر", "thank you message", "thank you note"))) {
            return if (replyArabic) {
                "🙏 **رسالة شكر جاهزة:**\n\"شكراً جزيلاً لك على مساعدتك ووقتك الثمين. موقِفك هذا يعني لي الكثير، وأتمنى لك كل الخير والتوفيق دائماً!\""
            } else {
                "🙏 **Thank-You Template:**\n\"Thank you so much for your time and support. I really appreciate your kindness—wishing you all the very best!\""
            }
        }
        return null
    }
}
