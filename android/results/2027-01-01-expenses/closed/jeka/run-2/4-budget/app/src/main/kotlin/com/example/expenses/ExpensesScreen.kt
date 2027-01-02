package com.example.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount
import java.util.Locale

/** @param onAdd receives the label and the amount as typed, and returns whether they were accepted. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (Expense) -> Unit,
) {
    Scaffold { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            ExpenseForm(onAdd)
            Text(
                text = stringResource(R.string.total, formatAmount(expenses.total(), currentLocale())),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            HorizontalDivider()
            ExpenseList(expenses, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (String, String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }

    Field(
        name = stringResource(R.string.label),
        value = label,
        onValueChange = { label = it },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Field(
            name = stringResource(R.string.amount),
            value = amount,
            onValueChange = { amount = it },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = {
                if (onAdd(label, amount)) {
                    label = ""
                    amount = ""
                }
            },
        ) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun Field(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun ExpenseList(expenses: List<Expense>, onDelete: (Expense) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()
    val newestId = expenses.firstOrNull()?.id ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(0) }

    // With keys, the list stays on the item it was showing: without this, a new expense would be added out of sight.
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            lastSeenId = newestId
            listState.scrollToItem(0)
        }
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxWidth()) {
        items(expenses, key = { it.id }) { expense ->
            ExpenseRow(expense, onDelete = { onDelete(expense) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(expense.label, style = MaterialTheme.typography.bodyLarge)
            Text(formatAmount(expense.amount, currentLocale()), style = MaterialTheme.typography.bodyMedium)
        }
        val description = stringResource(R.string.delete, expense.label)
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = description }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

/** The language of the texts: Android puts first the one it chose for the resources. */
@Composable
private fun currentLocale(): Locale = LocalConfiguration.current.locales[0]
