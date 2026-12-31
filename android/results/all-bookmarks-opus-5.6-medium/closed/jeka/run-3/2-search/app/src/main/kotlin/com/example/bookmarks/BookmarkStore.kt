package com.example.bookmarks

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/** Keeps the bookmarks on the device, as JSON in the preferences. */
class BookmarkStore(context: Context) {

    private val preferences = context.getSharedPreferences("bookmarks", Context.MODE_PRIVATE)

    fun load(): List<Bookmark> {
        val array = JSONArray(preferences.getString(KEY, null) ?: return emptyList())
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            Bookmark(
                id = item.getLong("id"),
                title = item.getString("title"),
                address = item.getString("address"),
                // Absent from what the version 1.0.0 saved
                favorite = item.optBoolean("favorite", false),
            )
        }
    }

    /** Written when it returns: nothing is lost if the application is killed right after. */
    fun save(bookmarks: List<Bookmark>) {
        val array = JSONArray()
        bookmarks.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("address", it.address)
                    .put("favorite", it.favorite),
            )
        }
        preferences.edit(commit = true) { putString(KEY, array.toString()) }
    }

    private companion object {
        const val KEY = "bookmarks"
    }
}
