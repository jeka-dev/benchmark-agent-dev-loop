package com.example.bookmarks

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmark")
data class Bookmark(
    /** Increases with each bookmark, hence gives their order. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
)

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM bookmark ORDER BY id DESC")
    fun newestFirst(): Flow<List<Bookmark>>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Bookmark::class], version = 1, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
}
