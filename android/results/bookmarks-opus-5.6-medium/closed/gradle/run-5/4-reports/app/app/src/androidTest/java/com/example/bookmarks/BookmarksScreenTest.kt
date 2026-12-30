package com.example.bookmarks

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.UiAutomation
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookmarksScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<BookmarksApplication>()

    // Unique, so that the tests do not depend on the bookmarks already on the device.
    private val title = "Example ${UUID.randomUUID()}"
    private val address = "https://example.com/${UUID.randomUUID()}"

    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    // The form and a few bookmarks only fit together on a phone held upright.
    @Before
    fun holdThePhoneUpright() {
        automation.setRotation(UiAutomation.ROTATION_FREEZE_0)
    }

    @After
    fun letThePhoneTurn() {
        automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    @After
    fun deleteSavedBookmarks() = runBlocking {
        application.repository.bookmarks.value
            .filter { it.title.startsWith(title) }
            .forEach { application.repository.delete(it.id) }
    }

    @Test
    fun savesABookmarkAndShowsItInTheList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Title").performTextInput("  $title ")
            compose.onNodeWithContentDescription("Address").performTextInput(" $address ")
            compose.onNodeWithText("Save").performClick()

            compose.waitUntil(5_000) { isInTheList(title) }
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(address).assertIsDisplayed()
            assertField("Title", "")
            assertField("Address", "")
        }
    }

    @Test
    fun showsThatABookmarkIsInvalid() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Invalid bookmark").assertDoesNotExist()
            compose.onNodeWithContentDescription("Title").performTextInput(title)
            compose.onNodeWithContentDescription("Address").performTextInput("example.com")
            compose.onNodeWithText("Save").performClick()

            compose.onNodeWithText("Invalid bookmark").assertIsDisplayed()
            assertField("Title", title)
            assertField("Address", "example.com")
            assertTrue(!isInTheList(title))
        }
    }

    @Test
    fun fillsTheFieldsWithASharedText() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(application.packageName)
            .putExtra(Intent.EXTRA_SUBJECT, title)
            .putExtra(Intent.EXTRA_TEXT, "Look at $address and https://example.org")
        // Null when the application does not propose itself for a shared text.
        val target = intent.resolveActivity(application.packageManager)
        assertEquals(MainActivity::class.java.name, target?.className)

        ActivityScenario.launch<MainActivity>(intent.setComponent(target)).use {
            assertField("Title", title)
            assertField("Address", address)
            assertTrue(!isInTheList(title))
        }
    }

    @Test
    fun fillsTheFieldsWithALink() {
        val linkTitle = "$title é & more"
        val linkAddress = "$address?a=1&b=2#c"
        val link = "bookmarks://add?title=${Uri.encode(linkTitle)}&url=${Uri.encode(linkAddress)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(application.packageName)
        // Null when the application does not open the link.
        val target = intent.resolveActivity(application.packageManager)
        assertEquals(MainActivity::class.java.name, target?.className)

        ActivityScenario.launch<MainActivity>(intent.setComponent(target)).use {
            assertField("Title", linkTitle)
            assertField("Address", linkAddress)
            assertTrue(!isInTheList(linkTitle))
        }
    }

    @Test
    fun searchesTheBookmarks() {
        ActivityScenario.launch(MainActivity::class.java).use {
            save("$title one", "$address/first")
            save("$title two", "$address/second")

            compose.onNodeWithContentDescription("Search").performTextInput("$title ONE".uppercase())
            compose.onNodeWithText("$title one").assertIsDisplayed()
            compose.onNodeWithText("$title two").assertDoesNotExist()

            compose.onNodeWithContentDescription("Search")
                .performTextReplacement("$address/SECOND".uppercase())
            compose.onNodeWithText("$title one").assertDoesNotExist()
            compose.onNodeWithText("$title two").assertIsDisplayed()

            compose.onNodeWithContentDescription("Search").performTextReplacement(" ")
            compose.onNodeWithText("$title one").assertIsDisplayed()
            compose.onNodeWithText("$title two").assertIsDisplayed()
        }
    }

    @Test
    fun putsTheFavoritesFirst() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val older = "$title older"
            val newer = "$title newer"
            save(older, "$address/older")
            save(newer, "$address/newer")
            assertTrue(top(newer) < top(older))

            compose.onNodeWithContentDescription("Favorite $older").performClick()
            compose.waitUntil(5_000) { isDescribed("Unfavorite $older") }
            assertTrue(top(older) < top(newer))

            compose.onNodeWithContentDescription("Unfavorite $older").performClick()
            compose.waitUntil(5_000) { isDescribed("Favorite $older") }
            assertTrue(top(newer) < top(older))
        }
    }

    @Test
    fun keepsWhatIsTypedWhenThePhoneIsTurned() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Title").performTextInput(title)
            compose.onNodeWithContentDescription("Address").performTextInput(address)
            compose.onNodeWithContentDescription("Search").performTextInput("find")

            turn(scenario, UiAutomation.ROTATION_FREEZE_90, Configuration.ORIENTATION_LANDSCAPE)
            try {
                assertField("Title", title)
                assertField("Address", address)
                assertField("Search", "find")
                // The user goes on typing in the same field, at the same place.
                compose.onNodeWithContentDescription("Search").assertIsFocused().assertIsDisplayed()
                compose.onNodeWithContentDescription("Search").performTextInput("er")
                assertField("Search", "finder")
            } finally {
                turn(scenario, UiAutomation.ROTATION_FREEZE_0, Configuration.ORIENTATION_PORTRAIT)
            }
        }
    }

    @Test
    fun fillsTheFieldsOfTheOpenApplicationWithASharedText() {
        fun share(subject: String, text: String) =
            Intent(application, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text)

        ActivityScenario.launch<MainActivity>(share("Before", "https://example.org")).use {
            lateinit var activity: MainActivity
            it.onActivity { opened -> activity = opened }
            assertField("Title", "Before")
            automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            compose.waitUntil(10_000) { activity.lifecycle.currentState == Lifecycle.State.CREATED }

            // The flags are those of the share sheet of Android.
            application.startActivity(
                share(title, address)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
                    .addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
            )

            // The application that was open is the one that comes back, not a second one.
            compose.waitUntil(10_000) { activity.lifecycle.currentState == Lifecycle.State.RESUMED }
            assertField("Title", title)
            assertField("Address", address)
            val tasks = application.getSystemService(ActivityManager::class.java).appTasks
            assertEquals(1, tasks.size)
        }
    }

    @Test
    fun bringsADeletedBookmarkBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val titles = listOf("$title 3", "$title 2", "$title 1")
            titles.reversed().forEachIndexed { index, each -> save(each, "$address/$index") }
            titles.take(2).forEach {
                compose.onNodeWithContentDescription("Favorite $it").performClick()
                compose.waitUntil(5_000) { isDescribed("Unfavorite $it") }
            }

            compose.onNodeWithContentDescription("Delete ${titles[1]}").performClick()
            compose.waitUntil(5_000) { !isInTheList(titles[1]) }
            val start = SystemClock.uptimeMillis()
            compose.waitUntil(5_000) { isShown("Undo") }
            while (SystemClock.uptimeMillis() - start < 5_000) {
                compose.onNodeWithText("Undo").assertIsDisplayed()
                Thread.sleep(200)
            }

            compose.onNodeWithText("Undo").performClick()
            compose.waitUntil(5_000) { isDescribed("Unfavorite ${titles[1]}") }
            assertEquals(titles, titles.sortedBy(::top))
            compose.waitUntil(5_000) { !isShown("Undo") }
        }
    }

    private fun turn(scenario: ActivityScenario<MainActivity>, rotation: Int, orientation: Int) {
        automation.setRotation(rotation)
        compose.waitUntil(10_000) {
            var current = 0
            scenario.onActivity { current = it.resources.configuration.orientation }
            current == orientation
        }
    }

    private fun save(title: String, address: String) {
        compose.onNodeWithContentDescription("Title").performTextInput(title)
        compose.onNodeWithContentDescription("Address").performTextInput(address)
        compose.onNodeWithText("Save").performClick()
        // Without a touch of the screen, Android gives the focus back to the first field, and keeps
        // the keyboard over the list.
        Espresso.closeSoftKeyboard()
        compose.waitUntil(5_000) { isInTheList(title) }
    }

    private fun top(text: String): Float =
        compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun isInTheList(title: String): Boolean = isDescribed("Delete $title")

    private fun isDescribed(description: String): Boolean =
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()

    private fun isShown(text: String): Boolean =
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun assertField(name: String, value: String) {
        compose.onNodeWithContentDescription(name).assert(
            SemanticsMatcher("contains exactly '$value'") {
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == value
            },
        )
    }
}
