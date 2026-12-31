package com.example.expenses

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "expense")
data class Expense(
    /** Always increasing: gives the order of creation. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: BigDecimal,
)

data class Totals(val before: BigDecimal, val after: BigDecimal)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expense ORDER BY id DESC")
    fun observeNewestFirst(): Flow<List<Expense>>

    @Insert
    suspend fun insert(expense: Expense)

    @Query("SELECT * FROM expense")
    suspend fun getAll(): List<Expense>

    /** Inserts the expense, and returns the total before and after it. */
    @Transaction
    suspend fun insertAndGetTotals(expense: Expense): Totals {
        val before = totalOf(getAll())
        insert(expense)
        return Totals(before, before + expense.amount)
    }

    @Query("DELETE FROM expense WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Amounts are stored as text, to stay exact. */
class AmountConverter {
    @TypeConverter
    fun toText(amount: BigDecimal): String = amount.toPlainString()

    @TypeConverter
    fun toAmount(text: String): BigDecimal = BigDecimal(text)
}

@Database(entities = [Expense::class], version = 1, exportSchema = false)
@TypeConverters(AmountConverter::class)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
}
