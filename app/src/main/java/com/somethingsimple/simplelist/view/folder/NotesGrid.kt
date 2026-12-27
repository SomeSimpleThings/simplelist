package com.somethingsimple.simplelist.view.folder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.somethingsimple.simplelist.R
import com.somethingsimple.simplelist.data.NotePreview
import com.somethingsimple.simplelist.ui.LayoutTokens
import com.somethingsimple.simplelist.ui.rememberNoteDrag

@Composable
internal fun NotesGrid(
    notes: List<NotePreview>,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    val grid = rememberLazyGridState()
    var rows by remember(notes) { mutableStateOf(notes) }
    fun move(from: Int, to: Int) {
        if (from !in rows.indices || to !in rows.indices) return
        rows = rows.toMutableList().apply { add(to, removeAt(from)) }
    }
    fun saveOrder() {
        if (rows != notes) onReorder(rows.map { it.id })
    }
    val reorder = rememberNoteDrag(
        grid,
        onMove = { from, to ->
            move(rows.indexOfFirst { it.id == from }, rows.indexOfFirst { it.id == to })
        },
        onFinish = { saveOrder() },
    )
    val earlier = stringResource(R.string.move_up)
    val later = stringResource(R.string.move_down)
    val delete = stringResource(R.string.delete_note)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(LayoutTokens.column),
        state = grid,
        modifier = Modifier.widthIn(max = LayoutTokens.maxWidth).fillMaxSize().testTag("grid"),
        contentPadding = PaddingValues(start = LayoutTokens.gutter, end = LayoutTokens.gutter,
            top = 4.dp, bottom = 108.dp),
        horizontalArrangement = Arrangement.spacedBy(LayoutTokens.gap),
        verticalArrangement = Arrangement.spacedBy(LayoutTokens.gap),
    ) {
        itemsIndexed(rows, key = { _, note -> note.id }) { index, note ->
            val dragging = reorder.activeKey == note.id
            Box(reorder.placement(note.id)) {
                // A restored note must not inherit the dismissed state saved by the lazy grid.
                val dismiss = remember(note.id) {
                    SwipeToDismissBoxState(
                        initialValue = SwipeToDismissBoxValue.Settled,
                        positionalThreshold = { width -> width * 0.4f },
                    )
                }
                SwipeToDismissBox(
                    state = dismiss,
                    gesturesEnabled = !dragging,
                    onDismiss = { onDelete(note.id) },
                    modifier = Modifier.graphicsLayer {
                        scaleX = if (dragging) 1.025f else 1f
                        scaleY = scaleX
                    },
                    backgroundContent = {
                        if (dismiss.dismissDirection != SwipeToDismissBoxValue.Settled) {
                            val start = dismiss.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                            Box(
                                Modifier.fillMaxSize()
                                    .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.large)
                                    .padding(horizontal = 24.dp),
                                contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd,
                            ) {
                                Icon(painterResource(R.drawable.ic_delete_24dp), delete, tint = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    },
                ) {
                    NoteCard(
                        note = note,
                        modifier = Modifier.fillMaxWidth().testTag("note-${note.id}")
                            .semantics {
                                customActions = buildList {
                                    if (index > 0) add(CustomAccessibilityAction(earlier) {
                                        move(index, index - 1)
                                        saveOrder()
                                        true
                                    })
                                    if (index < rows.lastIndex) add(CustomAccessibilityAction(later) {
                                        move(index, index + 1)
                                        saveOrder()
                                        true
                                    })
                                    add(CustomAccessibilityAction(delete) { onDelete(note.id); true })
                                }
                            },
                        handle = reorder.handle(note.id, longPress = true),
                        onOpen = { onOpen(note.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteCard(note: NotePreview, modifier: Modifier, handle: Modifier, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = colors.surfaceContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier.clickable(onClick = onOpen).then(handle).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = note.title.ifBlank { stringResource(R.string.untitled) },
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (note.preview.isNotBlank()) {
                Text(
                    text = note.preview, style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
