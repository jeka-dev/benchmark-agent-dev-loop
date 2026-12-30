package com.example.expenses

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.core.Money
import java.math.BigInteger

/** Keeps the expenses in a SQLite database. Each change is committed before the call returns. */
class SqliteExpenseStore(context: Context, name: String = "expenses.db") :
    SQLiteOpenHelper(context, name, null, 1), ExpenseStore {

    override fun onCreate(db: SQLiteDatabase) {
        // The cents are a text because they are unbounded, unlike a SQLite integer.
        // AUTOINCREMENT never reuses an id, so the order of the ids is the order of creation.
        db.execSQL(
            """
            CREATE TABLE expense (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                label TEXT NOT NULL,
                cents TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun load(): List<Expense> =
        readableDatabase.rawQuery("SELECT id, label, cents FROM expense ORDER BY id DESC", null).use {
            buildList {
                while (it.moveToNext()) {
                    add(Expense(it.getLong(0), it.getString(1), Money(BigInteger(it.getString(2)))))
                }
            }
        }

    override fun insert(label: String, amount: Money): Expense {
        val values = ContentValues().apply {
            put("label", label)
            put("cents", amount.cents.toString())
        }
        return Expense(writableDatabase.insertOrThrow("expense", null, values), label, amount)
    }

    override fun delete(id: Long) {
        writableDatabase.delete("expense", "id = ?", arrayOf(id.toString()))
    }
}
