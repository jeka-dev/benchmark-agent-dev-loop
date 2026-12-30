package com.example.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRulesTest {

    @Test
    fun addressStartsWithHttpOrHttps() {
        assertTrue(isValidAddress("http://a"))
        assertTrue(isValidAddress("https://example.com/path?q=1#top"))
        assertFalse(isValidAddress(""))
        assertFalse(isValidAddress("example.com"))
        assertFalse(isValidAddress("ftp://example.com"))
        assertFalse(isValidAddress("see https://example.com"))
    }

    @Test
    fun addressHasSomethingAfterItsScheme() {
        assertFalse(isValidAddress("http://"))
        assertFalse(isValidAddress("https://"))
    }

    @Test
    fun addressHasNoSpace() {
        assertFalse(isValidAddress("https://example.com/a b"))
        assertFalse(isValidAddress("https://example.com/a\tb"))
        assertFalse(isValidAddress("https:// "))
    }

    @Test
    fun bookmarkIsKeptWithoutSurroundingSpaces() {
        assertEquals(
            BookmarkInput("My site", "https://example.com"),
            checkBookmark("  My site ", " https://example.com\n"),
        )
    }

    @Test
    fun bookmarkNeedsTitleAndValidAddress() {
        assertNull(checkBookmark("", "https://example.com"))
        assertNull(checkBookmark("   ", "https://example.com"))
        assertNull(checkBookmark("My site", "example.com"))
        assertNull(checkBookmark("My site", " https:// "))
    }

    @Test
    fun firstAddressOfTextIsFound() {
        assertEquals("https://a.com/x", findAddress("https://a.com/x"))
        assertEquals("http://a.com", findAddress("Look:\nhttp://a.com and https://b.com"))
        assertEquals("https://b.com", findAddress("http:// is not one, https://b.com is"))
        assertEquals("https://a.com", findAddress("at https://a.com\u00A0today"))
    }

    @Test
    fun textWithoutAddressGivesNone() {
        assertNull(findAddress(""))
        assertNull(findAddress("nothing at example.com"))
        assertNull(findAddress("https://..."))
    }

    @Test
    fun punctuationAroundAddressIsLeftOut() {
        assertEquals("https://a.com/x", findAddress("Read https://a.com/x."))
        assertEquals("https://a.com/x", findAddress("Good (see https://a.com/x)!"))
        assertEquals("https://a.com/x", findAddress("<https://a.com/x>"))
        assertEquals("https://a.com/x_(y)", findAddress("Read https://a.com/x_(y), please"))
        assertEquals("https://a.com/?q=1", findAddress("https://a.com/?q=1"))
    }
}
