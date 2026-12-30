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
    fun all(): List<Bookmark>

    /** The new id, greater than all the former ones, makes the bookmark the newest. */
    @Transaction
    fun save(draft: Draft) {
        val sameAddress = all().filter { isSameAddress(it.address, draft.address) }
        sameAddress.forEach { delete(it.id) }
        insert(bookmarkToSave(draft, sameAddress))
    }

    /** The bookmark keeps its id, thus its place. */
    @Transaction
    fun restore(deletion: Deletion) {
        replacedByUndo(deletion, all()).forEach { delete(it.id) }
        insert(deletion.bookmark)
    }

    @Insert
    fun insert(bookmark: Bookmark)

    @Query("UPDATE bookmark SET favorite = :favorite WHERE id = :id")
    fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM bookmark WHERE id = :id")
    fun delete(id: Long)
}

@Database(entities = [Bookmark::class], version = 2, exportSchema = false)
abstract class BookmarkDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
}

/** Version 1 had no favorites. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bookmark ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
    }
}
