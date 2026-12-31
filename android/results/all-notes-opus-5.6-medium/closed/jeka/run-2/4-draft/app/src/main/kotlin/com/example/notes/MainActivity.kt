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
                val application = application as NotesApplication
                NotesViewModel(
                    application.database.noteDao(),
                    application.sortOrderStore,
                    createSavedStateHandle(),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                NotesScreen(
                    draft = viewModel.draft,
                    state = state,
                    onDraftChange = viewModel::onDraftChange,
                    onAdd = viewModel::addNote,
                    onToggleSortOrder = viewModel::toggleSortOrder,
                    onTogglePinned = viewModel::togglePinned,
                    onDelete = viewModel::deleteNote,
                )
            }
        }
    }
}
