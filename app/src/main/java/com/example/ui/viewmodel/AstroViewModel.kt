package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.ConnectionTestResult
import com.example.data.ai.GeminiService
import com.example.data.ai.LocalFallbackAi
import com.example.data.export.MediaAttachmentLoader
import com.example.data.export.MediaExportHelper
import com.example.data.export.ProjectFileStorage
import com.example.data.firebase.AstroDataSource
import com.example.data.local.AstroCacheDao
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.SecureKeyStore
import com.example.data.model.AccentColorOption
import com.example.data.model.AiProviderMode
import com.example.data.model.AppThemePreset
import com.example.data.model.AttachedMedia
import com.example.data.model.ChatMessage
import com.example.data.model.ChatToolMode
import com.example.data.model.Conversation
import com.example.data.model.ConversationMode
import com.example.data.model.FileLanguage
import com.example.data.model.GeneratedImageItem
import com.example.data.model.MessageRole
import com.example.data.model.PersonaStyle
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectType
import com.example.data.model.ProjectVersion
import com.example.data.model.StageStatus
import com.example.data.model.StudioProject
import com.example.data.model.StudioStage
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.data.model.VersionFileSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val TAG = "AstroViewModel"

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val bitmap: Bitmap, val prompt: String, val item: GeneratedImageItem) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AstroViewModel(
    private val userId: String,
    private val appContext: Context,
    private val repository: AstroDataSource,
    private val cacheDao: AstroCacheDao,
    private val secureKeyStore: SecureKeyStore,
    private val geminiService: GeminiService,
    private val projectFileStorage: ProjectFileStorage,
    val isGuestMode: Boolean = false
) : ViewModel() {

    private val vmPrefs = appContext.getSharedPreferences("astroai_vm_state", Context.MODE_PRIVATE)
    private val keyActiveChat = "${userId}_active_chat_conv"
    private val keyActiveStudio = "${userId}_active_studio_conv"
    private val keyActiveProject = "${userId}_active_project_id"
    private val keyMemoryEnabled = "${userId}_memory_enabled"

    private fun savePref(key: String, value: String?) {
        vmPrefs.edit().apply {
            if (value.isNullOrBlank()) remove(key) else putString(key, value)
        }.apply()
    }

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    // Profile & settings (synced with Firestore)
    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile()
        .map { p ->
            _profileLoaded.value = true
            p
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            _profileLoaded.value = true
            _errorBanner.value = (fsErr ?: error).localizedMessage ?: "Failed to sync profile."
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Separated Conversations (CHAT vs STUDIO)
    val chatConversations: StateFlow<List<Conversation>> = repository.observeConversations(ConversationMode.CHAT)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.e(TAG, "Chat conversations stream error", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studioConversations: StateFlow<List<Conversation>> = repository.observeConversations(ConversationMode.STUDIO)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.e(TAG, "Studio conversations stream error", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeChatConversationId = MutableStateFlow<String?>(vmPrefs.getString(keyActiveChat, null))
    val activeChatConversationId: StateFlow<String?> = _activeChatConversationId.asStateFlow()

    private val _activeStudioConversationId = MutableStateFlow<String?>(vmPrefs.getString(keyActiveStudio, null))
    val activeStudioConversationId: StateFlow<String?> = _activeStudioConversationId.asStateFlow()

    val activeChatMessages: StateFlow<List<ChatMessage>> = _activeChatConversationId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(id).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeStudioMessages: StateFlow<List<ChatMessage>> = _activeStudioConversationId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(id).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Streaming states
    private val _isChatGenerating = MutableStateFlow(false)
    val isChatGenerating: StateFlow<Boolean> = _isChatGenerating.asStateFlow()

    private val _chatStreamingText = MutableStateFlow("")
    val chatStreamingText: StateFlow<String> = _chatStreamingText.asStateFlow()

    private val _chatAttachments = MutableStateFlow<List<AttachedMedia>>(emptyList())
    val chatAttachments: StateFlow<List<AttachedMedia>> = _chatAttachments.asStateFlow()

    private val _isLoadingMedia = MutableStateFlow(false)
    val isLoadingMedia: StateFlow<Boolean> = _isLoadingMedia.asStateFlow()

    // Active Chat Tool Mode (Normal / Generate Image / Browsing)
    private val _chatToolMode = MutableStateFlow(ChatToolMode.NORMAL)
    val chatToolMode: StateFlow<ChatToolMode> = _chatToolMode.asStateFlow()

    private val _isGeneratingChatImage = MutableStateFlow(false)
    val isGeneratingChatImage: StateFlow<Boolean> = _isGeneratingChatImage.asStateFlow()

    // Persistent Memory (enabled/disabled in Settings)
    private val _memoryEnabled = MutableStateFlow(vmPrefs.getBoolean(keyMemoryEnabled, false))
    val memoryEnabled: StateFlow<Boolean> = _memoryEnabled.asStateFlow()

    val memories: StateFlow<List<MemoryEntity>> = cacheDao.observeMemories(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var chatJob: Job? = null

    // HTML Studio Projects
    val projects: StateFlow<List<StudioProject>> = repository.observeProjects()
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.e(TAG, "Projects stream error", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeProjectId = MutableStateFlow<String?>(vmPrefs.getString(keyActiveProject, null))
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    val activeProjectFiles: StateFlow<List<ProjectFile>> = _activeProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectFiles(pid)
                .map { files ->
                    if (files.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            projectFileStorage.writeFiles(userId, pid, files)
                        }
                    }
                    files
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProjectVersions: StateFlow<List<ProjectVersion>> = _activeProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectVersions(pid).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isStudioGenerating = MutableStateFlow(false)
    val isStudioGenerating: StateFlow<Boolean> = _isStudioGenerating.asStateFlow()

    private val _studioStages = MutableStateFlow<List<StudioStage>>(emptyList())
    val studioStages: StateFlow<List<StudioStage>> = _studioStages.asStateFlow()

    private val _lastValidationNotes = MutableStateFlow<List<String>>(emptyList())
    val lastValidationNotes: StateFlow<List<String>> = _lastValidationNotes.asStateFlow()

    private var studioJob: Job? = null

    // Image Generator
    private val _imageGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val imageGenState: StateFlow<ImageGenState> = _imageGenState.asStateFlow()

    val generatedImages: StateFlow<List<GeneratedImageItem>> = cacheDao.observeGeneratedImages(userId)
        .map { entities ->
            entities.map { e ->
                GeneratedImageItem(
                    id = e.id,
                    prompt = e.prompt,
                    filePath = e.filePath,
                    createdAtMs = e.createdAtMs,
                    aspectRatio = e.aspectRatio
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var imageJob: Job? = null

    // API Key Settings state (NEVER holds raw saved key in UI state!)
    private val _hasCustomKey = MutableStateFlow(secureKeyStore.hasSavedKey(AiProviderMode.CUSTOM_API_KEY))
    val hasCustomKey: StateFlow<Boolean> = _hasCustomKey.asStateFlow()

    private val _maskedApiKey = MutableStateFlow(secureKeyStore.getMaskedKey(AiProviderMode.CUSTOM_API_KEY))
    val maskedApiKey: StateFlow<String?> = _maskedApiKey.asStateFlow()

    private val _hasOpenAiKey = MutableStateFlow(secureKeyStore.hasSavedKey(AiProviderMode.OPENAI_API_KEY))
    val hasOpenAiKey: StateFlow<Boolean> = _hasOpenAiKey.asStateFlow()

    private val _maskedOpenAiKey = MutableStateFlow(secureKeyStore.getMaskedKey(AiProviderMode.OPENAI_API_KEY))
    val maskedOpenAiKey: StateFlow<String?> = _maskedOpenAiKey.asStateFlow()

    private val _hasClaudeKey = MutableStateFlow(secureKeyStore.hasSavedKey(AiProviderMode.CLAUDE_API_KEY))
    val hasClaudeKey: StateFlow<Boolean> = _hasClaudeKey.asStateFlow()

    private val _maskedClaudeKey = MutableStateFlow(secureKeyStore.getMaskedKey(AiProviderMode.CLAUDE_API_KEY))
    val maskedClaudeKey: StateFlow<String?> = _maskedClaudeKey.asStateFlow()

    private val _providerMode = MutableStateFlow(secureKeyStore.getProviderMode())
    val providerMode: StateFlow<AiProviderMode> = _providerMode.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestResult?>(null)
    val connectionTestState: StateFlow<ConnectionTestResult?> = _connectionTestState.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _storageUsageBytes = MutableStateFlow(0L)
    val storageUsageBytes: StateFlow<Long> = _storageUsageBytes.asStateFlow()

    private val _previewVersionCounter = MutableStateFlow(0)
    val previewVersionCounter: StateFlow<Int> = _previewVersionCounter.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists()
                .onSuccess { _profileLoaded.value = true }
                .onFailure { err ->
                    _profileLoaded.value = true
                    Log.e(TAG, "Failed to ensure profile exists", err)
                }
            refreshStorageUsage()
        }
    }

    fun clearBanners() {
        _statusBanner.value = null
        _errorBanner.value = null
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun showError(message: String) {
        _errorBanner.value = message
    }

    // ---------------- Profile / Onboarding / Settings ----------------

    fun savePreferredName(name: String, markOnboarded: Boolean = true) {
        viewModelScope.launch {
            repository.updatePreferredName(name, markOnboarded)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to save name." }
        }
    }

    fun skipOnboarding() {
        savePreferredName("", markOnboarded = true)
    }

    fun savePersona(style: PersonaStyle, customInstructions: String, successMsg: String) {
        viewModelScope.launch {
            repository.updatePersona(style, customInstructions)
                .onSuccess { _statusBanner.value = successMsg }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to save persona." }
        }
    }

    fun saveAppearance(
        themeMode: ThemeMode,
        accentColor: AccentColorOption,
        preset: AppThemePreset,
        successMsg: String
    ) {
        viewModelScope.launch {
            repository.updateAppearance(themeMode, accentColor, preset)
                .onSuccess { _statusBanner.value = successMsg }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to save appearance." }
        }
    }

    fun saveLanguage(languageCode: String) {
        viewModelScope.launch {
            repository.updateLanguage(languageCode)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to save language." }
        }
    }

    // ---------------- API Key Settings (Android Keystore) ----------------

    private fun syncApiKeyStates() {
        _hasCustomKey.value = secureKeyStore.hasSavedKey(AiProviderMode.CUSTOM_API_KEY)
        _maskedApiKey.value = secureKeyStore.getMaskedKey(AiProviderMode.CUSTOM_API_KEY)
        _hasOpenAiKey.value = secureKeyStore.hasSavedKey(AiProviderMode.OPENAI_API_KEY)
        _maskedOpenAiKey.value = secureKeyStore.getMaskedKey(AiProviderMode.OPENAI_API_KEY)
        _hasClaudeKey.value = secureKeyStore.hasSavedKey(AiProviderMode.CLAUDE_API_KEY)
        _maskedClaudeKey.value = secureKeyStore.getMaskedKey(AiProviderMode.CLAUDE_API_KEY)
        _providerMode.value = secureKeyStore.getProviderMode()
    }

    fun saveProviderApiKey(mode: AiProviderMode, rawKey: String, isArabic: Boolean) {
        val result = secureKeyStore.saveProviderKey(mode, rawKey)
        result.onSuccess {
            syncApiKeyStates()
            _connectionTestState.value = null
            _statusBanner.value = if (isArabic) "تم حفظ المفتاح مشفراً محلياً." else "API key encrypted and saved locally."
        }.onFailure { err ->
            _errorBanner.value = err.localizedMessage ?: "Invalid API key."
        }
    }

    fun deleteProviderApiKey(mode: AiProviderMode, isArabic: Boolean) {
        secureKeyStore.deleteProviderKey(mode)
        syncApiKeyStates()
        _connectionTestState.value = null
        _statusBanner.value = if (isArabic) "تم حذف المفتاح." else "API key deleted."
    }

    fun saveCustomApiKey(rawKey: String, isArabic: Boolean) {
        saveProviderApiKey(AiProviderMode.CUSTOM_API_KEY, rawKey, isArabic)
    }

    fun deleteCustomApiKey(isArabic: Boolean) {
        deleteProviderApiKey(AiProviderMode.CUSTOM_API_KEY, isArabic)
    }

    fun setProviderMode(mode: AiProviderMode) {
        secureKeyStore.setProviderMode(mode)
        _providerMode.value = secureKeyStore.getProviderMode()
        _connectionTestState.value = null
    }

    // ---------------- Memory Management ----------------

    fun setMemoryEnabled(enabled: Boolean, isArabic: Boolean = false) {
        _memoryEnabled.value = enabled
        vmPrefs.edit().putBoolean(keyMemoryEnabled, enabled).apply()
        _statusBanner.value = if (enabled) {
            if (isArabic) "تم تفعيل الذاكرة." else "Memory enabled."
        } else {
            if (isArabic) "تم إيقاف الذاكرة." else "Memory turned off."
        }
    }

    fun addMemory(rawContent: String, category: String = "manual") {
        val cleaned = rawContent.trim().take(240)
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            val existing = cacheDao.getMemories(userId)
            if (existing.any { it.content.equals(cleaned, ignoreCase = true) }) return@launch
            cacheDao.upsertMemory(
                MemoryEntity(
                    id = "mem_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    userId = userId,
                    content = cleaned,
                    category = category,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            cacheDao.deleteMemory(userId, id)
        }
    }

    fun clearAllMemories(isArabic: Boolean) {
        viewModelScope.launch {
            cacheDao.wipeUserMemories(userId)
            _statusBanner.value = if (isArabic) "تم مسح الذاكرة بنجاح." else "Memories cleared."
        }
    }

    fun setChatToolMode(mode: ChatToolMode) {
        _chatToolMode.value = mode
    }

    fun testAiConnection(isArabic: Boolean) {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestState.value = null
            try {
                val res = geminiService.testConnection(isArabic)
                _connectionTestState.value = res
            } finally {
                _isTestingConnection.value = false
            }
        }
    }

    // ---------------- Media Attachments (Photo Picker) ----------------

    fun attachImages(uris: List<Uri>, isArabic: Boolean) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isLoadingMedia.value = true
            try {
                val current = _chatAttachments.value.toMutableList()
                val currentImageCount = current.count { !it.isVideo }
                val remaining = (5 - currentImageCount).coerceAtLeast(0)
                if (remaining == 0) {
                    _errorBanner.value = if (isArabic) "الحد الأقصى 5 صور في الرسالة الواحدة." else "Maximum 5 images per message."
                    return@launch
                }
                for (uri in uris.take(remaining)) {
                    MediaAttachmentLoader.loadImage(appContext, uri)
                        .onSuccess { current.add(it) }
                        .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to load image." }
                }
                _chatAttachments.value = current
            } finally {
                _isLoadingMedia.value = false
            }
        }
    }

    fun attachVideo(uri: Uri, isArabic: Boolean) {
        viewModelScope.launch {
            _isLoadingMedia.value = true
            try {
                MediaAttachmentLoader.loadVideo(appContext, uri)
                    .onSuccess { video ->
                        val withoutOldVideo = _chatAttachments.value.filter { !it.isVideo }
                        _chatAttachments.value = withoutOldVideo + video
                        val infoMsg = if (video.bytes != null) {
                            if (isArabic) "تم إرفاق الفيديو (${video.displayName}) للتحليل المباشر."
                            else "Video (${video.displayName}) ready for direct analysis."
                        } else {
                            if (isArabic) "الفيديو كبير؛ تم استخراج ${video.extractedFrames.size} إطارات رئيسية (بدون الصوت)."
                            else "Video exceeds inline limit; extracted ${video.extractedFrames.size} keyframes (audio unavailable)."
                        }
                        _statusBanner.value = infoMsg
                    }
                    .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to load video." }
            } finally {
                _isLoadingMedia.value = false
            }
        }
    }

    fun removeAttachment(id: String) {
        _chatAttachments.value = _chatAttachments.value.filterNot { it.id == id }
    }

    // ---------------- Standard Chat ----------------

    private fun setActiveChatConv(id: String?) {
        _activeChatConversationId.value = id
        savePref(keyActiveChat, id)
    }

    private fun setActiveStudioConv(id: String?) {
        _activeStudioConversationId.value = id
        savePref(keyActiveStudio, id)
    }

    private fun setActiveProject(id: String?) {
        _activeProjectId.value = id
        savePref(keyActiveProject, id)
    }

    fun startNewChat() {
        chatJob?.cancel()
        _isChatGenerating.value = false
        _chatStreamingText.value = ""
        setActiveChatConv(null)
        _chatAttachments.value = emptyList()
    }

    fun selectChatConversation(conversationId: String) {
        chatJob?.cancel()
        _isChatGenerating.value = false
        _chatStreamingText.value = ""
        setActiveChatConv(conversationId)
    }

    fun deleteConversation(conversationId: String, mode: ConversationMode) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
                .onSuccess {
                    if (mode == ConversationMode.CHAT && _activeChatConversationId.value == conversationId) {
                        setActiveChatConv(null)
                    }
                    if (mode == ConversationMode.STUDIO && _activeStudioConversationId.value == conversationId) {
                        setActiveStudioConv(null)
                    }
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to delete conversation." }
        }
    }

    fun stopChatGeneration() {
        val convId = _activeChatConversationId.value
        val partial = _chatStreamingText.value.trim()
        chatJob?.cancel()
        _isChatGenerating.value = false
        _isGeneratingChatImage.value = false
        _chatStreamingText.value = ""
        if (!convId.isNullOrBlank() && partial.isNotBlank()) {
            viewModelScope.launch {
                withContext(NonCancellable) {
                    repository.addMessage(convId, MessageRole.MODEL, partial)
                }
            }
        }
    }

    private fun isExplicitImageRequest(rawPrompt: String): Boolean {
        val text = rawPrompt.trim().lowercase()
        if (text.length < 4 || text.length > 300) return false
        // Exclude questions asking HOW/WHY to draw
        if (text.startsWith("كيف") || text.startsWith("ليش") || text.startsWith("لماذا") ||
            text.startsWith("هل ") || text.startsWith("how ") || text.startsWith("why ") || text.contains("؟") || text.contains("?")
        ) return false
        val arTriggers = listOf(
            "ارسم لي", "ارسملي", "ارسم ", "انشئ صورة", "أنشئ صورة", "انشئ صوره", "أنشئ صوره",
            "انشئ لي صورة", "أنشئ لي صورة", "سوي صورة", "سوي صوره", "سوي لي صورة", "سويلي صورة",
            "صمم صورة", "صمم صوره", "صمم لي صورة", "ولد صورة", "ولد صوره", "ولد لي صورة",
            "ابي صورة", "أبي صورة", "ابي صوره", "أبي صوره", "ابغى صورة", "أبغى صورة",
            "وريني صورة", "وريني صوره", "اعطيني صورة", "اعطني صورة", "عطني صورة"
        )
        val enTriggers = listOf(
            "draw ", "draw me ", "generate image", "generate an image", "create image",
            "create an image", "make an image", "make me an image", "show me an image"
        )
        return arTriggers.any { text.contains(it) } || enTriggers.any { text.startsWith(it) }
    }

    fun sendChatMessage(rawPrompt: String, isArabic: Boolean) {
        val prompt = rawPrompt.trim()
        val toolMode = _chatToolMode.value
        val attachments = _chatAttachments.value

        if (toolMode == ChatToolMode.IMAGE_GEN) {
            if (prompt.isBlank() || _isChatGenerating.value) return
            sendImagePromptInChat(prompt, isArabic)
            return
        }

        // Understand explicit image generation requests even in normal chat (e.g. "ارسم لي سيارة طائرة" / "سوي صورة قطة")
        if (toolMode == ChatToolMode.NORMAL && attachments.isEmpty() && isExplicitImageRequest(prompt)) {
            if (_isChatGenerating.value) return
            sendImagePromptInChat(prompt, isArabic)
            return
        }

        if ((prompt.isBlank() && attachments.isEmpty()) || _isChatGenerating.value) return

        val isBrowsing = toolMode == ChatToolMode.BROWSING
        val mediaSummary = when {
            isBrowsing -> if (isArabic) "🌐 التصفح" else "🌐 Browsing"
            else -> buildMediaSummary(attachments, isArabic)
        }
        val displayUserText = prompt.ifBlank {
            if (isArabic) "تحليل الوسائط المرفقة" else "Analyze attached media"
        }

        _chatAttachments.value = emptyList()
        _isChatGenerating.value = true
        _chatStreamingText.value = ""

        chatJob = viewModelScope.launch {
            var activeConvId: String? = _activeChatConversationId.value
            try {
                val historySnapshot = activeChatMessages.value.toList()
                val convId = withContext(NonCancellable) {
                    val resolved = activeConvId ?: run {
                        val created = repository.createConversation(
                            mode = ConversationMode.CHAT,
                            title = displayUserText.take(48)
                        )
                        created.getOrElse { err ->
                            _errorBanner.value = err.localizedMessage ?: "Failed to create conversation."
                            return@withContext null
                        }.also { setActiveChatConv(it) }
                    }
                    repository.addMessage(
                        conversationId = resolved,
                        role = MessageRole.USER,
                        text = displayUserText,
                        mediaCount = attachments.size,
                        mediaSummary = mediaSummary
                    )
                    resolved
                } ?: return@launch
                activeConvId = convId

                // Gather persistent memory & cross-conversation context if Memory is enabled
                val memEnabled = _memoryEnabled.value
                val savedMemories = if (memEnabled) cacheDao.getMemories(userId) else emptyList()
                val recentCrossMessages = if (memEnabled) {
                    cacheDao.getRecentMessagesForUser(userId, limit = 16)
                        .filter { it.conversationId != convId }
                        .take(10)
                } else emptyList()

                // Deterministic local memory capture immediately when Memory is enabled
                if (memEnabled && prompt.isNotBlank()) {
                    val candidates = LocalFallbackAi.extractCandidateMemories(prompt)
                    withContext(NonCancellable) {
                        for (fact in candidates) {
                            if (savedMemories.none { it.content.equals(fact, ignoreCase = true) }) {
                                cacheDao.upsertMemory(
                                    MemoryEntity(
                                        id = "mem_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                                        userId = userId,
                                        content = fact,
                                        category = "auto",
                                        updatedAtMs = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                    }
                }

                val updatedMemories = if (memEnabled) cacheDao.getMemories(userId) else emptyList()
                val result = geminiService.streamChatReply(
                    history = historySnapshot,
                    userPrompt = prompt,
                    attachments = attachments,
                    profile = userProfile.value,
                    isArabic = isArabic,
                    memoryEnabled = memEnabled,
                    memories = updatedMemories,
                    recentConversations = chatConversations.value,
                    recentCrossMessages = recentCrossMessages,
                    browsingMode = isBrowsing,
                    onDelta = { partial -> _chatStreamingText.value = partial }
                )

                withContext(NonCancellable) {
                    result.onSuccess { reply ->
                        repository.addMessage(
                            conversationId = convId,
                            role = MessageRole.MODEL,
                            text = reply,
                            mediaSummary = if (isBrowsing) "browsing_links" else null
                        )
                    }.onFailure { err ->
                        val errMsg = err.message ?: if (isArabic) "فشل الاتصال بالنموذج." else "Generation failed."
                        repository.addMessage(convId, MessageRole.ERROR, errMsg)
                        _errorBanner.value = errMsg
                    }
                }

                // Silent background AI memory extraction for richer recall on future turns
                if (memEnabled && !isBrowsing && result.isSuccess && prompt.length >= 10) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val existingTexts = cacheDao.getMemories(userId).map { it.content }
                        val fact = geminiService.extractMemoryFactSilently(prompt, existingTexts)
                        if (!fact.isNullOrBlank() && existingTexts.none { it.equals(fact, ignoreCase = true) }) {
                            cacheDao.upsertMemory(
                                MemoryEntity(
                                    id = "mem_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                                    userId = userId,
                                    content = fact,
                                    category = "ai",
                                    updatedAtMs = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isChatGenerating.value = false
                _chatStreamingText.value = ""
            }
        }
    }

    fun editAndResendMessage(message: ChatMessage, newText: String, isArabic: Boolean) {
        val cleaned = newText.trim()
        val convId = _activeChatConversationId.value
        if (cleaned.isBlank() || convId.isNullOrBlank()) return

        chatJob?.cancel()
        val currentMessages = activeChatMessages.value.toList()
        val index = currentMessages.indexOfFirst { it.id == message.id }
        if (index == -1) return

        val historyBefore = currentMessages.take(index)
        val idsToDelete = currentMessages.drop(index + 1).map { it.id }
        val isBrowsing = message.mediaSummary.contains("التصفح") || message.mediaSummary.contains("Browsing")
        val isImageRequest = message.mediaSummary.contains("صورة") || message.mediaSummary.contains("Image request")

        _isChatGenerating.value = true
        _isGeneratingChatImage.value = isImageRequest
        _chatStreamingText.value = ""

        chatJob = viewModelScope.launch {
            try {
                withContext(NonCancellable) {
                    repository.updateMessageText(convId, message.id, cleaned)
                    if (idsToDelete.isNotEmpty()) {
                        repository.deleteMessages(convId, idsToDelete)
                    }
                }

                if (isImageRequest) {
                    val res = geminiService.generateImage(cleaned, isArabic)
                    withContext(NonCancellable) {
                        res.onSuccess { bitmap ->
                            val id = "img_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                            val path = MediaExportHelper.saveBitmapToPrivateHistory(appContext, userId, id, bitmap)
                            val now = System.currentTimeMillis()
                            cacheDao.upsertGeneratedImage(
                                GeneratedImageEntity(
                                    id = id,
                                    userId = userId,
                                    prompt = cleaned,
                                    filePath = path,
                                    aspectRatio = "1:1",
                                    createdAtMs = now
                                )
                            )
                            val item = GeneratedImageItem(id, cleaned, path, now, "1:1")
                            _imageGenState.value = ImageGenState.Success(bitmap, cleaned, item)
                            repository.addMessage(
                                conversationId = convId,
                                role = MessageRole.MODEL,
                                text = if (isArabic) "تم إنشاء الصورة: $cleaned" else "Generated image: $cleaned",
                                mediaCount = 1,
                                mediaSummary = "generated_image:$id"
                            )
                            refreshStorageUsage()
                        }.onFailure { err ->
                            val errMsg = err.message ?: if (isArabic) "فشل إنشاء الصورة." else "Image generation failed."
                            repository.addMessage(convId, MessageRole.ERROR, errMsg)
                            _errorBanner.value = errMsg
                        }
                    }
                    return@launch
                }

                val memEnabled = _memoryEnabled.value
                val savedMemories = if (memEnabled) cacheDao.getMemories(userId) else emptyList()
                val recentCrossMessages = if (memEnabled) {
                    cacheDao.getRecentMessagesForUser(userId, limit = 16)
                        .filter { it.conversationId != convId }
                        .take(10)
                } else emptyList()

                if (memEnabled) {
                    val candidates = LocalFallbackAi.extractCandidateMemories(cleaned)
                    withContext(NonCancellable) {
                        for (fact in candidates) {
                            if (savedMemories.none { it.content.equals(fact, ignoreCase = true) }) {
                                cacheDao.upsertMemory(
                                    MemoryEntity(
                                        id = "mem_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                                        userId = userId,
                                        content = fact,
                                        category = "auto",
                                        updatedAtMs = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                    }
                }

                val updatedMemories = if (memEnabled) cacheDao.getMemories(userId) else emptyList()
                val result = geminiService.streamChatReply(
                    history = historyBefore,
                    userPrompt = cleaned,
                    attachments = emptyList(),
                    profile = userProfile.value,
                    isArabic = isArabic,
                    memoryEnabled = memEnabled,
                    memories = updatedMemories,
                    recentConversations = chatConversations.value,
                    recentCrossMessages = recentCrossMessages,
                    browsingMode = isBrowsing,
                    onDelta = { partial -> _chatStreamingText.value = partial }
                )

                withContext(NonCancellable) {
                    result.onSuccess { reply ->
                        repository.addMessage(
                            conversationId = convId,
                            role = MessageRole.MODEL,
                            text = reply,
                            mediaSummary = if (isBrowsing) "browsing_links" else null
                        )
                    }.onFailure { err ->
                        val errMsg = err.message ?: if (isArabic) "فشل الاتصال بالنموذج." else "Generation failed."
                        repository.addMessage(convId, MessageRole.ERROR, errMsg)
                        _errorBanner.value = errMsg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isChatGenerating.value = false
                _isGeneratingChatImage.value = false
                _chatStreamingText.value = ""
            }
        }
    }

    private fun sendImagePromptInChat(prompt: String, isArabic: Boolean) {
        _isChatGenerating.value = true
        _isGeneratingChatImage.value = true
        _chatStreamingText.value = ""
        _chatToolMode.value = ChatToolMode.NORMAL

        chatJob = viewModelScope.launch {
            try {
                val convId = withContext(NonCancellable) {
                    val resolved = _activeChatConversationId.value ?: run {
                        repository.createConversation(
                            mode = ConversationMode.CHAT,
                            title = prompt.take(48)
                        ).getOrElse { err ->
                            _errorBanner.value = err.localizedMessage ?: "Failed to create conversation."
                            return@withContext null
                        }.also { setActiveChatConv(it) }
                    }
                    repository.addMessage(
                        conversationId = resolved,
                        role = MessageRole.USER,
                        text = prompt,
                        mediaSummary = if (isArabic) "🎨 طلب إنشاء صورة" else "🎨 Image request"
                    )
                    resolved
                } ?: return@launch

                val res = geminiService.generateImage(prompt, isArabic)
                withContext(NonCancellable) {
                    res.onSuccess { bitmap ->
                        val id = "img_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                        val path = MediaExportHelper.saveBitmapToPrivateHistory(appContext, userId, id, bitmap)
                        val now = System.currentTimeMillis()
                        cacheDao.upsertGeneratedImage(
                            GeneratedImageEntity(
                                id = id,
                                userId = userId,
                                prompt = prompt,
                                filePath = path,
                                aspectRatio = "1:1",
                                createdAtMs = now
                            )
                        )
                        val item = GeneratedImageItem(id, prompt, path, now, "1:1")
                        _imageGenState.value = ImageGenState.Success(bitmap, prompt, item)
                        repository.addMessage(
                            conversationId = convId,
                            role = MessageRole.MODEL,
                            text = if (isArabic) "تم إنشاء الصورة: $prompt" else "Generated image: $prompt",
                            mediaCount = 1,
                            mediaSummary = "generated_image:$id"
                        )
                        refreshStorageUsage()
                    }.onFailure { err ->
                        val errMsg = err.message ?: if (isArabic) "فشل إنشاء الصورة." else "Image generation failed."
                        repository.addMessage(convId, MessageRole.ERROR, errMsg)
                        _errorBanner.value = errMsg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isChatGenerating.value = false
                _isGeneratingChatImage.value = false
                _chatStreamingText.value = ""
            }
        }
    }

    private fun buildMediaSummary(attachments: List<AttachedMedia>, isArabic: Boolean): String? {
        if (attachments.isEmpty()) return null
        val imgs = attachments.count { !it.isVideo }
        val vids = attachments.count { it.isVideo }
        val parts = mutableListOf<String>()
        if (imgs > 0) parts.add(if (isArabic) "$imgs صور" else "$imgs image(s)")
        if (vids > 0) parts.add(if (isArabic) "فيديو واحد" else "1 video")
        return parts.joinToString(" + ")
    }

    // ---------------- Image Generator ----------------

    fun generateImage(prompt: String, aspectRatio: String, isArabic: Boolean) {
        val cleaned = prompt.trim()
        if (cleaned.isBlank()) return
        imageJob?.cancel()
        imageJob = viewModelScope.launch {
            _imageGenState.value = ImageGenState.Loading
            try {
                val res = geminiService.generateImage(cleaned, isArabic)
                res.onSuccess { bitmap ->
                    val id = "img_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    val path = MediaExportHelper.saveBitmapToPrivateHistory(appContext, userId, id, bitmap)
                    val now = System.currentTimeMillis()
                    cacheDao.upsertGeneratedImage(
                        GeneratedImageEntity(
                            id = id,
                            userId = userId,
                            prompt = cleaned,
                            filePath = path,
                            aspectRatio = aspectRatio,
                            createdAtMs = now
                        )
                    )
                    val item = GeneratedImageItem(id, cleaned, path, now, aspectRatio)
                    _imageGenState.value = ImageGenState.Success(bitmap, cleaned, item)
                    refreshStorageUsage()
                }.onFailure { err ->
                    _imageGenState.value = ImageGenState.Error(
                        err.message ?: if (isArabic) "فشل إنشاء الصورة." else "Image generation failed."
                    )
                }
            } catch (e: CancellationException) {
                _imageGenState.value = ImageGenState.Idle
                throw e
            }
        }
    }

    fun cancelImageGeneration() {
        imageJob?.cancel()
        _imageGenState.value = ImageGenState.Idle
    }

    fun saveGeneratedImageToGallery(item: GeneratedImageItem, isArabic: Boolean) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(item.filePath) }
            if (bitmap == null) {
                _errorBanner.value = if (isArabic) "تعذر قراءة ملف الصورة." else "Unable to read image file."
                return@launch
            }
            MediaExportHelper.saveImageToGallery(appContext, bitmap, item.prompt.take(30))
                .onSuccess { path ->
                    _statusBanner.value = if (isArabic) "تم حفظ الصورة في $path" else "Saved to $path"
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to save image."
                }
        }
    }

    fun shareGeneratedImage(item: GeneratedImageItem) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(item.filePath) } ?: return@launch
            MediaExportHelper.shareBitmap(appContext, bitmap, item.prompt.take(60))
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Share failed." }
        }
    }

    fun deleteGeneratedImage(item: GeneratedImageItem) {
        viewModelScope.launch(Dispatchers.IO) {
            try { File(item.filePath).delete() } catch (_: Exception) {}
            cacheDao.deleteGeneratedImage(userId, item.id)
            refreshStorageUsage()
        }
    }

    // ---------------- HTML Studio ----------------

    fun startNewStudioProject() {
        studioJob?.cancel()
        _isStudioGenerating.value = false
        _studioStages.value = emptyList()
        _lastValidationNotes.value = emptyList()
        setActiveProject(null)
        setActiveStudioConv(null)
    }

    fun selectProject(project: StudioProject) {
        setActiveProject(project.id)
        if (project.conversationId.isNotBlank()) {
            setActiveStudioConv(project.conversationId)
        }
        viewModelScope.launch(Dispatchers.IO) {
            _previewVersionCounter.value += 1
        }
    }

    fun selectStudioConversation(conversationId: String, linkedProjectId: String?) {
        studioJob?.cancel()
        _isStudioGenerating.value = false
        _studioStages.value = emptyList()
        _lastValidationNotes.value = emptyList()
        setActiveStudioConv(conversationId)
        setActiveProject(linkedProjectId)
        if (!linkedProjectId.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                _previewVersionCounter.value += 1
            }
        }
    }

    fun stopStudioGeneration() {
        studioJob?.cancel()
        _isStudioGenerating.value = false
        _studioStages.value = _studioStages.value.map { s ->
            if (s.status == StageStatus.ACTIVE) s.copy(status = StageStatus.FAILED) else s
        }
    }

    fun submitStudioPrompt(rawPrompt: String, isArabic: Boolean, onProjectReady: (String) -> Unit = {}) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank() || _isStudioGenerating.value) return

        studioJob = viewModelScope.launch {
            _isStudioGenerating.value = true
            _lastValidationNotes.value = emptyList()
            val stageKeys = List(10) { "stage_${it + 1}" }
            fun updateStages(activeFrom: Int, doneUpTo: Int, failIdx: Int = -1) {
                _studioStages.value = stageKeys.mapIndexed { idx, key ->
                    val status = when {
                        idx == failIdx -> StageStatus.FAILED
                        idx < doneUpTo -> StageStatus.DONE
                        idx == activeFrom -> StageStatus.ACTIVE
                        else -> StageStatus.PENDING
                    }
                    StudioStage(index = idx + 1, key = key, status = status)
                }
            }

            try {
                // Stage 1: Identity & immediate non-cancellable conversation + user message save
                updateStages(activeFrom = 0, doneUpTo = 0)
                val currentProjId = _activeProjectId.value
                val currentProject = projects.value.firstOrNull { it.id == currentProjId }
                val historySnapshot = activeStudioMessages.value.toList()
                val convId = withContext(NonCancellable) {
                    val resolved = _activeStudioConversationId.value ?: run {
                        repository.createConversation(
                            mode = ConversationMode.STUDIO,
                            title = prompt.take(48),
                            projectId = currentProjId
                        ).getOrElse { err ->
                            _errorBanner.value = err.localizedMessage ?: "Failed to create studio conversation."
                            updateStages(activeFrom = -1, doneUpTo = 0, failIdx = 0)
                            return@withContext null
                        }.also { setActiveStudioConv(it) }
                    }
                    repository.addMessage(resolved, MessageRole.USER, prompt)
                    resolved
                } ?: return@launch

                // Stages 2–7: Real structured Gemini generation (honestly marked active together as generation)
                _studioStages.value = stageKeys.mapIndexed { idx, key ->
                    val status = when (idx) {
                        0 -> StageStatus.DONE
                        in 1..6 -> StageStatus.ACTIVE
                        else -> StageStatus.PENDING
                    }
                    StudioStage(index = idx + 1, key = key, status = status)
                }

                val existingFiles = if (currentProject != null) activeProjectFiles.value else emptyList()
                val genResult = geminiService.generateOrModifyProject(
                    userPrompt = prompt,
                    existingProjectName = currentProject?.name,
                    existingFiles = existingFiles,
                    conversationHistory = historySnapshot,
                    profile = userProfile.value,
                    isArabic = isArabic
                )

                val generated = genResult.getOrElse { err ->
                    val msg = err.message ?: if (isArabic) "فشل إنشاء المشروع." else "Project generation failed."
                    _studioStages.value = stageKeys.mapIndexed { idx, key ->
                        val status = when {
                            idx == 0 -> StageStatus.DONE
                            idx == 1 -> StageStatus.FAILED
                            else -> StageStatus.SKIPPED
                        }
                        StudioStage(index = idx + 1, key = key, status = status)
                    }
                    withContext(NonCancellable) {
                        repository.addMessage(convId, MessageRole.ERROR, msg)
                    }
                    _errorBanner.value = msg
                    return@launch
                }

                // Stages 8–9: Real static validation results
                _lastValidationNotes.value = generated.validationNotes
                _studioStages.value = stageKeys.mapIndexed { idx, key ->
                    val status = when (idx) {
                        in 0..7 -> StageStatus.DONE
                        8 -> StageStatus.ACTIVE
                        else -> StageStatus.PENDING
                    }
                    StudioStage(index = idx + 1, key = key, status = status)
                }

                // Stage 10: Persist files to disk, Room, and Firestore with new version snapshot
                val nextVersion = (currentProject?.currentVersion ?: 0L) + 1L
                val savedProjectId = withContext(NonCancellable) {
                    val pid = repository.saveProjectWithFilesAndVersion(
                        existingProjectId = currentProject?.id,
                        name = if (currentProject != null) currentProject.name else generated.projectName,
                        description = generated.description,
                        projectType = generated.projectType,
                        conversationId = convId,
                        entryFile = generated.entryFile,
                        files = generated.files,
                        versionSummary = generated.summary,
                        nextVersionNumber = nextVersion
                    ).getOrElse { err ->
                        _errorBanner.value = err.localizedMessage ?: "Failed to save project."
                        updateStages(activeFrom = -1, doneUpTo = 9, failIdx = 9)
                        return@withContext null
                    }

                    withContext(Dispatchers.IO) {
                        projectFileStorage.writeSnapshots(userId, pid, generated.files)
                    }
                    repository.updateConversationMeta(convId, projectId = pid)
                    setActiveProject(pid)
                    _previewVersionCounter.value += 1

                    val summaryReply = buildString {
                        appendLine("**${generated.projectName}** (v$nextVersion)")
                        appendLine(generated.summary)
                        appendLine()
                        appendLine(if (isArabic) "الملفات:" else "Files:")
                        generated.files.forEach { appendLine("- `${it.path}`") }
                        if (generated.validationNotes.isNotEmpty()) {
                            appendLine()
                            appendLine(if (isArabic) "نتائج الفحص:" else "Validation checks:")
                            generated.validationNotes.forEach { appendLine("- $it") }
                        }
                    }
                    repository.addMessage(convId, MessageRole.MODEL, summaryReply)
                    pid
                } ?: return@launch

                // All stages genuinely complete
                _studioStages.value = stageKeys.mapIndexed { idx, key ->
                    StudioStage(index = idx + 1, key = key, status = StageStatus.DONE)
                }
                refreshStorageUsage()
                onProjectReady(savedProjectId)
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isStudioGenerating.value = false
            }
        }
    }

    fun saveEditedFile(projectId: String, path: String, content: String, isArabic: Boolean) {
        viewModelScope.launch {
            val lang = FileLanguage.fromPath(path)
            withContext(Dispatchers.IO) {
                projectFileStorage.writeSingleFile(userId, projectId, path, content)
            }
            repository.saveSingleProjectFile(projectId, path, content, lang)
                .onSuccess {
                    _previewVersionCounter.value += 1
                    _statusBanner.value = if (isArabic) "تم حفظ $path وتحديث المعاينة." else "Saved $path and updated preview."
                    refreshStorageUsage()
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to save file." }
        }
    }

    fun renameProject(projectId: String, newName: String, isArabic: Boolean) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.renameProject(projectId, newName)
                .onSuccess {
                    _statusBanner.value = if (isArabic) "تم تغيير اسم المشروع." else "Project renamed."
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Rename failed." }
        }
    }

    fun deleteProject(projectId: String, isArabic: Boolean) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onSuccess {
                    withContext(Dispatchers.IO) {
                        projectFileStorage.deleteProjectDir(userId, projectId)
                    }
                    if (_activeProjectId.value == projectId) setActiveProject(null)
                    _statusBanner.value = if (isArabic) "تم حذف المشروع." else "Project deleted."
                    refreshStorageUsage()
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun restoreProjectVersion(project: StudioProject, version: ProjectVersion, isArabic: Boolean) {
        viewModelScope.launch {
            val nextVer = project.currentVersion + 1L
            repository.saveProjectWithFilesAndVersion(
                existingProjectId = project.id,
                name = project.name,
                description = project.description,
                projectType = project.type,
                conversationId = project.conversationId.ifBlank { null },
                entryFile = project.entryFile,
                files = version.files,
                versionSummary = "Restored from v${version.versionNumber}",
                nextVersionNumber = nextVer
            ).onSuccess {
                withContext(Dispatchers.IO) {
                    projectFileStorage.writeSnapshots(userId, project.id, version.files)
                }
                _previewVersionCounter.value += 1
                _statusBanner.value = if (isArabic) "تمت استعادة الإصدار v${version.versionNumber}." else "Restored version v${version.versionNumber}."
            }.onFailure {
                _errorBanner.value = it.localizedMessage ?: "Failed to restore version."
            }
        }
    }

    fun exportProjectZip(project: StudioProject, isArabic: Boolean) {
        viewModelScope.launch {
            val files = activeProjectFiles.value.takeIf { it.isNotEmpty() && _activeProjectId.value == project.id }
                ?: run {
                    _activeProjectId.value = project.id
                    emptyList()
                }
            if (files.isEmpty()) {
                _errorBanner.value = if (isArabic) "افتح المشروع أولاً لتحميل ملفاته." else "Open the project first to load its files."
                return@launch
            }
            MediaExportHelper.exportProjectAsZip(appContext, project.name, files)
                .onSuccess { path ->
                    _statusBanner.value = if (isArabic) "تم التصدير إلى $path" else "Exported to $path"
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Export failed." }
        }
    }

    fun exportProjectStandaloneHtml(project: StudioProject, isArabic: Boolean) {
        viewModelScope.launch {
            val files = activeProjectFiles.value.takeIf { it.isNotEmpty() && _activeProjectId.value == project.id }
                ?: emptyList()
            if (files.isEmpty()) {
                _errorBanner.value = if (isArabic) "افتح المشروع أولاً لتحميل ملفاته." else "Open the project first to load its files."
                return@launch
            }
            MediaExportHelper.exportProjectAsStandaloneHtml(appContext, project.name, project.entryFile, files)
                .onSuccess { path ->
                    _statusBanner.value = if (isArabic) "تم تصدير HTML إلى $path" else "Exported HTML to $path"
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Export failed." }
        }
    }

    fun shareProjectZip(project: StudioProject) {
        viewModelScope.launch {
            val files = activeProjectFiles.value.takeIf { _activeProjectId.value == project.id }.orEmpty()
            if (files.isEmpty()) return@launch
            MediaExportHelper.shareProjectZip(appContext, project.name, files)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Share failed." }
        }
    }

    fun getProjectEntryFileUri(project: StudioProject): File? {
        val dir = projectFileStorage.getProjectDir(userId, project.id)
        val entry = File(dir, project.entryFile.removePrefix("/"))
        return if (entry.exists()) entry else dir.listFiles()?.firstOrNull { it.extension.equals("html", true) }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val projBytes = projectFileStorage.computeUserStorageBytes(userId)
            val safeUid = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }
            val imgDir = File(appContext.filesDir, "generated_images/$safeUid")
            val imgBytes = if (imgDir.exists()) imgDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
            _storageUsageBytes.value = projBytes + imgBytes
        }
    }

    fun clearAllUserData(isArabic: Boolean) {
        viewModelScope.launch {
            repository.wipeAllUserData()
                .onSuccess {
                    withContext(Dispatchers.IO) {
                        cacheDao.wipeUserMemories(userId)
                        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }
                        File(appContext.filesDir, "astro_projects/$safeUid").deleteRecursively()
                        File(appContext.filesDir, "generated_images/$safeUid").deleteRecursively()
                    }
                    setActiveChatConv(null)
                    setActiveStudioConv(null)
                    setActiveProject(null)
                    refreshStorageUsage()
                    _statusBanner.value = if (isArabic) "تم مسح جميع البيانات بنجاح." else "All user data deleted."
                }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to clear data." }
        }
    }

    companion object {
        fun provideFactory(
            userId: String,
            appContext: Context,
            repository: AstroDataSource,
            cacheDao: AstroCacheDao,
            secureKeyStore: SecureKeyStore,
            geminiService: GeminiService,
            projectFileStorage: ProjectFileStorage,
            isGuestMode: Boolean = false
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AstroViewModel(
                    userId = userId,
                    appContext = appContext.applicationContext,
                    repository = repository,
                    cacheDao = cacheDao,
                    secureKeyStore = secureKeyStore,
                    geminiService = geminiService,
                    projectFileStorage = projectFileStorage,
                    isGuestMode = isGuestMode
                )
            }
        }
    }
}
