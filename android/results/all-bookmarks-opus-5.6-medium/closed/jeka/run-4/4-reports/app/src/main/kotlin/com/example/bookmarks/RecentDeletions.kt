package com.example.bookmarks

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The bookmarks that can still be brought back, each one for [UNDO_TIME] after its deletion. */
class RecentDeletions(private val scope: CoroutineScope) {

    // Compared by identity: the same bookmark may be deleted, brought back, and deleted again.
    class Deletion(val bookmark: Bookmark)

    private val _pending = MutableStateFlow(emptyList<Deletion>())
    val pending: StateFlow<List<Deletion>> = _pending.asStateFlow()

    fun add(bookmark: Bookmark) {
        val deletion = Deletion(bookmark)
        _pending.update { it + deletion }
        scope.launch {
            delay(UNDO_TIME)
            _pending.update { it - deletion }
        }
    }

    /** Takes out the last deleted bookmark, or returns `null` when it is too late. */
    fun takeLast(): Bookmark? {
        val last = _pending.value.lastOrNull() ?: return null
        _pending.update { it - last }
        return last.bookmark
    }

    companion object {
        val UNDO_TIME = 10.seconds
    }
}
