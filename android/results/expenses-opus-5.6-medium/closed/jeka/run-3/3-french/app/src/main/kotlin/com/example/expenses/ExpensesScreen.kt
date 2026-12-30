package com.example.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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

/**
 * @param expenses the newest first, or null while they are loading
 * @param onAdd receives the content of the fields, and returns whether it was accepted
 */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>?,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (Expense) -> Unit,
) {
    val resources = LocalResources.current
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpenseForm(onAdd)
            if (expenses != null) {
                Text(
                    stringResource(R.string.total, resources.formatAmount(total(expenses.map { it.amount }))),
                    style = MaterialTheme.typography.titleLarge,
                )
                ExpenseList(expenses, onDelete, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (String, String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    val labelName = stringResource(R.string.label)
    val amountName = stringResource(R.string.amount)

    OutlinedTextField(
        value = label,
        onValueChange = { label = it },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = labelName },
        placeholder = { Text(labelName) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next,
        ),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = amountName },
            placeholder = { Text(amountName) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
        )
        Button(onClick = {
            if (onAdd(label, amount)) {
                label = ""
                amount = ""
            }
        }) { Text(stringResource(R.string.add)) }
    }
}

@Composable
private fun ExpenseList(expenses: List<Expense>, onDelete: (Expense) -> Unit, modifier: Modifier) {
    val resources = LocalResources.current
    val listState = rememberLazyListState()
    val newestId = expenses.firstOrNull()?.id ?: 0
    var shownNewestId by rememberSaveable { mutableStateOf(newestId) }
    // The list keeps its position when items are inserted above: go up to show a new expense.
    LaunchedEffect(newestId) {
        if (newestId > shownNewestId) listState.scrollToItem(0)
        shownNewestId = newestId
    }
    LazyColumn(modifier.fillMaxWidth(), listState) {
        items(expenses, key = { it.id }) { expense ->
            val deleteName = stringResource(R.string.delete, expense.label)
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(expense.label, style = MaterialTheme.typography.bodyLarge)
                    Text(resources.formatAmount(expense.amount), style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(
                    onClick = { onDelete(expense) },
                    modifier = Modifier.semantics { contentDescription = deleteName },
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                }
            }
            HorizontalDivider()
        }
    }
}
