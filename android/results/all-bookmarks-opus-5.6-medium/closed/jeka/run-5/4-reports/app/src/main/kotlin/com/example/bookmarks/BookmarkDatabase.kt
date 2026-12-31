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

@Entity(tableName = "bookmark")
data class Bookmark(
    val title: String,
    val address: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "favorite", defaultValue = "0") val isFavorite: Boolean = false,
)

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM bookmark")
    fun all(): Flow<List<Bookmark>>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE bookmark SET favorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    /** Puts a deleted bookmark back. Its id, which it keeps, gives its place in the list. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(bookmark: Bookmark)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM bookmark")
    suspend fun current(): List<Bookmark>

    /** Adds the bookmark, in place of those that have the same address. Its new id makes it the newest one. */
    @Transaction
    suspend fun save(draft: Draft) {
        val replaced = current().filter { isSameAddress(it.address, draft.address) }
        replaced.forEach { delete(it.id) }
        insert(bookmarkReplacing(replaced, draft))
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
                context.applicationContext, BookmarkDatabase::class.java, "bookmarks.db"
            ).addMigrations(ADD_FAVORITE).build().also { instance = it }
        }
    }
}

/** From the version 1.0.0 of the application, which had no favorites. */
private val ADD_FAVORITE = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }
}
