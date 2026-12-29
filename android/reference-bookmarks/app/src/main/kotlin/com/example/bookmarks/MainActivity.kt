package com.example.bookmarks

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var all by mutableStateOf(emptyList<Bookmark>())
    private var before by mutableStateOf<List<Bookmark>?>(null)
    private var title by mutableStateOf("")
    private var address by mutableStateOf("")
    private var search by mutableStateOf("")
    private var invalid by mutableStateOf(false)
    private val file get() = getSharedPreferences("bookmarks", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        all = fromText(file.getString("all", "")!!)
        if (savedInstanceState == null) receive(intent) else {
            title = savedInstanceState.getString("title", "")
            address = savedInstanceState.getString("address", "")
            search = savedInstanceState.getString("search", "")
        }
        setContent { MaterialTheme { Screen() } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("title", title)
        outState.putString("address", address)
        outState.putString("search", search)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> {
                title = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                address = firstAddress(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
            }
            Intent.ACTION_VIEW -> {
                title = intent.data?.getQueryParameter("title").orEmpty()
                address = intent.data?.getQueryParameter("url").orEmpty()
            }
        }
    }

    private fun change(after: List<Bookmark>) {
        all = after
        file.edit().putString("all", toText(after)).apply()
    }

    @Composable
    private fun Screen() = Column(Modifier.safeDrawingPadding()) {
        Field("Title", title) { title = it }
        Field("Address", address) { address = it }
        Row {
            Button({
                invalid = !isValid(title, address)
                if (!invalid) {
                    change(save(all, title, address))
                    title = ""
                    address = ""
                }
            }) { Text("Save") }
            if (invalid) Text("Invalid bookmark")
            before?.let { old ->
                TextButton({ change(old); before = null }) { Text("Undo") }
                LaunchedEffect(old) { delay(8000); before = null }
            }
        }
        Field("Search", search) { search = it }
        LazyColumn {
            items(shown(all, search), key = { it.address }) { bookmark ->
                Row {
                    Column(Modifier.weight(1f)) { Text(bookmark.title); Text(bookmark.address) }
                    Symbol(if (bookmark.favorite) "Unfavorite ${bookmark.title}" else "Favorite ${bookmark.title}", "★") {
                        change(all.map { if (it == bookmark) it.copy(favorite = !it.favorite) else it })
                    }
                    Symbol("Delete ${bookmark.title}", "×") { before = all; change(all - bookmark) }
                }
            }
        }
    }

    @Composable
    private fun Symbol(name: String, symbol: String, onClick: () -> Unit) =
        TextButton(onClick, Modifier.semantics { contentDescription = name }) { Text(symbol) }

    @Composable
    private fun Field(name: String, value: String, onChange: (String) -> Unit) =
        TextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = name }, singleLine = true)
}
