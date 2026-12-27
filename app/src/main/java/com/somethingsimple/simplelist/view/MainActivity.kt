package com.somethingsimple.simplelist.view

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.somethingsimple.simplelist.NoteApplication
import com.somethingsimple.simplelist.data.Appearance
import com.somethingsimple.simplelist.data.ThemeMode
import com.somethingsimple.simplelist.ui.SimpleListTheme
import com.somethingsimple.simplelist.view.folder.FolderViewModel
import com.somethingsimple.simplelist.view.folder.NotesRoute
import com.somethingsimple.simplelist.view.note.EditorRoute
import com.somethingsimple.simplelist.view.note.NotesViewModel
import com.somethingsimple.simplelist.view.settings.SettingsRoute
import com.somethingsimple.simplelist.view.settings.SettingsViewModel
import kotlinx.serialization.Serializable

@Serializable private data object Home : NavKey
@Serializable private data object Settings : NavKey
@Serializable private data class Editor(val id: Long) : NavKey

class MainActivity : ComponentActivity() {
    private val model by viewModels<FolderViewModel> {
        viewModelFactory { initializer { FolderViewModel((application as NoteApplication).notes) } }
    }

    private val settings by viewModels<SettingsViewModel> {
        viewModelFactory { initializer { SettingsViewModel((application as NoteApplication).settings) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appearance = settings.appearance.collectAsStateWithLifecycle().value ?: return@setContent
            val dark = when (appearance.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            SimpleListTheme(appearance.dynamicColors, dark) {
                Surface(Modifier.fillMaxSize()) { AppNavigation(appearance) }
            }
        }
    }

    @Composable
    private fun AppNavigation(appearance: Appearance) {
        val stack = rememberNavBackStack(Home)
        var closing by remember { mutableStateOf<Editor?>(null) }
        fun pop() {
            if (stack.size > 1) stack.removeAt(stack.lastIndex)
        }
        NavDisplay(
            backStack = stack,
            transitionSpec = {
                (fadeIn(tween(190)) + slideInVertically(tween(220)) { it / 20 }) togetherWith
                    fadeOut(tween(120))
            },
            popTransitionSpec = {
                fadeIn(tween(160)) togetherWith
                    (fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 24 })
            },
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
                    SettingsRoute(settings, appearance, onBack = { if (stack.last() == Settings) pop() })
                }
            },
        )
    }
}
