package com.refract.study.feature.pomodoro.scene

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.refract.study.core.database.search.NoteIndexer
import com.refract.study.core.media.AssetStore
import com.refract.study.core.model.PomodoroScene
import com.refract.study.core.model.SceneConfig
import com.refract.study.core.model.SceneKind
import com.refract.study.core.model.SceneManifest
import com.refract.study.core.repository.PomodoroRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class SceneImportException(message: String) : Exception(message)

object SceneValidator {
    private const val MAX_MODEL_BYTES = 300L * 1024L * 1024L
    private const val MAX_VIDEO_BYTES = 2L * 1024L * 1024L * 1024L

    fun validateVideo(file: File): String {
        if (!file.exists() || file.length() < 1024L) throw SceneImportException("视频文件为空或无法读取")
        if (file.length() > MAX_VIDEO_BYTES) throw SceneImportException("视频超过 2GB 上限")
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            if (!hasVideo) throw SceneImportException("所选文件不包含可播放的视频轨道")
        } catch (e: SceneImportException) {
            throw e
        } catch (e: Exception) {
            throw SceneImportException("系统无法解码这个视频文件，请换用 H.264 / VP9 的 MP4 或 WebM")
        } finally {
            runCatching { retriever.release() }
        }
        return file.name
    }

    /** Validates a copied Live2D folder and returns the manifest entry relative to the scene dir. */
    fun validateLive2D(sceneDir: File, displayName: String): SceneManifest {
        val candidates = sceneDir.walkTopDown().filter { it.isFile && it.name.endsWith(".model3.json") }.toList()
        if (candidates.isEmpty()) {
            val legacy = sceneDir.walkTopDown().any { it.isFile && it.name.endsWith(".model.json") }
            throw SceneImportException(
                if (legacy) "仅支持 Cubism 3/4 的 .model3.json 模型；检测到旧版 .model.json"
                else "没有找到 .model3.json 模型清单，请选择包含 model3.json、.moc3 与贴图的完整文件夹",
            )
        }
        if (candidates.size > 1) {
            // If there are multiple models, prefer the shallowest then alphabetically first.
            candidates.sortedWith(compareBy<File> { it.relativeTo(sceneDir).path.count { ch -> ch == File.separatorChar } }.thenBy { it.name })
        }
        val modelFile = candidates.minBy { it.relativeTo(sceneDir).path.count { ch -> ch == File.separatorChar } }
        val raw = modelFile.readText()
        if (Regex("https?://", RegexOption.IGNORE_CASE).containsMatchIn(raw)) {
            throw SceneImportException("模型清单包含外部链接；只支持本地模型资源")
        }
        val root = runCatching { NoteIndexer.json.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: throw SceneImportException("模型清单不是合法的 JSON")
        val refs = root["FileReferences"] as? JsonObject
            ?: throw SceneImportException("模型清单缺少 FileReferences")
        val moc = (refs["Moc"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: throw SceneImportException("模型清单缺少 Moc（.moc3）引用")
        val modelDir = modelFile.parentFile ?: sceneDir
        val mocFile = File(modelDir, moc)
        if (!mocFile.exists() || !mocFile.canonicalPath.startsWith(sceneDir.canonicalPath)) {
            throw SceneImportException("模型引用的 moc3 文件不存在：$moc")
        }
        val textures = refs["Textures"] as? JsonArray
        if (textures.isNullOrEmpty()) throw SceneImportException("模型清单没有引用任何贴图")
        textures.forEach { element ->
            val rel = (element as? JsonPrimitive)?.content ?: return@forEach
            val texture = File(modelDir, rel)
            if (!texture.exists() || !texture.canonicalPath.startsWith(sceneDir.canonicalPath)) {
                throw SceneImportException("模型引用的贴图不存在：$rel")
            }
        }
        val entry = modelFile.relativeTo(sceneDir).path.replace(File.separatorChar, '/')
        return SceneManifest(entry = entry, displayName = displayName)
    }

    /** Validates a copied Spine folder; Spine 4.2 is required by the bundled runtime. */
    fun validateSpine(sceneDir: File, displayName: String): SceneManifest {
        val files = sceneDir.walkTopDown().filter { it.isFile }.toList()
        val atlas = files.filter { it.name.endsWith(".atlas", true) }.minByOrNull { it.relativeTo(sceneDir).path.count { ch -> ch == File.separatorChar } }
            ?: throw SceneImportException("没有找到 .atlas 图集文件")
        val skeletons = files.filter { it.name.endsWith(".json", true) || it.name.endsWith(".skel", true) }
            .filterNot { it.name.endsWith(".model3.json") || it.name.contains("manifest") }
        if (skeletons.isEmpty()) throw SceneImportException("没有找到 .json / .skel 骨骼文件")
        val atlasBase = atlas.nameWithoutExtension
        val skeleton = skeletons.firstOrNull { it.nameWithoutExtension == atlasBase }
            ?: skeletons.minByOrNull { it.relativeTo(sceneDir).path.count { ch -> ch == File.separatorChar } }
            ?: throw SceneImportException("没有找到 Spine 骨骼文件")
        val atlasText = atlas.readText()
        val pages = atlasText.lines().map { it.trim() }.filter { line ->
            line.isNotEmpty() && !line.contains(':') && Regex("\\.(png|jpg|jpeg|webp)$", RegexOption.IGNORE_CASE).containsMatchIn(line)
        }
        if (pages.isEmpty()) throw SceneImportException(".atlas 没有引用任何纹理贴图")
        pages.forEach { page ->
            val texture = File(atlas.parentFile, page)
            if (!texture.exists() || !texture.canonicalPath.startsWith(sceneDir.canonicalPath)) {
                throw SceneImportException(".atlas 引用的贴图不存在：$page")
            }
        }
        if (skeleton.name.endsWith(".json", true)) {
            val raw = skeleton.readText()
            if (Regex("https?://", RegexOption.IGNORE_CASE).containsMatchIn(raw)) {
                throw SceneImportException("骨骼 JSON 包含外部链接；只支持本地资源")
            }
            val root = runCatching { NoteIndexer.json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw SceneImportException("骨骼 JSON 无法解析")
            val version = ((root["skeleton"] as? JsonObject)?.get("spine") as? JsonPrimitive)?.content
            if (version != null && !version.startsWith("4.2")) {
                throw SceneImportException("当前仅支持 Spine 4.2 资源，检测到 $version；请在 Spine 中导出为 4.2")
            }
        }
        val entry = skeleton.relativeTo(sceneDir).path.replace(File.separatorChar, '/')
        val atlasRel = atlas.relativeTo(sceneDir).path.replace(File.separatorChar, '/')
        return SceneManifest(entry = entry, atlas = atlasRel, displayName = displayName)
    }
}

class SceneImporter(
    private val context: Context,
    private val repository: PomodoroRepository,
    private val assetStore: AssetStore,
) {
    private val json = NoteIndexer.json

    suspend fun importVideo(uri: Uri): Result<PomodoroScene> = withContext(Dispatchers.IO) {
        runCatching {
            val sceneId = UUID.randomUUID().toString()
            val dir = File(assetStore.scenesDir, sceneId).apply { mkdirs() }
            try {
                val displayName = queryDisplayName(uri)?.substringBeforeLast('.')?.take(30)?.ifBlank { "我的视频" } ?: "我的视频"
                val mime = context.contentResolver.getType(uri).orEmpty()
                val ext = when {
                    mime.contains("webm") -> "webm"
                    mime.contains("mkv") -> "mkv"
                    else -> "mp4"
                }
                val target = File(dir, "video.$ext")
                var total = 0L
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > 2L * 1024L * 1024L * 1024L) throw SceneImportException("视频超过 2GB 上限")
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: throw SceneImportException("无法读取所选视频")
                val entry = SceneValidator.validateVideo(target)
                val thumb = File(dir, "thumb.jpg")
                runCatching { makeVideoThumbnail(target, thumb) }
                val now = System.currentTimeMillis()
                val scene = PomodoroScene(
                    id = sceneId,
                    name = displayName,
                    kind = SceneKind.VIDEO,
                    builtIn = false,
                    assetPath = sceneId,
                    manifest = SceneManifest(entry = entry, displayName = displayName),
                    config = SceneConfig(scrim = 0.22f, vignette = 0.32f, grain = 0.035f),
                    thumbnailPath = thumb.takeIf { it.exists() }?.absolutePath,
                    createdAt = now,
                    updatedAt = now,
                )
                repository.upsertScene(scene)
                scene
            } catch (e: Throwable) {
                dir.deleteRecursively()
                throw e
            }
        }
    }

    suspend fun importLive2D(treeUri: Uri): Result<PomodoroScene> = withContext(Dispatchers.IO) {
        importTree(treeUri, SceneKind.LIVE2D)
    }

    suspend fun importSpine(treeUri: Uri): Result<PomodoroScene> = withContext(Dispatchers.IO) {
        importTree(treeUri, SceneKind.SPINE)
    }

    private suspend fun importTree(treeUri: Uri, kind: SceneKind): Result<PomodoroScene> = runCatching {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: throw SceneImportException("无法读取所选文件夹")
        if (!root.isDirectory) throw SceneImportException("请选择一个文件夹")
        val displayName = (root.name ?: "导入场景").trim().take(24).ifBlank { "导入场景" }
        val sceneId = UUID.randomUUID().toString()
        val dir = File(assetStore.scenesDir, sceneId).apply { mkdirs() }
        val state = CopyState()
        try {
            copyDocumentDir(root, dir, state, depth = 0)
            if (state.files == 0) throw SceneImportException("文件夹是空的")
            val manifest = when (kind) {
                SceneKind.LIVE2D -> SceneValidator.validateLive2D(dir, displayName)
                SceneKind.SPINE -> SceneValidator.validateSpine(dir, displayName)
                else -> throw SceneImportException("不支持的模型类型")
            }
            val now = System.currentTimeMillis()
            val scene = PomodoroScene(
                id = sceneId,
                name = displayName,
                kind = kind,
                builtIn = false,
                assetPath = sceneId,
                manifest = manifest,
                config = SceneConfig(scrim = 0.14f, vignette = 0.24f, grain = 0.035f, fitCover = true),
                thumbnailPath = null,
                createdAt = now,
                updatedAt = now,
            )
            repository.upsertScene(scene)
            scene
        } catch (e: Throwable) {
            dir.deleteRecursively()
            throw e
        }
    }

    private data class CopyState(var bytes: Long = 0L, var files: Int = 0)

    private fun copyDocumentDir(dir: DocumentFile, target: File, state: CopyState, depth: Int) {
        if (depth > 12) throw SceneImportException("文件夹嵌套层级过深")
        target.mkdirs()
        val children = dir.listFiles()
        if (children.size > 4000) throw SceneImportException("文件数量过多（超过 4000）")
        children.forEach { child ->
            val safeName = (child.name ?: return@forEach).replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
            if (safeName.isBlank() || safeName == "." || safeName == "..") return@forEach
            val dest = File(target, safeName)
            if (!dest.canonicalPath.startsWith(target.canonicalPath)) return@forEach
            if (child.isDirectory) {
                copyDocumentDir(child, dest, state, depth + 1)
            } else if (child.isFile) {
                state.files++
                if (state.files > 4000) throw SceneImportException("文件数量过多（超过 4000）")
                context.contentResolver.openInputStream(child.uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            state.bytes += read
                            if (state.bytes > 300L * 1024L * 1024L) throw SceneImportException("模型文件夹超过 300MB 上限")
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: throw SceneImportException("无法读取文件：${child.name}")
            }
        }
    }

    private fun makeVideoThumbnail(video: File, output: File) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.absolutePath)
            val frame: Bitmap? = retriever.getFrameAtTime(300_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            if (frame != null) {
                val scaled = if (frame.width > 720) Bitmap.createScaledBitmap(frame, 720, (720f * frame.height / frame.width).toInt().coerceAtLeast(1), true) else frame
                FileOutputStream(output).use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            }
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
