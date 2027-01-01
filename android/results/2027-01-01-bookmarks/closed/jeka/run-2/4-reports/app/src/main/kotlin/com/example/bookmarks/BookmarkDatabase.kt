package com.example.bookmarks

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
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

/** The [id] increases with each new bookmark. */
@Entity
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
)

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM Bookmark")
    fun all(): Flow<List<Bookmark>>

    /** Saves an address once: the new bookmark replaces the one that has the same address. */
    @Transaction
    suspend fun save(draft: BookmarkDraft) {
        val same = current().filter { isSameAddress(it.address, draft.address) }
        delete(same)
        insert(bookmarkToSave(draft, same))
    }

    /** Brings a deleted bookmark back, with its id, hence at the same place. */
    @Transaction
    suspend fun undo(deletion: Deletion) {
        delete(replacedByUndo(deletion, current()))
        insert(deletion.bookmark)
    }

    @Query("SELECT * FROM Bookmark")
    suspend fun current(): List<Bookmark>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE Bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Delete
    suspend fun delete(bookmarks: List<Bookmark>)
}

/** Version 2 adds the favorites. */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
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
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
