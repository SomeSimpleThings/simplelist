package com.somethingsimple.simplelist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class NoteDao {
    @Query(
        """
        SELECT id, title, COALESCE((
            SELECT group_concat(text, char(10)) FROM (
                SELECT text FROM note_items WHERE noteId = notes.id ORDER BY position LIMIT 4
            )
        ), '') AS preview
        FROM notes ORDER BY position, id
        """
    )
    abstract fun previews(): Flow<List<NotePreview>>

    @Query("SELECT * FROM notes WHERE id = :id")
    protected abstract suspend fun findNote(id: Long): Note?

    @Query("SELECT * FROM note_items WHERE noteId = :id ORDER BY position")
    abstract suspend fun items(id: Long): List<NoteItem>

    @Transaction
    open suspend fun read(id: Long): NoteContent? =
        findNote(id)?.let { NoteContent(it, items(id)) }

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM notes")
    protected abstract suspend fun nextPosition(): Long

    @Insert
    protected abstract suspend fun insert(note: Note): Long

    @Insert
    protected abstract suspend fun insertItems(items: List<NoteItem>)

    @Transaction
    open suspend fun create(): Long = insert(Note(position = nextPosition()))

    @Query("UPDATE notes SET title = :title WHERE id = :id")
    protected abstract suspend fun rename(id: Long, title: String): Int

    @Query("DELETE FROM note_items WHERE noteId = :id")
    protected abstract suspend fun clearItems(id: Long)

    @Transaction
    open suspend fun save(content: NoteContent) {
        val id = content.note.id
        require(content.items.all { it.noteId == id })
        check(rename(id, content.note.title) == 1) { "Note no longer exists" }
        // Replace the ordered rows together so swaps cannot violate the unique position index.
        clearItems(id)
        insertItems(content.items.mapIndexed { index, item -> item.copy(position = index) })
    }

    @Query("UPDATE notes SET position = :position WHERE id = :id")
    protected abstract suspend fun move(id: Long, position: Long)

    @Transaction
    open suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> move(id, index.toLong()) }
    }

    @Query("DELETE FROM notes WHERE id = :id")
    protected abstract suspend fun remove(id: Long)

    @Transaction
    open suspend fun delete(id: Long): NoteContent? = read(id)?.also { remove(id) }

    @Transaction
    open suspend fun restore(content: NoteContent) {
        insert(content.note)
        insertItems(content.items)
    }
}
