package com.example.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: NotesViewModel by viewModels { NotesViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val notes by viewModel.notes.collectAsStateWithLifecycle()
            NotesTheme {
                NotesScreen(
                    notes = notes,
                    onAdd = viewModel::add,
                    onTogglePinned = viewModel::togglePinned,
                    onDelete = viewModel::delete,
                )
            }
        }
    }
}
