package com.example.data.ai.local

/**
 * Comprehensive offline bilingual (Arabic + English) encyclopedia & world capitals database.
 * Uses normalized stemming + fuzzy matching so typos and dialect phrasings match accurately.
 */
object LocalKnowledgeBase {

    private data class CountryInfo(
        val names: List<String>,
        val nameAr: String,
        val nameEn: String,
        val capitalAr: String,
        val capitalEn: String,
        val continentAr: String,
        val continentEn: String,
        val currencyAr: String,
        val currencyEn: String
    )

    private data class KnowledgeEntry(
        val keywords: List<String>,
        val answerAr: String,
        val answerEn: String
    )

    private val countries: List<CountryInfo> = listOf(
        // Arab World
        CountryInfo(listOf("السعوديه", "سعوديه", "المملكه", "saudi", "saudi arabia", "ksa"), "السعودية", "Saudi Arabia", "الرياض", "Riyadh", "آسيا", "Asia", "الريال السعودي", "Saudi Riyal (SAR)"),
        CountryInfo(listOf("مصر", "egypt"), "مصر", "Egypt", "القاهرة", "Cairo", "أفريقيا", "Africa", "الجنيه المصري", "Egyptian Pound (EGP)"),
        CountryInfo(listOf("الامارات", "امارات", "uae", "emirates"), "الإمارات", "UAE", "أبوظبي", "Abu Dhabi", "آسيا", "Asia", "الدرهم الإماراتي", "UAE Dirham (AED)"),
        CountryInfo(listOf("الكويت", "كويت", "kuwait"), "الكويت", "Kuwait", "مدينة الكويت", "Kuwait City", "آسيا", "Asia", "الدينار الكويتي", "Kuwaiti Dinar (KWD)"),
        CountryInfo(listOf("قطر", "qatar"), "قطر", "Qatar", "الدوحة", "Doha", "آسيا", "Asia", "الريال القطري", "Qatari Riyal (QAR)"),
        CountryInfo(listOf("البحرين", "بحرين", "bahrain"), "البحرين", "Bahrain", "المنامة", "Manama", "آسيا", "Asia", "الدينار البحريني", "Bahraini Dinar (BHD)"),
        CountryInfo(listOf("عمان", "سلطنه عمان", "oman"), "عُمان", "Oman", "مسقط", "Muscat", "آسيا", "Asia", "الريال العماني", "Omani Rial (OMR)"),
        CountryInfo(listOf("اليمن", "يمن", "yemen"), "اليمن", "Yemen", "صنعاء", "Sana'a", "آسيا", "Asia", "الريال اليمني", "Yemeni Rial (YER)"),
        CountryInfo(listOf("العراق", "عراق", "iraq"), "العراق", "Iraq", "بغداد", "Baghdad", "آسيا", "Asia", "الدينار العراقي", "Iraqi Dinar (IQD)"),
        CountryInfo(listOf("الاردن", "اردن", "jordan"), "الأردن", "Jordan", "عمّان", "Amman", "آسيا", "Asia", "الدينار الأردني", "Jordanian Dinar (JOD)"),
        CountryInfo(listOf("سوريا", "سوريه", "syria"), "سوريا", "Syria", "دمشق", "Damascus", "آسيا", "Asia", "الليرة السورية", "Syrian Pound (SYP)"),
        CountryInfo(listOf("لبنان", "lebanon"), "لبنان", "Lebanon", "بيروت", "Beirut", "آسيا", "Asia", "الليرة اللبنانية", "Lebanese Pound (LBP)"),
        CountryInfo(listOf("فلسطين", "palestine"), "فلسطين", "Palestine", "القدس", "Jerusalem", "آسيا", "Asia", "الشيكل / الدينار الأردني", "Shekel / Jordanian Dinar"),
        CountryInfo(listOf("المغرب", "مغرب", "morocco"), "المغرب", "Morocco", "الرباط", "Rabat", "أفريقيا", "Africa", "الدرهم المغربي", "Moroccan Dirham (MAD)"),
        CountryInfo(listOf("الجزائر", "جزائر", "algeria"), "الجزائر", "Algeria", "الجزائر", "Algiers", "أفريقيا", "Africa", "الدينار الجزائري", "Algerian Dinar (DZD)"),
        CountryInfo(listOf("تونس", "tunisia"), "تونس", "Tunisia", "تونس", "Tunis", "أفريقيا", "Africa", "الدينار التونسي", "Tunisian Dinar (TND)"),
        CountryInfo(listOf("ليبيا", "libya"), "ليبيا", "Libya", "طرابلس", "Tripoli", "أفريقيا", "Africa", "الدينار الليبي", "Libyan Dinar (LYD)"),
        CountryInfo(listOf("السودان", "سودان", "sudan"), "السودان", "Sudan", "الخرطوم", "Khartoum", "أفريقيا", "Africa", "الجنيه السوداني", "Sudanese Pound (SDG)"),
        CountryInfo(listOf("موريتانيا", "mauritania"), "موريتانيا", "Mauritania", "نواكشوط", "Nouakchott", "أفريقيا", "Africa", "الأوقية", "Ouguiya (MRU)"),
        CountryInfo(listOf("الصومال", "صومال", "somalia"), "الصومال", "Somalia", "مقديشو", "Mogadishu", "أفريقيا", "Africa", "الشلن الصومالي", "Somali Shilling (SOS)"),
        CountryInfo(listOf("جيبوتي", "djibouti"), "جيبوتي", "Djibouti", "جيبوتي", "Djibouti City", "أفريقيا", "Africa", "الفرنك الجيبوتي", "Djiboutian Franc (DJF)"),
        CountryInfo(listOf("جزر القمر", "comoros"), "جزر القمر", "Comoros", "موروني", "Moroni", "أفريقيا", "Africa", "الفرنك القمري", "Comorian Franc (KMF)"),
        // World Majors
        CountryInfo(listOf("فرنسا", "france"), "فرنسا", "France", "باريس", "Paris", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("بريطانيا", "انجلترا", "المملكه المتحده", "uk", "england", "britain", "united kingdom"), "المملكة المتحدة", "United Kingdom", "لندن", "London", "أوروبا", "Europe", "الجنيه الإسترليني", "British Pound (GBP)"),
        CountryInfo(listOf("المانيا", "المانيه", "germany"), "ألمانيا", "Germany", "برلين", "Berlin", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("ايطاليا", "italy"), "إيطاليا", "Italy", "روما", "Rome", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("اسبانيا", "spain"), "إسبانيا", "Spain", "مدريد", "Madrid", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("البرتغال", "portugal"), "البرتغال", "Portugal", "لشبونة", "Lisbon", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("هولندا", "netherlands", "holland"), "هولندا", "Netherlands", "أمستردام", "Amsterdam", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("سويسرا", "switzerland"), "سويسرا", "Switzerland", "برن", "Bern", "أوروبا", "Europe", "الفرنك السويسري", "Swiss Franc (CHF)"),
        CountryInfo(listOf("السويد", "sweden"), "السويد", "Sweden", "ستوكهولم", "Stockholm", "أوروبا", "Europe", "الكرونا السويدية", "Swedish Krona (SEK)"),
        CountryInfo(listOf("النرويج", "norway"), "النرويج", "Norway", "أوسلو", "Oslo", "أوروبا", "Europe", "الكرونا النرويجية", "Norwegian Krone (NOK)"),
        CountryInfo(listOf("تركيا", "turkey", "turkiye"), "تركيا", "Turkey", "أنقرة", "Ankara", "آسيا / أوروبا", "Asia / Europe", "الليرة التركية", "Turkish Lira (TRY)"),
        CountryInfo(listOf("روسيا", "russia"), "روسيا", "Russia", "موسكو", "Moscow", "أوروبا / آسيا", "Europe / Asia", "الروبل الروسي", "Russian Ruble (RUB)"),
        CountryInfo(listOf("اليونان", "greece"), "اليونان", "Greece", "أثينا", "Athens", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("بلجيكا", "belgium"), "بلجيكا", "Belgium", "بروكسل", "Brussels", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("النمسا", "austria"), "النمسا", "Austria", "فيينا", "Vienna", "أوروبا", "Europe", "اليورو", "Euro (EUR)"),
        CountryInfo(listOf("بولندا", "poland"), "بولندا", "Poland", "وارسو", "Warsaw", "أوروبا", "Europe", "الزلوتي البولندي", "Polish Zloty (PLN)"),
        CountryInfo(listOf("اوكرانيا", "ukraine"), "أوكرانيا", "Ukraine", "كييف", "Kyiv", "أوروبا", "Europe", "الهريفنيا", "Ukrainian Hryvnia (UAH)"),
        CountryInfo(listOf("امريكا", "الولايات المتحده", "usa", "us", "america", "united states"), "الولايات المتحدة", "United States", "واشنطن العاصمة", "Washington, D.C.", "أمريكا الشمالية", "North America", "الدولار الأمريكي", "US Dollar (USD)"),
        CountryInfo(listOf("كندا", "canada"), "كندا", "Canada", "أوتاوا", "Ottawa", "أمريكا الشمالية", "North America", "الدولار الكندي", "Canadian Dollar (CAD)"),
        CountryInfo(listOf("المكسيك", "mexico"), "المكسيك", "Mexico", "مكسيكو سيتي", "Mexico City", "أمريكا الشمالية", "North America", "البيزو المكسيكي", "Mexican Peso (MXN)"),
        CountryInfo(listOf("البرازيل", "brazil"), "البرازيل", "Brazil", "برازيليا", "Brasilia", "أمريكا الجنوبية", "South America", "الريال البرازيلي", "Brazilian Real (BRL)"),
        CountryInfo(listOf("الارجنتين", "argentina"), "الأرجنتين", "Argentina", "بوينس آيرس", "Buenos Aires", "أمريكا الجنوبية", "South America", "البيزو الأرجنتيني", "Argentine Peso (ARS)"),
        CountryInfo(listOf("اليابان", "japan"), "اليابان", "Japan", "طوكيو", "Tokyo", "آسيا", "Asia", "الين الياباني", "Japanese Yen (JPY)"),
        CountryInfo(listOf("الصين", "china"), "الصين", "China", "بكين", "Beijing", "آسيا", "Asia", "اليوان الصيني", "Chinese Yuan (CNY)"),
        CountryInfo(listOf("كوريا الجنوبيه", "كوريا", "korea", "south korea"), "كوريا الجنوبية", "South Korea", "سول", "Seoul", "آسيا", "Asia", "الوون الكوري", "South Korean Won (KRW)"),
        CountryInfo(listOf("الهند", "india"), "الهند", "India", "نيودلهي", "New Delhi", "آسيا", "Asia", "الروبية الهندية", "Indian Rupee (INR)"),
        CountryInfo(listOf("باكستان", "pakistan"), "باكستان", "Pakistan", "إسلام أباد", "Islamabad", "آسيا", "Asia", "الروبية الباكستانية", "Pakistani Rupee (PKR)"),
        CountryInfo(listOf("اندونيسيا", "indonesia"), "إندونيسيا", "Indonesia", "جاكرتا", "Jakarta", "آسيا", "Asia", "الروبية الإندونيسية", "Indonesian Rupiah (IDR)"),
        CountryInfo(listOf("ماليزيا", "malaysia"), "ماليزيا", "Malaysia", "كوالالمبور", "Kuala Lumpur", "آسيا", "Asia", "الرينغيت الماليزي", "Malaysian Ringgit (MYR)"),
        CountryInfo(listOf("سنغافوره", "singapore"), "سنغافورة", "Singapore", "سنغافورة", "Singapore", "آسيا", "Asia", "الدولار السنغافوري", "Singapore Dollar (SGD)"),
        CountryInfo(listOf("تايلاند", "thailand"), "تايلاند", "Thailand", "بانكوك", "Bangkok", "آسيا", "Asia", "البات التايلاندي", "Thai Baht (THB)"),
        CountryInfo(listOf("استراليا", "australia"), "أستراليا", "Australia", "كانبيرا", "Canberra", "أوقيانوسيا", "Oceania", "الدولار الأسترالي", "Australian Dollar (AUD)"),
        CountryInfo(listOf("نيوزيلندا", "new zealand"), "نيوزيلندا", "New Zealand", "ويلينغتون", "Wellington", "أوقيانوسيا", "Oceania", "الدولار النيوزيلندي", "New Zealand Dollar (NZD)"),
        CountryInfo(listOf("جنوب افريقيا", "south africa"), "جنوب أفريقيا", "South Africa", "بريتوريا / كيب تاون / بلومفونتين", "Pretoria / Cape Town / Bloemfontein", "أفريقيا", "Africa", "الراند", "South African Rand (ZAR)"),
        CountryInfo(listOf("نيجيريا", "nigeria"), "نيجيريا", "Nigeria", "أبوجا", "Abuja", "أفريقيا", "Africa", "النايرا", "Nigerian Naira (NGN)"),
        CountryInfo(listOf("ايران", "iran"), "إيران", "Iran", "طهران", "Tehran", "آسيا", "Asia", "الريال الإيراني", "Iranian Rial (IRR)")
    )

