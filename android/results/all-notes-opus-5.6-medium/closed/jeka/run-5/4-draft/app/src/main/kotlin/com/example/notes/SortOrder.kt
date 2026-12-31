package com.example.notes

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import java.text.Collator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The names of the values are stored: don't rename them. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** The pinned notes, then the others, each group in this order. */
    fun sort(notes: List<Note>): List<Note> {
        val newestFirst = compareByDescending(Note::id)
        val order = when (this) {
            NEWEST -> newestFirst
            ALPHABETICAL -> {
                // The rules of the user's language: "é" is between "e" and "f". SECONDARY ignores case only.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                Comparator<Note> { a, b -> collator.compare(a.text, b.text) }.then(newestFirst)
            }
        }
        return notes.sortedWith(compareByDescending(Note::pinned).then(order))
    }
}

/** Keeps the chosen order. There must be only one instance at a time for a given file. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder() }

    suspend fun toggle() {
        dataStore.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() =
        SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        fun open(
            context: Context,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = SortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { context.preferencesDataStoreFile("settings") },
            )
        )
    }
}
