package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.model.AccentColorOption
import com.example.data.model.AppThemePreset
import com.example.data.model.PersonaStyle
import com.example.data.model.ProjectType
import com.example.data.model.ThemeMode

data class AppStrings(
    val isArabic: Boolean,
    val appName: String,
    // Auth
    val authTagline: String,
    val authSubtitle: String,
    val signInWithGoogle: String,
    val continueAsGuest: String,
    val guestModeNotice: String,
    val guestAccountTitle: String,
    val exitGuestMode: String,
    val signInToSync: String,
    val clearAllDataConfirmGuest: String,
    val privacySummaryGuest: String,
    val switchAccount: String,
    val switchAccountSubtitle: String,
    val chooseGoogleAccount: String,
    val switchToGuestMode: String,
    val activeAccountLabel: String,
    val authFooterNote: String,
    // Onboarding
    val onboardingTitle: String,
    val onboardingSubtitle: String,
    val onboardingHint: String,
    val continueBtn: String,
    val skipBtn: String,
    // Top switcher & nav
    val modeChat: String,
    val modeStudio: String,
    val tabImages: String,
    val tabSettings: String,
    // Chat
    val newChat: String,
    val historyTitle: String,
    val noChatsYet: String,
    val chatEmptyTitle: String,
    val chatEmptySubtitle: String,
    val chatInputHint: String,
    val send: String,
    val stop: String,
    val copy: String,
    val copied: String,
    val share: String,
    val delete: String,
    val attachImages: String,
    val attachVideo: String,
    val maxImagesNotice: String,
    val videoInlineNote: String,
    val videoKeyframesNote: String,
    val suggestions: List<String>,
    // Image Generator
    val imgGenTitle: String,
    val imgGenSubtitle: String,
    val imgPromptHint: String,
    val generateImageBtn: String,
    val generatingImageStatus: String,
    val saveToGallery: String,
    val savedToGallery: String,
    val fullscreen: String,
    val recentImages: String,
    val noImagesYet: String,
    // HTML Studio
    val studioTitle: String,
    val studioEmptyTitle: String,
    val studioEmptySubtitle: String,
    val studioInputHint: String,
    val studioModifyHint: String,
    val createProjectBtn: String,
    val applyChangesBtn: String,
    val projectsTab: String,
    val builderTab: String,
    val openProject: String,
    val viewCode: String,
    val exportProject: String,
    val exportZip: String,
    val exportSingleHtml: String,
    val shareZip: String,
    val renameProject: String,
    val reopenChat: String,
    val projectInfo: String,
    val versionHistory: String,
    val restoreVersion: String,
    val activeProjectLabel: String,
    val newProject: String,
    val noProjectsYet: String,
    val studioStages: List<String>,
    // WebView Preview
    val previewTitle: String,
    val reload: String,
    val exitFullscreen: String,
    val consoleErrors: String,
    val noConsoleErrors: String,
    // Code Editor
    val codeEditorTitle: String,
    val saveFile: String,
    val fileSaved: String,
    val addFile: String,
    val fileNameHint: String,
    // Settings (all 12 sections)
    val settingsTitle: String,
    val sAccount: String,
    val sPreferredName: String,
    val sGeminiApi: String,
    val sCustomizeAstro: String,
    val sAppearance: String,
    val sLanguage: String,
    val sDataManagement: String,
    val sStorage: String,
    val sPrivacy: String,
    val sAppInfo: String,
    val sVersion: String,
    val sSignOut: String,
    // Settings details
    val addOrEditName: String,
    val saveName: String,
    val removeName: String,
    val noNameSet: String,
    val apiModeFirebase: String,
    val apiModeCustom: String,
    val apiKeyHint: String,
    val saveApiKey: String,
    val replaceApiKey: String,
    val deleteApiKey: String,
    val testConnection: String,
    val apiSecurityNotice: String,
    val apiStatusConnected: String,
    val apiStatusDefault: String,
    val apiStatusCustom: String,
    val customInstructionsHint: String,
    val savePersona: String,
    val themePreviewLabel: String,
    val applyAppearance: String,
    val langSystem: String,
    val langArabic: String,
    val langEnglish: String,
    val clearAllData: String,
    val clearAllDataConfirm: String,
    val localStorageUsed: String,
    val privacySummary: String,
    val appInfoSummary: String,
    val cancel: String,
    val confirm: String,
    val close: String,
    val ok: String,
    val rename: String,
    val versionLabel: String,
    val filesCountLabel: String,
    val personaLabel: (PersonaStyle) -> String,
    val themeModeLabel: (ThemeMode) -> String,
    val accentLabel: (AccentColorOption) -> String,
    val presetLabel: (AppThemePreset) -> String,
    val projectTypeLabel: (ProjectType) -> String,
    val studioSuggestions: List<String>
)

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }

