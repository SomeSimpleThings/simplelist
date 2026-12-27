package com.somethingsimple.simplelist.view.note

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.somethingsimple.simplelist.R
import com.somethingsimple.simplelist.data.NoteContent
import com.somethingsimple.simplelist.data.NoteItem

@Composable
internal fun EditorTitle(content: NoteContent, onTitle: (String) -> Unit, onNext: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.displaySmall
    val tasks = content.items.count { it.checkable }
    val done = content.items.count { it.checkable && it.checked }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        BasicTextField(
            value = content.note.title,
            onValueChange = onTitle,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("title"),
            textStyle = style.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (content.note.title.isEmpty()) {
                        Text(stringResource(R.string.editor_title), color = colors.outline, style = style)
                    }
                    field()
                }
            },
        )
        if (tasks > 0) {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearProgressIndicator(
                    progress = { done.toFloat() / tasks },
                    modifier = Modifier.weight(1f).height(8.dp),
                )
                Text(
                    stringResource(R.string.editor_progress, done, tasks),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun EditorRow(
    row: NoteItem,
    index: Int,
    dragging: Boolean,
    handle: Modifier,
    requestFocus: Boolean,
    onFocused: () -> Unit,
    onText: (String) -> Unit,
    onCheck: (Boolean) -> Unit,
    onNext: () -> Unit,
    onRemove: () -> Unit,
    previous: String?,
    next: String?,
    onMove: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val requester = remember(row.id) { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val delete = stringResource(R.string.editor_remove)
    val earlier = stringResource(R.string.move_up)
    val later = stringResource(R.string.move_down)
    val move = stringResource(R.string.editor_move)
    val mark = stringResource(R.string.editor_mark)
    val dismiss = remember(row.id) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            positionalThreshold = { it * 0.4f },
        )
    }

    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            requester.requestFocus()
            keyboard?.show()
            onFocused()
        }
    }

    SwipeToDismissBox(
        state = dismiss,
        gesturesEnabled = !dragging,
        onDismiss = { onRemove() },
        modifier = Modifier.testTag("row-$index"),
        backgroundContent = {
            if (dismiss.dismissDirection != SwipeToDismissBoxValue.Settled) {
                val start = dismiss.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                Box(
                    Modifier.fillMaxSize().background(colors.errorContainer, MaterialTheme.shapes.medium)
                        .padding(horizontal = 16.dp),
                    contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    Icon(Icons.Default.Delete, delete, tint = colors.onErrorContainer)
                }
            }
        },
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = when {
                dragging -> colors.primaryContainer
                row.checkable -> colors.surfaceContainer
                else -> colors.surface
            },
            shadowElevation = if (dragging) 6.dp else 0.dp,
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (row.checkable) {
                    Checkbox(
                        checked = row.checked,
                        onCheckedChange = onCheck,
                        modifier = Modifier.testTag("check-$index").semantics { contentDescription = mark },
                    )
                }
                BasicTextField(
                    value = row.text,
                    onValueChange = onText,
                    modifier = Modifier.weight(1f).focusRequester(requester).testTag("item-$index"),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = if (row.checked) colors.onSurfaceVariant else colors.onSurface,
                        textDecoration = if (row.checked) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    singleLine = row.checkable,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = if (row.checkable) ImeAction.Next else ImeAction.Default,
                    ),
                    keyboardActions = KeyboardActions(onNext = { onNext() }),
                    decorationBox = { field ->
                        Box(Modifier.heightIn(min = 48.dp).padding(vertical = 12.dp), Alignment.CenterStart) {
                            if (row.text.isEmpty()) {
                                Text(
                                    stringResource(if (row.checkable) R.string.editor_task else R.string.editor_body),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            field()
                        }
                    },
                )
                Canvas(
                    handle.size(48.dp).testTag("handle-$index").semantics {
                        contentDescription = move
                        customActions = buildList {
                            previous?.let { add(CustomAccessibilityAction(earlier) { onMove(it); true }) }
                            next?.let { add(CustomAccessibilityAction(later) { onMove(it); true }) }
                            add(CustomAccessibilityAction(delete) { onRemove(); true })
                        }
                    },
                ) {
                    for (x in listOf(-4, 4)) for (y in listOf(-7, 0, 7)) {
                        drawCircle(colors.outline, 1.7.dp.toPx(), center + Offset(x.dp.toPx(), y.dp.toPx()))
                    }
                }
            }
        }
    }
}
