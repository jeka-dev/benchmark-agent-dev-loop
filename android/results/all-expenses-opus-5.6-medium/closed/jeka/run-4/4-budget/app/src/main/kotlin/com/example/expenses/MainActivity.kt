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
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: ExpensesViewModel by viewModels { ExpensesViewModel.Factory }

    // Nothing to do with the answer: without the permission, Android ignores the notifications.
    private val notificationPermission = registerForActivityResult(RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Not when the activity is created again, after a rotation for instance.
        if (savedInstanceState == null) askForNotifications()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                val expenses = viewModel.expenses.collectAsStateWithLifecycle().value
                ExpensesScreen(expenses, onAdd = viewModel::add, onDelete = viewModel::delete)
            }
        }
    }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(POST_NOTIFICATIONS) != PERMISSION_GRANTED
        ) {
            notificationPermission.launch(POST_NOTIFICATIONS)
        }
    }
}
