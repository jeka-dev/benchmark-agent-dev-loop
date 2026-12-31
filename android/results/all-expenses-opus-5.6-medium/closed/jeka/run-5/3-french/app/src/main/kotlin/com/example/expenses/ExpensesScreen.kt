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
import java.util.Locale

/**
 * @param expenses the newest first, or null while they are loading.
 * @param onAdd receives the label and the amount as typed, and returns whether they were accepted.
 */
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
                    stringResource(R.string.total, amountText(totalOf(expenses.map { it.amount }))),
                    style = MaterialTheme.typography.titleLarge,
                )
                ExpenseList(expenses, onDelete)
            }
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (label: String, amount: String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    val labelName = stringResource(R.string.label)
    val amountName = stringResource(R.string.amount)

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
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.weight(1f).semantics { contentDescription = amountName },
            label = { Text(amountName) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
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
private fun ExpenseList(expenses: List<Expense>, onDelete: (Expense) -> Unit) {
    val listState = rememberLazyListState()

    // The list keeps its position relative to the items on screen: without this, a new expense would be hidden above.
    val newestId = expenses.firstOrNull()?.id ?: 0
    var lastNewestId by rememberSaveable { mutableLongStateOf(newestId) }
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
    val deleteName = stringResource(R.string.delete, expense.label)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(expense.label, Modifier.weight(1f))
        // The limit keeps some room for the label, however long the amount is.
        Text(amountText(expense.amount), Modifier.widthIn(max = 160.dp))
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteName },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

@Composable
private fun amountText(amount: BigDecimal): String =
    formatAmount(amount, Locale.forLanguageTag(stringResource(R.string.language)))
