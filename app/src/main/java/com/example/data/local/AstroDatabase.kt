package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_conversations")
data class CachedConversationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val mode: String,
    val title: String,
    val projectId: String,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_messages")
data class CachedMessageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val conversationId: String,
    val role: String,
    val text: String,
    val mediaCount: Long,
    val mediaSummary: String,
    val createdAtMs: Long
)

@Entity(tableName = "cached_projects")
data class CachedProjectEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val description: String,
    val projectType: String,
    val conversationId: String,
    val entryFile: String,
    val currentVersion: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_project_files")
data class CachedProjectFileEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val path: String,
    val content: String,
    val language: String,
    val updatedAtMs: Long
)

@Entity(tableName = "generated_images")
data class GeneratedImageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val prompt: String,
    val filePath: String,
    val aspectRatio: String,
    val createdAtMs: Long
)

@Entity(tableName = "local_profiles")
data class LocalProfileEntity(
    @PrimaryKey val userId: String,
    val preferredName: String,
    val hasCompletedOnboarding: Boolean,
    val personaStyle: String,
    val customInstructions: String,
    val themeMode: String,
    val accentColor: String,
    val appThemePreset: String,
    val languageCode: String,
    val updatedAtMs: Long
)

@Entity(tableName = "local_project_versions")
data class LocalProjectVersionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val versionNumber: Long,
    val summary: String,
    val filesJson: String,
    val createdAtMs: Long
)

@Dao
interface AstroCacheDao {
    // Profiles (used for Guest Mode persistence)
    @Query("SELECT * FROM local_profiles WHERE userId = :userId LIMIT 1")
    fun observeLocalProfile(userId: String): Flow<LocalProfileEntity?>

    @Query("SELECT * FROM local_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getLocalProfile(userId: String): LocalProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalProfile(profile: LocalProfileEntity)

    // Conversations
    @Query("SELECT * FROM cached_conversations WHERE userId = :userId AND mode = :mode ORDER BY updatedAtMs DESC")
    fun observeConversations(userId: String, mode: String): Flow<List<CachedConversationEntity>>

    @Query("SELECT * FROM cached_conversations WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getConversation(userId: String, id: String): CachedConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversations(items: List<CachedConversationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(item: CachedConversationEntity)

    @Query("DELETE FROM cached_conversations WHERE userId = :userId AND mode = :mode")
    suspend fun clearConversationsByMode(userId: String, mode: String)

    @Query("DELETE FROM cached_conversations WHERE id = :id AND userId = :userId")
    suspend fun deleteConversation(userId: String, id: String)

    // Messages
    @Query("SELECT * FROM cached_messages WHERE userId = :userId AND conversationId = :conversationId ORDER BY createdAtMs ASC")
    fun observeMessages(userId: String, conversationId: String): Flow<List<CachedMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(items: List<CachedMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(item: CachedMessageEntity)

    @Query("DELETE FROM cached_messages WHERE userId = :userId AND conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(userId: String, conversationId: String)

    // Projects
    @Query("SELECT * FROM cached_projects WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeProjects(userId: String): Flow<List<CachedProjectEntity>>

    @Query("SELECT * FROM cached_projects WHERE userId = :userId AND id = :projectId LIMIT 1")
    suspend fun getProject(userId: String, projectId: String): CachedProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjects(items: List<CachedProjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(item: CachedProjectEntity)

    @Query("DELETE FROM cached_projects WHERE userId = :userId AND id = :projectId")
    suspend fun deleteProject(userId: String, projectId: String)

    // Project Files
    @Query("SELECT * FROM cached_project_files WHERE userId = :userId AND projectId = :projectId ORDER BY path ASC")
    fun observeProjectFiles(userId: String, projectId: String): Flow<List<CachedProjectFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjectFiles(items: List<CachedProjectFileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjectFile(item: CachedProjectFileEntity)

    @Query("DELETE FROM cached_project_files WHERE userId = :userId AND projectId = :projectId")
    suspend fun deleteProjectFiles(userId: String, projectId: String)

    // Project Versions (local Guest Mode)
    @Query("SELECT * FROM local_project_versions WHERE userId = :userId AND projectId = :projectId ORDER BY versionNumber DESC")
    fun observeLocalVersions(userId: String, projectId: String): Flow<List<LocalProjectVersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalVersion(version: LocalProjectVersionEntity)

    @Query("DELETE FROM local_project_versions WHERE userId = :userId AND projectId = :projectId")
    suspend fun deleteLocalVersions(userId: String, projectId: String)

    // Generated Images
    @Query("SELECT * FROM generated_images WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeGeneratedImages(userId: String): Flow<List<GeneratedImageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGeneratedImage(item: GeneratedImageEntity)

    @Query("DELETE FROM generated_images WHERE userId = :userId AND id = :id")
    suspend fun deleteGeneratedImage(userId: String, id: String)

    // User wipes
    @Query("DELETE FROM cached_conversations WHERE userId = :userId")
    suspend fun wipeUserConversations(userId: String)

    @Query("DELETE FROM cached_messages WHERE userId = :userId")
    suspend fun wipeUserMessages(userId: String)

    @Query("DELETE FROM cached_projects WHERE userId = :userId")
    suspend fun wipeUserProjects(userId: String)

    @Query("DELETE FROM cached_project_files WHERE userId = :userId")
    suspend fun wipeUserProjectFiles(userId: String)

    @Query("DELETE FROM local_project_versions WHERE userId = :userId")
    suspend fun wipeUserLocalVersions(userId: String)

    @Query("DELETE FROM generated_images WHERE userId = :userId")
    suspend fun wipeUserImages(userId: String)
}

@Database(
    entities = [
        CachedConversationEntity::class,
        CachedMessageEntity::class,
        CachedProjectEntity::class,
        CachedProjectFileEntity::class,
        GeneratedImageEntity::class,
        LocalProfileEntity::class,
        LocalProjectVersionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AstroDatabase : RoomDatabase() {
    abstract fun astroCacheDao(): AstroCacheDao

    companion object {
        @Volatile
        private var INSTANCE: AstroDatabase? = null

        fun getInstance(context: Context): AstroDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AstroDatabase::class.java,
                    "astroai_local_cache.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
