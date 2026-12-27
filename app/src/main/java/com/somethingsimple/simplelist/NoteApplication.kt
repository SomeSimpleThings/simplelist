package com.somethingsimple.simplelist

import android.app.Application
import androidx.room.Room
import com.somethingsimple.simplelist.data.NotesDatabase
import com.somethingsimple.simplelist.data.NotesRepository
import com.somethingsimple.simplelist.data.SettingsRepository
import com.somethingsimple.simplelist.data.settingsStore

class NoteApplication : Application() {
    val settings by lazy { SettingsRepository(settingsStore) }

    val notes by lazy {
        val db = Room.databaseBuilder(this, NotesDatabase::class.java, "simplelist.db").build()
        NotesRepository(db.notes())
    }
}
