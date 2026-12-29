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

/** The generated ids always increase, and are never reused: they give the order of creation. */
@Entity(tableName = "expense")
data class Expense(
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

    /** Returns the total, including this expense. No other write can happen in between. */
    @Transaction
    suspend fun insertAndGetTotal(expense: Expense): BigDecimal {
        insert(expense)
        return total(amounts())
    }

    @Query("DELETE FROM expense WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Amounts are stored as text, to stay exact. */
class AmountConverter {
    @TypeConverter
    fun toText(amount: BigDecimal): String = amount.toPlainString()

    @TypeConverter
    fun fromText(text: String): BigDecimal = BigDecimal(text)
}

@Database(entities = [Expense::class], version = 1, exportSchema = false)
@TypeConverters(AmountConverter::class)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun expenses(): ExpenseDao

    companion object {
        fun open(context: Context): ExpenseDatabase =
            Room.databaseBuilder(context, ExpenseDatabase::class.java, "expenses.db").build()
    }
}
