package com.somethingsimple.simplelist.view.folder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somethingsimple.simplelist.data.NoteContent
import com.somethingsimple.simplelist.data.NotePreview
import kotlinx.coroutines.flow.StateFlow
import com.somethingsimple.simplelist.data.NotesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FolderViewModel(private val repository: NotesRepository) : ViewModel() {
    val notes: StateFlow<List<NotePreview>?> = repository.notes.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), null,
    )

    suspend fun create() = repository.create()

    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repository.reorder(ids) }
    }

    suspend fun delete(id: Long) = repository.delete(id)

    fun restore(note: NoteContent) {
        viewModelScope.launch { repository.restore(note) }
    }
}
