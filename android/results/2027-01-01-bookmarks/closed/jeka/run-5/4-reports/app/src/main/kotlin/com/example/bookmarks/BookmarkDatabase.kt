package com.example.bookmarks

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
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

    @Query("SELECT * FROM bookmark")
    fun all(): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmark")
    suspend fun current(): List<Bookmark>

    /**
     * Saves the address once. The bookmark that had it is replaced by one with a new id, hence the newest.
     * They can be several: the versions before 1.2.0 accepted the same address many times.
     */
    @Transaction
    suspend fun save(draft: Draft) {
        val same = current().filter { isSameAddress(it.address, draft.address) }
        same.forEach { delete(it.id) }
        insert(bookmarkToSave(draft, same))
    }

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long): Int

    /** Deletes the bookmark, and returns what [restore] needs, or null if it was already deleted. */
    @Transaction
    suspend fun deleteForUndo(id: Long): DeletedBookmark? {
        val current = current()
        val bookmark = current.find { it.id == id } ?: return null
        delete(id)
        return DeletedBookmark(bookmark, newestId = current.maxOf { it.id })
    }

    /** Brings the bookmark back with its id, hence at the same place. */
    @Transaction
    suspend fun restore(deleted: DeletedBookmark) {
        replacedByRestored(deleted, current()).forEach { delete(it.id) }
        insert(deleted.bookmark)
    }
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {

    abstract fun bookmarks(): BookmarkDao

    companion object {
        @Volatile
        private var instance: BookmarkDatabase? = null

        /** From the version 1.0.0 of the application, which had no favorites. */
        private val ADD_FAVORITE = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): BookmarkDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, BookmarkDatabase::class.java, "bookmarks.db",
            ).addMigrations(ADD_FAVORITE).build().also { instance = it }
        }
    }
}
