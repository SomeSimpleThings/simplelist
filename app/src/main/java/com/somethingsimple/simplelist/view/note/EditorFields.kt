package com.somethingsimple.simplelist.view.note

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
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
internal fun EditorTitle(
    content: NoteContent,
    onTitle: (String) -> Unit,
    onFocused: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.displaySmall
    val title = stringResource(R.string.editor_title)
    val tasks = content.items.count { it.checkable }
    val done = content.items.count { it.checkable && it.checked }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        BasicTextField(
            value = content.note.title,
            onValueChange = onTitle,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("title")
                .onFocusChanged { if (it.isFocused) onFocused() }
                .semantics { contentDescription = title },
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
                        Text(title, Modifier.clearAndSetSemantics {}, color = colors.outline, style = style)
                    }
                    field()
                }
            },
        )
        if (tasks > 0) {
            val progress by animateFloatAsState(done.toFloat() / tasks, label = "Checklist progress")
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.weight(1f).height(8.dp).clearAndSetSemantics {},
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
    handle: @Composable () -> Unit,
    requestFocus: Boolean,
    onFocused: () -> Unit,
    onText: (String) -> Unit,
    onCheck: (Boolean) -> Unit,
    onNext: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val requester = remember(row.id) { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val label = row.text.ifBlank { stringResource(if (row.checkable) R.string.editor_task else R.string.editor_add_text) }
    val fieldLabel = stringResource(if (row.checkable) R.string.task_number else R.string.text_number, index + 1)

    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(requestFocus, windowFocused) {
        if (requestFocus && windowFocused) {
            requester.requestFocus()
            keyboard?.show()
        }
    }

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
                    modifier = Modifier.testTag("check-$index").semantics { contentDescription = label },
                )
            }
            BasicTextField(
                value = row.text,
                onValueChange = onText,
                modifier = Modifier.weight(1f).focusRequester(requester).testTag("item-$index")
                    .onFocusChanged { if (it.isFocused) onFocused() }
                    .semantics { contentDescription = fieldLabel },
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
            handle()
        }
    }
}

@Composable
internal fun EditorDragHandle(index: Int, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.editor_move, index + 1)
    val color = MaterialTheme.colorScheme.outline
    Canvas(
        modifier.size(48.dp).testTag("handle-$index").semantics { contentDescription = label },
    ) {
        for (x in listOf(-4, 4)) for (y in listOf(-7, 0, 7)) {
            drawCircle(color, 1.7.dp.toPx(), center + Offset(x.dp.toPx(), y.dp.toPx()))
        }
    }
}
