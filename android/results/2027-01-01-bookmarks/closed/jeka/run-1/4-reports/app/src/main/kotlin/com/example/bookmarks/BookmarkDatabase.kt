package com.example.bookmarks

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** The ids always increase, so they also give the order of creation. */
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

    /** Replaces the bookmark with the same address, if any. The new id makes it the newest one. */
    @Transaction
    suspend fun save(draft: Draft) {
        val key = addressKey(draft.address)
        val same = list().filter { addressKey(it.address) == key }
        same.forEach { delete(it.id) }
        insert(bookmarkToSave(draft, same))
    }

    /** Deletes a bookmark, and returns what is needed to restore it, or `null` if it was already deleted. */
    @Transaction
    suspend fun remove(id: Long): Deletion? {
        val current = list()
        val bookmark = current.find { it.id == id } ?: return null
        delete(id)
        return Deletion(bookmark, lastId = current.maxOf { it.id })
    }

    /** The bookmark gets its former id back, hence its place in the list. */
    @Transaction
    suspend fun restore(deletion: Deletion) = insert(bookmarkToRestore(deletion, list()))

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Version 1 had no favorites. */
private val migration1To2 = object : Migration(1, 2) {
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
                context.applicationContext, BookmarkDatabase::class.java, "bookmarks.db",
            ).addMigrations(migration1To2).build().also { instance = it }
        }
    }
}
