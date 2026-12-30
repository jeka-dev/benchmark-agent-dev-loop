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
    @Query("SELECT * FROM bookmark ORDER BY id DESC")
    fun newestFirst(): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmark")
    suspend fun all(): List<Bookmark>

    /** Adds [bookmark] as the newest one, in place of those that have the same address. */
    @Transaction
    suspend fun save(bookmark: Bookmark) {
        val same = withSameAddress(bookmark, all())
        same.forEach { delete(it.id) }
        insert(replacementOf(same, bookmark))
    }

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("SELECT * FROM bookmark WHERE id = :id")
    suspend fun find(id: Long): Bookmark?

    /** Deletes a bookmark, and returns it as it was: inserting it again brings it back at the same place. */
    @Transaction
    suspend fun remove(id: Long): Bookmark? = find(id)?.also { delete(id) }

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
}

/** Version 1.1.0 of the application adds the favorites. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }
}
