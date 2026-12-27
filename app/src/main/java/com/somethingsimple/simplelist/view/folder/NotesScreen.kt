package com.somethingsimple.simplelist.view.folder

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somethingsimple.simplelist.R
import com.somethingsimple.simplelist.data.NotePreview
import com.somethingsimple.simplelist.ui.LayoutTokens
import com.somethingsimple.simplelist.ui.SimpleListTheme
import kotlinx.coroutines.launch

@Composable
fun NotesRoute(model: FolderViewModel, onOpen: (Long) -> Unit, onSettings: () -> Unit) {
    val notes by model.notes.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val messages = remember { SnackbarHostState() }
    val removed = stringResource(R.string.folder_removed_message)
    val undo = stringResource(R.string.undo)
    var creating by remember { mutableStateOf(false) }
    NotesScreen(
        notes = notes,
        messages = messages,
        onOpen = onOpen,
        onSettings = onSettings,
        onCreate = {
            if (!creating) {
                creating = true
                scope.launch {
                    try {
                        onOpen(model.create())
                    } finally {
                        creating = false
                    }
                }
            }
        },
        onDelete = { id ->
            scope.launch {
                val deleted = model.delete(id) ?: return@launch
                messages.currentSnackbarData?.dismiss()
                val result = messages.showSnackbar(removed, undo, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) model.restore(deleted)
            }
        },
        onReorder = model::reorder,
    )
}

@Composable
internal fun NotesScreen(
    notes: List<NotePreview>?,
    messages: SnackbarHostState,
    onOpen: (Long) -> Unit,
    onSettings: () -> Unit,
    onCreate: () -> Unit,
    onDelete: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val largeText = LocalDensity.current.fontScale > 1.3f
    Scaffold(
        modifier = Modifier.testTag("notes"),
        containerColor = colors.surface,
        snackbarHost = { SnackbarHost(messages) },
        floatingActionButton = {
            if (!notes.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onCreate,
                    modifier = Modifier.testTag("create"),
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    expanded = !largeText,
                    icon = {
                        Icon(painterResource(R.drawable.ic_add_24dp),
                            if (largeText) stringResource(R.string.new_note) else null)
                    },
                    text = { Text(stringResource(R.string.new_note)) },
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.widthIn(max = LayoutTokens.maxWidth).fillMaxWidth()
                    .padding(horizontal = LayoutTokens.gutter, vertical = if (largeText) 8.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LayoutTokens.gap),
            ) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LayoutTokens.gap),
                ) {
                    Text(
                        stringResource(R.string.notes),
                        style = if (largeText) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall,
                        modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                    )
                    if (!largeText && !notes.isNullOrEmpty()) {
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
                            Text(
                                notes.size.toString(),
                                Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
                FilledTonalIconButton(
                    onClick = onSettings, modifier = Modifier.size(48.dp).testTag("settings"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.surfaceContainerHigh, contentColor = colors.onSurface,
                    ),
                ) { Icon(painterResource(R.drawable.ic_settings_24dp), stringResource(R.string.settings)) }
            }
            when {
                notes == null -> Unit
                notes.isEmpty() -> EmptyNotes(onCreate)
                else -> NotesGrid(notes, onOpen, onDelete, onReorder)
            }
        }
    }
}

@Composable
private fun EmptyNotes(onCreate: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 420.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp).padding(top = 12.dp, bottom = if (compact) 20.dp else 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painterResource(R.drawable.notes_empty), contentDescription = null,
                modifier = Modifier.height(if (compact) 108.dp else 194.dp).fillMaxWidth(),
            )
            Spacer(Modifier.height(if (compact) 8.dp else 24.dp))
            Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.empty_body), Modifier.widthIn(max = 264.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))
            Button(onClick = onCreate, modifier = Modifier.heightIn(min = 56.dp).testTag("create")) {
                Icon(painterResource(R.drawable.ic_add_24dp), null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.new_note))
            }
        }
    }
}

@Preview(widthDp = 320, heightDp = 640, showBackground = true)
@Composable
private fun EmptyPreview() {
    SimpleListTheme(dynamic = false, darkMode = false) {
        NotesScreen(emptyList(), remember { SnackbarHostState() }, {}, {}, {}, {}, {})
    }
}

@Preview(widthDp = 900, heightDp = 600, showBackground = true)
@Preview(widthDp = 320, heightDp = 640, fontScale = 1.8f, locale = "ru", showBackground = true)
@Composable
private fun WidePreview() {
    SimpleListTheme(dynamic = false, darkMode = true) {
        val notes = listOf(
            NotePreview(1, "Market", "Pears\nBread\nMint"),
            NotePreview(2, "Ideas", "Sketch the river at sunset"),
            NotePreview(3, "Weekend", "Bike ride\nLunch with Sasha"),
        )
        NotesScreen(notes, remember { SnackbarHostState() }, {}, {}, {}, {}, {})
    }
}
