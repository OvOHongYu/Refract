package com.refract.study.feature.views.graph

import com.refract.study.core.model.Folder
import com.refract.study.core.model.FolderNode
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.Tag
import com.refract.study.core.model.buildTree
import com.refract.study.core.model.pathsById
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin

enum class GraphLens(val label: String) {
    TAGS("标签谱系"),
    FOLDERS("文件夹谱系"),
}

enum class GraphNodeKind { NOTE, TAG, FOLDER }

data class GraphNode(
    val id: String,
    val kind: GraphNodeKind,
    val refId: Long,
    val label: String,
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val weight: Int = 1,
    val noteId: Long? = null,
)

data class GraphEdge(
    val from: String,
    val to: String,
    val weight: Int = 1,
)

data class GraphData(
    val nodes: List<GraphNode> = emptyList(),
    val edges: List<GraphEdge> = emptyList(),
    val aggregated: Boolean = false,
    val hiddenNoteCount: Int = 0,
    val emptyMessage: String = "",
)

/**
 * Deterministic, pure layout for the two genealogy lenses. Coordinates are normalised to 0..1
 * so the Canvas can scale to any phone / tablet size and the same graph can be rendered as an
 * accessible relation list. Large libraries are aggregated instead of dumping hundreds of nodes.
 */
object GraphLayout {
    const val MAX_TAG_NOTES = 120
    const val MAX_FOLDER_NOTES = 180
    private const val TWO_PI = (2.0 * PI).toFloat()

    fun build(lens: GraphLens, notes: List<NoteSummary>, folders: List<Folder>, tags: List<Tag>): GraphData =
        when (lens) {
            GraphLens.TAGS -> buildTagGraph(notes, folders, tags)
            GraphLens.FOLDERS -> buildFolderGraph(notes, folders)
        }

    // ------------------------------------------------------------------ tag lens

