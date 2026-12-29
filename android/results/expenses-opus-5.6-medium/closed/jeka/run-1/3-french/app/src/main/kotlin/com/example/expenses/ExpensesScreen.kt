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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount
import java.math.BigDecimal

/** [expenses] is `null` until they are loaded. [onAdd] returns whether the input was valid. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>?,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (Expense) -> Unit,
) {
    // safeDrawing includes the keyboard
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpenseForm(onAdd)
            if (expenses != null) {
                Text(
                    text = stringResource(R.string.total, amountText(total(expenses.map(Expense::amount)))),
                    style = MaterialTheme.typography.titleLarge,
                )
                ExpenseList(expenses, onDelete, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (label: String, amount: String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }

    InputField(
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
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InputField(
            name = stringResource(R.string.amount),
            value = amount,
            onValueChange = { amount = it },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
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
private fun InputField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        // The content description already gives the name to screen readers
        label = { Text(name, Modifier.clearAndSetSemantics {}) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun ExpenseList(
    expenses: List<Expense>,
    onDelete: (Expense) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // The list keeps its position when an item is inserted above: show the expense just added.
    val newestId = expenses.firstOrNull()?.id ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) {
            lastSeenId = newestId
            listState.scrollToItem(0)
        }
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxWidth()) {
        items(expenses, key = Expense::id) { expense ->
            ExpenseRow(expense, onDelete = { onDelete(expense) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete, expense.label)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(expense.label, Modifier.weight(1f))
        // A huge amount wraps, to leave room for the label
        Text(amountText(expense.amount), Modifier.widthIn(max = 160.dp), textAlign = TextAlign.End)
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteDescription },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

@Composable
private fun amountText(amount: BigDecimal): String =
    formatAmount(amount, stringResource(R.string.decimal_separator))
