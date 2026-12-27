package com.somethingsimple.simplelist.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "notes-test-${UUID.randomUUID()}.db"
    private lateinit var db: NotesDatabase
    private lateinit var repository: NotesRepository

    @Before
    fun open() {
        db = Room.databaseBuilder(context, NotesDatabase::class.java, name).build()
        repository = NotesRepository(db.notes())
    }

    @After
    fun close() {
        db.close()
        context.deleteDatabase(name)
    }

    @Test
    fun editsSurviveReopenAndPreviewTracksItemOrder() = runBlocking {
        val first = repository.create()
        val second = repository.create()
        val text = NoteItem(first, text = "Milk")
        val task = NoteItem(first, text = "Tea", checkable = true)
        val note = Note(id = first, title = "Shopping")
        repository.save(NoteContent(note, listOf(text, task, NoteItem(first, "Remove me"))))
        repository.reorder(listOf(second, first))
        repository.save(NoteContent(note, listOf(task.copy(checked = true), text)))

        db.close()
        open()
        val restored = requireNotNull(repository.read(first))
        assertEquals("Shopping", restored.note.title)
        assertEquals(listOf(task.copy(checked = true), text.copy(position = 1)), restored.items)
        val previews = withTimeout(5_000) { repository.notes.first() }
        assertEquals(listOf(second, first), previews.map { it.id })
        assertEquals("", previews.first().preview)
        assertEquals("Tea\nMilk", previews.last().preview)
    }

    @Test
    fun deletionCascadesAndUndoRestoresOnlyThatNote() = runBlocking {
        val id = repository.create()
        val other = repository.create()
        val original = NoteContent(Note(id, "Title"), listOf(NoteItem(id, "Row")))
        repository.save(original)
        val deleted = requireNotNull(repository.delete(id))
        assertNull(repository.read(id))
        assertTrue(db.notes().items(id).isEmpty())
        assertEquals(other, repository.notes.first().single().id)
        repository.restore(deleted)
        assertEquals(original, repository.read(id))
    }

    @Test
    fun failedItemInsertRollsBackTitleAndRows() = runBlocking {
        val id = repository.create()
        val row = NoteItem(id, "Original")
        val original = NoteContent(Note(id, "Title"), listOf(row))
        repository.save(original)
        val result = runCatching {
            repository.save(NoteContent(Note(id, "Changed"), listOf(row, row)))
        }
        assertTrue(result.isFailure)
        assertEquals(original, repository.read(id))
    }
}
