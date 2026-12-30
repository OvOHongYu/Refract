package com.refract.study.designsystem.component

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

/**
 * Multi-select image picker using ACTION_GET_CONTENT + EXTRA_ALLOW_MULTIPLE (with OPEN_DOCUMENT fallback).
 * Some OEM photo-picker implementations of ACTION_PICK_IMAGES ignore multi-select; ACTION_GET_CONTENT
 * reliably enables multi-select in both system DocumentsUI and vendor gallery apps, returning all
 * selected URIs via ClipData (or a single data URI when the user picks one).
 */
class MultiImagePickerContract : ActivityResultContract<Unit, List<Uri>>() {
    override fun createIntent(context: Context, input: Unit): Intent {
        val getContent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        return if (getContent.resolveActivity(context.packageManager) != null) {
            getContent
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val out = LinkedHashSet<Uri>()
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { out.add(it) }
            }
        }
        intent.data?.let { out.add(it) }
        return out.toList()
    }
}
