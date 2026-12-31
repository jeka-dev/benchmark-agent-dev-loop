package com.example.split

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatAmount
import java.math.BigDecimal

@Composable
fun SplitScreen() {
    var amount by rememberSaveable { mutableStateOf("") }
    var people by rememberSaveable { mutableStateOf("") }
    // What was typed when the button was pressed, and not the text shown, which depends on the language.
    var submitted by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }

    // The insets include the keyboard, so it never hides the result.
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            NumberField(stringResource(R.string.amount), amount, { amount = it }, KeyboardType.Decimal, ImeAction.Next)
            NumberField(stringResource(R.string.people), people, { people = it }, KeyboardType.Number, ImeAction.Done)
            Button(onClick = { submitted = amount to people }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.split))
            }
            submitted?.let { (amount, people) ->
                Text(resultText(share(amount, people)), style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun resultText(share: BigDecimal?): String =
    if (share == null) {
        stringResource(R.string.invalid)
    } else {
        stringResource(R.string.each_pays, formatAmount(share, stringResource(R.string.decimal_separator)))
    }

/** The visible name has no semantics, as it is already the content description of the field. */
@Composable
private fun NumberField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
) {
    Column {
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(bottom = 4.dp).clearAndSetSemantics {},
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        )
    }
}
