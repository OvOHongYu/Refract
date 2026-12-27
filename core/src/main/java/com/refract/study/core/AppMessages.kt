package com.refract.study.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class AppMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val actionLabel: String? = null,
    val undoOpId: String? = null,
)

/** In-process one-shot messages rendered by the app-level snackbar (e.g. "已整理 · 撤销"). */
class AppMessages {
    private val _messages = MutableSharedFlow<AppMessage>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    fun show(text: String, undoOpId: String? = null, actionLabel: String? = if (undoOpId != null) "撤销" else null) {
        _messages.tryEmit(AppMessage(text = text, actionLabel = actionLabel, undoOpId = undoOpId))
    }
}
