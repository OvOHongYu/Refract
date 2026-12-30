package com.refract.study.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.refract.study.core.model.NoteSummary
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone

/**
 * Shared multi-select entry & batch action bar for Library views (Folders 3D/list, Outline, Tags; Graph excluded).
 * Reuses the existing SelectionBar, MoveDialog, BulkTagDialog and ConfirmDialog.
 */
@Composable
fun LibraryMultiSelectControls(
    viewModel: LibraryViewModel,
    notesInScope: List<NoteSummary>,
    selectionMode: Boolean,
    onSelectionModeChange: (Boolean) -> Unit,
    onOrganize: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIds by viewModel.selected.collectAsState(initial = emptySet())
    val state by viewModel.uiState.collectAsState(initial = LibraryUiState())
    var showMove by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    if (!selectionMode) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TagChip(label = "多选", tone = TagTone.NEUTRAL, leadingText = "☑", onClick = { onSelectionModeChange(true) })
        }
        return
    }

    Box(modifier.fillMaxWidth()) {
        SelectionBar(
            selectedCount = selectedIds.size,
            totalCount = notesInScope.size,
            onOrganize = {
                if (selectedIds.isNotEmpty()) onOrganize(selectedIds.toList())
            },
            onMove = { if (selectedIds.isNotEmpty()) showMove = true },
            onTags = { if (selectedIds.isNotEmpty()) showTags = true },
            onDelete = { if (selectedIds.isNotEmpty()) showDelete = true },
            onSelectAll = { viewModel.selectAll(notesInScope.map { it.id }) },
            onClose = {
                viewModel.clearSelection()
                onSelectionModeChange(false)
            },
        )
    }

    if (showMove) {
        MoveDialog(
            folders = state.folders,
            selectedCount = selectedIds.size,
            onDismiss = { showMove = false },
            onPick = { folderId, name ->
                showMove = false
                viewModel.moveSelected(folderId, name)
            },
        )
    }

    if (showTags) {
        BulkTagDialog(
            state = state,
            selectedIds = selectedIds,
            onDismiss = { showTags = false },
            onAdd = { raw -> viewModel.addTagToSelected(raw) },
            onAddExisting = { tag -> viewModel.addTagToSelected(tag) },
            onRemove = { tag -> viewModel.removeTagFromSelected(tag.id, tag.name) },
        )
    }

    if (showDelete) {
        ConfirmDialog(
            title = "删除所选笔记",
            body = "确定删除已选择的 ${selectedIds.size} 条笔记吗？此操作不可撤销。",
            confirmText = "删除",
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                viewModel.deleteSelected()
            },
            danger = true,
        )
    }
}
