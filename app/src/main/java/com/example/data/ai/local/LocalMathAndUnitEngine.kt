package com.example.data.ai.local

import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/**
 * Offline math, scientific calculator, unit converter, date/time/Hijri clock,
 * geometry solver, base converter, BMI, password, and random tools engine.
 */
object LocalMathAndUnitEngine {

    fun tryHandleDateTime(norm: String, replyArabic: Boolean): String? {
        val asksHijri = LocalTextNormalizer.hasAny(
            norm,
            words = setOf("هجري", "هجريه", "الهجري", "hijri", "islamic"),
            phrases = listOf("التاريخ الهجري", "كم هجري", "اليوم هجري", "hijri date", "islamic date")
        )
        val asksTime = LocalTextNormalizer.hasAny(
            norm,
            words = setOf("الساعه", "ساعه", "الوقت", "التاريخ", "تاريخ"),
            phrases = listOf(
                "كم الساعه", "كم الوقت", "ايش التاريخ", "تاريخ اليوم", "شو اليوم", "ايش اليوم", "وش اليوم",
                "what time", "today date", "current date", "what day", "what is the date", "time is it"
            )
        )
        val asksAge = Regex("(?:عمري|احسب عمري|مواليد|ولدت عام|ولدت سنه|born in|age if born|calculate age)\\s*(\\d{4})")
            .find(norm)
        if (asksAge != null) {
            val birthYear = asksAge.groupValues[1].toIntOrNull()
            val thisYear = Calendar.getInstance().get(Calendar.YEAR)
            if (birthYear != null && birthYear in 1900..thisYear) {
                val age = thisYear - birthYear
                return if (replyArabic) {
                    "🎂 إذا وُلدت عام **$birthYear**، فعمرك في **$thisYear** هو تقريباً **$age سنة**."
                } else {
                    "🎂 If you were born in **$birthYear**, you are approximately **$age years old** in **$thisYear**."
                }
            }
        }

        if (!asksHijri && !asksTime) return null

        val now = Date()
        val locale = if (replyArabic) Locale("ar") else Locale.US
        val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(now)
        val timeStr = SimpleDateFormat("HH:mm", locale).format(now)
        val hijriStr = getHijriDateString(replyArabic)

        return if (replyArabic) {
            buildString {
                appendLine("📅 اليوم: **$dateStr**")
                if (hijriStr != null) appendLine("🌙 الهجري: **$hijriStr**")
                append("⏰ الساعة الآن: **$timeStr**")
            }
        } else {
            buildString {
                appendLine("📅 Today is **$dateStr**")
                if (hijriStr != null) appendLine("🌙 Hijri date: **$hijriStr**")
                append("⏰ Device time: **$timeStr**")
            }
        }
    }

