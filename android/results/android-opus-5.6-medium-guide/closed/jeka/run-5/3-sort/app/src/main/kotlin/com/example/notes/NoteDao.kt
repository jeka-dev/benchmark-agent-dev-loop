package com.example.notes

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    /** The pinned notes, then the others, the newest first in each group. */
    @Query("SELECT * FROM note ORDER BY pinned DESC, id DESC")
    fun pinnedThenNewestFirst(): Flow<List<Note>>

    @Insert
    suspend fun insert(note: Note)

    @Query("UPDATE note SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM note WHERE id = :id")
    suspend fun delete(id: Long)
}
