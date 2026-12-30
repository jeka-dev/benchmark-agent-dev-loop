package com.example.bookmarks

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmark")
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
)

@Dao
interface BookmarkDao {

    /** The newest first. See [visibleBookmarks] for the order on the screen. */
    @Query("SELECT * FROM bookmark ORDER BY id DESC")
    fun observeAll(): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmark ORDER BY id DESC")
    suspend fun getAll(): List<Bookmark>

    /** Adds the bookmark, or replaces those that have the same address. The new id makes it the newest one. */
    @Transaction
    suspend fun save(valid: ValidBookmark) {
        val sameAddress = getAll().filter { isSameAddress(it.address, valid.address) }
        sameAddress.forEach { delete(it.id) }
        insert(mergeBookmark(valid, sameAddress))
    }

    /** Brings a deleted bookmark back, with its former id, hence at the same place in the list. */
    @Transaction
    suspend fun restore(deletion: Deletion) {
        if (deletion.savedAgain) {
            getAll().filter { isSameAddress(it.address, deletion.bookmark.address) }.forEach { delete(it.id) }
        }
        insert(deletion.bookmark)
    }

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM bookmark")
    suspend fun deleteAll()
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
}

/** Version 1.1.0 of the application adds the favorites. The bookmarks saved before are ordinary ones. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }
}
