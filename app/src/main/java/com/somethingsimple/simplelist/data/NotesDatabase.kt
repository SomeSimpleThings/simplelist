package com.somethingsimple.simplelist.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [Note::class, NoteItem::class], version = 1)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao
}
