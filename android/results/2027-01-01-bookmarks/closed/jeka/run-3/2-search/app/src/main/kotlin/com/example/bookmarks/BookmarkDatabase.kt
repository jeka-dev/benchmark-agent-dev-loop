package com.example.bookmarks

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
)

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM Bookmark ORDER BY id DESC")
    fun newestFirst(): Flow<List<Bookmark>>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE Bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM Bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
}

/** Version 2 adds the favorites. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }
}
