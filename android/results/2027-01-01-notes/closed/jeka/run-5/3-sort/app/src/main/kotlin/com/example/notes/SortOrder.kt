package com.example.notes

import android.content.Context
import android.icu.text.Collator
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/**
 * Sorts notes that are already the newest first, in each group of pinned and other notes. The sort is stable:
 * notes with the same text stay the newest first.
 */
fun List<Note>.sortedFor(order: SortOrder): List<Note> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.ALPHABETICAL -> {
        // The alphabetical order of the user's language. SECONDARY: accents matter, not the case.
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        sortedWith(compareByDescending<Note> { it.pinned }.thenBy(collator::compare) { it.text })
    }
}

/** Keeps the chosen order in a Preferences DataStore. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder }.distinctUntilChanged()

    suspend fun switch() {
        dataStore.edit { it[KEY] = it.sortOrder.next().name }
    }

    private val Preferences.sortOrder: SortOrder
        get() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        /** Only one can be open at a time: it is closed when [scope] is cancelled. */
        fun open(context: Context, scope: CoroutineScope): SortOrderStore = SortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { context.preferencesDataStoreFile("settings") },
        )
    }
}
