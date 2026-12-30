package com.example.bookmarks

import android.app.Application

class BookmarksApplication : Application() {
    val repository by lazy { BookmarkRepository(this) }
}
