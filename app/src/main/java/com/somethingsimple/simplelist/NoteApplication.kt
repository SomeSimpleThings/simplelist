package com.somethingsimple.simplelist

import android.app.Application
import androidx.room.Room
import com.somethingsimple.simplelist.data.NotesDatabase
import com.somethingsimple.simplelist.data.NotesRepository

class NoteApplication : Application() {
    val notes by lazy {
        val db = Room.databaseBuilder(this, NotesDatabase::class.java, "simplelist.db").build()
        NotesRepository(db.notes())
    }
}
