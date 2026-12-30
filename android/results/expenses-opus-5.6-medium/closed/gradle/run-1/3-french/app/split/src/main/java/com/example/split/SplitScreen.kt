package com.example.split

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun SplitTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFFB4C5FF), onPrimary = Color(0xFF05297A))
    } else {
        lightColorScheme(primary = Color(0xFF3F5AA9), onPrimary = Color.White)
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun SplitScreen() {
    var amount by rememberSaveable { mutableStateOf("") }
    var people by rememberSaveable { mutableStateOf("") }
    // The amount and the people at the last press of the button. The result is not kept as a text,
    // because it has to follow the language when it changes.
    var submitted by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    val amountName = stringResource(R.string.amount)
    val peopleName = stringResource(R.string.people)

    fun submit() {
        submitted = amount to people
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    modifier = Modifier.weight(1f).semantics { contentDescription = amountName },
                    label = { Text(amountName) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                )
                OutlinedTextField(
                    value = people,
                    onValueChange = { people = it },
                    modifier = Modifier.weight(1f).semantics { contentDescription = peopleName },
                    label = { Text(peopleName) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        submit()
                        defaultKeyboardAction(ImeAction.Done)
                    }),
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    submitted?.let { (amount, people) -> resultText(amount, people) }.orEmpty(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                Button(onClick = ::submit) { Text(stringResource(R.string.split)) }
            }
        }
    }
}

@Composable
private fun resultText(amount: String, people: String): String {
    val share = split(amount, people) ?: return stringResource(R.string.invalid)
    return stringResource(R.string.each_pays, share.format(stringResource(R.string.decimal_separator)))
}
