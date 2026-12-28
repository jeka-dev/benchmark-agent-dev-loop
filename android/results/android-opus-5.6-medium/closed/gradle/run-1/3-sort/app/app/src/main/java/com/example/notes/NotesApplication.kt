package com.example.notes

import android.app.Application
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.notes.data.NotesDatabase
import com.example.notes.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NotesApplication : Application() {
    val database: NotesDatabase by lazy { NotesDatabase.open(this) }

    val settings: SettingsRepository by lazy {
        SettingsRepository.open(CoroutineScope(SupervisorJob() + Dispatchers.IO)) {
            preferencesDataStoreFile("settings")
        }
    }

    /** For the writes, which must complete even when the screen is closed right after a tap. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
