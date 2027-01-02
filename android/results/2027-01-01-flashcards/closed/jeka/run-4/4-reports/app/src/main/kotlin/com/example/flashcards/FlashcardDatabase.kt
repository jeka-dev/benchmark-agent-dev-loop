package com.example.flashcards

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FlashcardDao {

    @Query("SELECT * FROM flashcards ORDER BY id")
    fun observeAll(): Flow<List<Flashcard>>

    @Insert
    suspend fun insert(card: Flashcard)

    @Insert
    suspend fun insertAll(cards: List<Flashcard>)

    @Query("SELECT question FROM flashcards")
    suspend fun questions(): List<String>

    /** Adds the cards of a shared text, and returns how many. */
    @Transaction
    suspend fun importText(text: String): Int {
        val cards = cardsToImport(text, questions())
        insertAll(cards)
        return cards.size
    }

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Flashcard::class], version = 1, exportSchema = false)
abstract class FlashcardDatabase : RoomDatabase() {

    abstract fun flashcardDao(): FlashcardDao

    companion object {
        @Volatile
        private var instance: FlashcardDatabase? = null

        /** Makes the application use [database], or its own one again if `null`. */
        @VisibleForTesting
        fun replaceForTest(database: FlashcardDatabase?) {
            instance = database
        }

        fun get(context: Context): FlashcardDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                FlashcardDatabase::class.java,
                "flashcards.db",
            ).build().also { instance = it }
        }
    }
}
