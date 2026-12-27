package com.refract.study.feature.views.graph

import com.refract.study.core.model.BlockKinds
import com.refract.study.core.model.Folder
import com.refract.study.core.model.NoteSource
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.Tag
import com.refract.study.core.model.TagRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphLayoutTest {
    private fun note(
        id: Long,
        folderId: Long? = null,
        tags: List<TagRef> = emptyList(),
        title: String = "笔记$id",
    ) = NoteSummary(
        id = id,
        title = title,
        titleAuto = true,
        excerpt = "",
        blockKinds = BlockKinds.TEXT,
        folderId = folderId,
        source = NoteSource.EDITOR,
        pinned = false,
        createdAt = 0L,
        updatedAt = id,
        tags = tags,
        headings = emptyList(),
        coverAssetId = null,
        coverPath = null,
        hasAudio = false,
        mediaRunning = false,
    )

    private val tags = listOf(
        Tag(1L, "概率论", "概率论", 0L),
        Tag(2L, "复习", "复习", 0L),
        Tag(3L, "未使用", "未使用", 0L),
    )

    @Test
    fun tagGraphShowsOnlyUsedTagsAndNoteEdges() {
        val notes = listOf(
            note(1, null, listOf(TagRef(1, "概率论"), TagRef(2, "复习"))),
            note(2, null, listOf(TagRef(1, "概率论"))),
        )
        val graph = GraphLayout.build(GraphLens.TAGS, notes, emptyList(), tags)
        assertFalse(graph.aggregated)
        assertEquals(2, graph.nodes.count { it.kind == GraphNodeKind.TAG })
        assertEquals(2, graph.nodes.count { it.kind == GraphNodeKind.NOTE })
        assertEquals(3, graph.edges.size)
        assertTrue(graph.nodes.none { it.label == "未使用" })
        graph.nodes.forEach { node ->
            assertTrue(node.x in 0.0f..1.0f && node.y in 0.0f..1.0f)
        }
    }

    @Test
    fun tagGraphAggregatesLargeLibrariesByTagAndFolder() {
        val notes = (1L..(GraphLayout.MAX_TAG_NOTES + 1)).map { id ->
            note(id, folderId = if (id % 2 == 0L) 10L else null, tags = listOf(TagRef(1, "概率论")))
        }
        val folders = listOf(Folder(10L, "数学", null, 0, 0L, 0L))
        val graph = GraphLayout.build(GraphLens.TAGS, notes, folders, tags)
        assertTrue(graph.aggregated)
        assertEquals(notes.size, graph.hiddenNoteCount)
        assertTrue(graph.nodes.none { it.kind == GraphNodeKind.NOTE })
        assertEquals(2, graph.nodes.count { it.kind == GraphNodeKind.FOLDER })
        assertEquals(2, graph.edges.size) // tag -> folder, tag -> unclassified cluster
        assertEquals(notes.size, graph.edges.sumOf { it.weight })
    }

    @Test
    fun emptyTagGraphExplainsWhatToDo() {
        val graph = GraphLayout.build(GraphLens.TAGS, listOf(note(1)), emptyList(), tags)
        assertTrue(graph.nodes.isEmpty())
        assertTrue(graph.emptyMessage.isNotBlank())
    }

    @Test
    fun folderGraphBuildsRootFolderNoteHierarchy() {
        val folders = listOf(
            Folder(10L, "数学", null, 0, 0L, 0L),
            Folder(11L, "概率论", 10L, 0, 0L, 0L),
        )
        val notes = listOf(
            note(1, 11, title = "贝叶斯"),
            note(2, 11, title = "条件概率"),
            note(3, null, title = "未分类笔记"),
        )
        val graph = GraphLayout.build(GraphLens.FOLDERS, notes, folders, emptyList())
        assertFalse(graph.aggregated)
        assertEquals(6, graph.nodes.size) // root + 2 folders + 3 notes
        assertEquals(5, graph.edges.size)
        assertEquals(1, graph.nodes.count { it.id == "root" })
        assertEquals(3, graph.nodes.count { it.kind == GraphNodeKind.NOTE })
        graph.nodes.forEach { node ->
            assertTrue(node.x in 0.0f..1.0f && node.y in 0.0f..1.0f)
        }
        // root x is left of child folders which are left of note leaves
        val root = graph.nodes.first { it.id == "root" }
        val math = graph.nodes.first { it.id == "folder:10" }
        val prob = graph.nodes.first { it.id == "folder:11" }
        val bayes = graph.nodes.first { it.noteId == 1L }
        assertTrue(root.x < math.x && math.x < prob.x && prob.x < bayes.x)
    }

    @Test
    fun folderGraphAggregatesWhenTooManyNotes() {
        val folders = listOf(Folder(10L, "数学", null, 0, 0L, 0L))
        val notes = (1L..(GraphLayout.MAX_FOLDER_NOTES + 1)).map { id -> note(id, folderId = 10L) }
        val graph = GraphLayout.build(GraphLens.FOLDERS, notes, folders, emptyList())
        assertTrue(graph.aggregated)
        assertEquals(notes.size, graph.hiddenNoteCount)
        assertTrue(graph.nodes.none { it.kind == GraphNodeKind.NOTE })
        assertEquals(2, graph.nodes.size) // root + folder cluster
        assertEquals(1, graph.edges.size)
    }

    @Test
    fun emptyFolderGraphExplainsWhatToDo() {
        val graph = GraphLayout.build(GraphLens.FOLDERS, emptyList(), emptyList(), emptyList())
        assertTrue(graph.nodes.isEmpty())
        assertTrue(graph.emptyMessage.isNotBlank())
    }
}
