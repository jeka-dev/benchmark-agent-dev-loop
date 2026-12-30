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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {

    private val viewModel: ExpensesViewModel by viewModels { ExpensesViewModel.Factory }

    /** Whatever the answer, the application works the same: without the permission, the system drops the notifications. */
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Not when the screen is only recreated, as after a rotation
        if (savedInstanceState == null) askForNotifications()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                ExpensesScreen(expenses, onAdd = viewModel::add, onDelete = viewModel::delete)
            }
        }
    }

    /** The system itself stops asking after two refusals. */
    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
