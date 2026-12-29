package com.example.expenses

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "expense")
data class Expense(
    /** Increases with each expense, so it also gives their order. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: BigDecimal,
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expense ORDER BY id DESC")
    fun newestFirst(): Flow<List<Expense>>

    @Insert
    suspend fun insert(expense: Expense)

    @Query("SELECT amount FROM expense")
    suspend fun amounts(): List<BigDecimal>

    /** Adds the expense, and returns the total with it. In a transaction, so that no other change comes in between. */
    @Transaction
    suspend fun add(expense: Expense): BigDecimal {
        insert(expense)
        return totalOf(amounts())
    }

    @Query("DELETE FROM expense WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Stores amounts as text, which keeps them exact. */
class AmountConverter {
    @TypeConverter
    fun toText(amount: BigDecimal): String = amount.toPlainString()

    @TypeConverter
    fun toAmount(text: String): BigDecimal = BigDecimal(text)
}

@Database(entities = [Expense::class], version = 1, exportSchema = false)
@TypeConverters(AmountConverter::class)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun expenses(): ExpenseDao

    companion object {
        @Volatile
        private var instance: ExpenseDatabase? = null

        /** The only instance of the process. */
        fun get(context: Context): ExpenseDatabase = instance ?: synchronized(this) {
            instance ?: open(context).also { instance = it }
        }

        fun open(context: Context): ExpenseDatabase =
            Room.databaseBuilder(context.applicationContext, ExpenseDatabase::class.java, "expenses.db").build()
    }
}
