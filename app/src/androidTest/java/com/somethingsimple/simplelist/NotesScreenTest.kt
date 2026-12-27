package com.somethingsimple.simplelist

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import com.somethingsimple.simplelist.data.Note
import com.somethingsimple.simplelist.data.NoteContent
import com.somethingsimple.simplelist.data.NoteItem
import com.somethingsimple.simplelist.view.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotesScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForTag(tag: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun settingsReturnsToNotes() {
        compose.onNodeWithTag("settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.settings)).assertIsDisplayed()
        pressBack()
        waitForTag("create")
    }

    @Test
    fun dragSwipeUndoAndReopen() = runBlocking {
        val repo = (compose.activity.application as NoteApplication).notes
        val first = repo.create()
        val second = repo.create()
        try {
            repo.save(NoteContent(Note(first, "Market"), listOf(NoteItem(first, "Tea"))))
            repo.save(NoteContent(Note(second, "Plans"), listOf(NoteItem(second, "Walk"))))
            waitForTag("note-$second")
            compose.waitForIdle()
            val top = compose.onNodeWithTag("note-$first")
            val bottom = compose.onNodeWithTag("note-$second")
            val distance = bottom.fetchSemanticsNode().boundsInRoot.center -
                top.fetchSemanticsNode().boundsInRoot.center
            top.performTouchInput {
                down(center)
                advanceEventTime(750)
                for (i in 1..12) moveBy(distance / 12f, delayMillis = 32)
                up()
            }
            compose.waitForIdle()
            withTimeout(5_000) {
                repo.notes.first { rows -> rows.indexOfFirst { it.id == second } < rows.indexOfFirst { it.id == first } }
            }
            compose.activityRule.scenario.recreate()
            waitForTag("note-$first")
            compose.waitForIdle()
            val positions = repo.notes.first().map { it.id }
            assertEquals(listOf(second, first), positions.filter { it == first || it == second })
            top.performTouchInput { swipeLeft() }
            val label = compose.activity.getString(R.string.undo)
            compose.waitUntil(5_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(null, repo.read(first))
            compose.onNodeWithText(label).performClick()
            waitForTag("note-$first")
            assertEquals("Tea", repo.read(first)?.items?.single()?.text)
            compose.onNodeWithText("Market").performClick()
            compose.waitForIdle()
            waitForTag("title")
            compose.onNodeWithTag("title").assertTextContains("Market")
            compose.onNodeWithTag("item-0").assertTextContains("Tea")
            pressBack()
            waitForTag("create")
        } finally {
            repo.delete(first)
            repo.delete(second)
        }
    }
}
