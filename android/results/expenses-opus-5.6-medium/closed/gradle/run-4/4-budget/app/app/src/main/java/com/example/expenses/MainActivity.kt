package com.example.expenses

import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: ExpensesViewModel by viewModels {
        viewModelFactory {
            initializer {
                ExpensesViewModel(
                    SqliteExpenseStore(applicationContext),
                    BudgetNotifier(applicationContext)::notifyExceeded,
                )
            }
        }
    }

    // Whatever the answer, there is nothing to do: without it, Android ignores the notifications.
    private val askPermission = registerForActivityResult(RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                ExpensesScreen(
                    expenses = viewModel.expenses,
                    total = viewModel.total,
                    onAdd = viewModel::add,
                    onDelete = viewModel::delete,
                )
            }
        }
        // Not when the screen is only created again, after a rotation for example.
        if (savedInstanceState == null) askForNotifications()
    }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askPermission.launch(POST_NOTIFICATIONS)
        }
    }
}
