package com.example.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                val viewModel: NotesViewModel = viewModel(factory = NotesViewModel.Factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                uiState?.let {
                    NotesScreen(
                        notes = it.notes,
                        sortOrder = it.sortOrder,
                        onToggleSortOrder = viewModel::toggleSortOrder,
                        onAdd = viewModel::add,
                        onTogglePinned = viewModel::togglePinned,
                        onDelete = viewModel::delete,
                    )
                }
            }
        }
    }
}
