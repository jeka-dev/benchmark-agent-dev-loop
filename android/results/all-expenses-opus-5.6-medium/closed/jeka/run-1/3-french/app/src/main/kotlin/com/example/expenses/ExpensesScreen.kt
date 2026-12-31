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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** @param expenses the newest first */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    onAdd: (NewExpense) -> Unit,
    onDelete: (Expense) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpenseForm(onAdd)
            Text(
                text = stringResource(R.string.total, amountText(totalOf(expenses.map { it.amount }))),
                style = MaterialTheme.typography.titleLarge,
            )
            HorizontalDivider()
            ExpenseList(expenses, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (NewExpense) -> Unit) {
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
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Field(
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
                parseExpense(label, amount)?.let {
                    onAdd(it)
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
    modifier: Modifier = Modifier,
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
private fun ExpenseList(expenses: List<Expense>, onDelete: (Expense) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()

    // As the items have keys, the list would stay on the former first item, and hide the new one above it.
    val newestId = expenses.firstOrNull()?.id ?: 0
    var shownNewestId by rememberSaveable { mutableLongStateOf(0) }
    LaunchedEffect(newestId) {
        if (newestId > shownNewestId) {
            listState.scrollToItem(0)
            shownNewestId = newestId
        }
    }

    LazyColumn(modifier.fillMaxWidth(), listState) {
        items(expenses, key = { it.id }) { expense ->
            ExpenseRow(expense, onDelete = { onDelete(expense) })
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(expense.label, Modifier.weight(1f))
        // Bounded, so that a huge amount wraps instead of pushing the button out of the screen
        Text(amountText(expense.amount), Modifier.widthIn(max = 160.dp))
        val description = stringResource(R.string.delete, expense.label)
        IconButton(onClick = onDelete, Modifier.semantics { contentDescription = description }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

@Composable
private fun amountText(amount: BigDecimal): String =
    formatAmount(amount, stringResource(R.string.decimal_separator))
