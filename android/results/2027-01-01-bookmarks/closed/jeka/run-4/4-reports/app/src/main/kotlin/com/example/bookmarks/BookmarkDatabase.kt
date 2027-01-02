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
    /** Increases with each bookmark, hence gives their order. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
)

@Dao
interface BookmarkDao {

    /** Saves a valid draft, in place of the bookmarks that have the same address. The result is the newest bookmark. */
    @Transaction
    suspend fun save(draft: BookmarkDraft) {
        val replaced = read().filter { isSameAddress(it.address, draft.address) }
        replaced.forEach { delete(it.id) }
        insert(draft.toBookmark(replaced))
    }

    /** Brings a deleted bookmark back, with its id, hence at the same place. */
    @Transaction
    suspend fun undo(deletion: Deletion) {
        read().filter(deletion::replacesWhenUndone).forEach { delete(it.id) }
        insert(deletion.bookmark)
    }

    /** In no particular order. */
    @Query("SELECT * FROM bookmark")
    fun all(): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmark")
    suspend fun read(): List<Bookmark>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
}

/** From the version 1.0.0 of the application, which had no favorites. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }
}
