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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** The pinned notes, then the others, in this order in each group. Notes with the same text: the newest first. */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending<Note> { it.pinned }
        val order = when (this) {
            NEWEST -> pinnedFirst
            ALPHABETICAL -> {
                // The alphabetical order of the user's language: accented letters are next to the plain ones.
                // Secondary strength is what ignores the case.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                pinnedFirst.thenBy(collator) { it.text }
            }
        }
        return notes.sortedWith(order.thenByDescending { it.id })
    }
}

/** Keeps the order chosen by the user. */
interface SortOrderStore {
    val sortOrder: Flow<SortOrder>

    /** Switches to the next order. */
    suspend fun switch()
}

class DataStoreSortOrderStore(private val dataStore: DataStore<Preferences>) : SortOrderStore {

    override val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder() }.distinctUntilChanged()

    override suspend fun switch() {
        dataStore.edit { it[KEY] = it.sortOrder().next().name }
    }

    private fun Preferences.sortOrder() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        /** To call once per process: DataStore refuses two instances on the same file. */
        fun open(context: Context) = DataStoreSortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { context.preferencesDataStoreFile("settings") },
            )
        )
    }
}
