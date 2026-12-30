package com.example.expenses

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: ExpensesViewModel by viewModels {
        viewModelFactory {
            initializer {
                val store = SqliteExpenseStore(applicationContext)
                ExpensesViewModel(store).apply { addCloseable(store) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExpensesTheme {
                ExpensesScreen(
                    expenses = viewModel.expenses,
                    total = viewModel.total,
                    onAdd = viewModel::add,
                    onDelete = viewModel::delete,
                )
            }
        }
    }
}
