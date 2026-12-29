package com.example.split

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.core.amountText

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Screen() } }
    }

    @Composable
    private fun Screen() {
        var amount by rememberSaveable { mutableStateOf("") }
        var people by rememberSaveable { mutableStateOf("") }
        var answer by rememberSaveable { mutableStateOf("") }
        Column(Modifier.safeDrawingPadding()) {
            Field(getString(R.string.amount), amount) { amount = it }
            Field(getString(R.string.people), people) { people = it }
            Button({
                answer = share(amount, people)?.let { getString(R.string.pays, amountText(it, resources.configuration.locales[0])) }
                    ?: getString(R.string.invalid)
            }) { Text(getString(R.string.split)) }
            Text(answer)
        }
    }

    @Composable
    private fun Field(name: String, value: String, onChange: (String) -> Unit) =
        TextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = name })
}
