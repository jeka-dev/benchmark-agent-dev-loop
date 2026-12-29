package com.example.expenses

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.Money

@Composable
fun ExpensesTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF8AD6B4), onPrimary = Color(0xFF003827))
    } else {
        lightColorScheme(primary = Color(0xFF1B6B4F), onPrimary = Color.White)
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** [onAdd] returns whether the expense was added: the fields are emptied only in that case. */
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    total: Money,
    onAdd: (label: String, amount: String) -> Boolean,
    onDelete: (id: Long) -> Unit,
) {
    val listState = rememberLazyListState()

    // The list keeps showing the same items when one is added above them: go up to show the new one.
    // This waits for the new item to be composed. The ids increase, so a deletion does not scroll.
    val newestId = expenses.firstOrNull()?.id ?: 0
    var shownId by rememberSaveable { mutableLongStateOf(newestId) }
    LaunchedEffect(newestId) {
        if (newestId > shownId) listState.scrollToItem(0)
        shownId = newestId
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            ExpenseForm(total, onAdd)
            HorizontalDivider()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), listState) {
                items(expenses, key = { it.id }) { expense ->
                    ExpenseRow(expense, onDelete = { onDelete(expense.id) })
                }
            }
        }
    }
}

/** The form and the total, in two rows only, to leave room for the list above the keyboard. */
@Composable
private fun ExpenseForm(total: Money, onAdd: (label: String, amount: String) -> Boolean) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    val labelName = stringResource(R.string.label)
    val amountName = stringResource(R.string.amount)

    fun submit() {
        if (onAdd(label, amount)) {
            label = ""
            amount = ""
        }
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            modifier = Modifier.weight(3f).semantics { contentDescription = labelName },
            label = { Text(labelName) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.weight(2f).semantics { contentDescription = amountName },
            label = { Text(amountName) },
            isError = amount.isNotEmpty() && Money.parse(amount) == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                submit()
                defaultKeyboardAction(ImeAction.Done)
            }),
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            moneyResource(R.string.total, total),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
        )
        Button(onClick = ::submit) { Text(stringResource(R.string.add)) }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    val deleteName = stringResource(R.string.delete, expense.label)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Both weights keep the button on the screen, however long the texts are.
        Text(expense.label, Modifier.weight(3f), style = MaterialTheme.typography.bodyLarge)
        Text(
            moneyResource(R.string.money, expense.amount),
            Modifier.weight(2f),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
        )
        IconButton(onDelete, Modifier.semantics { contentDescription = deleteName }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

/** The text [id], with [money] written as in the language of that text. */
@Composable
private fun moneyResource(@StringRes id: Int, money: Money): String =
    stringResource(id, money.format(stringResource(R.string.decimal_separator)))
