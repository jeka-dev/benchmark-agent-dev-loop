package com.example.notes

import android.content.Context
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.settings by preferencesDataStore("settings")
private val ALPHABETICAL = booleanPreferencesKey("alphabetical")

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = database(applicationContext).notes()
        setContent { MaterialTheme { NotesScreen(dao, applicationContext) } }
    }

    companion object {
        private var instance: NoteDatabase? = null

        fun database(context: Context) = instance
            ?: Room.databaseBuilder(context, NoteDatabase::class.java, "notes.db").build().also { instance = it }
    }
}

@Composable
fun NotesScreen(dao: NoteDao, context: Context) {
    val notes by remember { dao.all() }.collectAsState(emptyList())
    val alphabetical by remember { context.settings.data.map { it[ALPHABETICAL] ?: false } }.collectAsState(false)
    var draft by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.safeDrawingPadding()) {
        TextField(draft, { draft = it }, Modifier.fillMaxWidth().semantics { contentDescription = "New note" })
        Row {
            Button({
                noteOf(draft)?.let { note ->
                    draft = ""
                    scope.launch { dao.insert(note) }
                }
            }) { Text("Add") }
            TextButton({ scope.launch { context.settings.edit { it[ALPHABETICAL] = !alphabetical } } }) {
                Text(if (alphabetical) "Sort: A-Z" else "Sort: newest")
            }
        }
        LazyColumn {
            items(ordered(notes, alphabetical), key = { it.id }) { note ->
                Row {
                    Text(note.text, Modifier.weight(1f))
                    val pin = if (note.pinned) "Unpin" else "Pin"
                    TextButton(
                        { scope.launch { dao.update(note.copy(pinned = !note.pinned)) } },
                        Modifier.semantics { contentDescription = "$pin ${note.text}" }
                    ) { Text(pin) }
                    TextButton(
                        { scope.launch { dao.delete(note) } },
                        Modifier.semantics { contentDescription = "Delete ${note.text}" }
                    ) { Text("Delete") }
                }
            }
        }
    }
}
