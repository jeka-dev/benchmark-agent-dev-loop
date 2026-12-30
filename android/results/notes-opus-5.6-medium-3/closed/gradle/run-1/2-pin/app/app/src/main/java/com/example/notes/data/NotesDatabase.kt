package com.example.notes.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Note::class],
    version = 2,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // Adds Note.pinned.
    ],
)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        fun open(context: Context, name: String = "notes.db"): NotesDatabase =
            Room.databaseBuilder(context, NotesDatabase::class.java, name).build()
    }
}
