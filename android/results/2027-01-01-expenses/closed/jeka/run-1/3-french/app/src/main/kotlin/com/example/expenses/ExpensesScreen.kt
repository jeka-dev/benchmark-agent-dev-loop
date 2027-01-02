package com.example.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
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

/** [onAdd] receives the label and the amount as typed, and returns false if it refuses them. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (Expense) -> Unit,
) {
    Scaffold { insets ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            ExpenseForm(onAdd)
            Text(
                stringResource(R.string.total, amountText(totalOf(expenses))),
                Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            HorizontalDivider()
            ExpenseList(expenses, onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (String, String) -> Boolean) {
    val labelName = stringResource(R.string.label)
    val amountName = stringResource(R.string.amount)
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }

    OutlinedTextField(
        value = label,
        onValueChange = { label = it },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = labelName },
        label = { Text(labelName) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next,
        ),
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = amountName },
            label = { Text(amountName) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
        )
        Button(
            onClick = {
                if (onAdd(label, amount)) {
                    label = ""
                    amount = ""
                }
            },
        ) { Text(stringResource(R.string.add)) }
    }
}

@Composable
private fun ExpenseList(expenses: List<Expense>, onDelete: (Expense) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()
    val newestId = expenses.firstOrNull()?.id ?: 0
    var shownNewestId by rememberSaveable { mutableStateOf(newestId) }

    // With keys, the list stays on the items it shows: without this, a new expense would be hidden above them
    LaunchedEffect(newestId) {
        val added = shownNewestId in 1..<newestId
        shownNewestId = newestId
        if (added) listState.scrollToItem(0)
    }

    LazyColumn(modifier.fillMaxWidth(), listState) {
        items(expenses, key = { it.id }) { expense ->
            val deleteName = stringResource(R.string.delete, expense.label)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(expense.label, style = MaterialTheme.typography.bodyLarge)
                    Text(amountText(expense.amount), style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(
                    onClick = { onDelete(expense) },
                    modifier = Modifier.semantics { contentDescription = deleteName },
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                }
            }
        }
    }
}

/** The separator is a resource, so that it always goes with the language of the texts. */
@Composable
private fun amountText(amount: BigDecimal): String =
    formatAmount(amount, stringResource(R.string.decimal_separator).single())
