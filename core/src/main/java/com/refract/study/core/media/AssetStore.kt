package com.refract.study.core.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.refract.study.core.model.MediaKind
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class StoredFile(
    val relativePath: String,
    val file: File,
    val mime: String,
    val bytes: Long,
    val sha256: String,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val originalName: String = "",
)

class AssetStore(private val context: Context) {
    private val root: File = context.filesDir
    val notesDir: File get() = File(root, "notes").apply { mkdirs() }
    val thumbsDir: File get() = File(root, "thumbs").apply { mkdirs() }
    val scenesDir: File get() = File(root, "scenes").apply { mkdirs() }
    val tmpDir: File get() = File(root, "tmp").apply { mkdirs() }

    fun fileFor(relativePath: String): File = File(root, relativePath)

    fun exists(relativePath: String?): Boolean = relativePath != null && fileFor(relativePath).exists()

    fun noteDir(noteId: Long): File = File(notesDir, noteId.toString()).apply { mkdirs() }

    fun newTempAudioFile(): File = File(tmpDir, "rec-${UUID.randomUUID()}.m4a")

    fun importImage(noteId: Long, uri: Uri): StoredFile = importUri(noteId, uri, MediaKind.IMAGE)

    fun importAudio(noteId: Long, uri: Uri): StoredFile = importUri(noteId, uri, MediaKind.AUDIO)

    private fun importUri(noteId: Long, uri: Uri, kind: MediaKind): StoredFile {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: when (kind) {
            MediaKind.IMAGE -> "image/jpeg"
            MediaKind.AUDIO -> "audio/mpeg"
        }
        val displayName = queryDisplayName(uri) ?: "import"
        val ext = extensionFor(displayName, mime, kind)
        val target = File(noteDir(noteId), "${UUID.randomUUID()}.$ext")
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "无法读取所选文件" }
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                    total += read
                }
            }
        }
        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        val relative = "notes/$noteId/${target.name}"
        val (width, height) = if (kind == MediaKind.IMAGE) imageSize(target) else null to null
        val duration = if (kind == MediaKind.AUDIO) audioDuration(target) else null
        return StoredFile(
            relativePath = relative,
            file = target,
            mime = mime,
            bytes = total,
            sha256 = sha,
            width = width,
            height = height,
            durationMs = duration,
            originalName = displayName,
        )
    }

    fun acceptRecordedAudio(noteId: Long, tempFile: File, durationMs: Long?): StoredFile {
        require(tempFile.exists()) { "录音文件不存在" }
        val target = File(noteDir(noteId), "${UUID.randomUUID()}.m4a")
        tempFile.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        if (tempFile.absolutePath != target.absolutePath) tempFile.delete()
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(target).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return StoredFile(
            relativePath = "notes/$noteId/${target.name}",
            file = target,
            mime = "audio/mp4",
            bytes = target.length(),
            sha256 = digest.digest().joinToString("") { "%02x".format(it) },
            durationMs = durationMs ?: audioDuration(target),
            originalName = "录音",
        )
    }

    fun delete(relativePath: String?) {
        if (relativePath.isNullOrBlank()) return
        runCatching { fileFor(relativePath).delete() }
        // clean empty parent note folder
        val parent = fileFor(relativePath).parentFile
        if (parent != null && parent.parentFile?.name == "notes" && parent.list()?.isEmpty() == true) {
            runCatching { parent.delete() }
        }
    }

    fun deleteNoteDirectory(noteId: Long) {
        runCatching { File(notesDir, noteId.toString()).deleteRecursively() }
    }

    fun cleanTmp() {
        runCatching { tmpDir.listFiles()?.forEach { if (it.isFile) it.delete() } }
    }

    fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun audioDuration(file: File): Long? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } finally {
            retriever.release()
        }
    }.getOrNull()

    fun imageSize(file: File): Pair<Int?, Int?> = runCatching {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        val w = options.outWidth.takeIf { it > 0 }
        val h = options.outHeight.takeIf { it > 0 }
        w to h
    }.getOrDefault(null to null)

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun extensionFor(displayName: String, mime: String, kind: MediaKind): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
        if (fromName.isNotBlank() && fromName.length <= 5 && fromName.all { it.isLetterOrDigit() }) return fromName
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        if (!fromMime.isNullOrBlank()) return fromMime
        return when {
            mime.startsWith("image/png") -> "png"
            mime.startsWith("image/webp") -> "webp"
            mime.startsWith("audio/mp4") || mime.startsWith("audio/m4a") -> "m4a"
            mime.startsWith("audio/wav") || mime.startsWith("audio/x-wav") -> "wav"
            mime.startsWith("audio/ogg") -> "ogg"
            kind == MediaKind.IMAGE -> "jpg"
            else -> "mp3"
        }
    }
}
