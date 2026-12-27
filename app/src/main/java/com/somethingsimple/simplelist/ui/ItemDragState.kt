package com.somethingsimple.simplelist.ui

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

internal data class DragItem<K>(val key: K, val index: Int, val bounds: Rect)

@Composable
internal fun rememberNoteDrag(
    grid: LazyGridState,
    onMove: (Long, Long) -> Unit,
    onFinish: () -> Unit,
): ItemDragState<Long> = rememberItemDrag(
    scroll = grid,
    viewport = { grid.layoutInfo.run { viewportStartOffset..viewportEndOffset } },
    items = {
        grid.layoutInfo.visibleItemsInfo.map { item ->
            val x = item.offset.x.toFloat()
            val y = item.offset.y.toFloat()
            DragItem(item.key as Long, item.index, Rect(x, y, x + item.size.width, y + item.size.height))
        }
    },
    onMove = onMove,
    onFinish = onFinish,
)

@Composable
internal fun rememberBlockDrag(
    list: LazyListState,
    onMove: (String, String) -> Unit,
): ItemDragState<String> = rememberItemDrag(
    scroll = list,
    viewport = { list.layoutInfo.run { viewportStartOffset..viewportEndOffset } },
    items = {
        val layout = list.layoutInfo
        layout.visibleItemsInfo.mapNotNull { item ->
            // The note title occupies slot zero and cannot be reordered.
            if (item.index == 0) return@mapNotNull null
            val y = item.offset.toFloat()
            DragItem(item.key as String, item.index, Rect(0f, y, layout.viewportSize.width.toFloat(), y + item.size))
        }
    },
    onMove = onMove,
    onFinish = {},
)

@Composable
private fun <K : Any> rememberItemDrag(
    scroll: ScrollableState,
    viewport: () -> IntRange,
    items: () -> List<DragItem<K>>,
    onMove: (K, K) -> Unit,
    onFinish: () -> Unit,
): ItemDragState<K> {
    val move by rememberUpdatedState(onMove)
    val finish by rememberUpdatedState(onFinish)
    val state = remember(scroll) {
        val visible by derivedStateOf(items)
        ItemDragState({ visible }, viewport, { from, to -> move(from, to) }, { finish() })
    }
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    val edgeSpeed by remember(state, edge) {
        derivedStateOf {
            if (!state.hasMoved) return@derivedStateOf 0f
            val range = viewport()
            val y = state.pointerY
            when {
                y < range.first + edge && scroll.canScrollBackward -> (y - range.first - edge).coerceAtLeast(-edge)
                y > range.last - edge && scroll.canScrollForward -> (y - range.last + edge).coerceAtMost(edge)
                else -> 0f
            }
        }
    }
    LaunchedEffect(state, edgeSpeed != 0f) {
        if (edgeSpeed == 0f) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (edgeSpeed != 0f) {
            val now = withFrameNanos { it }
            val seconds = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
            val speed = edgeSpeed
            if (speed != 0f && scroll.scrollBy(speed * 12f * seconds) != 0f) {
                state.updateTarget(Offset(0f, speed))
            }
        }
    }
    return state
}

internal fun Modifier.dragPlacement(state: ItemDragState<*>): Modifier =
    zIndex(1f).graphicsLayer {
        val offset = state.dragOffset
        translationX = offset.x
        translationY = offset.y
    }

internal fun <K : Any> Modifier.dragHandle(
    state: ItemDragState<K>,
    key: K,
    longPress: Boolean,
): Modifier = pointerInput(state, key, longPress) {
    state.detectDrag(this, key, longPress)
}

internal class ItemDragState<K : Any>(
    private val items: () -> List<DragItem<K>>,
    private val viewport: () -> IntRange,
    private val onMove: (K, K) -> Unit,
    private val onFinish: () -> Unit,
) {
    var activeKey by mutableStateOf<K?>(null)
        private set
    var pointerY by mutableFloatStateOf(0f)
        private set
    var hasMoved by mutableStateOf(false)
        private set
    private var center by mutableStateOf(Offset.Zero)
    private var pendingIndex: Int? = null

    val dragOffset: Offset
        get() {
            val current = items().firstOrNull { it.key == activeKey } ?: return Offset.Zero
            return center - current.bounds.center
        }

    suspend fun detectDrag(scope: PointerInputScope, key: K, longPress: Boolean) {
        val start: (Offset) -> Unit = { position ->
            val item = items().firstOrNull { it.key == key }
            if (item != null && activeKey == null) {
                center = item.bounds.center
                pointerY = if (longPress) item.bounds.top + position.y else center.y
                activeKey = key
            }
        }
        val drag: (PointerInputChange, Offset) -> Unit = { change, delta ->
            if (activeKey == key) {
                change.consume()
                val movement = if (longPress) delta else Offset(0f, delta.y)
                hasMoved = true
                center += movement
                pointerY += delta.y
                updateTarget(movement)
            }
        }
        val finish = {
            if (activeKey == key) {
                hasMoved = false
                activeKey = null
                pendingIndex = null
                onFinish()
            }
        }
        try {
            if (longPress) {
                scope.detectDragGesturesAfterLongPress(start, finish, finish, drag)
            } else {
                scope.detectDragGestures(start, finish, finish, drag)
            }
        } finally {
            finish()
        }
    }

    fun updateTarget(movement: Offset) {
        val key = activeKey ?: return
        val visible = items()
        val current = visible.firstOrNull { it.key == key } ?: return
        // Several pointer events can arrive before the lazy layout measures the new order.
        if (pendingIndex != null && current.index != pendingIndex) return
        pendingIndex = null
        val range = viewport()
        if (range.last <= range.first) return
        val point = center.copy(y = center.y.coerceIn(range.first.toFloat(), range.last - 1f))
        val target = visible.firstOrNull { it.key != key && point in it.bounds } ?: return
        // Unequal rows can still overlap the pointer after a swap. Only move toward it.
        val direction = target.bounds.center - current.bounds.center
        if (movement.x * direction.x + movement.y * direction.y <= 0f) return
        pendingIndex = target.index
        onMove(key, target.key)
    }
}
