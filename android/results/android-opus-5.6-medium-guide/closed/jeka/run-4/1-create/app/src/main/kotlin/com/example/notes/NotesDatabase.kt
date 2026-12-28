package com.example.notes

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Ids are never reused, so that they give the order in which the notes were added. */
@Entity(tableName = "note")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
)

@Dao
interface NoteDao {

    @Query("SELECT * FROM note ORDER BY id DESC")
    fun newestFirst(): Flow<List<Note>>

    @Insert
    suspend fun insert(note: Note)

    @Query("DELETE FROM note WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Note::class], version = 1, exportSchema = false)
abstract class NotesDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        const val FILE_NAME = "notes.db"

        fun open(context: Context): NotesDatabase =
            Room.databaseBuilder(context, NotesDatabase::class.java, FILE_NAME).build()
    }
}
