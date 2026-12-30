package com.example.bookmarks

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** The ids are increasing, and never used twice: they give the order of the bookmarks. */
@Entity
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM Bookmark ORDER BY id DESC")
    fun newestFirst(): Flow<List<Bookmark>>

    @Insert
    fun insert(bookmark: Bookmark)

    @Query("DELETE FROM Bookmark WHERE id = :id")
    fun delete(id: Long)
}

@Database(entities = [Bookmark::class], version = 1, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
}
