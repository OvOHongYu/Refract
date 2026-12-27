package com.refract.study.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notes",
    indices = [Index("folderId"), Index("updatedAt"), Index("createdAt")],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val titleAuto: Boolean,
    val blocksJson: String,
    val plainText: String,
    val excerpt: String,
    val blockKinds: Int,
    val folderId: Long?,
    val source: String,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Int,
)

@Fts4
@Entity(tableName = "note_fts")
data class NoteFtsEntity(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val noteId: Long,
    val titleTokens: String,
    val tagTokens: String,
    val contentTokens: String,
)

@Entity(
    tableName = "folders",
    indices = [Index("parentId")],
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val parentId: Long?,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val normalizedName: String,
    val createdAt: Long,
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["noteId", "tagId"],
    indices = [Index("tagId"), Index("noteId")],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class NoteTagEntity(
    val noteId: Long,
    val tagId: Long,
    val origin: String,
    val createdAt: Long,
)

@Entity(
    tableName = "media_assets",
    indices = [Index("noteId"), Index("blockId")],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class MediaAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val noteId: Long,
    val blockId: String,
    val kind: String,
    val relativePath: String,
    val mime: String,
    val bytes: Long,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val originalName: String,
    val sha256: String,
    val createdAt: Long,
)

@Entity(
    tableName = "note_revisions",
    indices = [Index("noteId")],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class NoteRevisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val noteId: Long,
    val title: String,
    val blocksJson: String,
    val reason: String,
    val createdAt: Long,
)

@Entity(tableName = "ai_operations", indices = [Index("createdAt"), Index("type")])
data class AiOperationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val status: String,
    val noteIdsJson: String,
    val beforeJson: String,
    val afterJson: String,
    val summary: String,
    val createdAt: Long,
    val appliedAt: Long?,
    val undoneAt: Long?,
)

@Entity(tableName = "pomodoro_presets")
data class PomodoroPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val roundsBeforeLongBreak: Int,
    val autoStartBreaks: Boolean,
    val autoStartFocus: Boolean,
    val chime: Boolean,
    val vibration: Boolean,
    val builtIn: Boolean,
    val sortOrder: Int,
)

@Entity(tableName = "scenes")
data class SceneEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val builtIn: Boolean,
    val assetPath: String?,
    val manifestJson: String?,
    val configJson: String,
    val thumbnailPath: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Snapshot used to undo an organize operation without touching later content edits. */
@kotlinx.serialization.Serializable
data class OrganizeUndoSnapshot(
    val noteId: Long,
    val folderId: Long?,
    val tags: List<UndoTagRef>,
)

@kotlinx.serialization.Serializable
data class UndoTagRef(val tagId: Long, val origin: String)

@kotlinx.serialization.Serializable
data class OrganizeUndoPayload(
    val notes: List<OrganizeUndoSnapshot>,
    val createdFolderIds: List<Long> = emptyList(),
    val createdTagIds: List<Long> = emptyList(),
)
