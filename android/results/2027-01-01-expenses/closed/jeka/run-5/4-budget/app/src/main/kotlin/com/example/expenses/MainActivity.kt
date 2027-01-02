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
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: ExpensesViewModel by viewModels {
        viewModelFactory {
            initializer {
                val application = application as ExpensesApplication
                ExpensesViewModel(application.database.expenses(), BudgetNotifier(application)::notifyExceeded)
            }
        }
    }

    // Nothing to do with the answer: without the permission, the system ignores the notifications
    private val permissionRequest = registerForActivityResult(RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Not when the activity is only recreated, as after a rotation
        if (savedInstanceState == null) askForNotifications()
        setContent {
            val expenses by viewModel.expenses.collectAsStateWithLifecycle()
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                ExpensesScreen(expenses, onAdd = viewModel::add, onDelete = viewModel::delete)
            }
        }
    }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(POST_NOTIFICATIONS) != PERMISSION_GRANTED
        ) {
            permissionRequest.launch(POST_NOTIFICATIONS)
        }
    }
}
