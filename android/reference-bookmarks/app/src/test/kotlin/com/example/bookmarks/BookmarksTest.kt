package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarksTest {
    @Test
    fun validates() {
        assertTrue(isValid("a", " http://a "))
        listOf("ftp://a", "https://", "https://a b").forEach { assertFalse(it, isValid("a", it)) }
        assertEquals("https://a/b", firstAddress("see https://a/b now"))
    }

    @Test
    fun savesAnAddressOnce() {
        val all = save(save(listOf(Bookmark("a", "https://a.b", true)), "c", "https://c/x"), "d", "HTTPS://A.b/")
        assertEquals(listOf("d", "c"), shown(all, "").map { it.title })
        assertEquals(3, save(all, "e", "https://c/X").size)
        assertEquals(all, fromText(toText(all)))
    }
}
