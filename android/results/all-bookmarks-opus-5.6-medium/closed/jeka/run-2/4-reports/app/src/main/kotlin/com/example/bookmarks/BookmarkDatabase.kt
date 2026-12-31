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
    suspend fun list(): List<Bookmark>

    @Insert
    suspend fun insert(bookmark: Bookmark): Long

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)

    /** Adds the bookmark, or replaces the one that has the same address. Returns its id. */
    @Transaction
    suspend fun save(bookmark: ValidBookmark): Long {
        val sameAddress = list().filter { isSameAddress(it.address, bookmark.address) }
        sameAddress.forEach { delete(it.id) }
        return insert(replacementOf(sameAddress, bookmark))
    }

    /** Deletes the bookmark, and returns what [undoDelete] needs, or null if it was already deleted. */
    @Transaction
    suspend fun deleteWithUndo(id: Long): DeletedBookmark? {
        val all = list()
        val bookmark = all.find { it.id == id } ?: return null
        delete(id)
        return DeletedBookmark(bookmark, newestId = all.maxOf { it.id })
    }

    /** Brings the bookmark back with its id, thus at the same place in the list. */
    @Transaction
    suspend fun undoDelete(deleted: DeletedBookmark) {
        replacedByUndo(deleted, list()).forEach { delete(it.id) }
        insert(deleted.bookmark)
    }
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {

    abstract fun bookmarks(): BookmarkDao

    companion object {

        private val ADD_FAVORITE = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: BookmarkDatabase? = null

        fun get(context: Context): BookmarkDatabase = instance ?: synchronized(this) {
            instance ?: Room
                .databaseBuilder(context.applicationContext, BookmarkDatabase::class.java, "bookmarks.db")
                .addMigrations(ADD_FAVORITE)
                .build()
                .also { instance = it }
        }
    }
}
