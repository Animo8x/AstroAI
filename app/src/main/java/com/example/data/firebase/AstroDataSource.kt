package com.example.data.firebase

import com.example.data.model.AccentColorOption
import com.example.data.model.AppThemePreset
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationMode
import com.example.data.model.FileLanguage
import com.example.data.model.MessageRole
import com.example.data.model.PersonaStyle
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectType
import com.example.data.model.ProjectVersion
import com.example.data.model.StudioProject
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.data.model.VersionFileSnapshot
import kotlinx.coroutines.flow.Flow

interface AstroDataSource {
    fun observeUserProfile(): Flow<UserProfile?>
    suspend fun ensureUserProfileExists(): Result<UserProfile>
    suspend fun updatePreferredName(name: String, markOnboarded: Boolean = true): Result<Unit>
    suspend fun updatePersona(style: PersonaStyle, customInstructions: String): Result<Unit>
    suspend fun updateAppearance(
        themeMode: ThemeMode,
        accentColor: AccentColorOption,
        preset: AppThemePreset
    ): Result<Unit>
    suspend fun updateLanguage(languageCode: String): Result<Unit>

    fun observeConversations(mode: ConversationMode): Flow<List<Conversation>>
    suspend fun createConversation(
        mode: ConversationMode,
        title: String,
        projectId: String? = null
    ): Result<String>
    suspend fun updateConversationMeta(
        conversationId: String,
        title: String? = null,
        projectId: String? = null
    ): Result<Unit>
    suspend fun deleteConversation(conversationId: String): Result<Unit>

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>
    suspend fun addMessage(
        conversationId: String,
        role: MessageRole,
        text: String,
        mediaCount: Int = 0,
        mediaSummary: String? = null
    ): Result<String>
    suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit>
    suspend fun deleteMessages(
        conversationId: String,
        messageIds: List<String>
    ): Result<Unit>

    fun observeProjects(): Flow<List<StudioProject>>
    fun observeProjectFiles(projectId: String): Flow<List<ProjectFile>>
    fun observeProjectVersions(projectId: String): Flow<List<ProjectVersion>>
    suspend fun saveProjectWithFilesAndVersion(
        existingProjectId: String?,
        name: String,
        description: String,
        projectType: ProjectType,
        conversationId: String?,
        entryFile: String,
        files: List<VersionFileSnapshot>,
        versionSummary: String,
        nextVersionNumber: Long
    ): Result<String>
    suspend fun saveSingleProjectFile(
        projectId: String,
        path: String,
        content: String,
        language: FileLanguage
    ): Result<Unit>
    suspend fun renameProject(projectId: String, newName: String): Result<Unit>
    suspend fun deleteProject(projectId: String): Result<Unit>
    suspend fun wipeAllUserData(): Result<Unit>
}
