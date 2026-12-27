package com.refract.study.core.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class OcrMode { AUTO, CHINESE, LATIN }

data class OcrResult(val text: String, val language: String, val confidence: Float = 0f)

interface OcrEngine {
    suspend fun recognize(file: File, mode: OcrMode = OcrMode.AUTO): OcrResult
}

/**
 * Bundled, fully on-device ML Kit OCR (Chinese + Latin). Chinese is tried first in AUTO mode;
 * Latin is used as fallback or comparison when the Chinese model yields little Han text.
 */
class MlKitOcrEngine : OcrEngine {
    private val chinese: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }
    private val latin: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun recognize(file: File, mode: OcrMode): OcrResult {
        require(file.exists()) { "图片文件不存在" }
        val bitmap = decodeSampled(file, 2048) ?: error("无法解码图片")
        return try {
            when (mode) {
                OcrMode.CHINESE -> {
                    val text = runRecognizer(chinese, bitmap)
                    OcrResult(text, "zh")
                }
                OcrMode.LATIN -> {
                    val text = runRecognizer(latin, bitmap)
                    OcrResult(text, "en")
                }
                OcrMode.AUTO -> {
                    val zhText = runCatching { runRecognizer(chinese, bitmap) }.getOrElse { e ->
                        if (e is kotlinx.coroutines.CancellationException) throw e else ""
                    }
                    if (zhText.count { isHan(it) } >= 2) {
                        OcrResult(zhText, "zh")
                    } else {
                        val enText = runCatching { runRecognizer(latin, bitmap) }.getOrElse { "" }
                        val zhUseful = zhText.count { it.isLetterOrDigit() }
                        val enUseful = enText.count { it.isLetterOrDigit() }
                        if (enUseful > zhUseful) OcrResult(enText, "en") else OcrResult(zhText, "zh")
                    }
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun isHan(c: Char): Boolean = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.HAN

    private suspend fun runRecognizer(recognizer: TextRecognizer, bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val fromBlocks = result.textBlocks.flatMap { it.lines }.map { it.text }.filter { it.isNotBlank() }.joinToString("\n")
                    cont.resume(if (fromBlocks.isNotBlank()) fromBlocks else result.text.orEmpty().trim())
                }
                .addOnFailureListener { error ->
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }

    private fun decodeSampled(file: File, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (w / 2 >= maxSide || h / 2 >= maxSide) {
            sample *= 2
            w /= 2
            h /= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }
}
