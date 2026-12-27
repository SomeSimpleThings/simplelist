package com.somethingsimple.simplelist.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class ThemeMode(val key: String) {
    SYSTEM("system"), LIGHT("light"), DARK("dark"),
}

data class Appearance(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColors: Boolean = true,
)

private val themeKey = stringPreferencesKey("theme_mode")
private val dynamicKey = booleanPreferencesKey("dynamic")

internal fun appearanceMigration(context: Context, name: String) =
    SharedPreferencesMigration(context, name, setOf(themeKey.name, dynamicKey.name))

internal val Context.settingsStore by preferencesDataStore(
    name = "settings",
    produceMigrations = { context ->
        listOf(appearanceMigration(context, "${context.packageName}_preferences"))
    },
)

class SettingsRepository(private val store: DataStore<Preferences>) {
    val appearance = store.data.map { preferences ->
        Appearance(
            theme = ThemeMode.entries.find { it.key == preferences[themeKey] } ?: ThemeMode.SYSTEM,
            dynamicColors = preferences[dynamicKey] ?: true,
        )
    }.distinctUntilChanged()

    suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[themeKey] = mode.key }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        store.edit { it[dynamicKey] = enabled }
    }
}
