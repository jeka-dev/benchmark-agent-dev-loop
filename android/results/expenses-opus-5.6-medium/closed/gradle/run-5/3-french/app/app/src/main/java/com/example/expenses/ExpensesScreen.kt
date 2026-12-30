package com.example.expenses

import android.widget.Toast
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount
import java.io.IOException
import java.math.BigDecimal

@Composable
fun ExpensesScreen(book: ExpenseBook) {
    var label by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val context = LocalContext.current

    fun saving(change: () -> Unit) {
        try {
            change()
        } catch (_: IOException) {
            Toast.makeText(context, R.string.save_failed, Toast.LENGTH_LONG).show()
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.total, displayAmount(book.expenses.total())),
                style = MaterialTheme.typography.headlineSmall,
            )
            InputField(stringResource(R.string.label), label, { label = it }, Modifier.fillMaxWidth(), KeyboardType.Text, ImeAction.Next)
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                InputField(stringResource(R.string.amount), amount, { amount = it }, Modifier.weight(1f), KeyboardType.Decimal, ImeAction.Done)
                Button(
                    modifier = Modifier.padding(bottom = 4.dp),
                    onClick = {
                        saving {
                            if (book.add(label, amount)) {
                                label = ""
                                amount = ""
                                // Otherwise the list would stay on the item that was the first one.
                                listState.requestScrollToItem(0)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.add))
                }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f), listState) {
                items(book.expenses, key = { it.id }) { expense ->
                    ExpenseRow(expense, onDelete = { saving { book.delete(expense.id) } })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun InputField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
    )
}

@Composable
private fun ExpenseRow(expense: Expense, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(expense.label, style = MaterialTheme.typography.bodyLarge)
            Text(displayAmount(expense.amount), style = MaterialTheme.typography.bodyMedium)
        }
        val description = stringResource(R.string.delete, expense.label)
        IconButton(onDelete, Modifier.semantics { contentDescription = description }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
        }
    }
}

@Composable
private fun displayAmount(amount: BigDecimal): String =
    formatAmount(amount, stringResource(R.string.decimal_separator))