    private val entries: List<KnowledgeEntry> = listOf(
        // Islamic & Heritage
        KnowledgeEntry(
            keywords = listOf("اركان الاسلام", "pillars of islam"),
            answerAr = "🕌 **أركان الإسلام خمسة:**\n1. شهادة أن لا إله إلا الله وأن محمداً رسول الله\n2. إقام الصلاة\n3. إيتاء الزكاة\n4. صوم رمضان\n5. حج البيت لمن استطاع إليه سبيلاً",
            answerEn = "🕌 **The Five Pillars of Islam:**\n1. Shahada (Declaration of Faith)\n2. Salah (Five Daily Prayers)\n3. Zakah (Almsgiving)\n4. Sawm (Fasting in Ramadan)\n5. Hajj (Pilgrimage to Mecca if able)"
        ),
        KnowledgeEntry(
            keywords = listOf("اركان الايمان", "pillars of iman", "articles of faith"),
            answerAr = "✨ **أركان الإيمان ستة:**\n1. الإيمان بالله\n2. الإيمان بملائكته\n3. الإيمان بكتبه\n4. الإيمان برسله\n5. الإيمان باليوم الآخر\n6. الإيمان بالقدر خيره وشره",
            answerEn = "✨ **The Six Articles of Faith (Iman):**\n1. Belief in God (Allah)\n2. Belief in His Angels\n3. Belief in His Revealed Books\n4. Belief in His Messengers\n5. Belief in the Day of Judgment\n6. Belief in Divine Decree (Qadar)"
        ),
        KnowledgeEntry(
            keywords = listOf("الاشهر الهجريه", "شهور الهجريه", "hijri months", "islamic months"),
            answerAr = "🌙 **الأشهر الهجرية (12 شهراً):**\n1. محرم · 2. صفر · 3. ربيع الأول · 4. ربيع الآخر\n5. جمادى الأولى · 6. جمادى الآخرة · 7. رجب · 8. شعبان\n9. رمضان · 10. شوال · 11. ذو القعدة · 12. ذو الحجة",
            answerEn = "🌙 **The 12 Hijri (Islamic) Months:**\n1. Muharram · 2. Safar · 3. Rabi' al-Awwal · 4. Rabi' al-Thani\n5. Jumada al-Ula · 6. Jumada al-Thani · 7. Rajab · 8. Sha'ban\n9. Ramadan · 10. Shawwal · 11. Dhu al-Qi'dah · 12. Dhu al-Hijjah"
        ),
        KnowledgeEntry(
            keywords = listOf("الصلوات الخمس", "كم صلاه", "five prayers", "daily prayers"),
            answerAr = "🕌 **الصلوات المفروضة خمس يومياً:**\n1. الفجر (ركعتان)\n2. الظهر (4 ركعات)\n3. العصر (4 ركعات)\n4. المغرب (3 ركعات)\n5. العشاء (4 ركعات)",
            answerEn = "🕌 **The 5 Daily Prayers (Salah):**\n1. Fajr (2 rak'at)\n2. Dhuhr (4 rak'at)\n3. Asr (4 rak'at)\n4. Maghrib (3 rak'at)\n5. Isha (4 rak'at)"
        ),
        // Geography & World
        KnowledgeEntry(
            keywords = listOf("القارات", "عدد القارات", "continents", "how many continents"),
            answerAr = "🌍 **عدد قارات العالم 7 قارات:**\nآسيا، أفريقيا، أمريكا الشمالية، أمريكا الجنوبية، القارة القطبية الجنوبية (أنتاركتيكا)، أوروبا، أوقيانوسيا (أستراليا).\n\nأكبرها **آسيا** وأصغرها **أستراليا/أوقيانوسيا**.",
            answerEn = "🌍 **There are 7 continents:**\nAsia, Africa, North America, South America, Antarctica, Europe, and Australia/Oceania.\n\n**Asia** is the largest and **Australia** is the smallest."
        ),
        KnowledgeEntry(
            keywords = listOf("المحيطات", "اكبر محيط", "oceans", "largest ocean"),
            answerAr = "🌊 **المحيطات الخمسة:**\n1. المحيط الهادئ (الأكبر والأعمق)\n2. المحيط الأطلسي\n3. المحيط الهندي\n4. المحيط الجنوبي\n5. المحيط المتجمد الشمالي (الأصغر)",
            answerEn = "🌊 **The 5 Oceans:**\n1. Pacific Ocean (largest & deepest)\n2. Atlantic Ocean\n3. Indian Ocean\n4. Southern Ocean\n5. Arctic Ocean (smallest)"
        ),
        KnowledgeEntry(
            keywords = listOf("اعلي جبل", "اطول جبل", "قمه افرست", "highest mountain", "tallest mountain", "everest"),
            answerAr = "🏔️ أعلى قمة جبلية على وجه الأرض هي **جبل إيفرست (Everest)** بارتفاع **8,849 متراً** فوق سطح البحر، وتقع في سلسلة جبال الهيمالايا بين نيبال والصين.",
            answerEn = "🏔️ **Mount Everest** is Earth's highest mountain above sea level at **8,849 m (29,032 ft)**, located in the Himalayas on the border of Nepal and Tibet."
        ),
        KnowledgeEntry(
            keywords = listOf("اطول نهر", "نهر النيل", "الامازون", "longest river", "nile"),
            answerAr = "🌊 **نهر النيل** في أفريقيا يُعد من أطول أنهار العالم بطول يقارب **6,650 كم**، ويليه/ينافسه **نهر الأمازون** في أمريكا الجنوبية وهو الأكبر من حيث حجم المياه المتدفقة.",
            answerEn = "🌊 The **Nile River** (~6,650 km) in Africa is traditionally listed as the world's longest river, while the **Amazon River** carries by far the largest volume of water."
        ),
        // Science & Space
        KnowledgeEntry(
            keywords = listOf("الكواكب", "المجموعه الشمسيه", "عدد الكواكب", "planets", "solar system"),
            answerAr = "🪐 **كواكب المجموعة الشمسية (8 كواكب بالترتيب من الشمس):**\n1. عطارد (الأقرب والأصغر)\n2. الزهرة (الأكثر حرارة)\n3. الأرض\n4. المريخ (الكوكب الأحمر)\n5. المشتري (الأكبر)\n6. زحل (ذو الحلقات)\n7. أورانوس\n8. نبتون (الأبعد والأبرد)",
            answerEn = "🪐 **The 8 Planets (from closest to farthest from the Sun):**\n1. Mercury · 2. Venus (hottest) · 3. Earth · 4. Mars · 5. Jupiter (largest) · 6. Saturn (rings) · 7. Uranus · 8. Neptune (farthest)"
        ),
        KnowledgeEntry(
            keywords = listOf("سرعه الضوء", "speed of light"),
            answerAr = "⚡ **سرعة الضوء في الفراغ** تساوي تقريباً **299,792 كم/ثانية** (حوالي **300,000 كم/ثانية**)، ويصل ضوء الشمس إلى الأرض في نحو **8 دقائق و20 ثانية**.",
            answerEn = "⚡ The **speed of light in a vacuum** is **299,792 km/s** (~300,000 km/s). Sunlight takes about **8 minutes 20 seconds** to reach Earth."
        ),
        KnowledgeEntry(
            keywords = listOf("الثقب الاسود", "الثقوب السوداء", "black hole"),
            answerAr = "🕳️ **الثقب الأسود** منطقة في الفضاء جاذبيتها هائلة لدرجة أن لا شيء يستطيع الإفلات منها — حتى الضوء! يتكون غالباً عند انهيار نجم ضخم جداً في نهاية عمره.",
            answerEn = "🕳️ A **black hole** is a region of spacetime where gravity is so intense that nothing—not even light—can escape. Most form when massive stars collapse at the end of their life."
        ),
        KnowledgeEntry(
            keywords = listOf("الجاذبيه", "gravity", "قوانين نيوتن", "newton"),
            answerAr = "🍎 **الجاذبية وقوانين نيوتن للحركة:**\n1. **القانون الأول (القصور):** الجسم يبقى ساكناً أو متحركاً بسرعة ثابتة ما لم تؤثر عليه قوة.\n2. **القانون الثاني:** القوة = الكتلة × التسارع (`F = m × a`).\n3. **القانون الثالث:** لكل فعل رد فعل مساوٍ له في المقدار ومعاكس له في الاتجاه.",
            answerEn = "🍎 **Newton's 3 Laws of Motion:**\n1. **Inertia:** An object stays at rest or constant velocity unless acted on by a net force.\n2. **F = m × a:** Force equals mass times acceleration.\n3. **Action–Reaction:** Every action has an equal and opposite reaction."
        ),
        KnowledgeEntry(
            keywords = listOf("البناء الضويي", "التمثيل الضويي", "photosynthesis"),
            answerAr = "🌿 **البناء الضوئي** هو عملية تصنع بها النباتات غذاءها باستخدام **ضوء الشمس + الماء + ثاني أكسيد الكربون** لإنتاج **الجلوكوز (سكر)** وإطلاق **الأكسجين**.",
            answerEn = "🌿 **Photosynthesis** is how plants convert **sunlight + water + CO₂** into **glucose (food)** and release **oxygen**."
        ),
        KnowledgeEntry(
            keywords = listOf("الذره", "مكونات الذره", "atom", "atoms"),
            answerAr = "⚛️ **الذرة** هي أصغر وحدة بناء للمادة تحتفظ بخصائص العنصر، وتتكون من:\n- **نواة** في الوسط تحتوي على **بروتونات** (موجبة) و**نيوترونات** (متعادلة).\n- **إلكترونات** (سالبة) تدور حول النواة.",
            answerEn = "⚛️ An **atom** is the basic building block of matter, made of:\n- A central **nucleus** with **protons** (+) and **neutrons** (0).\n- **Electrons** (−) orbiting around it."
        ),
        KnowledgeEntry(
            keywords = listOf("dna", "الحمض النووي"),
            answerAr = "🧬 **الحمض النووي (DNA)** هو الجزيء الذي يحمل الشيفرة الوراثية لكل الكائنات الحية (لون العينين، الطول، خصائص الخلايا) وشكله حلزون مزدوج.",
            answerEn = "🧬 **DNA (Deoxyribonucleic Acid)** is the double-helix molecule carrying the genetic blueprint for all known living organisms."
        ),
        KnowledgeEntry(
            keywords = listOf("رمز الماء", "صيغه الماء", "water formula", "h2o"),
            answerAr = "💧 الصيغة الكيميائية للماء هي **`H₂O`** — أي ذرتان من **الهيدروجين** وذرة واحدة من **الأكسجين**. يغلي عند **100°م** ويتجمد عند **0°م**.",
            answerEn = "💧 Water's chemical formula is **`H₂O`** (two hydrogen atoms + one oxygen atom). It boils at **100°C** and freezes at **0°C** at sea level."
        ),
        // Historical Scholars
        KnowledgeEntry(
            keywords = listOf("الخوارزمي", "al khwarizmi", "khwarizmi"),
            answerAr = "📜 **محمد بن موسى الخوارزمي** (عالم مسلم من القرن التاسع): مؤسس علم **الجبر**، ومصدر كلمة **خوارزمية (Algorithm)** التي يقوم عليها كل الكمبيوتر والذكاء الاصطناعي اليوم!",
            answerEn = "📜 **Al-Khwarizmi** (9th-century scholar): Father of **algebra** and the origin of the word **Algorithm**, foundational to modern computing and AI."
        ),
        KnowledgeEntry(
            keywords = listOf("ابن سينا", "ibn sina", "avicenna"),
            answerAr = "📚 **ابن سينا** طبيب وفيلسوف مسلم يُلقب بـ **الشيخ الرئيس**، اشتهر بكتابه **«القانون في الطب»** الذي دُرّس في جامعات العالم قروناً طويلة.",
            answerEn = "📚 **Ibn Sina (Avicenna)** was a renowned Persian polymath and physician whose book *The Canon of Medicine* was a standard medical text for centuries."
        ),
        KnowledgeEntry(
            keywords = listOf("اينشتاين", "البرت اينشتاين", "einstein", "relativity", "النسبيه"),
            answerAr = "🧠 **ألبرت أينشتاين** عالم فيزياء ألماني واضع **النظرية النسبية** ومعادلة الطاقة الشهيرة **`E = mc²`**. فاز بجائزة نوبل في الفيزياء لتفسير التأثير الكهروضوئي.",
            answerEn = "🧠 **Albert Einstein** developed the theory of **Relativity** and the iconic equation **`E = mc²`**. He won the 1921 Nobel Prize in Physics for the photoelectric effect."
        ),
        // Programming & CS
        KnowledgeEntry(
            keywords = listOf("كوتلن", "kotlin"),
            answerAr = "💻 **Kotlin** لغة برمجة حديثة وآمنة ورسمية لتطوير تطبيقات **أندرويد** (تطبيق AstroAI نفسه مبني بها!).\n```kotlin\nfun greet(name: String) = \"أهلاً يا \$name!\"\n```",
            answerEn = "💻 **Kotlin** is a modern, null-safe language and the official standard for **Android** development:\n```kotlin\nfun greet(name: String) = \"Hello, \$name!\"\n```"
        ),
        KnowledgeEntry(
            keywords = listOf("بايثون", "python"),
            answerAr = "🐍 **Python** لغة سهلة القراءة وقوية جداً في **الذكاء الاصطناعي، تحليل البيانات، الأتمتة، وتطوير الويب**.\n```python\nname = \"Astro\"\nprint(f\"Hello, {name}!\")\n```",
            answerEn = "🐍 **Python** is a readable, beginner-friendly language dominating **AI, data science, automation, and web backends**:\n```python\nfor i in range(1, 4):\n    print(\"Step\", i)\n```"
        ),
        KnowledgeEntry(
            keywords = listOf("جافاسكريبت", "javascript", "js"),
            answerAr = "🌐 **JavaScript** لغة الويب الأساسية التي تضيف التفاعل والألعاب والحركة لصفحات **HTML وCSS**.\n```js\nconst greet = (n) => `مرحباً \${n}!`;\nconsole.log(greet(\"Astro\"));\n```",
            answerEn = "🌐 **JavaScript** powers interactivity, animations, and games in web browsers alongside HTML & CSS:\n```js\nconst greet = (n) => `Hello, \${n}!`;\nconsole.log(greet(\"Astro\"));\n```"
        ),
        KnowledgeEntry(
            keywords = listOf("ما هي html", "تعريف html", "what is html", "css"),
            answerAr = "🧱 **HTML** تبني هيكل صفحات الويب (العناوين، الأزرار، الصور)، و**CSS** تضيف الألوان والتصميم والتنسيق.\n*(لإنشاء مشاريع HTML كاملة استخدم الوضع السحابي مع HTML Studio)*.",
            answerEn = "🧱 **HTML** defines a webpage's structure (headings, buttons, images), while **CSS** styles layout, colors, and fonts."
        ),
        KnowledgeEntry(
            keywords = listOf("الذكاء الاصطناعي", "تعريف الذكاء الاصطناعي", "what is ai", "artificial intelligence", "machine learning", "تعلم الاله"),
            answerAr = "🤖 **الذكاء الاصطناعي (AI)** علم يجعل الحواسيب تحاكي قدرات بشرية مثل الفهم والتعلم والتخطيط.\n**تعلم الآلة (ML)** فرع منه تتعلم فيه الأنظمة الأنماط من البيانات بدلاً من برمجة كل قاعدة يدوياً.",
            answerEn = "🤖 **Artificial Intelligence (AI)** builds systems that perform tasks needing human-like intelligence. **Machine Learning (ML)** is a subset where models learn patterns directly from data."
        ),
        KnowledgeEntry(
            keywords = listOf("الخوارزميه", "خوارزميه", "ما هي الخوارزميه", "algorithm"),
            answerAr = "⚙️ **الخوارزمية (Algorithm)** هي مجموعة خطوات واضحة ومرتبة لحل مشكلة محددة — مثل وصفة طبخ أو خطوات ترتيب الأرقام من الأصغر للأكبر.",
            answerEn = "⚙️ An **Algorithm** is a clear, step-by-step procedure for solving a problem—like a recipe for sorting numbers or finding the shortest path."
        ),
        KnowledgeEntry(
            keywords = listOf("api", "واجهة برمجه"),
            answerAr = "🔌 **API (واجهة برمجة التطبيقات)** هي جسر يسمح لتطبيقين بالتحدث وتبادل البيانات — مثل نادل في مطعم يأخذ طلبك للمطبخ ويعيد لك الطعام.",
            answerEn = "🔌 An **API (Application Programming Interface)** lets two software systems talk—like a waiter taking your order to the kitchen and bringing the food back."
        ),
        KnowledgeEntry(
            keywords = listOf("git", "github", "جيت هوب", "جيتهب"),
            answerAr = "📦 **Git** نظام لتتبع تغييرات الكود والعودة لأي نسخة سابقة، و**GitHub** منصة سحابية لاستضافة المشاريع ومشاركتها والعمل الجماعي عليها.",
            answerEn = "📦 **Git** tracks code changes and lets you revert to earlier versions; **GitHub** hosts Git repositories online for backup, sharing, and collaboration."
        ),
        KnowledgeEntry(
            keywords = listOf("ram", "الرام", "cpu", "المعالج", "gpu", "كرت الشاشه"),
            answerAr = "🖥️ **أهم قطع الجهاز باختصار:**\n- **CPU (المعالج):** العقل الذي ينفذ العمليات.\n- **RAM (الذاكرة العشوائية):** طاولة العمل السريعة للتطبيقات المفتوحة.\n- **GPU (كرت الشاشة):** يعالج الرسوميات والألعاب وتدريب الذكاء الاصطناعي.\n- **Storage (التخزين SSD):** يحفظ ملفاتك وتطبيقاتك بشكل دائم.",
            answerEn = "🖥️ **Core computer parts:**\n- **CPU:** The brain executing instructions.\n- **RAM:** Fast temporary workspace for active apps.\n- **GPU:** Renders graphics, games, and AI math.\n- **SSD/Storage:** Keeps your files permanently."
        ),
        KnowledgeEntry(
            keywords = listOf("sql", "قاعده بيانات", "database"),
            answerAr = "🗄️ **قواعد البيانات (Database)** تخزن المعلومات بشكل منظم يسهل البحث فيه بسرعة، و**SQL** لغة الاستعلام عن البيانات (إضافة، قراءة، تعديل، حذف).\n```sql\nSELECT name FROM users WHERE active = 1;\n```",
            answerEn = "🗄️ A **Database** stores structured data for fast retrieval; **SQL** is the language used to query it:\n```sql\nSELECT name FROM users WHERE active = 1;\n```"
        ),
        // Math Formulas & Geometry
        KnowledgeEntry(
            keywords = listOf("فيثاغورس", "pythagorean", "pythagoras"),
            answerAr = "📐 **نظرية فيثاغورس** (للمثلث القائم الزاوية):\n**`a² + b² = c²`**\nحيث `c` هو الوتر (الضلع المقابل للزاوية القائمة).\nمثال: إذا كان الضلعان `3` و`4` فإن الوتر = `√(9 + 16) = 5`.",
            answerEn = "📐 **Pythagorean Theorem** (right triangles):\n**`a² + b² = c²`**\nExample: sides `3` and `4` give hypotenuse `c = √(9 + 16) = 5`."
        ),
        KnowledgeEntry(
            keywords = listOf("مساحه", "محيط", "قوانين الهندسه", "area formula", "perimeter", "circle area"),
            answerAr = "📐 **أهم قوانين المساحة والمحيط:**\n- **المربع:** المساحة = `الضلع²` · المحيط = `4 × الضلع`\n- **المستطيل:** المساحة = `الطول × العرض` · المحيط = `2 × (الطول + العرض)`\n- **المثلث:** المساحة = `½ × القاعدة × الارتفاع`\n- **الدائرة:** المساحة = `π × r²` · المحيط = `2 × π × r`",
            answerEn = "📐 **Key Geometry Formulas:**\n- **Square:** Area = `s²` · Perimeter = `4s`\n- **Rectangle:** Area = `l × w` · Perimeter = `2(l + w)`\n- **Triangle:** Area = `½ × b × h`\n- **Circle:** Area = `π × r²` · Circumference = `2 × π × r`"
        ),
        // Productivity, Study, Wellness
        KnowledgeEntry(
            keywords = listOf("مذاكره", "كيف اذاكر", "تنظيم الوقت", "بومودورو", "study tips", "pomodoro", "focus", "تركيز", "انتاجيه"),
            answerAr = "🎯 **طريقة بومودورو وأفضل نصائح المذاكرة:**\n1. ذاكر بتركيز تام لمدة **25 دقيقة** (بدون هاتف).\n2. خذ راحة **5 دقائق** (اشرب ماء وتحرّك).\n3. بعد 4 جولات خذ راحة **15–30 دقيقة**.\n4. اختبر نفسك بدل القراءة المتكررة فقط.\n5. نم **7–8 ساعات** ليلاً لتثبيت الحفظ!",
            answerEn = "🎯 **Pomodoro & Top Study Tips:**\n1. Focus for **25 minutes** (phone away).\n2. Rest **5 minutes** (water + stretch).\n3. After 4 rounds, take a **15–30 min** break.\n4. Use active recall (quiz yourself) instead of re-reading.\n5. Get **7–8 hrs sleep** to lock in memory."
        ),
        KnowledgeEntry(
            keywords = listOf("نوم", "ارق", "كيف انام", "sleep tips", "better sleep", "insomnia"),
            answerAr = "😴 **نصائح لنوم أعمق وأسرع:**\n- ثبّت موعد نوم واستيقاظ يومي.\n- أطفئ الشاشات قبل النوم بـ **30–60 دقيقة**.\n- تجنب الكافيين قبل النوم بـ 6 ساعات.\n- اجعل الغرفة مظلمة وباردة وهادئة.\n- جرّب تنفس **4-7-8** (شهيق 4ث، حبس 7ث، زفير 8ث).",
            answerEn = "😴 **Tips for Better Sleep:**\n- Keep a consistent sleep/wake schedule.\n- Avoid screens **30–60 min** before bed.\n- Skip caffeine 6+ hours before sleep.\n- Keep the room cool, dark, and quiet.\n- Try **4-7-8 breathing** (in 4s, hold 7s, out 8s)."
        ),
        KnowledgeEntry(
            keywords = listOf("سيره ذاتيه", "cv", "resume", "مقابله عمل", "job interview"),
            answerAr = "📄 **نصائح لسيرة ذاتية قوية ومقابلة عمل ناجحة:**\n- اجعل السيرة صفحة واحدة نظيفة ومنظمة.\n- اكتب **إنجازات بأرقام** لا مجرد مهام.\n- اذكر المهارات المرتبطة بالوظيفة فقط.\n- في المقابلة: أجب بأسلوب **STAR** (الموقف → المهمة → الفعل → النتيجة).",
            answerEn = "📄 **Strong CV & Interview Tips:**\n- Keep your CV clean and ideally 1 page.\n- Highlight **measurable achievements**, not just duties.\n- Tailor skills to the specific job.\n- In interviews, answer using **STAR** (Situation → Task → Action → Result)."
        ),
        KnowledgeEntry(
            keywords = listOf("كيف اتعلم البرمجه", "تعلم البرمجه", "learn coding", "learn programming"),
            answerAr = "🚀 **خطة سريعة لتعلم البرمجة من الصفر:**\n1. اختر لغة واحدة (**Python** للعام والذكاء، **Kotlin** لأندرويد، **JS** للويب).\n2. تعلّم الأساسيات: متغيرات، شروط، حلقات، دوال.\n3. ابنِ **3 مشاريع صغيرة حقيقية** (آلة حاسبة، قائمة مهام، لعبة بسيطة).\n4. تدرّب **30–60 دقيقة يومياً** — الاستمرار أهم من الكثرة!",
            answerEn = "🚀 **Beginner Roadmap to Learn Coding:**\n1. Pick one language (**Python** for AI/general, **Kotlin** for Android, **JS** for web).\n2. Master basics: variables, loops, conditionals, functions.\n3. Build **3 tiny real projects** (calculator, to-do list, mini game).\n4. Practice **30–60 min daily** — consistency beats cramming."
        )
    )

