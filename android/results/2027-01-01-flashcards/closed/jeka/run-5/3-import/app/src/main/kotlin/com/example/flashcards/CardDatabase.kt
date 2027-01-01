package com.example.flashcards

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    @Query("SELECT * FROM card ORDER BY id")
    fun observeAll(): Flow<List<Card>>

    @Insert
    suspend fun insert(card: Card)

    @Query("DELETE FROM card WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertAll(cards: List<Card>)

    @Query("SELECT question FROM card")
    suspend fun questions(): List<String>

    /** Adds the cards of this text, and returns how many. */
    @Transaction
    suspend fun importText(text: String): Int {
        val cards = newCardsFromText(text, questions())
        insertAll(cards)
        return cards.size
    }
}

@Database(entities = [Card::class], version = 1, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao

    companion object {

        @Volatile
        private var instance: CardDatabase? = null

        fun get(context: Context): CardDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                CardDatabase::class.java,
                "cards.db",
            ).build().also { instance = it }
        }
    }
}
