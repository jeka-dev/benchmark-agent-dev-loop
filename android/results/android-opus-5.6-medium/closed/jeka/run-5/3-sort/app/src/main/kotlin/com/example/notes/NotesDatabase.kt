package com.example.notes

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Installed applications hold notes: each new version of the schema needs a migration. */
@Database(entities = [Note::class], version = 2, exportSchema = false)
abstract class NotesDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        const val FILE_NAME = "notes.db"

        private val ADD_PINNED = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) =
                db.execSQL("ALTER TABLE notes ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
        }

        fun open(context: Context): NotesDatabase =
            Room.databaseBuilder(context, NotesDatabase::class.java, FILE_NAME)
                .addMigrations(ADD_PINNED)
                .build()
    }
}
