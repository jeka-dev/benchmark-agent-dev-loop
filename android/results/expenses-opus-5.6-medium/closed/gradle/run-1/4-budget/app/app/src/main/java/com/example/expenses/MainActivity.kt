package com.example.expenses

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: ExpensesViewModel by viewModels {
        viewModelFactory {
            initializer {
                val store = SqliteExpenseStore(applicationContext)
                val notifier = BudgetNotifier(applicationContext)
                ExpensesViewModel(store, notifier::notifyExceeded).apply { addCloseable(store) }
            }
        }
    }

    // Nothing depends on the answer: without the permission, only the notifications are missing.
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BudgetNotifier(applicationContext).createChannel()
        // Not when the activity is only recreated, for a rotation for instance.
        if (savedInstanceState == null) askForNotifications()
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

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(permission)
        }
    }
}
