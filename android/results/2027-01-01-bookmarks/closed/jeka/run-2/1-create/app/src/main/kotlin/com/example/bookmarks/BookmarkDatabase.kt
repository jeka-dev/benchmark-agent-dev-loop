package com.example.bookmarks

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
    suspend fun insert(bookmark: Bookmark)

    @Query("DELETE FROM Bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Bookmark::class], version = 1, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {

    abstract fun bookmarks(): BookmarkDao

    companion object {
        @Volatile
        private var instance: BookmarkDatabase? = null

        fun get(context: Context): BookmarkDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                BookmarkDatabase::class.java,
                "bookmarks.db",
            ).build().also { instance = it }
        }
    }
}
