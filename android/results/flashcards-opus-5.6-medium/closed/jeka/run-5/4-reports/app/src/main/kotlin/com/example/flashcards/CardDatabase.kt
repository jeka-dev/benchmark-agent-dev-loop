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
    @Query("SELECT * FROM card ORDER BY id")
    fun observeAll(): Flow<List<Card>>

    @Insert
    suspend fun insert(card: Card)

    @Delete
    suspend fun delete(card: Card)

    @Insert
    suspend fun insertAll(cards: List<Card>)

    @Query("SELECT question FROM card")
    suspend fun questions(): List<String>

    /** Adds the cards of a shared text, and returns how many. */
    @Transaction
    suspend fun importText(text: String): Int {
        val cards = parseSharedCards(text, questions())
        insertAll(cards)
        return cards.size
    }
}

@Database(entities = [Card::class], version = 1, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
}
