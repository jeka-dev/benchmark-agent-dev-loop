package com.example.split

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount

@Composable
fun SplitScreen() {
    var amount by rememberSaveable { mutableStateOf("") }
    var people by rememberSaveable { mutableStateOf("") }
    // What was typed when the button was pressed, not the text shown: that one depends on the language
    var submitted by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    val focusManager = LocalFocusManager.current

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InputField(amount, { amount = it }, stringResource(R.string.amount), KeyboardType.Decimal, ImeAction.Next)
            InputField(people, { people = it }, stringResource(R.string.people), KeyboardType.Number, ImeAction.Done)
            Button(
                onClick = {
                    submitted = amount to people
                    // Hides the keyboard, to show the result
                    focusManager.clearFocus()
                },
            ) {
                Text(stringResource(R.string.split))
            }
            submitted?.let { (amount, people) ->
                Text(resultText(amount, people), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    name: String,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
) {
    OutlinedTextField(
        value,
        onValueChange,
        Modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
    )
}

@Composable
private fun resultText(amount: String, people: String): String {
    val share = share(amount, people) ?: return stringResource(R.string.invalid)
    return stringResource(R.string.each_pays, formatAmount(share, stringResource(R.string.decimal_separator)))
}
