package com.example.expenses

import android.content.res.Configuration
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount
import java.math.BigDecimal
import java.util.Locale

/** [expenses] is null while loading. [onAdd] returns false when it refuses the expense. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>?,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (id: Long) -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        val screen = Modifier.safeDrawingPadding().padding(16.dp)
        val spacing = Arrangement.spacedBy(16.dp)
        // Side by side in landscape, where the keyboard would leave no room for the list.
        if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            Row(screen, spacing) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), spacing) {
                    ExpenseForm(onAdd)
                    if (expenses != null) Total(expenses)
                }
                if (expenses != null) ExpenseList(expenses, onDelete, Modifier.weight(1f))
            }
        } else {
            Column(screen, spacing) {
                ExpenseForm(onAdd)
                if (expenses != null) {
                    Total(expenses)
                    ExpenseList(expenses, onDelete, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ExpenseForm(onAdd: (String, String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        // Without semantics, else screen readers say the name twice.
        label = { Text(name, Modifier.clearAndSetSemantics {}) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        modifier = modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun Total(expenses: List<Expense>) {
    Text(
        stringResource(R.string.total, amountText(expenses.total())),
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun ExpenseList(
    expenses: List<Expense>,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val newest = expenses.firstOrNull()?.id ?: 0
    var shownNewest by rememberSaveable { mutableLongStateOf(newest) }
    // The list keeps its position when an item is inserted, which would hide a new expense.
    LaunchedEffect(newest) {
        if (newest > shownNewest) listState.scrollToItem(0)
        shownNewest = newest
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
    val deleteDescription = stringResource(R.string.delete, expense.label)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(expense.label, style = MaterialTheme.typography.bodyLarge)
            Text(amountText(expense.amount), style = MaterialTheme.typography.bodyMedium)
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { contentDescription = deleteDescription },
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

/** Follows the language of the texts, which is not always the first one of the device. */
@Composable
private fun amountText(amount: BigDecimal): String =
    formatAmount(amount, Locale.forLanguageTag(stringResource(R.string.language)))
