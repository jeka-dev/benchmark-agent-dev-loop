package com.example.expenses

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal

interface ExpenseStore {
    /** All the expenses, the newest first. */
    fun load(): List<Expense>

    fun add(expense: NewExpense): Expense

    fun delete(id: Long)
}

/** Keeps the amounts as text, so that they are never rounded. */
class SqliteExpenseStore(context: Context, fileName: String = "expenses.db") :
    SQLiteOpenHelper(context, fileName, null, 1), ExpenseStore {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE expense (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, label TEXT NOT NULL, amount TEXT NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun load(): List<Expense> =
        readableDatabase.rawQuery("SELECT id, label, amount FROM expense ORDER BY id DESC", null).use {
            buildList {
                while (it.moveToNext()) {
                    add(Expense(it.getLong(0), it.getString(1), BigDecimal(it.getString(2))))
                }
            }
        }

    override fun add(expense: NewExpense): Expense {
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