    private fun getHijriDateString(isArabic: Boolean): String? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val hijri = java.time.chrono.HijrahDate.now()
                val day = hijri.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
                val month = hijri.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
                val year = hijri.get(java.time.temporal.ChronoField.YEAR)
                val monthsAr = listOf(
                    "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
                    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
                )
                val monthsEn = listOf(
                    "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani", "Jumada al-Ula", "Jumada al-Thani",
                    "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
                )
                val mName = if (isArabic) monthsAr.getOrElse(month - 1) { "$month" }
                else monthsEn.getOrElse(month - 1) { "$month" }
                "$day $mName $year هـ".let { if (isArabic) it else "$day $mName $year AH" }
            }.getOrNull()
        } else null
    }

    fun tryHandleUtility(raw: String, norm: String, replyArabic: Boolean): String? {
        val rawDigits = LocalTextNormalizer.normalizeDigits(raw.trim())

        // Coin flip
        if (LocalTextNormalizer.hasAny(
                norm,
                phrases = listOf("ارمي عمله", "رمي عمله", "قرعه عمله", "ملك او كتابه", "flip a coin", "coin flip", "heads or tails", "toss a coin")
            )
        ) {
            val heads = Random.nextBoolean()
            return if (replyArabic) {
                "🪙 النتيجة: **${if (heads) "ملك (صورة)" else "كتابة"}**"
            } else {
                "🪙 Result: **${if (heads) "Heads" else "Tails"}**"
            }
        }

        // Dice roll
        if (LocalTextNormalizer.hasAny(
                norm,
                phrases = listOf("ارمي نرد", "رمي نرد", "نرد", "roll dice", "roll a die", "roll a dice")
            )
        ) {
            val roll = Random.nextInt(1, 7)
            return if (replyArabic) "🎲 طلع رقم: **$roll**" else "🎲 You rolled: **$roll**"
        }

        // Random number in range
        val randRange = Regex("(?:رقم عشواي|عشواي|random number|random|pick a number).*?(\\d+)\\s*(?:الي|إلى|to|-)\\s*(\\d+)")
            .find(norm)
        if (randRange != null) {
            val a = randRange.groupValues[1].toIntOrNull()
            val b = randRange.groupValues[2].toIntOrNull()
            if (a != null && b != null) {
                val lo = minOf(a, b)
                val hi = maxOf(a, b)
                if (hi > lo && hi - lo <= 1_000_000) {
                    val picked = Random.nextInt(lo, hi + 1)
                    return if (replyArabic) "🎯 الرقم العشوائي بين **$lo** و **$hi**: **$picked**"
                    else "🎯 Random number between **$lo** and **$hi**: **$picked**"
                }
            }
        } else if (norm.contains("رقم عشواي") || norm == "random" || norm == "random number") {
            val picked = Random.nextInt(1, 101)
            return if (replyArabic) "🎯 الرقم العشوائي (1–100): **$picked**"
            else "🎯 Random number (1–100): **$picked**"
        }

        // Choose between options
        val chooseMatch = Regex("^(?:اختر لي بين|اختر بين|اختار بين|choose between|pick between)\\s+(.+)$").find(norm)
        if (chooseMatch != null) {
            val opts = chooseMatch.groupValues[1]
                .split(Regex("\\s+(?:او|أو|or)\\s+|\\s*[,،|]\\s*"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (opts.size >= 2) {
                val chosen = opts[Random.nextInt(opts.size)]
                return if (replyArabic) "🎲 أختار لك: **$chosen**!"
                else "🎲 I pick: **$chosen**!"
            }
        }

        // Password generator
        if (LocalTextNormalizer.hasAny(
                norm,
                phrases = listOf("ولد كلمه سر", "انشئ كلمه سر", "كلمه مرور قويه", "كلمه سر قويه", "generate password", "create password", "random password", "strong password")
            )
        ) {
            val lenMatch = Regex("\\b(\\d{1,2})\\b").find(norm)
            val len = (lenMatch?.groupValues?.get(1)?.toIntOrNull() ?: 16).coerceIn(8, 32)
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#$%&*_-+"
            val pw = buildString(len) {
                repeat(len) { append(chars[Random.nextInt(chars.length)]) }
            }
            return if (replyArabic) {
                "🔐 كلمة مرور قوية ($len خانة):\n`$pw`\n\n*(تم توليدها محلياً بدون إنترنت)*"
            } else {
                "🔐 Strong password ($len chars):\n`$pw`\n\n*(Generated locally offline)*"
            }
        }

        // Word / char / sentence count
        if (norm.startsWith("احسب عدد") || norm.startsWith("عد ") || norm.startsWith("count words") || norm.startsWith("word count")) {
            val target = raw.substringAfter(":", raw.substringAfter("\n", "")).trim()
            if (target.isNotBlank()) {
                val words = target.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                val chars = target.length
                val charsNoSpace = target.count { !it.isWhitespace() }
                val sentences = target.split(Regex("[.!?؟]+")).count { it.trim().isNotEmpty() }.coerceAtLeast(1)
                return if (replyArabic) {
                    "📊 **تحليل النص:**\n- الكلمات: **$words**\n- الأحرف (مع المسافات): **$chars**\n- الأحرف (بدون مسافات): **$charsNoSpace**\n- الجمل: **$sentences**"
                } else {
                    "📊 **Text Stats:**\n- Words: **$words**\n- Characters (with spaces): **$chars**\n- Characters (no spaces): **$charsNoSpace**\n- Sentences: **$sentences**"
                }
            }
        }

        // Reverse text
        if (norm.startsWith("اعكس ") || norm.startsWith("reverse ")) {
            val target = raw.substringAfter(":", raw.substringAfter(" ")).trim()
            if (target.isNotBlank()) {
                return if (replyArabic) "🔁 النص المعكوس:\n`${target.reversed()}`"
                else "🔁 Reversed:\n`${target.reversed()}`"
            }
        }

        // BMI calculator: "bmi 75 180" or "مؤشر كتلة الجسم 75 180"
        if (norm.contains("bmi") || norm.contains("موشر كتله") || norm.contains("كتله الجسم")) {
            val nums = Regex("\\d+(?:\\.\\d+)?").findAll(rawDigits).map { it.value.toDouble() }.toList()
            if (nums.size >= 2) {
                val weight = nums[0]
                val heightRaw = nums[1]
                val heightM = if (heightRaw > 3.0) heightRaw / 100.0 else heightRaw
                if (weight in 20.0..300.0 && heightM in 0.8..2.5) {
                    val bmi = weight / (heightM * heightM)
                    val categoryAr = when {
                        bmi < 18.5 -> "نحافة"
                        bmi < 25.0 -> "وزن مثالي وصحي"
                        bmi < 30.0 -> "زيادة وزن"
                        else -> "سمنة"
                    }
                    val categoryEn = when {
                        bmi < 18.5 -> "Underweight"
                        bmi < 25.0 -> "Normal / Healthy"
                        bmi < 30.0 -> "Overweight"
                        else -> "Obese"
                    }
                    val fmt = formatNum(bmi)
                    return if (replyArabic) {
                        "⚖️ **مؤشر كتلة الجسم (BMI):** **$fmt**\n- التصنيف: **$categoryAr**\n*(مؤشر تقريبي عام ولا يغني عن رأي الطبيب)*"
                    } else {
                        "⚖️ **BMI:** **$fmt**\n- Category: **$categoryEn**\n*(General indicator only, not medical advice)*"
                    }
                }
            }
        }

        return null
    }

    fun trySolveMathOrConvert(raw: String, norm: String, replyArabic: Boolean): String? {
        val rawDigits = LocalTextNormalizer.normalizeDigits(raw.trim())

        // 1. Prime check
        val primeMatch = Regex("(?:هل\\s+(\\d+)\\s+(?:عدد\\s+)?اولي|is\\s+(\\d+)\\s+prime)").find(norm)
        if (primeMatch != null) {
            val nStr = primeMatch.groupValues[1].ifBlank { primeMatch.groupValues[2] }
            val n = nStr.toLongOrNull()
            if (n != null && n in 0..10_000_000_000L) {
                val prime = isPrime(n)
                return if (replyArabic) {
                    if (prime) "✅ نعم، **$n** هو **عدد أولي** (لا يقبل القسمة إلا على 1 وعلى نفسه)."
                    else "❌ لا، **$n** ليس عدداً أولياً."
                } else {
                    if (prime) "✅ Yes, **$n** is a **prime number**."
                    else "❌ No, **$n** is **not** a prime number."
                }
            }
        }

        // 2. Base conversion (binary / hex / decimal)
        val toBin = Regex("(?:حول|convert)?\\s*(\\d+)\\s*(?:الي|to|in)\\s*(?:ثناي|باينري|binary|bin)").find(norm)
        if (toBin != null) {
            val n = toBin.groupValues[1].toLongOrNull()
            if (n != null) {
                val bin = n.toString(2)
                return if (replyArabic) "💻 **$n** في النظام الثنائي (Binary) = **`$bin`**"
                else "💻 **$n** in binary = **`$bin`**"
            }
        }
        val toHex = Regex("(?:حول|convert)?\\s*(\\d+)\\s*(?:الي|to|in)\\s*(?:سادس عشر|ست عشري|هيكس|hex|hexadecimal)").find(norm)
        if (toHex != null) {
            val n = toHex.groupValues[1].toLongOrNull()
            if (n != null) {
                val hex = n.toString(16).uppercase(Locale.ROOT)
                return if (replyArabic) "💻 **$n** في النظام الست عشري (Hex) = **`0x$hex`**"
                else "💻 **$n** in hexadecimal = **`0x$hex`**"
            }
        }

        // 3. Unit & temperature converter
        tryConvertUnits(norm, replyArabic)?.let { return it }

        // 4. Percentage queries: "15% من 200", "20% of 150", "اخصم 25% من 400", "زود 15% على 200"
        val pctDisc = Regex("(?:اخصم|خصم|discount)\\s*(\\d+(?:\\.\\d+)?)\\s*%?\\s*(?:من|off|from)\\s*(\\d+(?:\\.\\d+)?)").find(rawDigits.lowercase(Locale.ROOT))
        if (pctDisc != null) {
            val pct = pctDisc.groupValues[1].toDouble()
            val base = pctDisc.groupValues[2].toDouble()
            val saved = base * pct / 100.0
            val finalVal = base - saved
            return if (replyArabic) {
                "🧮 خصم **$pct%** من **$base**:\n- قيمة الخصم: **${formatNum(saved)}**\n- السعر بعد الخصم: **${formatNum(finalVal)}**"
            } else {
                "🧮 **$pct%** off **$base**:\n- Discount: **${formatNum(saved)}**\n- Final price: **${formatNum(finalVal)}**"
            }
        }
        val pctAdd = Regex("(?:زود|اضف|أضف|add)\\s*(\\d+(?:\\.\\d+)?)\\s*%\\s*(?:علي|على|to|on)\\s*(\\d+(?:\\.\\d+)?)").find(rawDigits.lowercase(Locale.ROOT))
        if (pctAdd != null) {
            val pct = pctAdd.groupValues[1].toDouble()
            val base = pctAdd.groupValues[2].toDouble()
            val inc = base * pct / 100.0
            val finalVal = base + inc
            return if (replyArabic) {
                "🧮 زيادة **$pct%** على **$base**:\n- الزيادة: **${formatNum(inc)}**\n- الإجمالي: **${formatNum(finalVal)}**"
            } else {
                "🧮 Adding **$pct%** to **$base**:\n- Increase: **${formatNum(inc)}**\n- Total: **${formatNum(finalVal)}**"
            }
        }
        val pctOf = Regex("(\\d+(?:\\.\\d+)?)\\s*%\\s*(?:من|of)\\s*(\\d+(?:\\.\\d+)?)").find(rawDigits.lowercase(Locale.ROOT))
        if (pctOf != null) {
            val pct = pctOf.groupValues[1].toDouble()
            val base = pctOf.groupValues[2].toDouble()
            val res = base * pct / 100.0
            return if (replyArabic) "🧮 **$pct%** من **$base** = **`${formatNum(res)}`**"
            else "🧮 **$pct%** of **$base** = **`${formatNum(res)}`**"
        }

        // 5. Factorial ("5!" or "مضروب 5" / "factorial 5")
        val factMatch = Regex("(?:مضروب|factorial)\\s*(\\d{1,2})|^(\\d{1,2})!$").find(norm)
            ?: Regex("^(\\d{1,2})!$").find(rawDigits.trim())
        if (factMatch != null) {
            val n = factMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.toIntOrNull()
            if (n != null && n in 0..20) {
                var f = 1L
                for (i in 2..n) f *= i
                return if (replyArabic) "🧮 مضروب **$n!** = **`$f`**"
                else "🧮 **$n!** = **`$f`**"
            }
        }

        // 6. Translate Arabic math words into operators and evaluate scientifically
        var expr = rawDigits
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", PI.toString())
            .replace("٪", "%")
            .replace(Regex("^(?:احسب|كم يساوي|كم ناتج|حل المعادله|حل|جد ناتج|calculate|compute|solve|eval|what is|whats)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(?:زائد|plus)\\b", RegexOption.IGNORE_CASE), "+")
            .replace(Regex("\\b(?:ناقص|minus)\\b", RegexOption.IGNORE_CASE), "-")
            .replace(Regex("\\b(?:ضرب|في|times|multiplied by)\\b", RegexOption.IGNORE_CASE), "*")
            .replace(Regex("\\b(?:قسمة|قسمه|على|علي|تقسيم|divided by)\\b", RegexOption.IGNORE_CASE), "/")
            .replace(Regex("\\b(?:أس|اس|power)\\b", RegexOption.IGNORE_CASE), "^")
            .replace(Regex("جذر\\s*(\\d+(?:\\.\\d+)?)"), "sqrt($1)")
            .replace(Regex("(?i)\\bpi\\b"), PI.toString())
            .replace("=", "")
            .replace("؟", "")
            .replace("?", "")
            .trim()

        // Allow only safe mathematical tokens
        val sanitized = expr.replace(Regex("(?i)(sqrt|sin|cos|tan|log|ln|abs)"), "")
        if (!Regex("^[0-9.+\\-*/^()%\\s]+$").matches(sanitized)) return null
        val hasOp = Regex("[+\\-*/^%]").containsMatchIn(expr) ||
            Regex("(?i)(sqrt|sin|cos|tan|log|ln|abs)\\(").containsMatchIn(expr)
        if (!hasOp || expr.length > 100) return null

        return try {
            val result = evalScientific(expr)
            if (result.isNaN() || result.isInfinite()) return null
            val formatted = formatNum(result)
            if (replyArabic) "🧮 النتيجة: **`$expr = $formatted`**"
            else "🧮 Result: **`$expr = $formatted`**"
        } catch (_: Exception) {
            null
        }
    }

    private fun tryConvertUnits(norm: String, replyArabic: Boolean): String? {
        val pattern = Regex("(?:حول|كم|convert)?\\s*(-?\\d+(?:\\.\\d+)?)\\s*([a-z\u0621-\u064A/]+)\\s*(?:الي|ل|to|in)\\s*([a-z\u0621-\u064A/]+)")
        val m = pattern.find(norm) ?: return null
        val value = m.groupValues[1].toDoubleOrNull() ?: return null
        val from = canonicalUnit(m.groupValues[2]) ?: return null
        val to = canonicalUnit(m.groupValues[3]) ?: return null
        if (from == to) return null

        // Temperature
        if (from in listOf("c", "f", "k") && to in listOf("c", "f", "k")) {
            val c = when (from) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                else -> value - 273.15
            }
            val res = when (to) {
                "c" -> c
                "f" -> c * 9.0 / 5.0 + 32.0
                else -> c + 273.15
            }
            return if (replyArabic) "🌡️ **${formatNum(value)} ${unitLabel(from, true)}** = **${formatNum(res)} ${unitLabel(to, true)}**"
            else "🌡️ **${formatNum(value)} ${unitLabel(from, false)}** = **${formatNum(res)} ${unitLabel(to, false)}**"
        }

        // Factor-based families (base unit factor)
        val families: List<Map<String, Double>> = listOf(
            // Length (base: meter)
            mapOf("mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0, "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344),
            // Weight (base: gram)
            mapOf("mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "ton" to 1_000_000.0, "oz" to 28.3495, "lb" to 453.592),
            // Volume (base: ml)
            mapOf("ml" to 1.0, "l" to 1000.0, "gal" to 3785.41),
            // Data (base: byte)
            mapOf("b" to 1.0, "kb" to 1024.0, "mb" to 1024.0 * 1024.0, "gb" to 1024.0 * 1024.0 * 1024.0, "tb" to 1024.0.pow(4)),
            // Time (base: second)
            mapOf("sec" to 1.0, "min" to 60.0, "hr" to 3600.0, "day" to 86400.0, "week" to 604800.0, "year" to 31536000.0),
            // Speed (base: m/s)
            mapOf("ms" to 1.0, "kmh" to 0.277778, "mph" to 0.44704)
        )

        for (fam in families) {
            val fFactor = fam[from]
            val tFactor = fam[to]
            if (fFactor != null && tFactor != null) {
                val res = value * fFactor / tFactor
                return if (replyArabic) "📏 **${formatNum(value)} ${unitLabel(from, true)}** = **${formatNum(res)} ${unitLabel(to, true)}**"
                else "📏 **${formatNum(value)} ${unitLabel(from, false)}** = **${formatNum(res)} ${unitLabel(to, false)}**"
            }
        }
        return null
    }

    private fun canonicalUnit(raw: String): String? = when (raw.lowercase(Locale.ROOT)) {
        "km", "كلم", "كيلومتر", "كيلو", "kilometer", "kilometers" -> "km"
        "m", "متر", "امطار", "meter", "meters" -> "m"
        "cm", "سم", "سنتيمتر", "سنتي", "centimeter", "centimeters" -> "cm"
        "mm", "ملم", "مليمتر", "millimeter", "millimeters" -> "mm"
        "mi", "ميل", "mile", "miles" -> "mi"
        "ft", "قدم", "foot", "feet" -> "ft"
        "in", "انش", "بوصه", "inch", "inches" -> "in"
        "yd", "يارده", "yard", "yards" -> "yd"
        "kg", "كجم", "كيلوجرام", "كيلوغرام", "kilogram", "kilograms" -> "kg"
        "g", "جم", "جرام", "غرام", "gram", "grams" -> "g"
        "mg", "ملجم", "milligram" -> "mg"
        "ton", "طن", "tons" -> "ton"
        "lb", "lbs", "باوند", "رطل", "pound", "pounds" -> "lb"
        "oz", "اونصه", "ounce", "ounces" -> "oz"
        "l", "لتر", "liter", "liters", "litre" -> "l"
        "ml", "مل", "مليلتر", "milliliter" -> "ml"
        "gal", "جالون", "gallon", "gallons" -> "gal"
        "c", "مويه", "مئويه", "سيليزيه", "celsius" -> "c"
        "f", "فهرنهايت", "fahrenheit" -> "f"
        "k", "كلفن", "kelvin" -> "k"
        "b", "byte", "bytes", "بايت" -> "b"
        "kb", "كيلوبايت", "kilobyte" -> "kb"
        "mb", "ميجابايت", "ميغا", "megabyte" -> "mb"
        "gb", "جيجابايت", "غيغا", "جيجا", "gigabyte" -> "gb"
        "tb", "تيرابايت", "تيرا", "terabyte" -> "tb"
        "sec", "s", "ثانيه", "ثواني", "second", "seconds" -> "sec"
        "min", "دقيقه", "دقايق", "minute", "minutes" -> "min"
        "hr", "h", "ساعه", "ساعات", "hour", "hours" -> "hr"
        "day", "days", "يوم", "ايام" -> "day"
        "week", "weeks", "اسبوع", "اسابيع" -> "week"
        "year", "years", "سنه", "سنوات", "عام" -> "year"
        "kmh", "km/h", "كم/س" -> "kmh"
        "mph", "ميل/س" -> "mph"
        "m/s" -> "ms"
        else -> null
    }

    private fun unitLabel(u: String, ar: Boolean): String = if (ar) {
        when (u) {
            "km" -> "كم"; "m" -> "متر"; "cm" -> "سم"; "mm" -> "ملم"; "mi" -> "ميل"
            "ft" -> "قدم"; "in" -> "بوصة"; "yd" -> "ياردة"; "kg" -> "كجم"; "g" -> "جرام"
            "mg" -> "ملجم"; "ton" -> "طن"; "lb" -> "رطل"; "oz" -> "أونصة"; "l" -> "لتر"
            "ml" -> "مل"; "gal" -> "جالون"; "c" -> "°م"; "f" -> "°ف"; "k" -> "كلفن"
            "b" -> "بايت"; "kb" -> "كيلوبايت"; "mb" -> "ميجابايت"; "gb" -> "جيجابايت"; "tb" -> "تيرابايت"
            "sec" -> "ثانية"; "min" -> "دقيقة"; "hr" -> "ساعة"; "day" -> "يوم"; "week" -> "أسبوع"; "year" -> "سنة"
            "kmh" -> "كم/س"; "mph" -> "ميل/س"; "ms" -> "م/ث"
            else -> u
        }
    } else u.uppercase(Locale.ROOT)

    private fun isPrime(n: Long): Boolean {
        if (n < 2) return false
        if (n == 2L || n == 3L) return true
        if (n % 2L == 0L || n % 3L == 0L) return false
        var i = 5L
        while (i * i <= n) {
            if (n % i == 0L || n % (i + 2L) == 0L) return false
            i += 6L
        }
        return true
    }

    private fun formatNum(v: Double): String =
        if (v % 1.0 == 0.0 && abs(v) < 1e15) v.toLong().toString()
        else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')

    private fun evalScientific(expr: String): Double {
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
                        eat('%'.code) -> x % parseFactor()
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
                } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
                    while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
                    val func = expr.substring(startPos, pos).lowercase(Locale.ROOT)
                    x = if (eat('('.code)) {
                        val arg = parseExpression()
                        if (!eat(')'.code)) throw IllegalArgumentException("Missing )")
                        arg
                    } else parseFactor()
                    x = when (func) {
                        "sqrt" -> sqrt(x)
                        "sin" -> sin(Math.toRadians(x))
                        "cos" -> cos(Math.toRadians(x))
                        "tan" -> tan(Math.toRadians(x))
                        "log" -> log10(x)
                        "ln" -> ln(x)
                        "abs" -> abs(x)
                        else -> throw IllegalArgumentException("Unknown func: $func")
                    }
                } else {
                    throw IllegalArgumentException("Invalid token")
                }
                if (eat('^'.code)) x = x.pow(parseFactor())
                return x
            }
        }.parse()
    }
}
