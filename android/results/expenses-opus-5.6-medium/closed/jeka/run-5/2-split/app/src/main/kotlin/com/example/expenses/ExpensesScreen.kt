package com.example.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount

/** [onAdd] receives the label and the amount as typed, and returns whether they were valid. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (Expense) -> Unit,
) {
    // safeDrawing includes the keyboard: the list stays above it.
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpenseForm(total = "Total: ${formatAmount(totalOf(expenses.map { it.amount }))}", onAdd = onAdd)
            HorizontalDivider()
            ExpenseList(expenses, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ExpenseForm(total: String, onAdd: (String, String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            modifier = Modifier.weight(3f).semantics { contentDescription = "Label" },
            placeholder = { Text("Label") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.weight(2f).semantics { contentDescription = "Amount" },
            placeholder = { Text("Amount") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(total, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        Button(onClick = {
            if (onAdd(label, amount)) {
                label = ""
                amount = ""
            }
        }) { Text("Add") }
    }
}

@Composable
private fun ExpenseList(expenses: List<Expense>, onDelete: (Expense) -> Unit, modifier: Modifier) {
    val state = rememberLazyListState()

    // A list with keys stays on the item it shows: without this, a new expense would be added out of sight.
    val newest = expenses.firstOrNull()?.id ?: 0
    var lastSeen by rememberSaveable { mutableLongStateOf(0) }
    LaunchedEffect(newest) {
        if (newest > lastSeen) {
            lastSeen = newest
            state.scrollToItem(0)
        }
    }

    LazyColumn(modifier.fillMaxWidth(), state) {
        items(expenses, key = { it.id }) { expense ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(expense.label, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        formatAmount(expense.amount),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                IconButton(
                    onClick = { onDelete(expense) },
                    modifier = Modifier.semantics { contentDescription = "Delete ${expense.label}" },
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                }
            }
        }
    }
}
