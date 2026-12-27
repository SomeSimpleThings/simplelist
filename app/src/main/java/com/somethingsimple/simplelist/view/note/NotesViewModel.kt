package com.somethingsimple.simplelist.view.note

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somethingsimple.simplelist.data.NoteContent
import com.somethingsimple.simplelist.data.NoteItem
import com.somethingsimple.simplelist.data.NotesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SaveStatus { Loading, Missing, Saving, Saved, Failed }

data class EditorUiState(
    val content: NoteContent? = null,
    val status: SaveStatus = SaveStatus.Loading,
)

class NotesViewModel(
    private val repository: NotesRepository,
    private val id: Long,
) : ViewModel() {
    private val draft = MutableStateFlow(EditorUiState())
    val state = draft.asStateFlow()
    private var saved: NoteContent? = null
    private var pending: Job? = null
    private val writes = Mutex()

    init {
        viewModelScope.launch {
            saved = repository.read(id)
            draft.value = EditorUiState(saved, if (saved == null) SaveStatus.Missing else SaveStatus.Saved)
        }
    }

    private val items get() = draft.value.content?.items.orEmpty()

    fun titleChanged(title: String) {
        val current = draft.value.content ?: return
        edit(current.copy(note = current.note.copy(title = title)))
    }

    fun changeItem(itemId: String, change: (NoteItem) -> NoteItem) {
        val index = items.indexOfFirst { it.id == itemId }
        if (index >= 0) changeItems { set(index, change(get(index))) }
    }

    fun add(checkable: Boolean, after: String? = null): String {
        val item = NoteItem(noteId = id, checkable = checkable)
        val index = items.indexOfFirst { it.id == after }
        changeItems { if (index < 0) add(item) else add(index + 1, item) }
        return item.id
    }

    fun move(itemId: String, targetId: String) {
        val from = items.indexOfFirst { it.id == itemId }
        val to = items.indexOfFirst { it.id == targetId }
        if (from >= 0 && to >= 0 && from != to) changeItems { add(to, removeAt(from)) }
    }

    fun remove(itemId: String) {
        changeItems { removeAll { it.id == itemId } }
    }

    fun restore(item: NoteItem, index: Int) {
        if (items.none { it.id == item.id }) changeItems { add(index.coerceAtMost(size), item) }
    }

    private fun changeItems(change: MutableList<NoteItem>.() -> Unit) {
        val current = draft.value.content ?: return
        edit(current.copy(items = current.items.toMutableList().apply(change)))
    }

    private fun edit(updated: NoteContent) {
        if (draft.value.content == updated) return
        draft.value = EditorUiState(updated, SaveStatus.Saving)
        pending?.cancel()
        pending = viewModelScope.launch {
            delay(350)
            pending = null // Further edits may cancel the delay, never an in-flight write.
            flush()
        }
    }

    fun saveNow() {
        viewModelScope.launch { flush() }
    }

    // A close request may arrive during autosave. Recheck the latest draft inside the lock.
    suspend fun flush(): Boolean = writes.withLock {
        pending?.cancel()
        pending = null
        try {
            while (true) {
                val current = draft.value.content ?: return@withLock true
                if (current == saved) break
                repository.save(current)
                saved = current
            }
            draft.value = draft.value.copy(status = SaveStatus.Saved)
            true
        } catch (_: SQLiteException) {
            draft.value = draft.value.copy(status = SaveStatus.Failed)
            false
        }
    }
}

internal fun NoteContent.shareText(): String = buildList {
    if (note.title.isNotBlank()) add(note.title)
    for (item in items) {
        add(when {
            !item.checkable -> item.text
            item.checked -> "☑ " + item.text
            else -> "☐ " + item.text
        })
    }
}.joinToString("\n")
