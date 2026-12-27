package com.somethingsimple.simplelist.view

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.core.view.WindowCompat
import androidx.fragment.compose.AndroidFragment
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.preference.PreferenceManager
import com.somethingsimple.simplelist.NoteApplication
import com.somethingsimple.simplelist.R
import com.somethingsimple.simplelist.ui.SimpleListTheme
import com.somethingsimple.simplelist.view.folder.FolderViewModel
import com.somethingsimple.simplelist.view.folder.NotesRoute
import com.somethingsimple.simplelist.view.note.EditorRoute
import com.somethingsimple.simplelist.view.note.NotesViewModel
import com.somethingsimple.simplelist.view.settings.SettingsFragment
import kotlinx.serialization.Serializable

@Serializable private data object Home : NavKey
@Serializable private data object Settings : NavKey
@Serializable private data class Editor(val id: Long) : NavKey

class MainActivity : AppCompatActivity() {
    private val model by viewModels<FolderViewModel> {
        viewModelFactory { initializer { FolderViewModel((application as NoteApplication).notes) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        delegate.localNightMode = prefs.nightMode()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colorKey = getString(R.string.dynamic_key)
            var dynamic by remember { mutableStateOf(prefs.getBoolean(colorKey, true)) }
            DisposableEffect(prefs) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { settings, key ->
                    when (key) {
                        colorKey -> dynamic = settings.getBoolean(colorKey, true)
                        getString(R.string.theme_key) -> delegate.localNightMode = settings.nightMode()
                    }
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            val dark = isSystemInDarkTheme()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            SimpleListTheme(dynamic, dark) {
                Surface(Modifier.fillMaxSize()) { AppNavigation() }
            }
        }
    }

    private fun SharedPreferences.nightMode() = when (getString(this@MainActivity.getString(R.string.theme_key), "system")) {
        "light" -> AppCompatDelegate.MODE_NIGHT_NO
        "dark" -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    @Composable
    private fun AppNavigation() {
        val stack = rememberNavBackStack(Home)
        var closing by remember { mutableStateOf<Editor?>(null) }
        fun pop() {
            if (stack.size > 1) stack.removeAt(stack.lastIndex)
        }
        NavDisplay(
            backStack = stack,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            onBack = {
                val current = stack.last()
                if (current is Editor) closing = current else pop()
            },
            entryProvider = entryProvider {
                entry<Home> {
                    NotesRoute(
                        model = model,
                        onOpen = { if (stack.last() == Home) stack.add(Editor(it)) },
                        onSettings = { if (stack.last() == Home) stack.add(Settings) },
                    )
                }
                entry<Editor> { key ->
                    val editor = viewModel<NotesViewModel> {
                        NotesViewModel((application as NoteApplication).notes, key.id)
                    }
                    LaunchedEffect(closing) {
                        if (closing == key) {
                            if (editor.flush() && stack.last() == key) pop()
                            closing = null
                        }
                    }
                    EditorRoute(editor, onClose = { if (stack.last() == key) closing = key })
                }
                entry<Settings> {
                    Scaffold(topBar = {
                        TopAppBar(
                            title = { Text(stringResource(R.string.settings)) },
                            navigationIcon = {
                                IconButton(onClick = { if (stack.last() == Settings) pop() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                                }
                            },
                        )
                    }) { padding ->
                        AndroidFragment<SettingsFragment>(Modifier.fillMaxSize().padding(padding))
                    }
                }
            },
        )
    }
}
