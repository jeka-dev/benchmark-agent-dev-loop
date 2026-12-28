package com.example.notes

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity
data class Note(@PrimaryKey(autoGenerate = true) val id: Long = 0, val text: String, val pinned: Boolean = false)

@Dao
interface NoteDao {
    @Query("SELECT * FROM Note")
    fun all(): Flow<List<Note>>

    @Insert
    suspend fun insert(note: Note)

    @Update
    suspend fun update(note: Note)

    @Delete
    suspend fun delete(note: Note)
}

@Database(entities = [Note::class], version = 1, exportSchema = false)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao
}

fun noteOf(text: String): Note? = text.trim().takeIf { it.isNotEmpty() }?.let { Note(text = it) }

fun ordered(notes: List<Note>, alphabetical: Boolean): List<Note> {
    val order = if (alphabetical) compareBy<Note> { it.text.lowercase() } else compareByDescending { it.id }
    return notes.sortedWith(compareByDescending<Note> { it.pinned }.then(order))
}
