package com.refract.study.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.refract.study.core.AppContainer
import com.refract.study.core.model.Folder
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.Tag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val loading: Boolean = true,
    val notes: List<NoteSummary> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
)

class LibraryViewModel(private val container: AppContainer) : ViewModel() {
    val uiState: StateFlow<LibraryUiState> = combine(
        container.noteRepository.summaries,
        container.taxonomyRepository.folders,
        container.taxonomyRepository.tags,
    ) { notes, folders, tags ->
        LibraryUiState(loading = false, notes = notes, folders = folders, tags = tags)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    private val _selected = MutableStateFlow<Set<Long>>(emptySet())
    val selected: StateFlow<Set<Long>> = _selected.asStateFlow()

    fun toggleSelect(noteId: Long) {
        val current = _selected.value
        _selected.value = if (noteId in current) current - noteId else current + noteId
    }

    fun clearSelection() {
        _selected.value = emptySet()
    }

    fun selectAll(ids: List<Long>) {
        _selected.value = ids.toSet()
    }

    fun deleteSelected() {
        val ids = _selected.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.noteRepository.deleteNotes(ids)
            _selected.value = emptySet()
            container.messages.show("已删除 ${ids.size} 条笔记")
        }
    }

    fun moveSelected(folderId: Long?, folderName: String) {
        val ids = _selected.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.noteRepository.moveNotes(ids, folderId)
            _selected.value = emptySet()
            container.messages.show("已移动 ${ids.size} 条笔记到「$folderName」")
        }
    }

    fun addTagToSelected(rawName: String) {
        val ids = _selected.value.toList()
        if (ids.isEmpty()) return
        val cleaned = container.noteRepository.cleanTagName(rawName)
        if (cleaned == null) {
            container.messages.show("标签需为 2–16 个字符")
            return
        }
        viewModelScope.launch {
            runCatching { container.noteRepository.addTagToNotes(ids, cleaned) }
                .onSuccess { container.messages.show("已为 ${ids.size} 条笔记加上「$cleaned」") }
                .onFailure { container.messages.show(it.message ?: "添加标签失败") }
        }
    }

    fun addTagToSelected(tag: Tag) {
        addTagToSelected(tag.name)
    }

    fun removeTagFromSelected(tagId: Long, tagName: String) {
        val ids = _selected.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.noteRepository.removeTagFromNotes(ids, tagId)
            container.messages.show("已从 ${ids.size} 条笔记移除「$tagName」")
        }
    }
}
