package com.example.flashcards

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    /** All the cards, in the order they were added. */
    @Query("SELECT * FROM card ORDER BY id")
    fun observeAll(): Flow<List<Card>>

    @Insert
    suspend fun insert(card: Card)

    @Query("DELETE FROM card WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Card::class], version = 1, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
}
