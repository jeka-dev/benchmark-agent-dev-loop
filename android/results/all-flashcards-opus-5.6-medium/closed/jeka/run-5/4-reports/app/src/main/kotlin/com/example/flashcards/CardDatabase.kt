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

    /** The cards, in the order they were added. */
    @Query("SELECT * FROM card ORDER BY id")
    fun observeAll(): Flow<List<Card>>

    @Insert
    suspend fun insert(card: Card)

    @Query("DELETE FROM card WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT question FROM card")
    suspend fun questions(): List<String>

    @Insert
    suspend fun insertAll(cards: List<Card>)

    /** Adds the cards of a shared text, and returns how many. */
    @Transaction
    suspend fun importText(text: String): Int {
        val cards = cardsToImport(text, questions())
        insertAll(cards)
        return cards.size
    }
}

@Database(entities = [Card::class], version = 1, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
}
