package com.example.flashcards

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    /** The cards, in the order they were added. */
    @Query("SELECT * FROM Card ORDER BY id")
    fun all(): Flow<List<Card>>

    @Query("SELECT * FROM Card")
    suspend fun current(): List<Card>

    @Insert
    suspend fun insert(card: Card)

    @Insert
    suspend fun insertAll(cards: List<Card>)

    /** Adds the cards of a shared text, and returns how many. */
    @Transaction
    suspend fun importCards(text: String): Int {
        val cards = parseCards(text, current())
        insertAll(cards)
        return cards.size
    }

    @Delete
    suspend fun delete(card: Card)
}

@Database(entities = [Card::class], version = 1, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao

    companion object {
        @Volatile
        private var instance: CardDatabase? = null

        fun get(context: Context): CardDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, CardDatabase::class.java, "cards.db")
                .build()
                .also { instance = it }
        }

        /** Null to go back to the database of the device. */
        @VisibleForTesting
        fun replaceForTest(database: CardDatabase?) {
            instance = database
        }
    }
}
