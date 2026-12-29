package com.example.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount

/** @param expenses newest first, or null while they are loading */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>?,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (Expense) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpenseForm(onAdd)
            if (expenses != null) {
                Text(
                    stringResource(R.string.total, LocalResources.current.formatAmount(total(expenses))),
                    style = MaterialTheme.typography.titleLarge,
                )
                ExpenseList(expenses, onDelete)
            }
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (String, String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }

    Field(
        label, { label = it }, stringResource(R.string.label),
        KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        Modifier.fillMaxWidth(),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Field(
            amount, { amount = it }, stringResource(R.string.amount),
            KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            Modifier.weight(1f),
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
    value: String,
    onValueChange: (String) -> Unit,
    name: String,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

@Composable
private fun ExpenseList(expenses: List<Expense>, onDelete: (Expense) -> Unit) {
    val listState = rememberLazyListState()

    // The list keeps its position when an item is inserted above: bring a new expense into view.
    val newestId = expenses.firstOrNull()?.id ?: 0
    var lastNewestId by remember { mutableStateOf(newestId) }
    LaunchedEffect(newestId) {
        val added = newestId > lastNewestId
        lastNewestId = newestId
        if (added) listState.scrollToItem(0)
    }

    LazyColumn(Modifier.fillMaxSize(), listState) {
        items(expenses, key = { it.id }) { expense ->
            ExpenseRow(expense, onDelete = { onDelete(expense) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(expense.label, Modifier.weight(1f))
        // Bounded, so that a huge amount wraps rather than hiding the label and the button.
        Text(LocalResources.current.formatAmount(expense.amount), Modifier.widthIn(max = 180.dp))
        IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete, expense.label))
        }
    }
}
