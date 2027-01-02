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

    @Query("SELECT * FROM Bookmark ORDER BY id DESC")
    suspend fun allNewestFirst(): List<Bookmark>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE Bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM Bookmark WHERE id = :id")
    suspend fun delete(id: Long)

    /** Saves an address once. What it replaces is inserted again, which makes it the newest one. */
    @Transaction
    suspend fun save(bookmark: Bookmark) {
        val replaced = allNewestFirst().filter { isSameAddress(it.address, bookmark.address) }
        replaced.forEach { delete(it.id) }
        insert(bookmarkReplacing(replaced, bookmark))
    }

    /** The bookmark comes back with its id, hence at the same place. */
    @Transaction
    suspend fun undo(deletion: Deletion) {
        replacedByUndo(deletion, allNewestFirst()).forEach { delete(it.id) }
        insert(deletion.bookmark)
    }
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
