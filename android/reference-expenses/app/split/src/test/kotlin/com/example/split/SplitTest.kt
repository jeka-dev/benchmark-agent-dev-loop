package com.example.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitTest {
    @Test
    fun roundsUp() {
        assertEquals(334L, share("10", "3"))
        assertEquals(330L, share("9,90", "3"))
        assertNull(share("10", "0"))
        assertNull(share("abc", "2"))
    }
}
