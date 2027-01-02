package com.example.flashcards

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    /** The cards in the order they were added. */
    @Query("SELECT * FROM cards ORDER BY id")
    fun observeAll(): Flow<List<Card>>

    @Insert
    suspend fun insert(card: Card)

    @Insert
    suspend fun insertAll(cards: List<Card>)

    @Query("SELECT * FROM cards ORDER BY id")
    suspend fun getAll(): List<Card>

    /** Adds the cards of a shared text, and returns how many. */
    @Transaction
    suspend fun importText(text: String): Int {
        val cards = cardsToImport(text, getAll())
        insertAll(cards)
        return cards.size
    }

    @Delete
    suspend fun delete(card: Card)
}

@Database(entities = [Card::class], version = 1, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
}