    private fun buildTagGraph(notes: List<NoteSummary>, folders: List<Folder>, tags: List<Tag>): GraphData {
        val counts = HashMap<Long, Int>()
        notes.forEach { note -> note.tags.forEach { tag -> counts[tag.id] = (counts[tag.id] ?: 0) + 1 } }
        val activeTags = tags.filter { (counts[it.id] ?: 0) > 0 }.sortedBy { it.name.lowercase() }
        if (activeTags.isEmpty()) {
            return GraphData(emptyMessage = "还没有标签。给笔记添加标签后，这里会长出第一张关系网。")
        }
        val tagAngle = HashMap<Long, Float>()
        val tagNodes = activeTags.mapIndexed { index, tag ->
            val angle = (TWO_PI * index / activeTags.size) - (PI.toFloat() / 2f)
            tagAngle[tag.id] = angle
            GraphNode(
                id = "tag:${tag.id}",
                kind = GraphNodeKind.TAG,
                refId = tag.id,
                label = tag.name,
                x = 0.5f + cos(angle) * 0.275f,
                y = 0.5f + sin(angle) * 0.275f,
                radiusDp = 16f + ln((counts[tag.id] ?: 0) + 1f) * 2.4f,
                weight = counts[tag.id] ?: 0,
            )
        }

        if (notes.size > MAX_TAG_NOTES) {
            val paths = folders.pathsById()
            val folderKeys = notes.map { it.folderId }.distinct()
            val folderAngle = HashMap<Long, Float>()
            val folderNodes = folderKeys.mapIndexed { index, folderId ->
                val angle = (TWO_PI * index / folderKeys.size.coerceAtLeast(1)) - (PI.toFloat() / 2f) + 0.3f
                if (folderId != null) folderAngle[folderId] = angle
                GraphNode(
                    id = "folder:${folderId ?: 0}",
                    kind = GraphNodeKind.FOLDER,
                    refId = folderId ?: 0L,
                    label = folderId?.let { paths[it] } ?: "未分类",
                    x = 0.5f + cos(angle) * 0.44f,
                    y = 0.5f + sin(angle) * 0.44f,
                    radiusDp = 14f + ln((notes.count { it.folderId == folderId }) + 1f) * 2.6f,
                    weight = notes.count { it.folderId == folderId },
                )
            }
            val edgeWeights = LinkedHashMap<Pair<String, String>, Int>()
            notes.forEach { note ->
                val folderNodeId = "folder:${note.folderId ?: 0}"
                note.tags.forEach { tag ->
                    if (tag.id in tagAngle) {
                        val key = "tag:${tag.id}" to folderNodeId
                        edgeWeights[key] = (edgeWeights[key] ?: 0) + 1
                    }
                }
            }
            val edges = edgeWeights.map { (key, weight) -> GraphEdge(key.first, key.second, weight) }
            return GraphData(
                nodes = tagNodes + folderNodes,
                edges = edges,
                aggregated = true,
                hiddenNoteCount = notes.size,
            )
        }

        // Full note-tag bipartite graph. Notes are placed on the outer ring, anchored to the
        // circular mean of their tags with a deterministic jitter to avoid stacking.
        val activeTagIds = activeTags.map { it.id }.toSet()
        val orphanNotes = notes.filter { note -> note.tags.none { it.id in activeTagIds } }.sortedBy { it.id }
        val orphanIndex = orphanNotes.mapIndexed { index, note -> note.id to index }.toMap()
        val maxJitter = (TWO_PI / notes.size.coerceAtLeast(8)) * 0.85f
        val noteNodes = notes.sortedBy { it.id }.map { note ->
            val activeRefs = note.tags.filter { it.id in activeTagIds }
            var angle: Float
            if (activeRefs.isNotEmpty()) {
                var cx = 0f
                var sy = 0f
                activeRefs.forEach { tag ->
                    val a = tagAngle[tag.id] ?: 0f
                    cx += cos(a)
                    sy += sin(a)
                }
                val base = if (hypot(cx, sy) < 0.08f) {
                    tagAngle[activeRefs.first().id] ?: 0f
                } else {
                    atan2(sy, cx)
                }
                val jitter = deterministicUnit(note.id.toInt()) * maxJitter
                angle = base + jitter
            } else {
                val idx = orphanIndex[note.id] ?: 0
                angle = (TWO_PI * idx / orphanNotes.size.coerceAtLeast(1)) + (PI.toFloat() / 6f)
            }
            val ring = 0.425f + ((note.id % 5).toFloat() * 0.013f)
            GraphNode(
                id = "note:${note.id}",
                kind = GraphNodeKind.NOTE,
                refId = note.id,
                label = note.title.ifBlank { "未命名笔记" },
                x = (0.5f + cos(angle) * ring).coerceIn(0.055f, 0.945f),
                y = (0.5f + sin(angle) * ring).coerceIn(0.055f, 0.945f),
                radiusDp = 6.2f + activeRefs.size.coerceAtMost(4) * 0.9f,
                weight = activeRefs.size.coerceAtLeast(1),
                noteId = note.id,
            )
        }
        val edges = notes.flatMap { note ->
            note.tags.filter { it.id in activeTagIds }.map { tag ->
                GraphEdge(from = "note:${note.id}", to = "tag:${tag.id}", weight = 1)
            }
        }
        return GraphData(nodes = tagNodes + noteNodes, edges = edges)
    }

    // ------------------------------------------------------------------ folder lens

    private data class TreeBuildNode(
        val id: String,
        val kind: GraphNodeKind,
        val refId: Long,
        val label: String,
        val noteId: Long? = null,
        val weight: Int,
        val children: List<TreeBuildNode> = emptyList(),
    )

