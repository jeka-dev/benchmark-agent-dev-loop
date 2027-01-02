package com.example.flashcards

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "card")
data class Card(
    /** Increases with each card added, so it also gives the order of the list. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
)

@Dao
interface CardDao {

    @Query("SELECT * FROM card ORDER BY id")
    fun observeAll(): Flow<List<Card>>

    @Insert
    suspend fun insert(card: Card)

    @Insert
    suspend fun insertAll(cards: List<Card>)

    @Query("SELECT question FROM card")
    suspend fun questions(): List<String>

    /** Adds the cards of a shared text, and returns how many were added. */
    @Transaction
    suspend fun importText(text: String): Int {
        val cards = parseCards(text, questions())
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
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                CardDatabase::class.java,
                "flashcards.db",
            ).build().also { instance = it }
        }
    }
}