val ArabicStrings = AppStrings(
    isArabic = true,
    appName = "AstroAI",
    authTagline = "الذكاء الهندسي في متناول يدك",
    authSubtitle = "مساعد ذكاء اصطناعي متقدم للمحادثة وتحليل الصور والفيديو وتوليد الصور واستوديو متكامل لبناء مشاريع وألعاب HTML.",
    signInWithGoogle = "تسجيل الدخول عبر Google",
    continueAsGuest = "متابعة كضيف",
    guestModeNotice = "تُحفظ بيانات وضع الضيف محلياً على هذا الجهاز فقط.",
    guestAccountTitle = "وضع الضيف (محلي)",
    exitGuestMode = "الخروج من وضع الضيف",
    signInToSync = "سجّل الدخول عبر Google للمزامنة السحابية",
    clearAllDataConfirmGuest = "هل أنت متأكد من حذف جميع المحادثات والمشاريع والإصدارات المحفوظة محلياً على هذا الجهاز؟ لا يمكن التراجع.",
    privacySummaryGuest = "في وضع الضيف تُحفظ محادثاتك ومشاريعك محلياً على جهازك فقط ولا تُرفع إلى السحابة. لا تُخزّن مفاتيح API خارج جهازك. اختيار الصور والفيديو يتم عبر منتقي النظام بدون صلاحيات تخزين شاملة.",
    switchAccount = "تبديل الحساب",
    switchAccountSubtitle = "انتقل إلى حساب Google آخر أو وضع الضيف المحلي",
    chooseGoogleAccount = "اختيار حساب Google آخر",
    switchToGuestMode = "التبديل إلى وضع الضيف (محلي)",
    activeAccountLabel = "الحساب النشط",
    authFooterNote = "تُحفظ محادثاتك ومشاريعك وإعداداتك بأمان داخل حسابك الخاص وتُزامن تلقائياً عبر أجهزتك.",
    onboardingTitle = "ماذا تريد أن يناديك Astro؟",
    onboardingSubtitle = "اختياري تماماً — يمكنك تغييره أو حذفه في أي وقت من الإعدادات.",
    onboardingHint = "اكتب اسمك أو لقبك المفضل...",
    continueBtn = "متابعة",
    skipBtn = "تخطي",
    modeChat = "المحادثة",
    modeStudio = "HTML Studio",
    tabImages = "الصور",
    tabSettings = "الإعدادات",
    newChat = "محادثة جديدة",
    historyTitle = "المحادثات السابقة",
    noChatsYet = "لا توجد محادثات بعد.",
    chatEmptyTitle = "كيف يمكنني مساعدتك؟",
    chatEmptySubtitle = "اسألني في الرياضيات أو البرمجة أو الترجمة أو أرسل حتى 5 صور أو فيديو لتحليله.",
    chatInputHint = "اكتب رسالتك إلى Astro...",
    send = "إرسال",
    stop = "إيقاف",
    copy = "نسخ",
    copied = "تم النسخ",
    share = "مشاركة",
    delete = "حذف",
    attachImages = "صور (حتى 5)",
    attachVideo = "فيديو (1)",
    maxImagesNotice = "يمكن إرفاق حتى 5 صور كحد أقصى في الرسالة الواحدة.",
    videoInlineNote = "تم إرفاق الفيديو للتحليل المباشر.",
    videoKeyframesNote = "الفيديو كبير؛ تم استخراج إطارات رئيسية للتحليل البصري (الصوت غير مدعوم لهذا الحجم).",
    suggestions = listOf(
        "اشرح لي حل المعادلة التربيعية خطوة بخطوة",
        "اكتب دالة Kotlin لفرز قائمة حسب التاريخ",
        "ترجم هذا النص إلى الإنجليزية بأسلوب احترافي",
        "لخّص أهم مبادئ تصميم واجهات أندرويد الحديثة"
    ),
    imgGenTitle = "مولّد الصور",
    imgGenSubtitle = "أنشئ صوراً بالذكاء الاصطناعي من وصفك النصي واحفظها مباشرة في المعرض.",
    imgPromptHint = "صف الصورة التي تريد إنشاءها بدقة...",
    generateImageBtn = "إنشاء الصورة",
    generatingImageStatus = "جارٍ إنشاء الصورة... قد يستغرق ذلك 30–60 ثانية.",
    saveToGallery = "حفظ في المعرض",
    savedToGallery = "تم الحفظ في المعرض",
    fullscreen = "ملء الشاشة",
    recentImages = "الصور المنشأة",
    noImagesYet = "لم يتم إنشاء صور بعد.",
    studioTitle = "HTML Studio",
    studioEmptyTitle = "ابنِ ألعاباً ومواقع حقيقية",
    studioEmptySubtitle = "صف فكرتك وسينشئ Astro ملفات HTML وCSS وJavaScript قابلة للتشغيل والتعديل والتصدير.",
    studioInputHint = "صف اللعبة أو الموقع أو الأداة التي تريد بناءها...",
    studioModifyHint = "اطلب تعديلاً على المشروع الحالي...",
    createProjectBtn = "إنشاء المشروع",
    applyChangesBtn = "تطبيق التعديل",
    projectsTab = "المشاريع",
    builderTab = "الاستوديو",
    openProject = "فتح المشروع",
    viewCode = "عرض الأكواد",
    exportProject = "تصدير المشروع",
    exportZip = "تصدير كملف ZIP (جميع الملفات)",
    exportSingleHtml = "تصدير ملف HTML مستقل",
    shareZip = "مشاركة ZIP",
    renameProject = "إعادة تسمية",
    reopenChat = "إعادة فتح المحادثة",
    projectInfo = "معلومات المشروع",
    versionHistory = "سجل الإصدارات",
    restoreVersion = "استعادة الإصدار",
    activeProjectLabel = "المشروع النشط",
    newProject = "مشروع جديد",
    noProjectsYet = "لا توجد مشاريع بعد. ابدأ بإنشاء مشروعك الأول.",
    studioStages = listOf(
        "تحديد اسم المشروع وهويته",
        "تخطيط الفكرة والوظائف",
        "إنشاء التصميم",
        "إنشاء العناصر والمكونات",
        "أنظمة الحركة والتحكم",
        "أنظمة القتال أو التفاعل",
        "المؤثرات والصوت",
        "اختبار المشروع",
        "اكتشاف الأخطاء وإصلاحها",
        "تجهيز النسخة النهائية"
    ),
    previewTitle = "المعاينة المباشرة",
    reload = "تحديث",
    exitFullscreen = "إنهاء ملء الشاشة",
    consoleErrors = "سجل الأخطاء",
    noConsoleErrors = "لا توجد أخطاء JavaScript مسجلة.",
    codeEditorTitle = "محرر الأكواد",
    saveFile = "حفظ",
    fileSaved = "تم حفظ الملف وتحديث المعاينة.",
    addFile = "ملف جديد",
    fileNameHint = "مثال: game.js أو style.css",
    settingsTitle = "الإعدادات",
    sAccount = "الحساب",
    sPreferredName = "الاسم الشخصي",
    sGeminiApi = "إعداد Gemini API",
    sCustomizeAstro = "تخصيص Astro",
    sAppearance = "المظهر",
    sLanguage = "اللغة",
    sDataManagement = "إدارة البيانات",
    sStorage = "التخزين",
    sPrivacy = "الخصوصية",
    sAppInfo = "معلومات التطبيق",
    sVersion = "رقم الإصدار",
    sSignOut = "تسجيل الخروج",
    addOrEditName = "الاسم أو اللقب المفضل",
    saveName = "حفظ الاسم",
    removeName = "حذف الاسم",
    noNameSet = "لم يتم تعيين اسم (اختياري)",
    apiModeFirebase = "Firebase AI Logic (افتراضي وآمن)",
    apiModeCustom = "مفتاح Gemini API خاص (محلي)",
    apiKeyHint = "أدخل مفتاح Gemini API...",
    saveApiKey = "حفظ المفتاح مشفراً",
    replaceApiKey = "استبدال المفتاح",
    deleteApiKey = "حذف المفتاح",
    testConnection = "اختبار الاتصال",
    apiSecurityNotice = "يتم تشفير المفتاح محلياً باستخدام Android Keystore ولا يُرفع إلى السحابة ولا يُعرض كاملاً. ملاحظة أمنية: الاتصال المباشر بمفتاح العميل أقل أماناً من الاعتماد على Firebase App Check.",
    apiStatusConnected = "متصل وجاهز",
    apiStatusDefault = "يستخدم Firebase AI Logic عبر App Check (بدون حاجة لمفتاح)",
    apiStatusCustom = "يستخدم مفتاحك المحفوظ محلياً (مشفّر)",
    customInstructionsHint = "اكتب تعليمات إضافية لأسلوب Astro...",
    savePersona = "حفظ التخصيص",
    themePreviewLabel = "معاينة المظهر قبل التطبيق",
    applyAppearance = "تطبيق المظهر",
    langSystem = "تلقائي (حسب الهاتف)",
    langArabic = "العربية (RTL)",
    langEnglish = "English (LTR)",
    clearAllData = "حذف جميع المحادثات والمشاريع",
    clearAllDataConfirm = "هل أنت متأكد من حذف جميع المحادثات والمشاريع والإصدارات من السحابة وهذا الجهاز؟ لا يمكن التراجع.",
    localStorageUsed = "المساحة المحلية المستخدمة للمشاريع والصور",
    privacySummary = "بيانات كل مستخدم معزولة كلياً حسب حساب Google. لا تُخزّن مفاتيح API في قاعدة البيانات السحابية. اختيار الصور والفيديو يتم عبر منتقي النظام بدون صلاحيات تخزين شاملة.",
    appInfoSummary = "AstroAI — مساعد ذكاء اصطناعي متقدم واستوديو تطوير مشاريع HTML أصلي لأندرويد.",
    cancel = "إلغاء",
    confirm = "تأكيد",
    close = "إغلاق",
    ok = "حسناً",
    rename = "إعادة تسمية",
    versionLabel = "إصدار",
    filesCountLabel = "ملفات",
    personaLabel = { style ->
        when (style) {
            PersonaStyle.PROFESSIONAL -> "احترافي (افتراضي)"
            PersonaStyle.FORMAL -> "رسمي"
            PersonaStyle.PLAYFUL -> "مرح"
            PersonaStyle.CONCISE -> "مختصر"
            PersonaStyle.DETAILED -> "مفصل"
            PersonaStyle.TUTOR -> "تعليمي"
            PersonaStyle.CREATIVE -> "إبداعي"
        }
    },
    themeModeLabel = { mode ->
        when (mode) {
            ThemeMode.SYSTEM -> "تلقائي"
            ThemeMode.DARK -> "داكن"
            ThemeMode.LIGHT -> "فاتح"
        }
    },
    accentLabel = { accent ->
        when (accent) {
            AccentColorOption.MONOCHROME -> "أبيض / أسود"
            AccentColorOption.SILVER -> "فضي"
            AccentColorOption.SLATE -> "رمادي معدني"
            AccentColorOption.INDIGO -> "نيلي"
            AccentColorOption.EMERALD -> "زمردي"
            AccentColorOption.AMBER -> "كهرماني"
        }
    },
    presetLabel = { preset ->
        when (preset) {
            AppThemePreset.OBSIDIAN -> "Obsidian"
            AppThemePreset.CHALK -> "Chalk"
            AppThemePreset.GRAPHITE -> "Graphite"
            AppThemePreset.TITANIUM -> "Titanium"
        }
    },
    projectTypeLabel = { type ->
        when (type) {
            ProjectType.GAME_2D -> "لعبة 2D"
            ProjectType.GAME_3D -> "لعبة 3D"
            ProjectType.WEBSITE -> "موقع ويب"
            ProjectType.INTERACTIVE -> "تفاعلي"
            ProjectType.TOOL -> "أداة"
            ProjectType.WEB_APP -> "تطبيق ويب"
        }
    },
    studioSuggestions = listOf(
        "لعبة مركبة فضائية 2D بتحكم باللمس وعداد نقاط",
        "موقع شخصي بسيط بالأبيض والأسود لمصمم واجهات",
        "مكعب ثلاثي الأبعاد دوار تفاعلي باستخدام Canvas",
        "آلة حاسبة علمية بتصميم نظيف ووضع داكن"
    )
)

