package com.somethingsimple.simplelist

import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.somethingsimple.simplelist.data.Note
import com.somethingsimple.simplelist.data.NoteContent
import com.somethingsimple.simplelist.data.NoteItem
import com.somethingsimple.simplelist.data.ThemeMode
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
    fun applicationIdMatchesPlayRegistration() {
        assertEquals("com.somethingsimple.simplelist", compose.activity.packageName)
    }

    @Test
    fun settingsReturnsToNotes() {
        waitForTag("settings")
        compose.onNodeWithTag("settings").performClick()
        waitForTag("theme-system")
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.settings)).assertIsDisplayed()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForTag("create")
    }

    @Test
    fun privacyPolicyOpensOfflineAndSurvivesRecreation() {
        waitForTag("settings")
        compose.onNodeWithTag("settings").performClick()
        waitForTag("theme-system")
        val title = compose.activity.getString(R.string.privacy_title)
        val policy = compose.activity.getString(R.string.privacy_text)
        compose.onNodeWithText(title).performScrollTo().performClick()
        compose.onNodeWithText(policy).assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(policy).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(android.R.string.ok)).performClick()
        compose.onNodeWithText(policy).assertDoesNotExist()
    }

    @Test
    fun settingsSurviveRecreation() = runBlocking {
        val settings = (compose.activity.application as NoteApplication).settings
        val initial = settings.appearance.first()
        fun waitFor(matcher: SemanticsMatcher) {
            compose.waitUntil(5_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        }
        val dynamic = hasTestTag("dynamicColors")
        val toggled = if (initial.dynamicColors) isOff() else isOn()
        try {
            waitForTag("settings")
            compose.onNodeWithTag("settings").performClick()
            waitForTag("theme-system")
            for (mode in ThemeMode.entries) {
                val tag = "theme-${mode.key}"
                compose.onNodeWithTag(tag).performClick()
                waitFor(hasTestTag(tag) and isSelected())
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                compose.onNode(dynamic).performScrollTo().performClick()
                waitFor(dynamic and toggled)
            } else {
                compose.onNode(dynamic).assertDoesNotExist()
            }
            compose.activityRule.scenario.recreate()
            waitFor(hasTestTag("theme-dark") and isSelected())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) waitFor(dynamic and toggled)
            compose.onNodeWithTag("settingsBack").performClick()
            waitForTag("create")
        } finally {
            settings.setTheme(initial.theme)
            settings.setDynamicColors(initial.dynamicColors)
        }
    }

    @Test
    fun dragSwipeUndoAndReopen() = runBlocking {
        val repo = (compose.activity.application as NoteApplication).notes
        val first = repo.create()
        val second = repo.create()
        try {
            repo.save(NoteContent(Note(first, "Market"), listOf(NoteItem(first, "Tea"))))
            repo.save(NoteContent(Note(second, "Plans"), listOf(NoteItem(second, "Walk"))))
            // Wait for both saved previews. Creation emits empty, shorter cards first.
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Tea").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithText("Walk").fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            val top = compose.onNodeWithTag("note-$first")
            val bottom = compose.onNodeWithTag("note-$second")
            val distance = bottom.fetchSemanticsNode().boundsInRoot.center -
                top.fetchSemanticsNode().boundsInRoot.center
            top.performTouchInput { down(center) }
            compose.mainClock.advanceTimeBy(750)
            top.performTouchInput {
                for (i in 1..12) moveBy(distance / 12f, delayMillis = 32)
                up()
            }
            compose.waitForIdle()
            val after = bottom.fetchSemanticsNode().boundsInRoot.center -
                top.fetchSemanticsNode().boundsInRoot.center
            assertEquals(-distance.x, after.x, 1f)
            assertEquals(-distance.y, after.y, 1f)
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
            compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForTag("create")
        } finally {
            repo.delete(first)
            repo.delete(second)
        }
    }
}
