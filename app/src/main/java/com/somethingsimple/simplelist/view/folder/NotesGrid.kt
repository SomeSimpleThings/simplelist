package com.somethingsimple.simplelist.view.folder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.somethingsimple.simplelist.R
import com.somethingsimple.simplelist.data.NotePreview
import com.somethingsimple.simplelist.ui.LayoutTokens
import com.somethingsimple.simplelist.ui.SwipeToDelete
import com.somethingsimple.simplelist.ui.dragHandle
import com.somethingsimple.simplelist.ui.dragPlacement
import com.somethingsimple.simplelist.ui.itemActions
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
    val delete = stringResource(R.string.delete_note)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(LayoutTokens.column * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)),
        state = grid,
        modifier = Modifier.widthIn(max = LayoutTokens.maxWidth).fillMaxSize().testTag("grid"),
        contentPadding = PaddingValues(start = LayoutTokens.gutter, end = LayoutTokens.gutter,
            top = 4.dp, bottom = 108.dp),
        horizontalArrangement = Arrangement.spacedBy(LayoutTokens.gap),
        verticalArrangement = Arrangement.spacedBy(LayoutTokens.gap),
    ) {
        itemsIndexed(rows, key = { _, note -> note.id }) { index, note ->
            val dragging = reorder.activeKey == note.id
            val remove = { onDelete(note.id) }
            SwipeToDelete(
                modifier = if (dragging) Modifier.dragPlacement(reorder) else Modifier.animateItem(),
                shape = MaterialTheme.shapes.large,
                dragging = dragging,
                onDelete = remove,
            ) {
                NoteCard(
                    note = note,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("note-${note.id}")
                        .clickable { onOpen(note.id) }
                        .dragHandle(reorder, note.id, longPress = true)
                        .itemActions(index, rows.lastIndex, delete, onMove = {
                            move(index, it)
                            saveOrder()
                        }, onDelete = remove),
                )
            }
        }
    }
}

@Composable
private fun NoteCard(note: NotePreview, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier.padding(20.dp),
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
