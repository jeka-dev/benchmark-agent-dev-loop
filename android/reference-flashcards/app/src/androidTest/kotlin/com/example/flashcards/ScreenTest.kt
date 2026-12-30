package com.example.flashcards

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ScreenTest {
    @get:Rule
    val rule = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun empty() {
        context.getSharedPreferences("flashcards", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun open(intent: Intent = Intent()) = ActivityScenario.launch<MainActivity>(intent.setClass(context, MainActivity::class.java))
    private fun sees(text: String) = rule.onNodeWithText(text).assertIsDisplayed()
    private fun press(text: String) = rule.onNodeWithText(text).performClick()
    private fun delete(question: String) = rule.onNodeWithContentDescription("Delete $question").performClick()
    private fun shared(text: String) = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, text)

    private fun add(question: String) {
        rule.onNodeWithContentDescription("Question").performTextInput(question)
        rule.onNodeWithContentDescription("Answer").performTextInput("$question!")
        press("Add")
    }

    private fun answer(button: String) {
        press("Show answer")
        press(button)
    }

    @Test
    fun adds() {
        open().use { add("one"); sees("one"); sees("1 card") }
    }

    @Test
    fun deletes() {
        open().use { add("one"); delete("one"); sees("0 cards") }
    }

    @Test
    fun reviews() {
        open().use { add("one"); press("Review"); answer("Known"); sees("Finished: 1 known, 0 again") }
    }

    @Test
    fun reviewsAgain() {
        open().use { add("one"); press("Review"); answer("Again"); sees("2 / 2"); answer("Known"); sees("Finished: 1 known, 1 again") }
    }

    @Test
    fun imports() {
        open(shared("one;1\ntwo;2")).use { sees("2 cards imported"); sees("two") }
    }

    @Test
    fun keepsTheReview() {
        open().use { add("one"); add("two"); press("Review"); answer("Again"); it.recreate(); sees("2 / 3") }
    }

    @Test
    fun importsWhileOpen() {
        open().use {
            it.onActivity { activity -> activity.startActivity(shared("one;1").setClass(activity, MainActivity::class.java)) }
            rule.waitUntil(5000) { runCatching { sees("1 card imported") }.isSuccess }
        }
    }

    @Test
    fun importsOnce() {
        open(shared("one;1\ntwo;2")).use { delete("one"); it.recreate(); sees("1 card") }
    }
}