    fun tryAnswer(raw: String, norm: String, tokens: List<String>, stems: Set<String>, replyArabic: Boolean): String? {
        // 1. Check world capitals & country facts first
        val asksCapital = LocalTextNormalizer.hasAny(
            norm,
            words = setOf("عاصمه", "عاصمتها", "capital"),
            phrases = listOf("ما عاصمة", "ايش عاصمة", "شو عاصمة", "وش عاصمة", "وين تقع", "عمله ", "currency of", "where is", "capital of")
        )
        for (c in countries) {
            val hit = c.names.any { n ->
                val nn = LocalTextNormalizer.normalize(n)
                norm == nn || norm.contains(nn) || tokens.any { it == nn || LocalTextNormalizer.isFuzzyMatch(it, nn) }
            }
            if (hit && (asksCapital || tokens.size <= 3)) {
                return if (replyArabic) {
                    "🌍 **${c.nameAr}:**\n- 🏛️ العاصمة: **${c.capitalAr}**\n- 🗺️ القارة: **${c.continentAr}**\n- 💵 العملة: **${c.currencyAr}**"
                } else {
                    "🌍 **${c.nameEn}:**\n- 🏛️ Capital: **${c.capitalEn}**\n- 🗺️ Continent: **${c.continentEn}**\n- 💵 Currency: **${c.currencyEn}**"
                }
            }
        }

        // 2. Score all knowledge entries
        var bestEntry: KnowledgeEntry? = null
        var bestScore = 0.0
        for (entry in entries) {
            val score = LocalTextNormalizer.scoreMatch(norm, tokens, stems, entry.keywords)
            if (score > bestScore) {
                bestScore = score
                bestEntry = entry
            }
        }

        if (bestEntry != null && bestScore >= 2.2) {
            return if (replyArabic) bestEntry.answerAr else bestEntry.answerEn
        }
        return null
    }
}
