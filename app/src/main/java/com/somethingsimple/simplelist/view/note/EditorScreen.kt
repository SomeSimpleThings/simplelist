package com.somethingsimple.simplelist.view.note

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somethingsimple.simplelist.R
import com.somethingsimple.simplelist.data.Note
import com.somethingsimple.simplelist.data.NoteContent
import com.somethingsimple.simplelist.data.NoteItem
import com.somethingsimple.simplelist.ui.LayoutTokens
import com.somethingsimple.simplelist.ui.SimpleListTheme
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun EditorRoute(model: NotesViewModel, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removed = stringResource(R.string.editor_removed)
    val undo = stringResource(R.string.undo)

    LifecycleStartEffect(model) {
        onStopOrDispose { model.saveNow() }
    }
    EditorScreen(
        state = state,
        messages = messages,
        onClose = {
            keyboard?.hide()
            onClose()
        },
        onRetry = model::saveNow,
        onShare = {
            val text = state.content?.shareText().orEmpty()
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            context.startActivity(Intent.createChooser(send, null))
        },
        onTitle = model::titleChanged,
        onAdd = model::add,
        onMove = model::move,
        onText = { id, text -> model.changeItem(id) { it.copy(text = text) } },
        onCheck = { id, checked -> model.changeItem(id) { it.copy(checked = checked) } },
        onRemove = { item, index ->
            model.remove(item.id)
            scope.launch {
                messages.currentSnackbarData?.dismiss()
                if (messages.showSnackbar(removed, undo, duration = SnackbarDuration.Short) ==
                    SnackbarResult.ActionPerformed
                ) model.restore(item, index)
            }
        },
    )
}

@Composable
private fun EditorScreen(
    state: EditorUiState,
    messages: SnackbarHostState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onShare: () -> Unit,
    onTitle: (String) -> Unit,
    onAdd: (Boolean, String?) -> String,
    onMove: (String, String) -> Unit,
    onText: (String, String) -> Unit,
    onCheck: (String, Boolean) -> Unit,
    onRemove: (NoteItem, Int) -> Unit,
) {
    val content = state.content
    val list = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(list) { from, to ->
        onMove(from.key as String, to.key as String)
    }
    var requested by remember { mutableStateOf<String?>(null) }
    fun insert(task: Boolean, after: String? = null) {
        requested = onAdd(task, after)
    }

    val target = content?.items?.indexOfFirst { it.id == requested } ?: -1
    LaunchedEffect(requested, target) {
        // The title and progress share the first lazy-list slot.
        if (target >= 0) list.scrollToItem(target + 1)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding().testTag("editor"),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(messages) },
        topBar = {
            EditorHeader(
                status = state.status,
                canShare = content?.let { it.note.title.isNotBlank() || it.items.any { row ->
                    row.text.isNotBlank()
                } } == true,
                onClose = onClose,
                onRetry = onRetry,
                onShare = onShare,
            )
        },
        bottomBar = {
            if (content != null) InsertBar { insert(it) }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), Alignment.TopCenter) {
            when {
                state.status == SaveStatus.Missing -> Text(
                    stringResource(R.string.editor_missing), Modifier.align(Alignment.Center),
                )
                content == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    state = list,
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxSize().testTag("editorRows"),
                    contentPadding = PaddingValues(horizontal = LayoutTokens.gutter, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "header") {
                        EditorTitle(content, onTitle) {
                            if (content.items.isEmpty()) insert(false)
                            else requested = content.items.first().id
                        }
                    }
                    if (content.items.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(R.string.editor_body),
                                Modifier.fillMaxWidth().clickable { insert(false) }.padding(vertical = 14.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    itemsIndexed(content.items, key = { _, row -> row.id }) { index, row ->
                        ReorderableItem(reorder, key = row.id) { dragging ->
                            EditorRow(
                                row = row,
                                index = index,
                                dragging = dragging,
                                handle = Modifier.draggableHandle(),
                                requestFocus = requested == row.id,
                                onFocused = { if (requested == row.id) requested = null },
                                onText = { onText(row.id, it) },
                                onCheck = { onCheck(row.id, it) },
                                onNext = { insert(true, row.id) },
                                onRemove = { onRemove(row, index) },
                                previous = content.items.getOrNull(index - 1)?.id,
                                next = content.items.getOrNull(index + 1)?.id,
                                onMove = { onMove(row.id, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorHeader(
    status: SaveStatus,
    canShare: Boolean,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Top
        )).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("editorBack")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
        }
        Box(Modifier.weight(1f)) {
            when (status) {
                SaveStatus.Failed -> TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.editor_retry), color = MaterialTheme.colorScheme.error)
                }
                SaveStatus.Saved, SaveStatus.Saving -> Text(
                    stringResource(if (status == SaveStatus.Saved) R.string.editor_saved else R.string.editor_saving),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Unit
            }
        }
        IconButton(onClick = onShare, enabled = canShare, modifier = Modifier.testTag("share")) {
            Icon(Icons.Default.Share, stringResource(R.string.editor_share))
        }
        FilledIconButton(onClick = onClose, modifier = Modifier.size(48.dp).testTag("done")) {
            Icon(Icons.Default.Check, stringResource(R.string.editor_done))
        }
    }
}

@Composable
private fun InsertBar(onAdd: (Boolean) -> Unit) {
    Box(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
        )), contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (task in listOf(false, true)) {
                FilledTonalButton(
                    onClick = { onAdd(task) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                        .testTag(if (task) "addTask" else "addText"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painterResource(if (task) R.drawable.ic_check_box_24dp else R.drawable.ic_text_fields_24dp),
                        contentDescription = null, modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (task) R.string.editor_add_task else R.string.editor_add_text))
                }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 680, showBackground = true)
@Composable
private fun EditorPreview() {
    val note = NoteContent(Note(1, "Sunday market"), listOf(
        NoteItem(1, "Pick up flowers on the way home."),
        NoteItem(1, "Peaches", checkable = true, checked = true),
        NoteItem(1, "Fresh mint", checkable = true),
    ))
    SimpleListTheme(dynamic = false) {
        EditorScreen(EditorUiState(note, SaveStatus.Saved), remember { SnackbarHostState() },
            {}, {}, {}, {}, { _, _ -> "" }, { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> })
    }
}
