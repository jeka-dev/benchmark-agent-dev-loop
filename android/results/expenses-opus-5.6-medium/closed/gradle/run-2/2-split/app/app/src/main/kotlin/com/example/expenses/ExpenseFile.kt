package com.example.expenses

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Keeps the expenses in [file], in the order of the list. */
class ExpenseFile(private val file: File) {

    fun read(): List<Expense> {
        if (!file.exists()) return emptyList()
        return DataInputStream(file.inputStream().buffered()).use { input ->
            val version = input.readInt()
            check(version == VERSION) { "Unknown version of the expenses file: $version" }
            List(input.readInt()) {
                Expense(input.readLong(), input.readText(), BigDecimal(input.readText()))
            }
        }
    }

    /** Writes a new file, then renames it, so that a crash never leaves a partial file. */
    fun write(expenses: List<Expense>) {
        val temporary = File(file.path + ".tmp")
        FileOutputStream(temporary).use { stream ->
            val output = DataOutputStream(stream.buffered())
            output.writeInt(VERSION)
            output.writeInt(expenses.size)
            for (expense in expenses) {
                output.writeLong(expense.id)
                output.writeText(expense.label)
                output.writeText(expense.amount.toPlainString())
            }
            output.flush()
            stream.fd.sync()
        }
        Files.move(
            temporary.toPath(),
            file.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    // Not writeUTF, which is limited to 64 KB.
    private fun DataOutputStream.writeText(text: String) {
        val bytes = text.toByteArray()
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readText(): String {
        val bytes = ByteArray(readInt())
        readFully(bytes)
        return String(bytes)
    }

    private companion object {
        const val VERSION = 1
    }
}
