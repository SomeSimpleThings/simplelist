package com.somethingsimple.simplelist.data

import kotlinx.coroutines.flow.distinctUntilChanged

class NotesRepository(private val dao: NoteDao) {
    val notes = dao.previews().distinctUntilChanged()

    suspend fun create() = dao.create()
    suspend fun read(id: Long) = dao.read(id)
    suspend fun save(content: NoteContent) = dao.save(content)
    suspend fun reorder(ids: List<Long>) = dao.reorder(ids)
    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun restore(content: NoteContent) = dao.restore(content)
}
