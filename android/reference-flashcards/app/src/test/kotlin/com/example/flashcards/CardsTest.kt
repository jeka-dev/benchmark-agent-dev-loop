package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardsTest {
    private val a = Card("a", "1")
    private val b = Card("b", "2")

    @Test
    fun imports() {
        assertEquals(listOf(a, b), import(listOf(a), "b ; 2\nA;3\nB;4\nnothing\n;5\nc; "))
        assertEquals(listOf(a), add(listOf(a), " ", "x"))
        assertEquals(listOf(a, b), fromText(toText(listOf(a, b))))
        assertEquals(emptyList<Card>(), fromText(toText(emptyList())))
    }

    @Test
    fun reviews() {
        val review = Review(listOf(a, b)).again()
        assertEquals(listOf(b, a), review.left)
        assertEquals(2 to 3, review.position to review.total)
        assertEquals("Finished: 2 known, 1 again", review.known().known().summary())
    }
}
