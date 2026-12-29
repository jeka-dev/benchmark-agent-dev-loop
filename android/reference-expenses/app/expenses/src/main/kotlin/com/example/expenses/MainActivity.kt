package com.example.expenses

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.core.amountText
import com.example.core.centsOf

class MainActivity : ComponentActivity() {
    private var expenses by mutableStateOf(emptyList<Expense>())
    private val file get() = getSharedPreferences("expenses", MODE_PRIVATE)
    private fun shown(cents: Long) = amountText(cents, resources.configuration.locales[0])
    private fun totalText() = getString(R.string.total, shown(total(expenses)))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        expenses = fromText(file.getString("all", "")!!)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent { MaterialTheme { Screen() } }
    }

    private fun change(after: List<Expense>) {
        val before = expenses
        expenses = after
        file.edit().putString("all", toText(after)).apply()
        if (goesOver(before, after)) notifyBudget()
    }

    private fun notifyBudget() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("budget", getString(R.string.budget), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(1, Notification.Builder(this, "budget").setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(getString(R.string.budget)).setContentText(totalText()).setContentIntent(open).setAutoCancel(true).build())
    }

    @Composable
    private fun Screen() {
        var label by rememberSaveable { mutableStateOf("") }
        var amount by rememberSaveable { mutableStateOf("") }
        Column(Modifier.safeDrawingPadding()) {
            Field(getString(R.string.label), label) { label = it }
            Field(getString(R.string.amount), amount) { amount = it }
            Button({
                val cents = centsOf(amount)
                if (cents != null && label.isNotBlank()) {
                    change(listOf(Expense(System.nanoTime(), label.trim(), cents)) + expenses)
                    label = ""
                    amount = ""
                }
            }) { Text(getString(R.string.add)) }
            Text(totalText())
            LazyColumn {
                items(expenses, key = { it.id }) { expense ->
                    Row {
                        Text(expense.label, Modifier.weight(1f))
                        Text(shown(expense.cents))
                        val delete = getString(R.string.delete, expense.label)
                        TextButton({ change(expenses - expense) }, Modifier.semantics { contentDescription = delete }) { Text("×") }
                    }
                }
            }
        }
    }

    @Composable
    private fun Field(name: String, value: String, onChange: (String) -> Unit) =
        TextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = name })
}
