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
            NotesTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                NotesScreen(
                    notes = state?.notes,
                    sortOrder = state?.sortOrder,
                    onSwitchSortOrder = viewModel::switchSortOrder,
                    onAdd = viewModel::add,
                    onTogglePin = viewModel::togglePin,
                    onDelete = viewModel::delete,
                )
            }
        }
    }
}
