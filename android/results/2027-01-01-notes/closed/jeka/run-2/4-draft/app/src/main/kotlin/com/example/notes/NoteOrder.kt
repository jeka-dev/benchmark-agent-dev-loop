package com.example.notes

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import java.text.Collator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The order of the notes. The pinned ones are always before the others. The names are stored: don't change them. */
enum class NoteOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): NoteOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** Sorts [notes], given as [NoteDao.observeAll] does: the pinned first, and the newest first in each group. */
    fun sort(notes: List<Note>): List<Note> = when (this) {
        NEWEST -> notes
        ALPHABETICAL -> {
            // Follows the language of the user, as 'é' with 'e', unlike NOCASE of SQLite. SECONDARY ignores the case.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            notes.sortedWith(compareByDescending<Note> { it.pinned }.thenBy(collator) { it.text })
        }
    }
}

/** Keeps the order chosen by the user. */
class NoteOrderStore(private val dataStore: DataStore<Preferences>) {

    val order: Flow<NoteOrder> = dataStore.data.map { it.noteOrder() }.distinctUntilChanged()

    suspend fun switch() {
        dataStore.edit { it[KEY] = it.noteOrder().next().name }
    }

    private fun Preferences.noteOrder() =
        NoteOrder.entries.find { it.name == this[KEY] } ?: NoteOrder.NEWEST

    companion object {
        private val KEY = stringPreferencesKey("note_order")

        /** Only one can be open at a time for a [file], until [scope] is cancelled. */
        fun open(
            file: File,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = NoteOrderStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { file },
            ),
        )
    }
}
