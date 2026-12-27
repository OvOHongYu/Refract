package com.refract.study.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        NoteEntity::class,
        NoteFtsEntity::class,
        FolderEntity::class,
        TagEntity::class,
        NoteTagEntity::class,
        MediaAssetEntity::class,
        NoteRevisionEntity::class,
        AiOperationEntity::class,
        PomodoroPresetEntity::class,
        SceneEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class RefractDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun ftsDao(): FtsDao
    abstract fun folderDao(): FolderDao
    abstract fun tagDao(): TagDao
    abstract fun noteTagDao(): NoteTagDao
    abstract fun mediaAssetDao(): MediaAssetDao
    abstract fun revisionDao(): RevisionDao
    abstract fun aiOperationDao(): AiOperationDao
    abstract fun pomodoroDao(): PomodoroDao

    companion object {
        fun build(context: Context): RefractDatabase =
            Room.databaseBuilder(context, RefractDatabase::class.java, "refract.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
