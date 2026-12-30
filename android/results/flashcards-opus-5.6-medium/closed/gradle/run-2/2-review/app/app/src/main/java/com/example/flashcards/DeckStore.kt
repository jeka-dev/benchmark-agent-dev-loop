package com.example.flashcards

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** Keeps the deck in a private file of the application. */
class DeckStore(context: Context) {

    // AtomicFile keeps the previous content if the application dies while writing.
    private val file = AtomicFile(File(context.filesDir, "cards.json"))

    fun load(): Deck {
        if (!file.baseFile.exists()) return Deck()
        val array = JSONArray(file.readFully().decodeToString())
        return Deck(
            List(array.length()) { index ->
                val card = array.getJSONObject(index)
                Card(card.getLong("id"), card.getString("question"), card.getString("answer"))
            },
        )
    }

    fun save(deck: Deck) {
        val array = JSONArray()
        deck.cards.forEach { card ->
            array.put(
                JSONObject()
                    .put("id", card.id)
                    .put("question", card.question)
                    .put("answer", card.answer),
            )
        }
        val stream = file.startWrite()
        try {
            stream.write(array.toString().encodeToByteArray())
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
    }

    fun clear() = file.delete()
}
