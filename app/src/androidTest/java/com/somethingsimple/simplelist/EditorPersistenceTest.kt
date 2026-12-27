package com.somethingsimple.simplelist

import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.content.res.Configuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.somethingsimple.simplelist.view.note.shareText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.somethingsimple.simplelist.data.NotesRepository
import com.somethingsimple.simplelist.view.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorPersistenceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun node(tag: String) = compose.onNodeWithTag(tag)

    private fun waitForTag(tag: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    // The IME moves the toolbar independently of Compose's test clock.
    private fun tapBar(tag: String) {
        waitForTag(tag)
        var bounds = node(tag).fetchSemanticsNode().boundsInRoot
        var since = SystemClock.uptimeMillis()
        compose.waitUntil(5_000) {
            val current = node(tag).fetchSemanticsNode().boundsInRoot
            if (current != bounds) {
                bounds = current
                since = SystemClock.uptimeMillis()
            }
            SystemClock.uptimeMillis() - since >= 350
        }
        node(tag).assertIsDisplayed().performClick()
    }

    private fun withNewNote(test: suspend (NotesRepository, Long) -> Unit) = runBlocking {
        val notes = (compose.activity.application as NoteApplication).notes
        val previous = notes.notes.first().map { it.id }.toSet()
        waitForTag("create")
        node("create").performClick()
        compose.waitForIdle()
        val created = withTimeout(5_000) {
            notes.notes.first { rows -> rows.any { it.id !in previous } }.single { it.id !in previous }
        }
        try {
            waitForTag("title")
            test(notes, created.id)
        } finally {
            notes.delete(created.id)
        }
    }

    @Test
    fun opensNoteList() {
        node("notes").assertIsDisplayed()
        waitForTag("create")
        node("create").assertIsDisplayed()
    }

    @Test
    fun systemBackPersistsTitleAndCheckedItem() = withNewNote { notes, id ->
        node("title").performTextInput("Shopping")
        tapBar("addTask")
        waitForTag("item-0")
        node("item-0").assertIsFocused().performTextInput("Tea")
        node("check-0").performClick()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForTag("note-$id")
        val saved = requireNotNull(notes.read(id))
        assertEquals("Shopping", saved.note.title)
        assertEquals("Tea", saved.items.single().text)
        assertEquals(true, saved.items.single().checked)
    }

    @Test
    fun nextMovesFocusAndDoneSavesAfterRecreation() = withNewNote { notes, id ->
        node("title").performTextInput("Weekend")
        tapBar("addTask")
        waitForTag("item-0")
        node("item-0").performTextInput("Flowers")
        node("item-0").performImeAction()
        waitForTag("item-1")
        node("item-1").assertIsFocused().performTextInput("Bread")
        node("check-1").performClick()
        compose.activityRule.scenario.recreate()
        waitForTag("item-1")
        node("item-1").assertTextContains("Bread")
        node("check-1").assertIsOn()
        tapBar("addText")
        waitForTag("item-2")
        node("item-2").assertIsFocused().performTextInput("Line one\nLine two")
        node("done").performClick()
        waitForTag("note-$id")
        val content = requireNotNull(notes.read(id))
        assertEquals(listOf("Flowers", "Bread", "Line one\nLine two"), content.items.map { it.text })
        assertEquals("Weekend\n☐ Flowers\n☑ Bread\nLine one\nLine two", content.shareText())
        compose.onNodeWithText("Weekend").performClick()
        waitForTag("item-2")
        node("item-2").assertTextContains("Line two", substring = true)
        node("editorBack").performClick()
        waitForTag("note-$id")
    }

    @Test
    fun portraitAndLandscapeKeepDraftAndFocus() = withNewNote { notes, id ->
        node("title").performTextInput("Trip")
        node("title").performImeAction()
        waitForTag("item-0")
        node("item-0").assertIsFocused().performTextInput("First stop")
        for (orientation in listOf(Configuration.ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_PORTRAIT)) {
            compose.activityRule.scenario.onActivity {
                it.requestedOrientation = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            compose.waitUntil(5_000) { compose.activity.resources.configuration.orientation == orientation }
            waitForTag("item-0")
            node("item-0").assertTextContains("First stop").performClick()
            node("item-0").assertIsFocused().assertIsDisplayed()
            node("addTask").assertIsDisplayed()
        }
        node("editorBack").performClick()
        waitForTag("note-$id")
        assertEquals("First stop", notes.read(id)?.items?.single()?.text)
    }

    @Test
    fun dragSwipeUndoAndAutosave() = withNewNote { notes, id ->
        tapBar("addTask")
        waitForTag("item-0")
        node("item-0").performTextInput("First")
        node("check-0").performClick()
        tapBar("addTask")
        waitForTag("item-1")
        node("item-1").performTextInput("Second")
        compose.waitForIdle()
        val distance = node("handle-1").fetchSemanticsNode().boundsInRoot.center -
            node("handle-0").fetchSemanticsNode().boundsInRoot.center
        node("handle-0").performTouchInput {
            down(center)
            for (i in 1..16) moveBy(distance / 12f, delayMillis = 30)
            up()
        }
        compose.waitForIdle()
        node("item-1").assertTextContains("First")
        node("check-1").assertIsOn()
        node("row-1").performTouchInput {
            swipe(Offset(width * 0.78f, centerY), Offset(width * 0.05f, centerY), 250)
        }
        val undo = compose.activity.getString(R.string.undo)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(undo).fetchSemanticsNodes().isNotEmpty() }
        node("item-1").assertDoesNotExist()
        compose.onNodeWithText(undo).performClick()
        waitForTag("item-1")
        node("check-1").assertIsOn()
        withTimeout(5_000) {
            notes.notes.first { rows -> rows.any { it.id == id && it.preview == "Second\nFirst" } }
        }
        node("done").performClick()
        waitForTag("note-$id")
        assertEquals(listOf(false, true), notes.read(id)?.items?.map { it.checked })
    }
}
