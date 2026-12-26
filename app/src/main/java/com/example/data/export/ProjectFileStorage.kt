package com.example.data.export

import android.content.Context
import com.example.data.model.ProjectFile
import com.example.data.model.VersionFileSnapshot
import java.io.File

/**
 * Persists HTML Studio project files inside app-private storage with strict path traversal guards
 * so Android WebView can load real multi-file HTML/CSS/JS projects with working relative paths.
 */
class ProjectFileStorage(context: Context) {
    private val rootDir = File(context.applicationContext.filesDir, "astro_projects")

    private fun safeSegment(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }

    fun getProjectDir(userId: String, projectId: String): File {
        val dir = File(File(rootDir, safeSegment(userId)), safeSegment(projectId))
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun resolveSafeFile(baseDir: File, relativePath: String): File? {
        val cleaned = relativePath.trim().removePrefix("/").replace('\\', '/')
        if (cleaned.isBlank() || cleaned.contains("..")) return null
        val target = File(baseDir, cleaned).canonicalFile
        val baseCanonical = baseDir.canonicalFile
        return if (target.path.startsWith(baseCanonical.path + File.separator)) target else null
    }

    fun writeFiles(userId: String, projectId: String, files: List<ProjectFile>): File {
        val baseDir = getProjectDir(userId, projectId)
        val baseCanonical = baseDir.canonicalFile
        // Clear old files so removed files don't linger in preview
        baseDir.listFiles()?.forEach { it.deleteRecursively() }
        for (file in files) {
            val target = resolveSafeFile(baseCanonical, file.path) ?: continue
            target.parentFile?.mkdirs()
            target.writeText(file.content, Charsets.UTF_8)
        }
        return baseDir
    }

    fun writeSnapshots(userId: String, projectId: String, files: List<VersionFileSnapshot>): File {
        val baseDir = getProjectDir(userId, projectId)
        val baseCanonical = baseDir.canonicalFile
        baseDir.listFiles()?.forEach { it.deleteRecursively() }
        for (file in files) {
            val target = resolveSafeFile(baseCanonical, file.path) ?: continue
            target.parentFile?.mkdirs()
            target.writeText(file.content, Charsets.UTF_8)
        }
        return baseDir
    }

    fun writeSingleFile(userId: String, projectId: String, path: String, content: String): File? {
        val baseDir = getProjectDir(userId, projectId)
        val target = resolveSafeFile(baseDir, path) ?: return null
        target.parentFile?.mkdirs()
        target.writeText(content, Charsets.UTF_8)
        return target
    }

    fun deleteProjectDir(userId: String, projectId: String) {
        val dir = File(File(rootDir, safeSegment(userId)), safeSegment(projectId))
        if (dir.exists()) dir.deleteRecursively()
    }

    fun computeUserStorageBytes(userId: String): Long {
        val dir = File(rootDir, safeSegment(userId))
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
