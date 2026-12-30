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
import androidx.compose.ui.res.stringResource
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
    /** The amount and the people when the button was last used. Not the text shown, as the language may change. */
    var asked by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberField(stringResource(R.string.amount), amount, { amount = it }, KeyboardType.Decimal, ImeAction.Next)
            NumberField(stringResource(R.string.people), people, { people = it }, KeyboardType.Number, ImeAction.Done)
            Button(
                onClick = { asked = amount to people },
                Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.split))
            }
            asked?.let { (amount, people) ->
                Text(resultText(shareOf(amount, people)), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun resultText(share: BigDecimal?): String =
    if (share == null) stringResource(R.string.invalid)
    else stringResource(R.string.each_pays, formatAmount(share, stringResource(R.string.decimal_separator)))

@Composable
private fun NumberField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        placeholder = { Text(name) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
    )
}
