package com.somethingsimple.simplelist.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryTest {
    @Test
    fun importsAppearanceOnceAndReadsChangesFromDisk() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "settings-test-${UUID.randomUUID()}"
        val legacy = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val file = context.preferencesDataStoreFile(name)
        suspend fun withStore(block: suspend (SettingsRepository) -> Unit) {
            val job = Job()
            try {
                val store = PreferenceDataStoreFactory.create(
                    migrations = listOf(appearanceMigration(context, name)),
                    scope = CoroutineScope(Dispatchers.IO + job),
                    produceFile = { file },
                )
                block(SettingsRepository(store))
            } finally {
                job.cancelAndJoin()
            }
        }
        try {
            assertTrue(legacy.edit().putString("theme_mode", "dark").putBoolean("dynamic", false)
                .putBoolean("unrelated", true).commit())
            withStore { repository ->
                assertEquals(Appearance(ThemeMode.DARK, false), repository.appearance.first())
                assertFalse(legacy.contains("theme_mode"))
                assertFalse(legacy.contains("dynamic"))
                assertTrue(legacy.contains("unrelated"))
                repository.setTheme(ThemeMode.LIGHT)
                repository.setDynamicColors(true)
            }
            withStore { repository ->
                assertEquals(Appearance(ThemeMode.LIGHT, true), repository.appearance.first())
            }
        } finally {
            context.deleteSharedPreferences(name)
            file.delete()
        }
    }
}
