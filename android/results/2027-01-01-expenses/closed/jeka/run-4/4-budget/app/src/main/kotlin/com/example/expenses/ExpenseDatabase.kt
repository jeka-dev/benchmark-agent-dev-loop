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
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: BigDecimal,
)

@Dao
interface ExpenseDao {

    /** The newest first. */
    @Query("SELECT * FROM expense ORDER BY id DESC")
    fun observeAll(): Flow<List<Expense>>

    @Insert
    suspend fun insert(expense: Expense)

    @Query("SELECT amount FROM expense")
    suspend fun amounts(): List<BigDecimal>

    /** In a transaction, so that each expense knows the total it changes. */
    @Transaction
    suspend fun add(expense: Expense): TotalChange {
        val before = total(amounts())
        insert(expense)
        return TotalChange(before, before + expense.amount)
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

    companion object {

        @Volatile
        private var instance: ExpenseDatabase? = null

        fun get(context: Context): ExpenseDatabase = instance ?: synchronized(this) {
            instance ?: open(context).also { instance = it }
        }

        fun open(context: Context): ExpenseDatabase =
            Room.databaseBuilder(context.applicationContext, ExpenseDatabase::class.java, "expenses.db")
                // Syncs each change to the disk: the default, WAL, can lose the last ones if the device stops abruptly
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()
    }
}
