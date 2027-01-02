package com.example.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount
import java.math.BigDecimal

/** [onAdd] receives the label and the amount as typed, and returns whether they are valid. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    onAdd: (String, String) -> Boolean,
    onDelete: (Expense) -> Unit,
) {
    // safeDrawing includes the keyboard
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.total, amountText(total(expenses.map { it.amount }))),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            // The form scrolls with the list, to leave room for it on small screens
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "form") { ExpenseForm(onAdd) }
                items(expenses, key = { it.id }) { expense ->
                    ExpenseRow(expense, onDelete = { onDelete(expense) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (String, String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val labelName = stringResource(R.string.label)
    val amountName = stringResource(R.string.amount)

    fun submit() {
        if (onAdd(label, amount)) {
            label = ""
            amount = ""
            focusManager.clearFocus()
        }
    }

    Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text(labelName) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = labelName },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text(amountName) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f).semantics { contentDescription = amountName },
            )
            Button(onClick = ::submit) { Text(stringResource(R.string.add)) }
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    val deleteName = stringResource(R.string.delete, expense.label)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(expense.label, Modifier.weight(1f))
        Text(amountText(expense.amount), Modifier.widthIn(max = 200.dp))
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteName },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

@Composable
private fun amountText(amount: BigDecimal) = formatAmount(amount, stringResource(R.string.decimal_separator))
