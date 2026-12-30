package com.example.bookmarks

import android.app.Application

class BookmarksApplication : Application() {
    val store by lazy { BookmarkStore(this) }
}
