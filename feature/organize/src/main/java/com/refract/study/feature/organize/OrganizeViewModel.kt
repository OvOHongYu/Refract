package com.refract.study.feature.organize

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.refract.study.core.AppContainer
import com.refract.study.core.model.AppliedOrganizeResult
import com.refract.study.core.model.AiOperationRecord
import com.refract.study.core.model.OrganizeItem
import com.refract.study.core.model.OrganizePlan
import com.refract.study.core.model.OrganizeRunResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface OrganizeUiState {
    data object Loading : OrganizeUiState
    data class Preview(
        val plan: OrganizePlan,
        val selected: Set<Long> = plan.items.map { it.noteId }.toSet(),
        val applying: Boolean = false,
        val applyError: String? = null,
    ) : OrganizeUiState

    data class Applied(val result: AppliedOrganizeResult) : OrganizeUiState
    data class Empty(val message: String) : OrganizeUiState
    data class NeedsSetup(val message: String) : OrganizeUiState
    data class Error(val message: String) : OrganizeUiState
}

data class OrganizeProgress(val done: Int = 0, val total: Int = 1)

class OrganizeViewModel(
    private val container: AppContainer,
    private val noteIds: List<Long>,
    private val previewOnly: Boolean,
) : ViewModel() {
    private val _state = MutableStateFlow<OrganizeUiState>(OrganizeUiState.Loading)
    val state: StateFlow<OrganizeUiState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(OrganizeProgress(total = estimateBatches()))
    val progress: StateFlow<OrganizeProgress> = _progress.asStateFlow()

    init {
        runInitial()
    }

    private fun estimateBatches(): Int = ((noteIds.distinct().size + 7) / 8).coerceAtLeast(1)

    fun retry() {
        runInitial()
    }

    private fun runInitial() {
        if (noteIds.isEmpty()) {
            _state.value = OrganizeUiState.Empty("没有需要整理的笔记")
            return
        }
        _state.value = OrganizeUiState.Loading
        _progress.value = OrganizeProgress(0, estimateBatches())
        viewModelScope.launch {
            val result = container.aiRepository.runOrganize(
                noteIds = noteIds,
                autoApply = !previewOnly,
                onProgress = { done, total -> _progress.value = OrganizeProgress(done.coerceAtMost(total), total.coerceAtLeast(1)) },
            )
            _state.value = when (result) {
                is OrganizeRunResult.Applied -> OrganizeUiState.Applied(
                    AppliedOrganizeResult(result.opId, result.plan.items.size, "已整理 ${result.plan.items.size} 条笔记"),
                )
                is OrganizeRunResult.Preview -> OrganizeUiState.Preview(result.plan)
                is OrganizeRunResult.Empty -> OrganizeUiState.Empty(result.message)
                is OrganizeRunResult.NeedsSetup -> OrganizeUiState.NeedsSetup(result.message)
                is OrganizeRunResult.Error -> OrganizeUiState.Error(result.message)
            }
        }
    }

    fun toggleItem(noteId: Long) {
        val current = _state.value
        if (current !is OrganizeUiState.Preview || current.applying) return
        val next = if (noteId in current.selected) current.selected - noteId else current.selected + noteId
        _state.value = current.copy(selected = next, applyError = null)
    }

    fun setAllSelected(selected: Boolean) {
        val current = _state.value
        if (current !is OrganizeUiState.Preview || current.applying) return
        _state.value = current.copy(
            selected = if (selected) current.plan.items.map { it.noteId }.toSet() else emptySet(),
            applyError = null,
        )
    }

    fun applySelected() {
        val current = _state.value
        if (current !is OrganizeUiState.Preview || current.applying) return
        if (current.selected.isEmpty()) return
        _state.value = current.copy(applying = true, applyError = null)
        viewModelScope.launch {
            val result = container.aiRepository.applyPreview(current.plan, current.selected)
            result.fold(
                onSuccess = { applied ->
                    _state.value = OrganizeUiState.Applied(applied)
                },
                onFailure = { error ->
                    val latest = _state.value
                    if (latest is OrganizeUiState.Preview) {
                        _state.value = latest.copy(applying = false, applyError = error.message ?: "应用整理方案失败，请重试")
                    }
                },
            )
        }
    }

    fun undo(opId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = container.aiRepository.undo(opId)
            result.fold(
                onSuccess = {
                    container.messages.show("已撤销本次整理")
                    onDone()
                },
                onFailure = { container.messages.show(it.message ?: "撤销失败，请稍后重试") },
            )
        }
    }
}

class OrganizeHistoryViewModel(private val container: AppContainer) : ViewModel() {
    val history: StateFlow<List<AiOperationRecord>> = container.aiRepository.organizeHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun undo(opId: String) {
        viewModelScope.launch {
            container.aiRepository.undo(opId).fold(
                onSuccess = { container.messages.show("已撤销整理，相关笔记已恢复分类与标签") },
                onFailure = { container.messages.show(it.message ?: "撤销失败，请稍后重试") },
            )
        }
    }
}
