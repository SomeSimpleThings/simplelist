package com.somethingsimple.simplelist

import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.content.res.Configuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import com.somethingsimple.simplelist.view.note.shareText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.somethingsimple.simplelist.data.Note
import com.somethingsimple.simplelist.data.NoteContent
import com.somethingsimple.simplelist.data.NoteItem
import com.somethingsimple.simplelist.data.NotesRepository
import com.somethingsimple.simplelist.data.ThemeMode
import com.somethingsimple.simplelist.view.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        waitForTag("notes")
        node("notes").assertIsDisplayed()
        waitForTag("create")
        node("create").assertIsDisplayed()
    }

    @Test
    fun changingThemeKeepsFocusedDraft() = withNewNote { notes, id ->
        val activity = compose.activity
        val settings = (activity.application as NoteApplication).settings
        val initial = settings.appearance.first()
        fun lightBars() = compose.runOnIdle {
            WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                .isAppearanceLightStatusBars
        }
        try {
            val wasLight = lightBars()
            node("title").performClick().performTextInput("Weekend")
            settings.setTheme(if (wasLight) ThemeMode.DARK else ThemeMode.LIGHT)
            compose.waitUntil(5_000) { lightBars() != wasLight }
            node("title").assertIsFocused().assertTextContains("Weekend")
            node("title").performTextInput(" plans")
            node("done").performClick()
            waitForTag("note-$id")
            assertEquals("Weekend plans", notes.read(id)?.note?.title)
            node("note-$id").performClick()
            waitForTag("title")
            node("title").assertTextContains("Weekend plans")
            node("done").performClick()
            waitForTag("create")
        } finally {
            settings.setTheme(initial.theme)
        }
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
        fun waitForDraft() {
            val draft = hasTestTag("item-0") and isFocused() and hasText("First stop")
            compose.waitUntil(5_000) {
                compose.onAllNodes(draft).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(draft).assertIsDisplayed()
        }
        waitForDraft()
        for (orientation in listOf(Configuration.ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_PORTRAIT)) {
            compose.activityRule.scenario.onActivity {
                it.requestedOrientation = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            compose.waitUntil(5_000) { compose.activity.resources.configuration.orientation == orientation }
            waitForDraft()
            node("addTask").assertIsDisplayed()
        }
        node("editorBack").performClick()
        waitForTag("note-$id")
        assertEquals("First stop", notes.read(id)?.items?.single()?.text)
    }

    @Test
    fun holdingHandleAtEdgeMovesBlockBeyondInitialViewport() = runBlocking {
        val notes = (compose.activity.application as NoteApplication).notes
        val id = notes.create()
        try {
            val blocks = List(36) { NoteItem(id, "Block $it", position = it) }
            notes.save(NoteContent(Note(id, "Long list"), blocks))
            waitForTag("note-$id")
            node("note-$id").performClick()
            waitForTag("handle-0")
            compose.waitForIdle()
            val list = node("editorRows")
            val bounds = list.fetchSemanticsNode().boundsInRoot
            val start = node("handle-0").fetchSemanticsNode().boundsInRoot.center - bounds.topLeft
            val visible = compose.onAllNodes(hasText("Block", substring = true))
                .fetchSemanticsNodes().size
            assertTrue(visible > 0)
            compose.mainClock.autoAdvance = false
            try {
                list.performTouchInput {
                    down(start)
                    val distance = Offset(0f, height - start.y - 6f)
                    for (step in 1..16) moveBy(distance / 16f, delayMillis = 20)
                }
                compose.mainClock.advanceTimeBy(1_500)
                list.performTouchInput { up() }
            } finally {
                compose.mainClock.autoAdvance = true
            }
            node("done").performClick()
            waitForTag("note-$id")
            val saved = requireNotNull(notes.read(id)).items.map { it.id }
            val moved = blocks.first().id
            assertTrue("Block did not leave the original viewport", saved.indexOf(moved) >= visible)
            assertEquals(blocks.drop(1).map { it.id }, saved.filterNot { it == moved })
            assertEquals(blocks.size, saved.size)
        } finally {
            notes.delete(id)
        }
    }

    @Test
    fun accessibleActionsReorderAndRemoveTheSelectedBlock() = withNewNote { notes, id ->
        tapBar("addTask")
        waitForTag("item-0")
        node("item-0").performTextInput("Tea")
        node("item-0").performImeAction()
        waitForTag("item-1")
        node("item-1").performTextInput("Coffee")
        node("check-1").assertContentDescriptionEquals("Coffee")
        node("handle-1").assertContentDescriptionEquals(compose.activity.getString(R.string.editor_move, 2))

        fun performRowAction(index: Int, label: Int) {
            val name = compose.activity.getString(label)
            val actions = node("handle-$index").fetchSemanticsNode().config[SemanticsActions.CustomActions]
            val action = actions.single { it.label == name }
            compose.runOnIdle { assertTrue(action.action()) }
            compose.waitForIdle()
        }

        performRowAction(1, R.string.move_up)
        node("item-0").assertTextContains("Coffee")
        node("check-0").assertContentDescriptionEquals("Coffee")
        performRowAction(1, R.string.editor_remove)
        node("item-1").assertDoesNotExist()
        node("done").performClick()
        waitForTag("note-$id")
        assertEquals("Coffee", notes.read(id)?.items?.single()?.text)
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
