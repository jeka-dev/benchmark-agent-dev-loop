package com.example.expenses

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expense ORDER BY id DESC")
    fun newestFirst(): Flow<List<Expense>>

    @Insert
    suspend fun insert(expense: Expense)

    @Query("SELECT * FROM expense")
    suspend fun all(): List<Expense>

    /** Inserts [expense], and returns how it changes the total. */
    @Transaction
    suspend fun add(expense: Expense): TotalChange {
        val before = all().total()
        insert(expense)
        return TotalChange(before, before + expense.amount)
    }

    @Query("DELETE FROM expense WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Stores the amounts as text, to keep them exact. */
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
        fun open(context: Context): ExpenseDatabase =
            Room.databaseBuilder(context, ExpenseDatabase::class.java, "expenses.db").build()
    }
}
