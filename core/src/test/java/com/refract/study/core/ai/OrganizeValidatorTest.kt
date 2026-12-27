package com.refract.study.core.ai

import com.refract.study.core.model.FolderAction
import com.refract.study.core.model.FolderDecisionDto
import com.refract.study.core.model.NewFolderDto
import com.refract.study.core.model.OrganizeItemDto
import com.refract.study.core.model.OrganizePlanDto
import com.refract.study.core.model.Tag
import com.refract.study.core.model.TagChangeDto
import com.refract.study.core.model.TagOrigin
import com.refract.study.core.model.TagRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrganizeValidatorTest {
    private val notes = listOf(
        OrganizeNoteInput(1L, "贝叶斯笔记", null, emptyList(), "条件概率与后验概率"),
        OrganizeNoteInput(
            2L, "线性代数复习", null,
            listOf(TagRef(10L, "旧标签", TagOrigin.MANUAL), TagRef(11L, "AI标签", TagOrigin.AI)),
            "矩阵与特征值",
        ),
    )
    private val folderPaths = mapOf(5L to "数学 / 概率论", 7L to "数学")
    private val rootFolders = mapOf("数学" to 7L)
    private val existingTags = listOf(
        Tag(5L, "贝叶斯", "贝叶斯", 0L),
        Tag(6L, "期末复习", "期末复习", 0L),
        Tag(10L, "旧标签", "旧标签", 0L),
        Tag(11L, "AI标签", "ai标签", 0L),
    )

    @Test
    fun validActionsAreResolvedAndNewFolderReused() {
        val dto = OrganizePlanDto(
            newFolders = listOf(NewFolderDto("nf1", "线性代数")),
            items = listOf(
                OrganizeItemDto(
                    noteId = 1L,
                    folder = FolderDecisionDto("existing", 5L, null),
                    tags = TagChangeDto(listOf("贝叶斯", "新标签", "额外", "超过", "再超"), emptyList()),
                    reason = "归入概率论",
                ),
                OrganizeItemDto(
                    noteId = 2L,
                    folder = FolderDecisionDto("new", null, "nf1"),
                    tags = TagChangeDto(listOf("期末复习"), listOf(10L, 11L, 999L)),
                    reason = "移除旧标签并新建文件夹",
                ),
                OrganizeItemDto(noteId = 99L, folder = FolderDecisionDto("existing", 5L, null), reason = "未知笔记"),
            ),
        )

        val plan = OrganizeValidator.validate(dto, notes, folderPaths, rootFolders, existingTags)
        assertEquals(2, plan.items.size)

        val first = plan.items.first { it.noteId == 1L }
        assertEquals(FolderAction.MOVE_EXISTING, first.folderAction)
        assertEquals(5L, first.toFolderId)
        assertEquals("数学 / 概率论", first.toFolderPath)
        assertEquals(3, first.tagsToAdd.size)
        assertEquals(5L, first.tagsToAdd[0].existingTagId)
        assertNull(first.tagsToAdd[1].existingTagId)
        assertFalse(first.removesManualTag)
        assertTrue(plan.warnings.any { it.contains("最多新增") })

        val second = plan.items.first { it.noteId == 2L }
        assertEquals(FolderAction.MOVE_NEW, second.folderAction)
        assertEquals("nf1", second.newFolderTempId)
        assertEquals("线性代数", second.newFolderName)
        assertEquals("线性代数", second.toFolderPath)
        assertTrue(second.removesManualTag)
        assertEquals(listOf(10L, 11L), second.tagsToRemove.map { it.id })
        assertEquals(6L, second.tagsToAdd.single().existingTagId)
        assertEquals(listOf("nf1"), plan.newFolders.map { it.tempId })
        assertTrue(plan.requiresManualTagConfirm)
    }

    @Test
    fun newFolderModeReusesExistingRootWhenNameCollides() {
        val dto = OrganizePlanDto(
            newFolders = listOf(NewFolderDto("nf1", "数学")),
            items = listOf(
                OrganizeItemDto(1L, FolderDecisionDto("new", null, "nf1"), TagChangeDto(emptyList(), emptyList()), ""),
            ),
        )
        val plan = OrganizeValidator.validate(dto, notes, folderPaths, rootFolders, existingTags)
        val item = plan.items.single()
        assertEquals(FolderAction.MOVE_EXISTING, item.folderAction)
        assertEquals(7L, item.toFolderId)
        assertEquals("数学", item.toFolderPath)
        assertTrue(plan.newFolders.isEmpty())
    }

    @Test
    fun invalidIdsAndNoOpsAreDropped() {
        val dto = OrganizePlanDto(
            newFolders = listOf(NewFolderDto("bad", "这是一个明显超过十二个字符长度的文件夹名称")),
            items = listOf(
                OrganizeItemDto(1L, FolderDecisionDto("existing", 404L, null), TagChangeDto(emptyList(), listOf(10L)), ""),
                OrganizeItemDto(2L, FolderDecisionDto("new", null, "missing"), TagChangeDto(listOf("x", "#", "旧标签"), emptyList()), "  "),
            ),
        )
        val plan = OrganizeValidator.validate(dto, notes, folderPaths, rootFolders, existingTags)
        // Note 1: folder invalid + no attached tag 10 -> no changes; note 2: add already attached 旧标签 & short tags -> no changes.
        assertTrue(plan.items.isEmpty())
        assertTrue(plan.newFolders.isEmpty())
        assertFalse(plan.requiresManualTagConfirm)
        assertEquals(2, plan.skipped)
    }

    @Test
    fun addingTagBeingRemovedIsIgnored() {
        val dto = OrganizePlanDto(
            items = listOf(
                OrganizeItemDto(2L, null, TagChangeDto(listOf("旧标签"), listOf(10L)), "替换标签"),
            ),
        )
        val plan = OrganizeValidator.validate(dto, notes, folderPaths, rootFolders, existingTags)
        val item = plan.items.single()
        assertTrue(item.tagsToAdd.isEmpty())
        assertEquals(listOf(10L), item.tagsToRemove.map { it.id })
        assertTrue(item.removesManualTag)
    }
}
