package com.example.flashcards

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

class MainActivity : ComponentActivity() {
    private var all by mutableStateOf(emptyList<Card>())
    private var review by mutableStateOf<Review?>(null)
    private var question by mutableStateOf("")
    private var answer by mutableStateOf("")
    private var imported by mutableStateOf("")
    private val file get() = getSharedPreferences("flashcards", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        all = fromText(file.getString("all", "")!!)
        if (savedInstanceState == null) receive(intent) else {
            question = savedInstanceState.getString("question", "")
            answer = savedInstanceState.getString("answer", "")
            imported = savedInstanceState.getString("imported", "")
            savedInstanceState.getString("left")?.let {
                review = Review(fromText(it), savedInstanceState.getInt("position"), savedInstanceState.getInt("again"),
                    savedInstanceState.getBoolean("answered"))
            }
        }
        setContent { MaterialTheme { Column(Modifier.safeDrawingPadding()) { review?.let { ReviewScreen(it) } ?: ListScreen() } } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("question", question)
        outState.putString("answer", answer)
        outState.putString("imported", imported)
        review?.let {
            outState.putString("left", toText(it.left))
            outState.putInt("position", it.position)
            outState.putInt("again", it.again)
            outState.putBoolean("answered", it.answered)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        val before = all.size
        change(import(all, intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()))
        imported = count(all.size - before) + " imported"
        review = null
    }

    private fun change(after: List<Card>) {
        all = after
        file.edit().putString("all", toText(after)).apply()
    }

    @Composable
    private fun ListScreen() {
        Field("Question", question) { question = it }
        Field("Answer", answer) { answer = it }
        Row {
            Button({
                val after = add(all, question, answer)
                if (after != all) {
                    change(after)
                    question = ""
                    answer = ""
                }
            }) { Text("Add") }
            Button({ if (all.isNotEmpty()) review = Review(all) }) { Text("Review") }
        }
        Text(count(all.size))
        if (imported.isNotEmpty()) Text(imported)
        LazyColumn {
            items(all) { card ->
                Row {
                    Text(card.question, Modifier.weight(1f))
                    TextButton({ change(all - card) }, Modifier.semantics { contentDescription = "Delete ${card.question}" }) { Text("×") }
                }
            }
        }
    }

    @Composable
    private fun ReviewScreen(current: Review) {
        BackHandler { review = null }
        if (current.left.isEmpty()) {
            Text(current.summary())
            Button({ review = null }) { Text("Back to the list") }
            return
        }
        Text("${current.position} / ${current.total}")
        Text(current.left.first().question)
        if (current.answered) {
            Text(current.left.first().answer)
            Row {
                Button({ review = current.known() }) { Text("Known") }
                Button({ review = current.again() }) { Text("Again") }
            }
        } else Button({ review = current.copy(answered = true) }) { Text("Show answer") }
    }

    @Composable
    private fun Field(name: String, value: String, onChange: (String) -> Unit) =
        TextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = name }, singleLine = true)
}
