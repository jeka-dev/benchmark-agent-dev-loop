package com.example.notes

import com.example.notes.data.SettingsRepository
import com.example.notes.data.SortOrder
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Uses a real DataStore file. */
class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "settings.preferences_pb")

    /** Opens the file, as a new start of the application would, and closes it after [block]. */
    private fun session(block: suspend (SettingsRepository) -> Unit) = runBlocking {
        val job = Job()
        try {
            block(SettingsRepository.open(CoroutineScope(Dispatchers.IO + job)) { file })
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `the order is newest at first`() = session {
        assertEquals(SortOrder.NEWEST, it.sortOrder.first())
    }

    @Test
    fun `the order is kept when reopened`() {
        session { it.switchSortOrder() }
        session {
            assertEquals(SortOrder.ALPHABETICAL, it.sortOrder.first())
            it.switchSortOrder()
        }
        session { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }

    @Test
    fun `a damaged file gives the default order`() {
        file.writeText("not a preferences file")
        session { assertEquals(SortOrder.NEWEST, it.sortOrder.first()) }
    }
}
