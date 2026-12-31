package com.example.expenses

import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: ExpensesViewModel by viewModels {
        viewModelFactory {
            initializer {
                // The view model outlives the activity: it must not keep a reference to it.
                val notifier = BudgetNotifier(applicationContext)
                ExpensesViewModel(ExpenseStore(File(filesDir, "expenses.txt")), notifier::notifyExceeded)
            }
        }
    }

    // Nothing to do with the answer: without the permission, the system ignores the notifications.
    private val notificationPermission = registerForActivityResult(RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                ExpensesScreen(viewModel.expenses, viewModel::add, viewModel::delete)
            }
        }
        // Not when the activity is created again, after a rotation for example.
        if (savedInstanceState == null) askForNotifications()
    }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(POST_NOTIFICATIONS) != PERMISSION_GRANTED
        ) {
            notificationPermission.launch(POST_NOTIFICATIONS)
        }
    }
}
