package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ConversationMode {
    CHAT,
    STUDIO;

    companion object {
        fun fromRaw(raw: String?): ConversationMode =
            entries.firstOrNull { it.name == raw } ?: CHAT
    }
}

enum class MessageRole {
    USER,
    MODEL,
    SYSTEM,
    ERROR;

    companion object {
        fun fromRaw(raw: String?): MessageRole =
            entries.firstOrNull { it.name == raw } ?: MODEL
    }
}

enum class PersonaStyle {
    PROFESSIONAL,
    FORMAL,
    PLAYFUL,
    CONCISE,
    DETAILED,
    TUTOR,
    CREATIVE;

    companion object {
        fun fromRaw(raw: String?): PersonaStyle =
            entries.firstOrNull { it.name == raw } ?: PROFESSIONAL
    }
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class AccentColorOption {
    MONOCHROME,
    SILVER,
    SLATE,
    INDIGO,
    EMERALD,
    AMBER;

    companion object {
        fun fromRaw(raw: String?): AccentColorOption =
            entries.firstOrNull { it.name == raw } ?: MONOCHROME
    }
}

enum class AppThemePreset {
    OBSIDIAN,
    CHALK,
    GRAPHITE,
    TITANIUM;

    companion object {
        fun fromRaw(raw: String?): AppThemePreset =
            entries.firstOrNull { it.name == raw } ?: OBSIDIAN
    }
}

enum class ProjectType {
    GAME_2D,
    GAME_3D,
    WEBSITE,
    INTERACTIVE,
    TOOL,
    WEB_APP;

    companion object {
        fun fromRaw(raw: String?): ProjectType =
            entries.firstOrNull { it.name == raw } ?: WEBSITE
    }
}

enum class FileLanguage {
    HTML,
    CSS,
    JS,
    JSON,
    SVG,
    TEXT;

    companion object {
        fun fromRaw(raw: String?): FileLanguage =
            entries.firstOrNull { it.name == raw } ?: TEXT

        fun fromPath(path: String): FileLanguage {
            val ext = path.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "html", "htm" -> HTML
                "css" -> CSS
                "js", "mjs" -> JS
                "json" -> JSON
                "svg" -> SVG
                else -> TEXT
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val preferredName: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val personaStyle: String = PersonaStyle.PROFESSIONAL.name,
    val customInstructions: String = "",
    val themeMode: String = ThemeMode.DARK.name,
    val accentColor: String = AccentColorOption.MONOCHROME.name,
    val appThemePreset: String = AppThemePreset.OBSIDIAN.name,
    val languageCode: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val persona: PersonaStyle get() = PersonaStyle.fromRaw(personaStyle)
    val theme: ThemeMode get() = ThemeMode.fromRaw(themeMode)
    val accent: AccentColorOption get() = AccentColorOption.fromRaw(accentColor)
    val preset: AppThemePreset get() = AppThemePreset.fromRaw(appThemePreset)
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = ConversationMode.CHAT.name,
    val title: String = "",
    val projectId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val conversationMode: ConversationMode get() = ConversationMode.fromRaw(mode)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = MessageRole.USER.name,
    val text: String = "",
    val mediaCount: Long = 0L,
    val mediaSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val messageRole: MessageRole get() = MessageRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class StudioProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val projectType: String = ProjectType.WEBSITE.name,
    val conversationId: String = "",
    val entryFile: String = "index.html",
    val currentVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val type: ProjectType get() = ProjectType.fromRaw(projectType)
}

@Keep
@IgnoreExtraProperties
data class ProjectFile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val path: String = "",
    val content: String = "",
    val language: String = FileLanguage.HTML.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val fileLanguage: FileLanguage get() = FileLanguage.fromRaw(language)
}

@Keep
@IgnoreExtraProperties
data class VersionFileSnapshot(
    val path: String = "",
    val content: String = "",
    val language: String = FileLanguage.HTML.name
)

@Keep
@IgnoreExtraProperties
data class ProjectVersion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val versionNumber: Long = 1L,
    val summary: String = "",
    val files: List<VersionFileSnapshot> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class StageStatus { PENDING, ACTIVE, DONE, SKIPPED, FAILED }

data class StudioStage(
    val index: Int,
    val key: String,
    val status: StageStatus = StageStatus.PENDING,
    val detail: String = ""
)

data class AttachedMedia(
    val id: String,
    val uriString: String,
    val mimeType: String,
    val isVideo: Boolean,
    val displayName: String,
    val sizeBytes: Long,
    val bytes: ByteArray? = null,
    val durationMs: Long = 0L,
    val previewBitmap: android.graphics.Bitmap? = null,
    val extractedFrames: List<android.graphics.Bitmap> = emptyList()
)

data class GeneratedImageItem(
    val id: String,
    val prompt: String,
    val filePath: String,
    val createdAtMs: Long,
    val aspectRatio: String
)

enum class AiProviderMode {
    FIREBASE_AI_LOGIC,
    CUSTOM_API_KEY,
    OPENAI_API_KEY,
    CLAUDE_API_KEY,
    LOCAL_FALLBACK
}

enum class ChatToolMode {
    NORMAL,
    IMAGE_GEN,
    BROWSING
}
