package com.refract.study.core.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.media.AssetStore
import com.refract.study.core.model.BlockFactory
import com.refract.study.core.model.BlockType
import com.refract.study.core.model.SearchField
import com.refract.study.core.model.SearchQuery
import com.refract.study.core.model.TagOrigin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the real Room schema (including the manual FTS4 table and its rowid binding) plus
 * the repository indexing/search pipeline on the JVM via Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomSearchIntegrationTest {
    private lateinit var context: Context
    private lateinit var db: RefractDatabase
    private lateinit var notes: NoteRepository
    private lateinit var taxonomy: TaxonomyRepository
    private lateinit var search: SearchRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RefractDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val assets = AssetStore(context)
        notes = NoteRepository(db, assets)
        taxonomy = TaxonomyRepository(db)
        search = SearchRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun notesTagsAndFtsStayInSyncAcrossCrud() = runBlocking {
        val folderId = taxonomy.createFolder("数学")
        val bayes = notes.createNote(
            listOf(
                BlockFactory.text(BlockType.HEADING1, "贝叶斯方法"),
                BlockFactory.text(BlockType.PARAGRAPH, "磨砂玻璃效果背后是条件概率与后验概率。"),
                BlockFactory.text(BlockType.PARAGRAPH, "DeepSeek API 可以用来整理笔记。"),
            ),
            folderId = folderId,
        )
        notes.addTag(bayes, "概率论", TagOrigin.MANUAL)
        notes.addTag(bayes, "期末复习", TagOrigin.MANUAL)
        val algebra = notes.createNote(
            listOf(BlockFactory.text(BlockType.PARAGRAPH, "线性代数：矩阵、特征值与特征向量。")),
        )
        notes.addTag(algebra, "线性代数", TagOrigin.MANUAL)

        val summaries = notes.summaries.first()
        assertEquals(2, summaries.size)
        assertEquals(setOf("概率论", "期末复习"), summaries.first { it.id == bayes }.tags.map { it.name }.toSet())
        assertEquals(folderId, summaries.first { it.id == bayes }.folderId)
        assertTrue(summaries.first { it.id == bayes }.headings.isNotEmpty())

        // Chinese phrase inside a longer run (bigram phrase matching).
        val glass = search.search(SearchQuery(text = "磨砂玻璃", field = SearchField.CONTENT))
        assertEquals(listOf(bayes), glass.map { it.noteId })
        assertTrue(glass.first().matchedFields.contains(SearchField.CONTENT))

        // Two terms -> implicit AND across the content.
        val twoTerms = search.search(SearchQuery(text = "磨砂 玻璃", field = SearchField.CONTENT))
        assertEquals(listOf(bayes), twoTerms.map { it.noteId })
        assertTrue(search.search(SearchQuery(text = "磨砂 特征值", field = SearchField.CONTENT)).isEmpty())

        // Field separation: tag vs title vs content.
        val byTag = search.search(SearchQuery(text = "概率论", field = SearchField.TAG))
        assertEquals(listOf(bayes), byTag.map { it.noteId })
        assertTrue(byTag.first().matchedFields.contains(SearchField.TAG))
        assertTrue(search.search(SearchQuery(text = "概率论", field = SearchField.TITLE)).isEmpty())
        val byTitle = search.search(SearchQuery(text = "贝叶斯", field = SearchField.TITLE))
        assertEquals(listOf(bayes), byTitle.map { it.noteId })
        // "后验概率" only appears in the body, not in the auto-derived title.
        assertTrue(search.search(SearchQuery(text = "后验概率", field = SearchField.TITLE)).isEmpty())
        assertEquals(listOf(bayes), search.search(SearchQuery(text = "后验概率", field = SearchField.CONTENT)).map { it.noteId })

        // Latin prefix search.
        val latin = search.search(SearchQuery(text = "deepseek", field = SearchField.ALL))
        assertEquals(listOf(bayes), latin.map { it.noteId })

        // Tag removal updates the index.
        val probabilityTag = summaries.first { it.id == bayes }.tags.first { it.name == "概率论" }
        notes.removeTag(bayes, probabilityTag.id)
        assertTrue(search.search(SearchQuery(text = "概率论", field = SearchField.TAG)).isEmpty())
        assertEquals(listOf(bayes), search.search(SearchQuery(text = "磨砂玻璃", field = SearchField.CONTENT)).map { it.noteId })

        // Time filter (all notes updated recently, future range yields nothing).
        val now = System.currentTimeMillis()
        assertEquals(2, search.search(SearchQuery(field = SearchField.TIME, fromMillis = now - 60_000L, toMillis = now + 60_000L)).size)
        assertTrue(search.search(SearchQuery(field = SearchField.TIME, fromMillis = now + 60_000L)).isEmpty())

        // Deleting a note removes it from FTS and cascades its tag links.
        notes.deleteNotes(listOf(bayes))
        assertTrue(search.search(SearchQuery(text = "磨砂玻璃", field = SearchField.CONTENT)).isEmpty())
        assertEquals(1, notes.summaries.first().size)
        assertFalse(notes.summaries.first().first().title.isBlank())

        // Folder deletion moves notes to unclassified and removes the folder.
        db.folderDao().getAll().forEach { println("folder before delete: ${it.name}") }
        taxonomy.deleteFolder(folderId)
        assertTrue(taxonomy.folders.first().isEmpty())
        assertTrue(notes.summaries.first().first().folderId == null)
    }

    @Test
    fun welcomeSeedCreatesSearchableNoteWithTagsAndFolder() = runBlocking {
        val folderId = taxonomy.createFolder("开始")
        notes.seedWelcome(folderId, listOf("指南", "折光"))
        val summaries = notes.summaries.first()
        assertEquals(1, summaries.size)
        val welcome = summaries.single()
        assertEquals("欢迎来到折光", welcome.title)
        assertEquals(folderId, welcome.folderId)
        assertEquals(setOf("指南", "折光"), welcome.tags.map { it.name }.toSet())
        assertTrue(welcome.headings.any { it.text == "欢迎来到折光" })
        val hits = search.search(SearchQuery(text = "悬浮球", field = SearchField.CONTENT))
        assertEquals(listOf(welcome.id), hits.map { it.noteId })
        val tagHits = search.search(SearchQuery(text = "折光", field = SearchField.TAG))
        assertEquals(listOf(welcome.id), tagHits.map { it.noteId })
    }
}
