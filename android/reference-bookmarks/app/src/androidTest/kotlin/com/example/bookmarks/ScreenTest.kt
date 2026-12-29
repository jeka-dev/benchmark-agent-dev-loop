package com.example.bookmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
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
        context.getSharedPreferences("bookmarks", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun open(intent: Intent = Intent()) = ActivityScenario.launch<MainActivity>(intent.setClass(context, MainActivity::class.java))
    private fun type(field: String, text: String) = rule.onNodeWithContentDescription(field).performTextInput(text)
    private fun holds(field: String, text: String) = rule.onNodeWithContentDescription(field).assertTextContains(text)
    private fun sees(text: String) = rule.onNodeWithText(text).assertIsDisplayed()
    private fun press(name: String) = rule.onNodeWithContentDescription(name).performClick()
    private fun shared(address: String) = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "see $address")

    private fun save(title: String, address: String = "https://$title.com") {
        type("Title", title)
        type("Address", address)
        rule.onNodeWithText("Save").performClick()
    }

    @Test
    fun saves() {
        open().use { save("news"); sees("news") }
    }

    @Test
    fun refuses() {
        open().use { save("news", "nothing"); sees("Invalid bookmark") }
    }

    @Test
    fun receives() {
        open(shared("https://a.b")).use { holds("Address", "https://a.b") }
    }

    @Test
    fun searches() {
        open().use {
            save("news")
            save("maps")
            type("Search", "NEW")
            sees("news")
            rule.onNodeWithText("maps").assertDoesNotExist()
        }
    }

    @Test
    fun marks() {
        open().use { save("news"); press("Favorite news"); rule.onNodeWithContentDescription("Unfavorite news").assertIsDisplayed() }
    }

    @Test
    fun opensALink() {
        open(Intent(Intent.ACTION_VIEW, Uri.parse("bookmarks://add?title=a%20b"))).use { holds("Title", "a b") }
    }

    @Test
    fun keepsWhatIsTyped() {
        open().use { type("Title", "half"); it.recreate(); holds("Title", "half") }
    }

    @Test
    fun receivesWhileOpen() {
        open().use {
            it.onActivity { activity -> activity.startActivity(shared("https://c.d").setClass(activity, MainActivity::class.java)) }
            rule.waitUntil(5000) { runCatching { holds("Address", "https://c.d") }.isSuccess }
        }
    }

    @Test
    fun undoes() {
        open().use { save("news"); press("Delete news"); rule.onNodeWithText("Undo").performClick(); sees("news") }
    }
}
