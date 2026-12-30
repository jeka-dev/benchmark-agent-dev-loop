package com.example.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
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

/** The only screen. [expenses] is null until the expenses are loaded. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>?,
    onAdd: (NewExpense) -> Unit,
    onDelete: (Long) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpenseForm(onAdd)
            if (expenses != null) {
                Text(
                    text = stringResource(R.string.total, formatAmount(expenses.total(), stringResource(R.string.decimal_separator))),
                    style = MaterialTheme.typography.titleLarge,
                )
                ExpenseList(expenses, onDelete, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (NewExpense) -> Unit) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    fun add() {
        val expense = parseExpense(label, amount) ?: return
        onAdd(expense)
        label = ""
        amount = ""
        // Closes the keyboard, which would hide most of the list.
        focusManager.clearFocus()
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpenseField(
            value = label,
            onValueChange = { label = it },
            name = stringResource(R.string.label),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.weight(3f),
        )
        ExpenseField(
            value = amount,
            onValueChange = { amount = it },
            name = stringResource(R.string.amount),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            modifier = Modifier.weight(2f),
        )
        Button(onClick = ::add) {
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun ExpenseField(
    value: String,
    onValueChange: (String) -> Unit,
    name: String,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        // The content description already names the field: do not announce the name twice.
        label = { Text(name, Modifier.clearAndSetSemantics {}, maxLines = 1) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun ExpenseList(expenses: List<Expense>, onDelete: (Long) -> Unit, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val newestId = expenses.firstOrNull()?.id ?: 0
    var lastSeenId by rememberSaveable { mutableLongStateOf(newestId) }

    // The list keeps its position when an item is inserted above: scroll to show a new expense.
    LaunchedEffect(newestId) {
        if (newestId > lastSeenId) listState.scrollToItem(0)
        lastSeenId = newestId
    }

    LazyColumn(modifier.fillMaxWidth(), listState) {
        items(expenses, key = { it.id }) { expense ->
            ExpenseRow(expense, onDelete = { onDelete(expense.id) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    val deleteDescription = stringResource(R.string.delete_expense, expense.label)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(expense.label, Modifier.weight(1f))
        // Bounded, so that a huge amount wraps instead of pushing the button out of the screen.
        Text(
            text = formatAmount(expense.amount, stringResource(R.string.decimal_separator)),
            modifier = Modifier.widthIn(max = 160.dp),
            textAlign = TextAlign.End,
        )
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = deleteDescription }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}
