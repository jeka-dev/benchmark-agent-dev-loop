package com.example.expenses

import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Keeps the expenses in a text file, one per line: id, amount and URL-encoded label. */
class ExpenseStore(private val file: File) {

    fun load(): List<Expense> {
        if (!file.exists()) return emptyList()
        return file.readLines().map { line ->
            val (id, amount, label) = line.split(' ', limit = 3)
            Expense(id.toLong(), URLDecoder.decode(label, "UTF-8"), BigDecimal(amount))
        }
    }

    /** Replaces the file in one step: a process killed meanwhile leaves the former content intact. */
    fun save(expenses: List<Expense>) {
        val content = expenses.joinToString("") {
            "${it.id} ${it.amount.toPlainString()} ${URLEncoder.encode(it.label, "UTF-8")}\n"
        }
        val temp = File(file.path + ".tmp")
        FileOutputStream(temp).use {
            it.write(content.toByteArray())
            it.fd.sync()
        }
        Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }
}
