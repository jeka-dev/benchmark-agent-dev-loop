package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.text.Collator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class SortOrder {
    NEWEST, ALPHABETICAL;

    fun next() = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/** The pinned notes, then the others, each group in the given order. Notes with the same text: the newest first. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending<Note> { it.pinned }
    val inGroup = when (order) {
        SortOrder.NEWEST -> pinnedFirst
        SortOrder.ALPHABETICAL -> {
            // The alphabetical order of the user's language: ignores case, and puts "é" next to "e"
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            pinnedFirst.thenBy(collator) { it.text }
        }
    }
    return sortedWith(inGroup.thenByDescending { it.id })
}

/** Keeps the chosen order in the preferences. */
class SortOrderStore(private val preferences: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = preferences.data.map { it.sortOrder() }

    suspend fun switch() {
        preferences.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() =
        SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    private companion object {
        val KEY = stringPreferencesKey("sort_order")
    }
}