val EnglishStrings = AppStrings(
    isArabic = false,
    appName = "AstroAI",
    authTagline = "Precision AI & Creation Studio",
    authSubtitle = "An advanced AI assistant combining multimodal chat, image generation, media analysis, and a full HTML creation studio.",
    signInWithGoogle = "Sign in with Google",
    continueAsGuest = "Continue as Guest",
    guestModeNotice = "Guest Mode saves data locally on this device only.",
    guestAccountTitle = "Guest Mode (Local)",
    exitGuestMode = "Exit Guest Mode",
    signInToSync = "Sign in with Google to sync to cloud",
    clearAllDataConfirmGuest = "This permanently deletes all local conversations, projects, and versions from this device. Continue?",
    privacySummaryGuest = "In Guest Mode, your chats and projects stay strictly on this device and are not synced to the cloud. API keys are never uploaded. Media selection uses Android's zero-permission Photo Picker.",
    switchAccount = "Switch Account",
    switchAccountSubtitle = "Move to another Google account or local Guest Mode",
    chooseGoogleAccount = "Choose another Google account",
    switchToGuestMode = "Switch to Guest Mode (Local)",
    activeAccountLabel = "Active account",
    authFooterNote = "Your chats, HTML projects, versions, and settings sync privately to your Google account across reinstalls.",
    onboardingTitle = "What should Astro call you?",
    onboardingSubtitle = "Completely optional — you can change or delete this anytime in Settings.",
    onboardingHint = "Enter your preferred name or nickname...",
    continueBtn = "Continue",
    skipBtn = "Skip",
    modeChat = "Chat",
    modeStudio = "HTML Studio",
    tabImages = "Images",
    tabSettings = "Settings",
    newChat = "New Chat",
    historyTitle = "Conversation History",
    noChatsYet = "No conversations yet.",
    chatEmptyTitle = "How can I help today?",
    chatEmptySubtitle = "Ask math or coding questions, write or translate, or attach up to 5 images or 1 video for analysis.",
    chatInputHint = "Message Astro...",
    send = "Send",
    stop = "Stop",
    copy = "Copy",
    copied = "Copied",
    share = "Share",
    delete = "Delete",
    attachImages = "Images (up to 5)",
    attachVideo = "Video (1)",
    maxImagesNotice = "You can attach up to 5 images per message.",
    videoInlineNote = "Video attached for direct multimodal analysis.",
    videoKeyframesNote = "Video exceeds inline limit; keyframes extracted for visual analysis (audio track excluded).",
    suggestions = listOf(
        "Solve 2x² - 7x + 3 = 0 step by step",
        "Write a clean Kotlin Flow debounce helper",
        "Translate this paragraph to Arabic professionally",
        "Explain how WebGL projection matrices work"
    ),
    imgGenTitle = "Image Generator",
    imgGenSubtitle = "Generate images from text prompts with Gemini and save directly to your gallery.",
    imgPromptHint = "Describe the image you want to create...",
    generateImageBtn = "Generate Image",
    generatingImageStatus = "Generating image... this typically takes 30–60s.",
    saveToGallery = "Save to Gallery",
    savedToGallery = "Saved to Gallery",
    fullscreen = "Fullscreen",
    recentImages = "Generated Images",
    noImagesYet = "No generated images yet.",
    studioTitle = "HTML Studio",
    studioEmptyTitle = "Build real games & web apps",
    studioEmptySubtitle = "Describe your idea and Astro creates runnable HTML, CSS, and JavaScript files you can preview, edit, and export.",
    studioInputHint = "Describe the game, website, or tool to build...",
    studioModifyHint = "Request a change to the active project...",
    createProjectBtn = "Create Project",
    applyChangesBtn = "Apply Changes",
    projectsTab = "Projects",
    builderTab = "Studio",
    openProject = "Open Project",
    viewCode = "View Code",
    exportProject = "Export Project",
    exportZip = "Export ZIP (all files)",
    exportSingleHtml = "Export Standalone HTML",
    shareZip = "Share ZIP",
    renameProject = "Rename",
    reopenChat = "Reopen Chat",
    projectInfo = "Project Info",
    versionHistory = "Version History",
    restoreVersion = "Restore Version",
    activeProjectLabel = "Active Project",
    newProject = "New Project",
    noProjectsYet = "No projects yet. Create your first HTML project.",
    studioStages = listOf(
        "Project name & identity",
        "Idea & feature planning",
        "Visual design setup",
        "Core elements & components",
        "Movement & controls",
        "Interaction & game mechanics",
        "Effects & audio",
        "Project testing",
        "Error check & fixes",
        "Finalizing build"
    ),
    previewTitle = "Live Preview",
    reload = "Reload",
    exitFullscreen = "Exit Fullscreen",
    consoleErrors = "Console Log",
    noConsoleErrors = "No JavaScript errors reported.",
    codeEditorTitle = "Code Editor",
    saveFile = "Save",
    fileSaved = "File saved and preview updated.",
    addFile = "New File",
    fileNameHint = "e.g. game.js or style.css",
    settingsTitle = "Settings",
    sAccount = "Account",
    sPreferredName = "Preferred Name",
    sGeminiApi = "Gemini API Setup",
    sCustomizeAstro = "Customize Astro",
    sAppearance = "Appearance",
    sLanguage = "Language",
    sDataManagement = "Data Management",
    sStorage = "Storage",
    sPrivacy = "Privacy",
    sAppInfo = "App Info",
    sVersion = "Version",
    sSignOut = "Sign Out",
    addOrEditName = "Preferred name or nickname",
    saveName = "Save Name",
    removeName = "Remove Name",
    noNameSet = "No name set (optional)",
    apiModeFirebase = "Firebase AI Logic (Default & Secure)",
    apiModeCustom = "Custom Gemini API Key (Local)",
    apiKeyHint = "Enter your Gemini API key...",
    saveApiKey = "Save Encrypted Key",
    replaceApiKey = "Replace Key",
    deleteApiKey = "Delete Key",
    testConnection = "Test Connection",
    apiSecurityNotice = "Keys are encrypted locally with Android Keystore, never uploaded to the cloud, and never displayed in full. Security note: direct client-side API key calls carry higher exposure risk than App Check attestation.",
    apiStatusConnected = "Connected & Ready",
    apiStatusDefault = "Using Firebase AI Logic with App Check (no key required)",
    apiStatusCustom = "Using your locally encrypted API key",
    customInstructionsHint = "Add custom instructions for Astro's tone or behavior...",
    savePersona = "Save Customization",
    themePreviewLabel = "Live Theme Preview",
    applyAppearance = "Apply Appearance",
    langSystem = "System Default",
    langArabic = "العربية (RTL)",
    langEnglish = "English (LTR)",
    clearAllData = "Delete All Chats & Projects",
    clearAllDataConfirm = "This permanently deletes all conversations, projects, and versions from your cloud account and this device. Continue?",
    localStorageUsed = "Local project & image storage used",
    privacySummary = "Each user's data is strictly isolated by Google account. API keys are never stored in Firestore. Media selection uses Android's zero-permission Photo Picker.",
    appInfoSummary = "AstroAI — Native Android AI assistant and HTML creation studio.",
    cancel = "Cancel",
    confirm = "Confirm",
    close = "Close",
    ok = "OK",
    rename = "Rename",
    versionLabel = "Version",
    filesCountLabel = "files",
    personaLabel = { style ->
        when (style) {
            PersonaStyle.PROFESSIONAL -> "Professional (Default)"
            PersonaStyle.FORMAL -> "Formal"
            PersonaStyle.PLAYFUL -> "Playful"
            PersonaStyle.CONCISE -> "Concise"
            PersonaStyle.DETAILED -> "Detailed"
            PersonaStyle.TUTOR -> "Educational"
            PersonaStyle.CREATIVE -> "Creative"
        }
    },
    themeModeLabel = { mode ->
        when (mode) {
            ThemeMode.SYSTEM -> "System"
            ThemeMode.DARK -> "Dark"
            ThemeMode.LIGHT -> "Light"
        }
    },
    accentLabel = { accent ->
        when (accent) {
            AccentColorOption.MONOCHROME -> "Black / White"
            AccentColorOption.SILVER -> "Silver"
            AccentColorOption.SLATE -> "Slate"
            AccentColorOption.INDIGO -> "Indigo"
            AccentColorOption.EMERALD -> "Emerald"
            AccentColorOption.AMBER -> "Amber"
        }
    },
    presetLabel = { preset ->
        when (preset) {
            AppThemePreset.OBSIDIAN -> "Obsidian"
            AppThemePreset.CHALK -> "Chalk"
            AppThemePreset.GRAPHITE -> "Graphite"
            AppThemePreset.TITANIUM -> "Titanium"
        }
    },
    projectTypeLabel = { type ->
        when (type) {
            ProjectType.GAME_2D -> "2D Game"
            ProjectType.GAME_3D -> "3D Game"
            ProjectType.WEBSITE -> "Website"
            ProjectType.INTERACTIVE -> "Interactive"
            ProjectType.TOOL -> "Tool"
            ProjectType.WEB_APP -> "Web App"
        }
    },
    studioSuggestions = listOf(
        "2D space dodge game with touch controls & score",
        "Minimalist black & white portfolio website",
        "Interactive 3D rotating wireframe cube on Canvas",
        "Clean scientific calculator with dark theme"
    )
)
