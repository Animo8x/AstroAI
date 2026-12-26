package com.example.data.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.ProjectFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object MediaExportHelper {

    private fun safeFileName(raw: String, fallback: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_\\- ]"), "_")
            .replace(Regex("\\s+"), "_")
            .take(60)
        return cleaned.ifBlank { fallback }
    }

    suspend fun saveBitmapToPrivateHistory(
        context: Context,
        userId: String,
        imageId: String,
        bitmap: Bitmap
    ): String = withContext(Dispatchers.IO) {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }
        val dir = File(context.filesDir, "generated_images/$safeUid")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "$imageId.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        file.absolutePath
    }

    suspend fun saveImageToGallery(
        context: Context,
        bitmap: Bitmap,
        title: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fileName = "${safeFileName(title, "AstroAI_Image")}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AstroAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create gallery entry."))
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    return@withContext Result.failure(IllegalStateException("Failed to encode PNG."))
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open gallery stream."))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success("Pictures/AstroAI/$fileName")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveFileToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AstroAI")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create download entry."))
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open download stream."))
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Downloads/AstroAI/$fileName")
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "AstroAI"
                )
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { it.write(bytes) }
                Result.success(outFile.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildZipBytes(files: List<ProjectFile>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val seen = mutableSetOf<String>()
            for (file in files) {
                val safePath = file.path.trim().removePrefix("/").replace('\\', '/')
                if (safePath.isBlank() || safePath.contains("..") || !seen.add(safePath)) continue
                val entry = ZipEntry(safePath)
                zos.putNextEntry(entry)
                zos.write(file.content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    /**
     * Inlines linked local CSS and JS files into a single standalone HTML file so the exported
     * file runs cleanly outside AstroAI when opened directly in any browser.
     */
    fun buildStandaloneHtml(entryFile: String, files: List<ProjectFile>): String {
        val byNormalized = files.associateBy {
            it.path.trim().removePrefix("./").removePrefix("/").replace('\\', '/')
        }
        var html = byNormalized[entryFile.removePrefix("./").removePrefix("/")]?.content
            ?: files.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }?.content
            ?: return ""

        // Inline local <link rel="stylesheet" href="...">
        val linkRegex = Regex("""<link\b[^>]*rel\s*=\s*["']stylesheet["'][^>]*href\s*=\s*["']([^"']+)["'][^>]*/?>""", RegexOption.IGNORE_CASE)
        val linkRegexAlt = Regex("""<link\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*rel\s*=\s*["']stylesheet["'][^>]*/?>""", RegexOption.IGNORE_CASE)
        val cssReplacer: (MatchResult) -> CharSequence = { match ->
            val href = match.groupValues[1].trim()
            if (href.startsWith("http://") || href.startsWith("https://") || href.startsWith("data:")) {
                match.value
            } else {
                val key = href.removePrefix("./").removePrefix("/")
                val cssFile = byNormalized[key]
                if (cssFile != null) "<style>\n/* ${cssFile.path} */\n${cssFile.content}\n</style>"
                else match.value
            }
        }
        html = linkRegex.replace(html, cssReplacer)
        html = linkRegexAlt.replace(html, cssReplacer)

        // Inline local <script src="..."></script>
        val scriptRegex = Regex("""<script\b[^>]*src\s*=\s*["']([^"']+)["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)
        html = scriptRegex.replace(html) { match ->
            val src = match.groupValues[1].trim()
            if (src.startsWith("http://") || src.startsWith("https://") || src.startsWith("data:")) {
                match.value
            } else {
                val key = src.removePrefix("./").removePrefix("/")
                val jsFile = byNormalized[key]
                if (jsFile != null) "<script>\n/* ${jsFile.path} */\n${jsFile.content}\n</script>"
                else match.value
            }
        }
        return html
    }

    suspend fun exportProjectAsZip(
        context: Context,
        projectName: String,
        files: List<ProjectFile>
    ): Result<String> {
        if (files.isEmpty()) return Result.failure(IllegalStateException("Project has no files to export."))
        val zipBytes = withContext(Dispatchers.Default) { buildZipBytes(files) }
        val fileName = "${safeFileName(projectName, "AstroAI_Project")}.zip"
        return saveFileToDownloads(context, fileName, "application/zip", zipBytes)
    }

    suspend fun exportProjectAsStandaloneHtml(
        context: Context,
        projectName: String,
        entryFile: String,
        files: List<ProjectFile>
    ): Result<String> {
        val html = withContext(Dispatchers.Default) { buildStandaloneHtml(entryFile, files) }
        if (html.isBlank()) return Result.failure(IllegalStateException("No HTML entry file found."))
        val fileName = "${safeFileName(projectName, "AstroAI_Project")}.html"
        return saveFileToDownloads(context, fileName, "text/html", html.toByteArray(Charsets.UTF_8))
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    suspend fun shareBitmap(context: Context, bitmap: Bitmap, title: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val cacheDir = File(context.cacheDir, "shared_images")
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val file = File(cacheDir, "astroai_share_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(Intent.createChooser(intent, title))
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun shareProjectZip(context: Context, projectName: String, files: List<ProjectFile>): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val cacheDir = File(context.cacheDir, "shared_exports")
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val zipFile = File(cacheDir, "${safeFileName(projectName, "AstroAI_Project")}.zip")
                zipFile.writeBytes(buildZipBytes(files))
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, projectName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(Intent.createChooser(intent, projectName))
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