    private fun buildFolderGraph(notes: List<NoteSummary>, folders: List<Folder>): GraphData {
        if (notes.isEmpty() && folders.isEmpty()) {
            return GraphData(emptyMessage = "还没有笔记和文件夹，先写下第一页吧。")
        }
        val aggregated = notes.size > MAX_FOLDER_NOTES
        val notesByFolder = notes.groupBy { it.folderId }
        val paths = folders.pathsById()

        fun noteNode(note: NoteSummary): TreeBuildNode = TreeBuildNode(
            id = "note:${note.id}",
            kind = GraphNodeKind.NOTE,
            refId = note.id,
            label = note.title.ifBlank { "未命名笔记" },
            noteId = note.id,
            weight = 1,
        )

        fun folderNode(node: FolderNode): TreeBuildNode {
            val folder = node.folder
            val directNotes = notesByFolder[folder.id].orEmpty().sortedBy { it.updatedAt }.let { list ->
                if (aggregated) emptyList() else list.take(MAX_FOLDER_NOTES + 1)
            }
            val childFolders = node.children.map { folderNode(it) }
            val children = childFolders + directNotes.map { noteNode(it) }
            val weight = (notesByFolder[folder.id]?.size ?: 0) + node.children.sumOf { subtreeNoteCount(it, notesByFolder) }
            return TreeBuildNode(
                id = "folder:${folder.id}",
                kind = GraphNodeKind.FOLDER,
                refId = folder.id,
                label = folder.name,
                weight = weight,
                children = children,
            )
        }

        val rootChildren = mutableListOf<TreeBuildNode>()
        val topFolders = folders.buildTree()
        topFolders.forEach { rootChildren += folderNode(it) }
        val unclassified = notesByFolder[null].orEmpty().sortedBy { it.updatedAt }
        if (unclassified.isNotEmpty()) {
            if (aggregated) {
                rootChildren += TreeBuildNode(
                    id = "folder:0",
                    kind = GraphNodeKind.FOLDER,
                    refId = 0L,
                    label = "未分类",
                    weight = unclassified.size,
                )
            } else {
                rootChildren += unclassified.map { noteNode(it) }
            }
        }
        if (rootChildren.isEmpty()) {
            return GraphData(emptyMessage = "还没有可以绘制的关系。")
        }
        val root = TreeBuildNode(
            id = "root",
            kind = GraphNodeKind.FOLDER,
            refId = -1L,
            label = "全部笔记",
            weight = notes.size,
            children = rootChildren,
        )

        val maxDepth = maxDepth(root)
        val leafCount = countLeaves(root).coerceAtLeast(1)
        var leafCursor = 0
        val nodes = mutableListOf<GraphNode>()
        val edges = mutableListOf<GraphEdge>()

        fun place(node: TreeBuildNode, depth: Int): Float {
            val x = 0.07f + if (maxDepth == 0) 0f else depth.toFloat() / maxDepth.toFloat() * 0.86f
            val y: Float
            if (node.children.isEmpty()) {
                y = (leafCursor + 0.5f) / leafCount.toFloat()
                leafCursor++
            } else {
                val childYs = node.children.map { place(it, depth + 1) }
                y = childYs.average().toFloat()
                node.children.forEach { child ->
                    edges += GraphEdge(from = node.id, to = child.id, weight = child.weight.coerceAtLeast(1))
                }
            }
            val radius = when (node.kind) {
                GraphNodeKind.NOTE -> 6.4f
                GraphNodeKind.TAG -> 16f
                GraphNodeKind.FOLDER -> if (node.id == "root") 17f else 13f + ln(node.weight + 1f).coerceAtMost(4.2f) * 2.4f
            }
            val displayLabel = when {
                node.kind == GraphNodeKind.NOTE -> node.label
                node.kind == GraphNodeKind.FOLDER && node.refId > 0 -> paths[node.refId]?.substringAfterLast(" / ") ?: node.label
                else -> node.label
            }
            nodes += GraphNode(
                id = node.id,
                kind = node.kind,
                refId = node.refId,
                label = displayLabel,
                x = x.coerceIn(0.04f, 0.96f),
                y = y.coerceIn(0.06f, 0.94f),
                radiusDp = radius,
                weight = node.weight,
                noteId = node.noteId,
            )
            return y
        }
        place(root, 0)

        return GraphData(
            nodes = nodes,
            edges = edges,
            aggregated = aggregated,
            hiddenNoteCount = if (aggregated) notes.size else 0,
        )
    }

    private fun subtreeNoteCount(node: FolderNode, notesByFolder: Map<Long?, List<NoteSummary>>): Int {
        val direct = notesByFolder[node.folder.id]?.size ?: 0
        return direct + node.children.sumOf { subtreeNoteCount(it, notesByFolder) }
    }

    private fun maxDepth(node: TreeBuildNode): Int {
        if (node.children.isEmpty()) return 0
        return 1 + node.children.maxOf { maxDepth(it) }
    }

    private fun countLeaves(node: TreeBuildNode): Int {
        if (node.children.isEmpty()) return 1
        return node.children.sumOf { countLeaves(it) }
    }

    private fun deterministicUnit(seed: Int): Float {
        val raw = sin(seed * 12.9898 + 78.233) * 43758.5453
        return ((raw - kotlin.math.floor(raw)).toFloat() * 2f - 1f)
    }
}
