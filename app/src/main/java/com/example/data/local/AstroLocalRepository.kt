package com.example.data.local

import com.example.data.firebase.AstroDataSource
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
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/**
 * Pure on-device Room repository used for Guest Mode.
 * Makes ZERO Firestore or FirebaseAuth calls and persists guest data locally across restarts.
 */
class AstroLocalRepository(
    private val userId: String,
    private val cacheDao: AstroCacheDao
) : AstroDataSource {

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun msToTimestamp(ms: Long): Timestamp = Timestamp(Date(ms))

    private fun LocalProfileEntity.toDomain(): UserProfile = UserProfile(
        id = userId,
        userId = userId,
        preferredName = preferredName,
        hasCompletedOnboarding = hasCompletedOnboarding,
        personaStyle = personaStyle,
        customInstructions = customInstructions,
        themeMode = themeMode,
        accentColor = accentColor,
        appThemePreset = appThemePreset,
        languageCode = languageCode,
        createdAt = msToTimestamp(updatedAtMs),
        updatedAt = msToTimestamp(updatedAtMs)
    )

    override fun observeUserProfile(): Flow<UserProfile?> =
        cacheDao.observeLocalProfile(userId).map { it?.toDomain() }

    override suspend fun ensureUserProfileExists(): Result<UserProfile> {
        return try {
            val existing = cacheDao.getLocalProfile(userId)
            if (existing != null) return Result.success(existing.toDomain())
            val fresh = LocalProfileEntity(
                userId = userId,
                preferredName = "",
                hasCompletedOnboarding = false,
                personaStyle = PersonaStyle.PROFESSIONAL.name,
                customInstructions = "",
                themeMode = ThemeMode.DARK.name,
                accentColor = AccentColorOption.MONOCHROME.name,
                appThemePreset = AppThemePreset.OBSIDIAN.name,
                languageCode = "system",
                updatedAtMs = System.currentTimeMillis()
            )
            cacheDao.upsertLocalProfile(fresh)
            Result.success(fresh.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun modifyProfile(block: (LocalProfileEntity) -> LocalProfileEntity): Result<Unit> {
        return try {
            val current = cacheDao.getLocalProfile(userId) ?: LocalProfileEntity(
                userId = userId,
                preferredName = "",
                hasCompletedOnboarding = false,
                personaStyle = PersonaStyle.PROFESSIONAL.name,
                customInstructions = "",
                themeMode = ThemeMode.DARK.name,
                accentColor = AccentColorOption.MONOCHROME.name,
                appThemePreset = AppThemePreset.OBSIDIAN.name,
                languageCode = "system",
                updatedAtMs = System.currentTimeMillis()
            )
            cacheDao.upsertLocalProfile(block(current).copy(updatedAtMs = System.currentTimeMillis()))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updatePreferredName(name: String, markOnboarded: Boolean): Result<Unit> =
        modifyProfile {
            it.copy(
                preferredName = name.trim().take(60),
                hasCompletedOnboarding = markOnboarded
            )
        }

    override suspend fun updatePersona(style: PersonaStyle, customInstructions: String): Result<Unit> =
        modifyProfile {
            it.copy(
                personaStyle = style.name,
                customInstructions = customInstructions.trim().take(2000)
            )
        }

    override suspend fun updateAppearance(
        themeMode: ThemeMode,
        accentColor: AccentColorOption,
        preset: AppThemePreset
    ): Result<Unit> = modifyProfile {
        it.copy(
            themeMode = themeMode.name,
            accentColor = accentColor.name,
            appThemePreset = preset.name
        )
    }

    override suspend fun updateLanguage(languageCode: String): Result<Unit> =
        modifyProfile {
            val safe = if (languageCode in setOf("ar", "en", "system")) languageCode else "system"
            it.copy(languageCode = safe)
        }

    override fun observeConversations(mode: ConversationMode): Flow<List<Conversation>> =
        cacheDao.observeConversations(userId, mode.name).map { list ->
            list.map { c ->
                Conversation(
                    id = c.id,
                    userId = c.userId,
                    mode = c.mode,
                    title = c.title,
                    projectId = c.projectId,
                    createdAt = msToTimestamp(c.updatedAtMs),
                    updatedAt = msToTimestamp(c.updatedAtMs)
                )
            }
        }

    override suspend fun createConversation(
        mode: ConversationMode,
        title: String,
        projectId: String?
    ): Result<String> {
        return try {
            val id = newId(if (mode == ConversationMode.CHAT) "gchat" else "gstudio")
            val safeTitle = title.trim()
                .ifBlank { if (mode == ConversationMode.CHAT) "New Chat" else "New Studio Project" }
                .take(160)
            cacheDao.upsertConversation(
                CachedConversationEntity(
                    id = id,
                    userId = userId,
                    mode = mode.name,
                    title = safeTitle,
                    projectId = projectId.orEmpty(),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateConversationMeta(
        conversationId: String,
        title: String?,
        projectId: String?
    ): Result<Unit> {
        return try {
            val existing = cacheDao.getConversation(userId, conversationId) ?: return Result.success(Unit)
            cacheDao.upsertConversation(
                existing.copy(
                    title = title?.trim()?.takeIf { it.isNotBlank() }?.take(160) ?: existing.title,
                    projectId = projectId?.takeIf { it.isNotBlank() } ?: existing.projectId,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteConversation(conversationId: String): Result<Unit> {
        return try {
            cacheDao.deleteMessagesForConversation(userId, conversationId)
            cacheDao.deleteConversation(userId, conversationId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        cacheDao.observeMessages(userId, conversationId).map { list ->
            list.map { m ->
                ChatMessage(
                    id = m.id,
                    userId = m.userId,
                    conversationId = m.conversationId,
                    role = m.role,
                    text = m.text,
                    mediaCount = m.mediaCount,
                    mediaSummary = m.mediaSummary,
                    createdAt = msToTimestamp(m.createdAtMs),
                    updatedAt = msToTimestamp(m.createdAtMs)
                )
            }
        }

    override suspend fun addMessage(
        conversationId: String,
        role: MessageRole,
        text: String,
        mediaCount: Int,
        mediaSummary: String?
    ): Result<String> {
        return try {
            val id = newId("gmsg")
            val now = System.currentTimeMillis()
            cacheDao.upsertMessage(
                CachedMessageEntity(
                    id = id,
                    userId = userId,
                    conversationId = conversationId,
                    role = role.name,
                    text = text,
                    mediaCount = mediaCount.coerceIn(0, 6).toLong(),
                    mediaSummary = mediaSummary.orEmpty(),
                    createdAtMs = now
                )
            )
            cacheDao.getConversation(userId, conversationId)?.let { conv ->
                cacheDao.upsertConversation(conv.copy(updatedAtMs = now))
            }
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        return try {
            val cleaned = newText.trim().take(99_000)
            cacheDao.updateMessageText(userId, messageId, cleaned)
            cacheDao.getConversation(userId, conversationId)?.let { conv ->
                cacheDao.upsertConversation(conv.copy(updatedAtMs = System.currentTimeMillis()))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteMessages(
        conversationId: String,
        messageIds: List<String>
    ): Result<Unit> {
        return try {
            for (msgId in messageIds) {
                cacheDao.deleteMessageById(userId, msgId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeProjects(): Flow<List<StudioProject>> =
        cacheDao.observeProjects(userId).map { list ->
            list.map { p ->
                StudioProject(
                    id = p.id,
                    userId = p.userId,
                    name = p.name,
                    description = p.description,
                    projectType = p.projectType,
                    conversationId = p.conversationId,
                    entryFile = p.entryFile,
                    currentVersion = p.currentVersion,
                    createdAt = msToTimestamp(p.updatedAtMs),
                    updatedAt = msToTimestamp(p.updatedAtMs)
                )
            }
        }

    override fun observeProjectFiles(projectId: String): Flow<List<ProjectFile>> =
        cacheDao.observeProjectFiles(userId, projectId).map { list ->
            list.map { f ->
                ProjectFile(
                    id = f.id,
                    userId = f.userId,
                    projectId = f.projectId,
                    path = f.path,
                    content = f.content,
                    language = f.language,
                    createdAt = msToTimestamp(f.updatedAtMs),
                    updatedAt = msToTimestamp(f.updatedAtMs)
                )
            }
        }

    override fun observeProjectVersions(projectId: String): Flow<List<ProjectVersion>> =
        cacheDao.observeLocalVersions(userId, projectId).map { list ->
            list.map { v ->
                ProjectVersion(
                    id = v.id,
                    userId = v.userId,
                    projectId = v.projectId,
                    versionNumber = v.versionNumber,
                    summary = v.summary,
                    files = decodeSnapshots(v.filesJson),
                    createdAt = msToTimestamp(v.createdAtMs),
                    updatedAt = msToTimestamp(v.createdAtMs)
                )
            }
        }

    override suspend fun saveProjectWithFilesAndVersion(
        existingProjectId: String?,
        name: String,
        description: String,
        projectType: ProjectType,
        conversationId: String?,
        entryFile: String,
        files: List<VersionFileSnapshot>,
        versionSummary: String,
        nextVersionNumber: Long
    ): Result<String> {
        return try {
            val now = System.currentTimeMillis()
            val projectId = existingProjectId?.takeIf { it.isNotBlank() } ?: newId("gproj")
            cacheDao.upsertProject(
                CachedProjectEntity(
                    id = projectId,
                    userId = userId,
                    name = name.trim().ifBlank { "Astro Project" }.take(120),
                    description = description.trim().take(1000),
                    projectType = projectType.name,
                    conversationId = conversationId.orEmpty(),
                    entryFile = entryFile.trim().ifBlank { "index.html" }.take(120),
                    currentVersion = nextVersionNumber.coerceAtLeast(1L),
                    updatedAtMs = now
                )
            )
            cacheDao.deleteProjectFiles(userId, projectId)
            val fileEntities = files.mapNotNull { f ->
                val p = f.path.trim()
                if (p.isBlank()) return@mapNotNull null
                CachedProjectFileEntity(
                    id = "${projectId}_${p.replace('/', '_').replace('.', '_')}",
                    userId = userId,
                    projectId = projectId,
                    path = p,
                    content = f.content,
                    language = FileLanguage.fromRaw(f.language).name,
                    updatedAtMs = now
                )
            }
            cacheDao.upsertProjectFiles(fileEntities)
            if (files.isNotEmpty()) {
                cacheDao.upsertLocalVersion(
                    LocalProjectVersionEntity(
                        id = newId("gv${nextVersionNumber}"),
                        userId = userId,
                        projectId = projectId,
                        versionNumber = nextVersionNumber.coerceAtLeast(1L),
                        summary = versionSummary.trim().ifBlank { "Version $nextVersionNumber" }.take(300),
                        filesJson = encodeSnapshots(files),
                        createdAtMs = now
                    )
                )
            }
            Result.success(projectId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveSingleProjectFile(
        projectId: String,
        path: String,
        content: String,
        language: FileLanguage
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val safePath = path.trim()
            cacheDao.upsertProjectFile(
                CachedProjectFileEntity(
                    id = "${projectId}_${safePath.replace('/', '_').replace('.', '_')}",
                    userId = userId,
                    projectId = projectId,
                    path = safePath,
                    content = content,
                    language = language.name,
                    updatedAtMs = now
                )
            )
            cacheDao.getProject(userId, projectId)?.let { proj ->
                cacheDao.upsertProject(proj.copy(updatedAtMs = now))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun renameProject(projectId: String, newName: String): Result<Unit> {
        return try {
            val existing = cacheDao.getProject(userId, projectId)
                ?: return Result.failure(IllegalStateException("Project not found."))
            cacheDao.upsertProject(
                existing.copy(
                    name = newName.trim().ifBlank { existing.name }.take(120),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteProject(projectId: String): Result<Unit> {
        return try {
            cacheDao.deleteProjectFiles(userId, projectId)
            cacheDao.deleteLocalVersions(userId, projectId)
            cacheDao.deleteProject(userId, projectId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun wipeAllUserData(): Result<Unit> {
        return try {
            cacheDao.wipeUserMessages(userId)
            cacheDao.wipeUserConversations(userId)
            cacheDao.wipeUserProjectFiles(userId)
            cacheDao.wipeUserLocalVersions(userId)
            cacheDao.wipeUserProjects(userId)
            cacheDao.wipeUserImages(userId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encodeSnapshots(files: List<VersionFileSnapshot>): String {
        val arr = JSONArray()
        files.forEach { f ->
            arr.put(
                JSONObject()
                    .put("path", f.path)
                    .put("content", f.content)
                    .put("language", f.language)
            )
        }
        return arr.toString()
    }

    private fun decodeSnapshots(raw: String): List<VersionFileSnapshot> {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VersionFileSnapshot(
                            path = o.optString("path"),
                            content = o.optString("content"),
                            language = o.optString("language", FileLanguage.HTML.name)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
