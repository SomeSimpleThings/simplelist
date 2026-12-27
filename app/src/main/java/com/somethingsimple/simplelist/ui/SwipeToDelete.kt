package com.somethingsimple.simplelist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somethingsimple.simplelist.R

@Composable
internal fun SwipeToDelete(
    modifier: Modifier,
    shape: Shape,
    dragging: Boolean,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    // Lazy items have stable keys. Undo must not restore the dismissed swipe position.
    val swipe = remember {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f })
    }
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        gesturesEnabled = !dragging,
        onDismiss = { onDelete() },
        backgroundContent = {
            val alignment = when (swipe.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                SwipeToDismissBoxValue.Settled -> return@SwipeToDismissBox
            }
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier.fillMaxSize().background(colors.errorContainer, shape).padding(horizontal = 16.dp),
                contentAlignment = alignment,
            ) {
                Icon(painterResource(R.drawable.ic_delete_24dp), null, tint = colors.onErrorContainer)
            }
        },
    ) { content() }
}

@Composable
internal fun Modifier.itemActions(
    index: Int,
    lastIndex: Int,
    deleteLabel: String,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
): Modifier {
    val earlier = stringResource(R.string.move_up)
    val later = stringResource(R.string.move_down)
    return semantics {
        customActions = buildList {
            if (index > 0) add(CustomAccessibilityAction(earlier) { onMove(index - 1); true })
            if (index < lastIndex) add(CustomAccessibilityAction(later) { onMove(index + 1); true })
            add(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
        }
    }
}
