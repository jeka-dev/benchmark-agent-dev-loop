package com.example.expenses

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal

/** Keeps the expenses in SQLite. Amounts are stored as text, so that they stay exact. */
class SqliteExpenseStore(context: Context, databaseName: String = "expenses.db") :
    SQLiteOpenHelper(context, databaseName, null, 1), ExpenseStore {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE expense (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "label TEXT NOT NULL, " +
                "amount TEXT NOT NULL)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("No migration from version $oldVersion to $newVersion")
    }

    override fun loadAll(): List<Expense> =
        readableDatabase.rawQuery("SELECT id, label, amount FROM expense ORDER BY id DESC", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Expense(cursor.getLong(0), cursor.getString(1), BigDecimal(cursor.getString(2))))
                }
            }
        }

    override fun insert(expense: NewExpense): Expense {
        val values = ContentValues().apply {
            put("label", expense.label)
            put("amount", expense.amount.toPlainString())
        }
        val id = writableDatabase.insertOrThrow("expense", null, values)
        return Expense(id, expense.label, expense.amount)
    }

    override fun delete(id: Long) {
        writableDatabase.delete("expense", "id = ?", arrayOf(id.toString()))
    }
}
