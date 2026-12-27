package com.refract.study.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observeById(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): NoteEntity?

    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    suspend fun getAll(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE folderId IS NULL ORDER BY updatedAt DESC")
    suspend fun getUnclassified(): List<NoteEntity>

    @Insert
    suspend fun insert(entity: NoteEntity): Long

    @Update
    suspend fun update(entity: NoteEntity)

    @Delete
    suspend fun delete(entity: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :now, version = version + 1 WHERE id = :noteId")
    suspend fun updateFolder(noteId: Long, folderId: Long?, now: Long)

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int

    @Query("SELECT * FROM notes WHERE folderId = :folderId")
    suspend fun getByFolder(folderId: Long): List<NoteEntity>
}

@Dao
interface FtsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NoteFtsEntity)

    @Query("DELETE FROM note_fts WHERE rowid = :noteId")
    suspend fun delete(noteId: Long)

    @Query("SELECT rowid FROM note_fts WHERE note_fts MATCH :expression LIMIT :limit")
    suspend fun search(expression: String, limit: Int): List<Long>

    @Query("DELETE FROM note_fts")
    suspend fun clear()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getById(id: Long): FolderEntity?

    @Insert
    suspend fun insert(entity: FolderEntity): Long

    @Update
    suspend fun update(entity: FolderEntity)

    @Delete
    suspend fun delete(entity: FolderEntity)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE normalizedName = :normalized")
    suspend fun getByNormalizedName(normalized: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: TagEntity): Long

    @Delete
    suspend fun delete(entity: TagEntity)
}

@Dao
interface NoteTagDao {
    @Query("SELECT * FROM note_tags ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<NoteTagEntity>>

    @Query("SELECT * FROM note_tags WHERE noteId = :noteId")
    suspend fun getForNote(noteId: Long): List<NoteTagEntity>

    @Query("SELECT * FROM note_tags")
    suspend fun getAll(): List<NoteTagEntity>

    @Query("SELECT * FROM note_tags WHERE noteId IN (:noteIds)")
    suspend fun getForNotes(noteIds: List<Long>): List<NoteTagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: NoteTagEntity): Long

    @Query("DELETE FROM note_tags WHERE noteId = :noteId AND tagId = :tagId")
    suspend fun delete(noteId: Long, tagId: Long)

    @Query("DELETE FROM note_tags WHERE noteId = :noteId")
    suspend fun deleteAllForNote(noteId: Long)

    @Query("DELETE FROM note_tags WHERE tagId = :tagId")
    suspend fun deleteAllForTag(tagId: Long)

    @Query("SELECT DISTINCT noteId FROM note_tags WHERE tagId = :tagId")
    suspend fun noteIdsForTag(tagId: Long): List<Long>
}

@Dao
interface MediaAssetDao {
    @Query("SELECT * FROM media_assets ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE noteId = :noteId ORDER BY createdAt ASC")
    suspend fun getForNote(noteId: Long): List<MediaAssetEntity>

    @Query("SELECT * FROM media_assets")
    suspend fun getAll(): List<MediaAssetEntity>

    @Query("SELECT * FROM media_assets WHERE noteId IN (:noteIds)")
    suspend fun getForNotes(noteIds: List<Long>): List<MediaAssetEntity>

    @Query("SELECT * FROM media_assets WHERE id = :id")
    suspend fun getById(id: Long): MediaAssetEntity?

    @Insert
    suspend fun insert(entity: MediaAssetEntity): Long

    @Query("DELETE FROM media_assets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM media_assets WHERE noteId = :noteId")
    suspend fun deleteForNote(noteId: Long)
}

@Dao
interface RevisionDao {
    @Insert
    suspend fun insert(entity: NoteRevisionEntity): Long

    @Query("SELECT * FROM note_revisions WHERE noteId = :noteId ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun latest(noteId: Long, limit: Int = 10): List<NoteRevisionEntity>

    @Query("DELETE FROM note_revisions WHERE noteId = :noteId AND id NOT IN (SELECT id FROM note_revisions WHERE noteId = :noteId ORDER BY createdAt DESC, id DESC LIMIT :limit)")
    suspend fun prune(noteId: Long, limit: Int = 10)
}

@Dao
interface AiOperationDao {
    @Query("SELECT * FROM ai_operations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AiOperationEntity>>

    @Query("SELECT * FROM ai_operations WHERE type = :type ORDER BY createdAt DESC")
    fun observeByType(type: String): Flow<List<AiOperationEntity>>

    @Query("SELECT * FROM ai_operations WHERE id = :id")
    suspend fun getById(id: String): AiOperationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AiOperationEntity)

    @Update
    suspend fun update(entity: AiOperationEntity)
}

@Dao
interface PomodoroDao {
    @Query("SELECT * FROM pomodoro_presets ORDER BY sortOrder ASC, name ASC")
    fun observePresets(): Flow<List<PomodoroPresetEntity>>

    @Query("SELECT * FROM pomodoro_presets ORDER BY sortOrder ASC, name ASC")
    suspend fun getPresets(): List<PomodoroPresetEntity>

    @Query("SELECT * FROM pomodoro_presets WHERE id = :id")
    suspend fun getPreset(id: String): PomodoroPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(entity: PomodoroPresetEntity)

    @Query("DELETE FROM pomodoro_presets WHERE id = :id AND builtIn = 0")
    suspend fun deletePreset(id: String)

    @Query("SELECT * FROM scenes ORDER BY builtIn DESC, createdAt ASC, name ASC")
    fun observeScenes(): Flow<List<SceneEntity>>

    @Query("SELECT * FROM scenes ORDER BY builtIn DESC, createdAt ASC, name ASC")
    suspend fun getScenes(): List<SceneEntity>

    @Query("SELECT * FROM scenes WHERE id = :id")
    suspend fun getScene(id: String): SceneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScene(entity: SceneEntity)

    @Query("DELETE FROM scenes WHERE id = :id AND builtIn = 0")
    suspend fun deleteScene(id: String)
}
