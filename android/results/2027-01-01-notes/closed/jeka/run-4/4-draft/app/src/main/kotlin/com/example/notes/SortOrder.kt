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

/** The names are stored: do not rename them. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL,
    ;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/** Sorts notes that are given the newest first. The pinned ones always come first. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> = when (order) {
    SortOrder.NEWEST -> sortedByDescending { it.pinned }
    SortOrder.ALPHABETICAL -> {
        // The alphabetical order of the user's language: ignores case, and knows accents
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        sortedWith(compareByDescending<Note> { it.pinned }.thenBy(collator) { it.text })
    }
}

/** Keeps the order chosen by the user. */
class SortOrderStore(private val dataStore: DataStore<Preferences>) {

    val sortOrder: Flow<SortOrder> = dataStore.data.map { it.sortOrder }.distinctUntilChanged()

    suspend fun toggle() {
        dataStore.edit { it[KEY] = it.sortOrder.next().name }
    }

    private val Preferences.sortOrder: SortOrder
        get() = SortOrder.entries.find { it.name == this[KEY] } ?: SortOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("sort_order")

        /** To call once in the application: DataStore allows a single instance for a file. */
        fun open(context: Context) = SortOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            ) { context.preferencesDataStoreFile("settings") },
        )
    }
}
