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
    suspend fun allNow(): List<Bookmark>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    /** Adds the bookmark, in place of those with the same address. Its new id makes it the newest. */
    @Transaction
    suspend fun save(bookmark: Bookmark) {
        val former = allNow().filter { isSameAddress(it.address, bookmark.address) }
        former.forEach { delete(it.id) }
        insert(bookmark.replacing(former))
    }

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM bookmark WHERE id = :id")
    suspend fun find(id: Long): Bookmark?

    /** Deletes a bookmark, and returns it as it was, or `null` when it was already deleted. */
    @Transaction
    suspend fun take(id: Long): Bookmark? = find(id)?.also { delete(id) }

    /**
     * Brings a deleted bookmark back. Its id is the former one, so its place in the list is too.
     * It replaces the bookmark saved with the same address in the meantime, if any.
     */
    @Transaction
    suspend fun restore(bookmark: Bookmark) {
        allNow().filter { isSameAddress(it.address, bookmark.address) }.forEach { delete(it.id) }
        insert(bookmark)
    }
}

/** Version 1.1.0 of the application adds the favorites. */
private val ADD_FAVORITE = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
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
            ).addMigrations(ADD_FAVORITE).build().also { instance = it }
        }
    }
}
