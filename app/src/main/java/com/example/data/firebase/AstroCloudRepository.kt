package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.AstroCacheDao
import com.example.data.local.CachedConversationEntity
import com.example.data.local.CachedMessageEntity
import com.example.data.local.CachedProjectEntity
import com.example.data.local.CachedProjectFileEntity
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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class AstroCloudRepository(
    private val db: FirebaseFirestore,
    private val cacheDao: AstroCacheDao
) : AstroDataSource {
    constructor(context: Context, cacheDao: AstroCacheDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        cacheDao = cacheDao
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "id_${UUID.randomUUID().toString().replace("-", "").take(12)}" }.take(120)
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    // ---------------- Profile & Settings ----------------

    override fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureUserProfileExists(): Result<UserProfile> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val parsed = existingSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(userId = uid)
                return Result.success(parsed)
            }
            val payload = mapOf(
                "userId" to uid,
                "hasCompletedOnboarding" to false,
                "personaStyle" to PersonaStyle.PROFESSIONAL.name,
                "customInstructions" to "",
                "themeMode" to ThemeMode.DARK.name,
                "accentColor" to AccentColorOption.MONOCHROME.name,
                "appThemePreset" to AppThemePreset.OBSIDIAN.name,
                "languageCode" to "system",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    hasCompletedOnboarding = false,
                    personaStyle = PersonaStyle.PROFESSIONAL.name,
                    themeMode = ThemeMode.DARK.name,
                    accentColor = AccentColorOption.MONOCHROME.name,
                    appThemePreset = AppThemePreset.OBSIDIAN.name,
                    languageCode = "system"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updatePreferredName(name: String, markOnboarded: Boolean): Result<Unit> {
        val cleaned = name.trim().take(60)
        return updateProfileFields(
            mapOf(
                "preferredName" to cleaned,
                "hasCompletedOnboarding" to markOnboarded
            )
        )
    }

    override suspend fun updatePersona(style: PersonaStyle, customInstructions: String): Result<Unit> {
        return updateProfileFields(
            mapOf(
                "personaStyle" to style.name,
                "customInstructions" to customInstructions.trim().take(2000)
            )
        )
    }

    override suspend fun updateAppearance(
        themeMode: ThemeMode,
        accentColor: AccentColorOption,
        preset: AppThemePreset
    ): Result<Unit> {
        return updateProfileFields(
            mapOf(
                "themeMode" to themeMode.name,
                "accentColor" to accentColor.name,
                "appThemePreset" to preset.name
            )
        )
    }

    override suspend fun updateLanguage(languageCode: String): Result<Unit> {
        val safeCode = when (languageCode) {
            "ar", "en", "system" -> languageCode
            else -> "system"
        }
        return updateProfileFields(mapOf("languageCode" to safeCode))
    }

    private suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val basePayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "hasCompletedOnboarding" to false,
                    "personaStyle" to PersonaStyle.PROFESSIONAL.name,
                    "customInstructions" to "",
                    "themeMode" to ThemeMode.DARK.name,
                    "accentColor" to AccentColorOption.MONOCHROME.name,
                    "appThemePreset" to AppThemePreset.OBSIDIAN.name,
                    "languageCode" to "system",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                basePayload.putAll(fields)
                docRef.set(basePayload).await()
            } else {
                val updatePayload = fields.toMutableMap().apply {
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Conversations (CHAT / STUDIO) ----------------

    override fun observeConversations(mode: ConversationMode): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            userDoc(uid).collection("conversations")
                .whereEqualTo("mode", mode.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .onEach { list ->
                    cacheDao.clearConversationsByMode(uid, mode.name)
                    cacheDao.upsertConversations(
                        list.map { c ->
                            CachedConversationEntity(
                                id = c.id,
                                userId = uid,
                                mode = c.mode,
                                title = c.title,
                                projectId = c.projectId,
                                updatedAtMs = c.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createConversation(
        mode: ConversationMode,
        title: String,
        projectId: String?
    ): Result<String> {
        var docPath = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            val id = newId(if (mode == ConversationMode.CHAT) "chat" else "studio")
            val docRef = userDoc(uid).collection("conversations").document(id)
            docPath = docRef.path
            val safeTitle = title.trim().ifBlank { if (mode == ConversationMode.CHAT) "New Chat" else "New Studio Project" }.take(160)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "mode" to mode.name,
                "title" to safeTitle,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!projectId.isNullOrBlank()) {
                payload["projectId"] = projectId.take(128)
            }
            val now = System.currentTimeMillis()
            cacheDao.upsertConversation(
                CachedConversationEntity(
                    id = id,
                    userId = uid,
                    mode = mode.name,
                    title = safeTitle,
                    projectId = projectId.orEmpty(),
                    updatedAtMs = now
                )
            )
            withTimeoutOrNull(4_000L) { docRef.set(payload).await() }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateConversationMeta(
        conversationId: String,
        title: String?,
        projectId: String?
    ): Result<Unit> {
        var docPath = "users/unknown/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val safeConvId = sanitizeId(conversationId)
            val docRef = userDoc(uid).collection("conversations").document(safeConvId)
            docPath = docRef.path
            val map = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (!title.isNullOrBlank()) map["title"] = title.trim().take(160)
            if (!projectId.isNullOrBlank()) map["projectId"] = projectId.take(128)
            docRef.update(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var docPath = "users/unknown/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val safeConvId = sanitizeId(conversationId)
            val convRef = userDoc(uid).collection("conversations").document(safeConvId)
            docPath = convRef.path
            // Delete child messages first
            val messages = convRef.collection("messages").get().await()
            val batch = db.batch()
            for (doc in messages.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(convRef)
            batch.commit().await()
            cacheDao.deleteMessagesForConversation(uid, safeConvId)
            cacheDao.deleteConversation(uid, safeConvId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Messages ----------------

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val safeConvId = sanitizeId(conversationId)
        val path = "users/$uid/conversations/$safeConvId/messages"
        emitAll(
            userDoc(uid).collection("conversations").document(safeConvId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .onEach { messages ->
                    cacheDao.upsertMessages(
                        messages.map { m ->
                            CachedMessageEntity(
                                id = m.id,
                                userId = uid,
                                conversationId = safeConvId,
                                role = m.role,
                                text = m.text,
                                mediaCount = m.mediaCount,
                                mediaSummary = m.mediaSummary,
                                createdAtMs = m.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun addMessage(
        conversationId: String,
        role: MessageRole,
        text: String,
        mediaCount: Int,
        mediaSummary: String?
    ): Result<String> {
        var docPath = "users/unknown/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val safeConvId = sanitizeId(conversationId)
            val msgId = newId("msg")
            val docRef = userDoc(uid).collection("conversations")
                .document(safeConvId)
                .collection("messages")
                .document(msgId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "conversationId" to safeConvId,
                "role" to role.name,
                "text" to text.take(99_000),
                "mediaCount" to mediaCount.coerceIn(0, 6).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!mediaSummary.isNullOrBlank()) {
                payload["mediaSummary"] = mediaSummary.take(500)
            }
            val now = System.currentTimeMillis()
            cacheDao.upsertMessage(
                CachedMessageEntity(
                    id = msgId,
                    userId = uid,
                    conversationId = safeConvId,
                    role = role.name,
                    text = text.take(99_000),
                    mediaCount = mediaCount.coerceIn(0, 6).toLong(),
                    mediaSummary = mediaSummary.orEmpty().take(500),
                    createdAtMs = now
                )
            )
            cacheDao.getConversation(uid, safeConvId)?.let { conv ->
                cacheDao.upsertConversation(conv.copy(updatedAtMs = now))
            }
            withTimeoutOrNull(4_000L) {
                docRef.set(payload).await()
                userDoc(uid).collection("conversations").document(safeConvId)
                    .update("updatedAt", FieldValue.serverTimestamp()).await()
            }
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        var docPath = "users/unknown/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val safeConvId = sanitizeId(conversationId)
            val safeMsgId = sanitizeId(messageId)
            val cleaned = newText.trim().take(99_000)
            val docRef = userDoc(uid).collection("conversations")
                .document(safeConvId)
                .collection("messages")
                .document(safeMsgId)
            docPath = docRef.path
            cacheDao.updateMessageText(uid, safeMsgId, cleaned)
            cacheDao.getConversation(uid, safeConvId)?.let { conv ->
                cacheDao.upsertConversation(conv.copy(updatedAtMs = System.currentTimeMillis()))
            }
            withTimeoutOrNull(4_000L) {
                docRef.update(
                    mapOf(
                        "text" to cleaned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                userDoc(uid).collection("conversations").document(safeConvId)
                    .update("updatedAt", FieldValue.serverTimestamp()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteMessages(
        conversationId: String,
        messageIds: List<String>
    ): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        var docPath = "users/unknown/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val safeConvId = sanitizeId(conversationId)
            val msgsCol = userDoc(uid).collection("conversations")
                .document(safeConvId)
                .collection("messages")
            docPath = msgsCol.path
            for (rawId in messageIds) {
                cacheDao.deleteMessageById(uid, sanitizeId(rawId))
            }
            withTimeoutOrNull(4_000L) {
                val batch = db.batch()
                for (rawId in messageIds) {
                    batch.delete(msgsCol.document(sanitizeId(rawId)))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- HTML Studio Projects ----------------

    override fun observeProjects(): Flow<List<StudioProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects"
        emitAll(
            userDoc(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudioProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .onEach { list ->
                    cacheDao.upsertProjects(
                        list.map { p ->
                            CachedProjectEntity(
                                id = p.id,
                                userId = uid,
                                name = p.name,
                                description = p.description,
                                projectType = p.projectType,
                                conversationId = p.conversationId,
                                entryFile = p.entryFile,
                                currentVersion = p.currentVersion,
                                updatedAtMs = p.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeProjectFiles(projectId: String): Flow<List<ProjectFile>> = flow {
        val uid = requireUserId()
        val safeProjectId = sanitizeId(projectId)
        val path = "users/$uid/projects/$safeProjectId/files"
        emitAll(
            userDoc(uid).collection("projects").document(safeProjectId).collection("files")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.path }
                }
                .onEach { files ->
                    cacheDao.upsertProjectFiles(
                        files.map { f ->
                            CachedProjectFileEntity(
                                id = f.id,
                                userId = uid,
                                projectId = safeProjectId,
                                path = f.path,
                                content = f.content,
                                language = f.language,
                                updatedAtMs = f.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeProjectVersions(projectId: String): Flow<List<ProjectVersion>> = flow {
        val uid = requireUserId()
        val safeProjectId = sanitizeId(projectId)
        val path = "users/$uid/projects/$safeProjectId/versions"
        emitAll(
            userDoc(uid).collection("projects").document(safeProjectId).collection("versions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProjectVersion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.versionNumber }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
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
        var docPath = "users/unknown/projects"
        return try {
            val uid = requireUserId()
            val projectId = if (existingProjectId.isNullOrBlank()) newId("proj") else sanitizeId(existingProjectId)
            val projRef = userDoc(uid).collection("projects").document(projectId)
            docPath = projRef.path

            val safeName = name.trim().ifBlank { "Astro Project" }.take(120)
            val safeDesc = description.trim().take(1000)
            val safeEntry = entryFile.trim().ifBlank { "index.html" }.take(120)
            val safeVersion = nextVersionNumber.coerceIn(1L, 10000L)

            val existingSnap = projRef.get().await()
            if (!existingSnap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to safeName,
                    "description" to safeDesc,
                    "projectType" to projectType.name,
                    "entryFile" to safeEntry,
                    "currentVersion" to safeVersion,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!conversationId.isNullOrBlank()) {
                    payload["conversationId"] = sanitizeId(conversationId)
                }
                projRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to safeName,
                    "description" to safeDesc,
                    "projectType" to projectType.name,
                    "entryFile" to safeEntry,
                    "currentVersion" to safeVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!conversationId.isNullOrBlank()) {
                    updateMap["conversationId"] = sanitizeId(conversationId)
                }
                projRef.update(updateMap).await()
            }

            // Upsert files (keeping only active paths)
            val existingFilesSnap = projRef.collection("files").get().await()
            val existingByPath = existingFilesSnap.documents.associateBy { it.getString("path") ?: "" }
            val incomingPaths = files.map { it.path }.toSet()

            for (file in files.take(25)) {
                val safePath = file.path.trim().take(200)
                if (safePath.isBlank()) continue
                val existingDoc = existingByPath[safePath]
                val safeLang = FileLanguage.fromRaw(file.language).name
                val safeContent = file.content.take(340_000)
                if (existingDoc != null) {
                    existingDoc.reference.update(
                        mapOf(
                            "content" to safeContent,
                            "language" to safeLang,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val fileId = sanitizeId("f_${safePath.replace("/", "_").replace(".", "_")}")
                    projRef.collection("files").document(fileId).set(
                        mapOf(
                            "userId" to uid,
                            "projectId" to projectId,
                            "path" to safePath,
                            "content" to safeContent,
                            "language" to safeLang,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Remove files no longer in the project
            for ((pathKey, doc) in existingByPath) {
                if (pathKey.isNotBlank() && pathKey !in incomingPaths) {
                    doc.reference.delete().await()
                }
            }

            // Create immutable version snapshot (keep total payload well below 1MB)
            val snapshotFiles = files.take(25).map { f ->
                mapOf(
                    "path" to f.path.trim().take(200),
                    "content" to f.content.take(60_000),
                    "language" to FileLanguage.fromRaw(f.language).name
                )
            }
            val approxBytes = snapshotFiles.sumOf { (it["content"] as String).toByteArray().size }
            if (approxBytes < 850_000 && snapshotFiles.isNotEmpty()) {
                val versionId = newId("v$safeVersion")
                projRef.collection("versions").document(versionId).set(
                    mapOf(
                        "userId" to uid,
                        "projectId" to projectId,
                        "versionNumber" to safeVersion,
                        "summary" to versionSummary.trim().ifBlank { "Version $safeVersion" }.take(300),
                        "files" to snapshotFiles,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveSingleProjectFile(
        projectId: String,
        path: String,
        content: String,
        language: FileLanguage
    ): Result<Unit> {
        var docPath = "users/unknown/projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val safeProjectId = sanitizeId(projectId)
            val safePath = path.trim().take(200)
            val projRef = userDoc(uid).collection("projects").document(safeProjectId)
            val existing = projRef.collection("files").whereEqualTo("path", safePath).get().await()
            if (existing.documents.isNotEmpty()) {
                val docRef = existing.documents.first().reference
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "content" to content.take(340_000),
                        "language" to language.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val fileId = sanitizeId("f_${safePath.replace("/", "_").replace(".", "_")}")
                val docRef = projRef.collection("files").document(fileId)
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "projectId" to safeProjectId,
                        "path" to safePath,
                        "content" to content.take(340_000),
                        "language" to language.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            projRef.update("updatedAt", FieldValue.serverTimestamp()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun renameProject(projectId: String, newName: String): Result<Unit> {
        var docPath = "users/unknown/projects/$projectId"
        return try {
            val uid = requireUserId()
            val safeProjectId = sanitizeId(projectId)
            val docRef = userDoc(uid).collection("projects").document(safeProjectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to newName.trim().ifBlank { "Astro Project" }.take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/unknown/projects/$projectId"
        return try {
            val uid = requireUserId()
            val safeProjectId = sanitizeId(projectId)
            val projRef = userDoc(uid).collection("projects").document(safeProjectId)
            docPath = projRef.path

            val filesSnap = projRef.collection("files").get().await()
            for (d in filesSnap.documents) d.reference.delete().await()
            val versSnap = projRef.collection("versions").get().await()
            for (d in versSnap.documents) d.reference.delete().await()
            projRef.delete().await()

            cacheDao.deleteProjectFiles(uid, safeProjectId)
            cacheDao.deleteProject(uid, safeProjectId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun wipeAllUserData(): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val convs = userDoc(uid).collection("conversations").get().await()
            for (c in convs.documents) {
                val msgs = c.reference.collection("messages").get().await()
                for (m in msgs.documents) m.reference.delete().await()
                c.reference.delete().await()
            }
            val projs = userDoc(uid).collection("projects").get().await()
            for (p in projs.documents) {
                val fs = p.reference.collection("files").get().await()
                for (f in fs.documents) f.reference.delete().await()
                val vs = p.reference.collection("versions").get().await()
                for (v in vs.documents) v.reference.delete().await()
                p.reference.delete().await()
            }
            cacheDao.wipeUserMessages(uid)
            cacheDao.wipeUserConversations(uid)
            cacheDao.wipeUserProjectFiles(uid)
            cacheDao.wipeUserProjects(uid)
            cacheDao.wipeUserImages(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
