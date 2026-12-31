package com.example.flashcards

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM Card ORDER BY id")
    fun observeAll(): Flow<List<Card>>

    @Query("SELECT * FROM Card ORDER BY id")
    suspend fun getAll(): List<Card>

    @Insert
    suspend fun insert(card: Card)

    @Insert
    suspend fun insertAll(cards: List<Card>)

    @Query("DELETE FROM Card WHERE id = :id")
    suspend fun delete(id: Long)

    /** Adds the cards of this text, and returns how many. */
    @Transaction
    suspend fun importText(text: String): Int {
        val cards = cardsToImport(text, getAll())
        insertAll(cards)
        return cards.size
    }
}

@Database(entities = [Card::class], version = 1, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
}
