package com.example.notes

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Note::class], version = 2, exportSchema = false)
abstract class NotesDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        private const val FILE_NAME = "notes.db"

        /** Version 1.1.0 of the application: notes can be pinned. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) =
                db.execSQL("ALTER TABLE notes ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
        }

        @Volatile
        private var instance: NotesDatabase? = null

        /** The single instance of the process. */
        fun get(context: Context): NotesDatabase = instance ?: synchronized(this) {
            instance ?: open(context).also { instance = it }
        }

        /** Opens the file of the application. Prefer [get], outside of the tests. */
        fun open(context: Context): NotesDatabase =
            Room.databaseBuilder(context.applicationContext, NotesDatabase::class.java, FILE_NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
