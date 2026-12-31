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

@Composable
fun SplitScreen() {
    var amount by rememberSaveable { mutableStateOf("") }
    var people by rememberSaveable { mutableStateOf("") }
    // Null until the button is used
    var result by rememberSaveable { mutableStateOf<String?>(null) }

    val eachPays = stringResource(R.string.each_pays)
    val invalid = stringResource(R.string.invalid)

    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NumberField(
                name = stringResource(R.string.amount),
                value = amount,
                onValueChange = { amount = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            )
            NumberField(
                name = stringResource(R.string.people),
                value = people,
                onValueChange = { people = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            Button(
                onClick = {
                    result = shareOf(amount, people)?.let { eachPays.format(formatAmount(it)) } ?: invalid
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.split))
            }
            result?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
private fun NumberField(
    name: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        label = { Text(name) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}
