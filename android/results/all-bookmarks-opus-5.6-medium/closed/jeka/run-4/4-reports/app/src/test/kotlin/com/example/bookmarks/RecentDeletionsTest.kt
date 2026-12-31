package com.example.bookmarks

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecentDeletionsTest {

    private val first = Bookmark(id = 1, title = "First", address = "https://example.com/1")
    private val second = Bookmark(id = 2, title = "Second", address = "https://example.com/2", favorite = true)

    @Test
    fun `a deletion can be undone for at least five seconds, then no more`() = runTest {
        val deletions = RecentDeletions(backgroundScope)
        deletions.add(first)
        advanceTimeBy(5.seconds)
        assertEquals(1, deletions.pending.value.size)

        advanceTimeBy(RecentDeletions.UNDO_TIME)
        assertTrue(deletions.pending.value.isEmpty())
        assertNull(deletions.takeLast())
    }

    @Test
    fun `several deletions are undone from the last one`() = runTest {
        val deletions = RecentDeletions(backgroundScope)
        deletions.add(first)
        deletions.add(second)

        assertEquals(second, deletions.takeLast())
        assertEquals(first, deletions.takeLast())
        assertNull(deletions.takeLast())
    }

    @Test
    fun `a bookmark deleted again has its whole time again`() = runTest {
        val deletions = RecentDeletions(backgroundScope)
        deletions.add(first)
        advanceTimeBy(RecentDeletions.UNDO_TIME - 1.seconds)
        deletions.takeLast()
        deletions.add(first)

        advanceTimeBy(RecentDeletions.UNDO_TIME - 1.milliseconds)
        assertEquals(first, deletions.takeLast())
    }
}
