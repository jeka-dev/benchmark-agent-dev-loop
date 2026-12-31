package com.example.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: NotesViewModel by viewModels {
        viewModelFactory {
            initializer {
                NotesViewModel(
                    (application as NotesApplication).database.noteDao(),
                    createSavedStateHandle(),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val notes by viewModel.notes.collectAsStateWithLifecycle()
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                NotesScreen(
                    draft = viewModel.draft,
                    notes = notes,
                    onDraftChange = viewModel::onDraftChange,
                    onAdd = viewModel::addNote,
                    onTogglePinned = viewModel::togglePinned,
                    onDelete = viewModel::deleteNote,
                )
            }
        }
    }
}
