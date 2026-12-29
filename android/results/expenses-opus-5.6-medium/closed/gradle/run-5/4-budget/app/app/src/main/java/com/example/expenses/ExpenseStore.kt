package com.example.expenses

import com.example.core.parseAmount
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Keeps the expenses in [file], one per line: id, amount and escaped label, separated by tabs. */
class ExpenseStore(private val file: File) {

    /** The saved expenses. An unreadable file is set aside, rather than overwritten by the next save. */
    fun load(): List<Expense> {
        if (!file.exists()) return emptyList()
        return try {
            file.readText().split('\n').filter { it.isNotEmpty() }.map(::decode)
        } catch (_: IllegalArgumentException) {
            Files.move(file.toPath(), sibling("corrupt").toPath(), REPLACE_EXISTING)
            emptyList()
        }
    }

    /** Replaces the file in one step, so that an interrupted save leaves the previous one intact. */
    @Throws(IOException::class)
    fun save(expenses: List<Expense>) {
        val temporary = sibling("tmp")
        FileOutputStream(temporary).use { output ->
            output.write(expenses.joinToString("") { encode(it) + "\n" }.toByteArray())
            output.fd.sync()
        }
        Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun sibling(extension: String) = File(file.path + "." + extension)

    private fun encode(expense: Expense): String {
        val label = expense.label.replace("\\", "\\\\").replace("\n", "\\n")
        return "${expense.id}\t${expense.amount.toPlainString()}\t$label"
    }

    private fun decode(line: String): Expense {
        val fields = line.split('\t', limit = 3)
        require(fields.size == 3) { "Malformed expense" }
        val amount = requireNotNull(parseAmount(fields[1])) { "Malformed amount" }
        val label = fields[2].replace(ESCAPE) { if (it.value == "\\n") "\n" else "\\" }
        return Expense(fields[0].toLong(), label, amount)
    }

    private companion object {
        val ESCAPE = Regex("\\\\[\\\\n]")
    }
}
