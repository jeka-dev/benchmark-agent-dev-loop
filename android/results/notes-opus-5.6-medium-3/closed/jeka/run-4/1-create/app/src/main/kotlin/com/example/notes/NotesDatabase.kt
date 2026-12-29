package com.example.notes

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Note::class], version = 1, exportSchema = false)
abstract class NotesDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        private const val FILE_NAME = "notes.db"

        @Volatile
        private var instance: NotesDatabase? = null

        /** The single instance of the process. */
        fun get(context: Context): NotesDatabase = instance ?: synchronized(this) {
            instance ?: open(context).also { instance = it }
        }

        /** Opens the file of the application. Prefer [get], outside of the tests. */
        fun open(context: Context): NotesDatabase =
            Room.databaseBuilder(context.applicationContext, NotesDatabase::class.java, FILE_NAME).build()
    }
}
