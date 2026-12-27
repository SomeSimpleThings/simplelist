package com.somethingsimple.simplelist.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val position: Long = 0,
)

@Entity(
    tableName = "note_items",
    foreignKeys = [
        ForeignKey(
            entity = Note::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["noteId", "position"], unique = true)],
)
data class NoteItem(
    val noteId: Long,
    val text: String = "",
    val checkable: Boolean = false,
    val checked: Boolean = false,
    val position: Int = 0,
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
)

data class NoteContent(val note: Note, val items: List<NoteItem>)

data class NotePreview(val id: Long, val title: String, val preview: String)
