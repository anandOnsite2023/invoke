package org.invokevirtual.launcher.ui.home

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.invokevirtual.launcher.data.CanvasBlock
import org.invokevirtual.launcher.data.DropZone
import org.invokevirtual.launcher.data.canMergeBlocks
import org.invokevirtual.launcher.data.dropZoneFor

/** The drag in progress on the Home grid: what is held, how far it moved and where it would land. */
@Stable
internal class HomeDragState {
    var draggedId by mutableStateOf<String?>(null)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var targetId by mutableStateOf<String?>(null)
        private set
    var zone by mutableStateOf<DropZone?>(null)
        private set

    fun start(blockId: String) {
        draggedId = blockId
        offset = Offset.Zero
        targetId = null
        zone = null
    }

    /** Moves the held block and works out which visible block, if any, its center is now over. */
    fun dragBy(amount: Offset, gridState: LazyGridState, blocksById: Map<String, CanvasBlock>) {
        val heldId = draggedId ?: return
        offset += amount
        val visible = gridState.layoutInfo.visibleItemsInfo
        val held = visible.firstOrNull { it.key == heldId }
        val heldBlock = blocksById[heldId]
        if (held == null || heldBlock == null) {
            targetId = null
            zone = null
            return
        }
        val centerX = held.offset.x + held.size.width / 2f + offset.x
        val centerY = held.offset.y + held.size.height / 2f + offset.y
        val over = visible.firstOrNull { item ->
            item.key != heldId &&
                item.key in blocksById &&
                centerX >= item.offset.x && centerX <= item.offset.x + item.size.width &&
                centerY >= item.offset.y && centerY <= item.offset.y + item.size.height
        }
        val overBlock = over?.let { blocksById[it.key] }
        if (over == null || overBlock == null) {
            targetId = null
            zone = null
        } else {
            targetId = overBlock.id
            zone = dropZoneFor(
                fractionX = (centerX - over.offset.x) / over.size.width.coerceAtLeast(1),
                canMerge = canMergeBlocks(heldBlock, overBlock),
            )
        }
    }

    /** Ends the drag and reports where it landed, or null when it was over nothing. */
    fun finish(): Drop? {
        val heldId = draggedId
        val overId = targetId
        val landedZone = zone
        cancel()
        return if (heldId != null && overId != null && landedZone != null) {
            Drop(heldId, overId, landedZone)
        } else {
            null
        }
    }

    fun cancel() {
        draggedId = null
        offset = Offset.Zero
        targetId = null
        zone = null
    }

    data class Drop(val draggedId: String, val targetId: String, val zone: DropZone)
}

/**
 * Lets a Home block be picked up with a long press and dragged while editing, lifts it above its
 * neighbours as it moves, and marks the block it would land on.
 */
internal fun Modifier.homeDragAndDrop(
    blockId: String,
    enabled: Boolean,
    dragState: HomeDragState,
    gridState: LazyGridState,
    blocksById: Map<String, CanvasBlock>,
    indicatorColor: Color,
    onDragStart: () -> Unit,
    onDrop: (HomeDragState.Drop) -> Unit,
): Modifier {
    if (!enabled) return this
    val isHeld = dragState.draggedId == blockId
    val zoneHere = if (dragState.targetId == blockId) dragState.zone else null
    return this
        .zIndex(if (isHeld) 1f else 0f)
        // Reads the drag before the lift below, so the block moving does not skew its own deltas.
        .pointerInput(blockId, blocksById) {
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    dragState.start(blockId)
                    onDragStart()
                },
                onDrag = { change, amount ->
                    change.consume()
                    dragState.dragBy(amount, gridState, blocksById)
                },
                onDragEnd = { dragState.finish()?.let(onDrop) },
                onDragCancel = { dragState.cancel() },
            )
        }
        .graphicsLayer {
            if (isHeld) {
                translationX = dragState.offset.x
                translationY = dragState.offset.y
                scaleX = 1.08f
                scaleY = 1.08f
                alpha = 0.92f
            }
        }
        .drawWithContent {
            drawContent()
            when (zoneHere) {
                DropZone.MERGE -> drawRoundRect(
                    color = indicatorColor,
                    cornerRadius = CornerRadius(20.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx()),
                )
                DropZone.BEFORE, DropZone.AFTER -> {
                    val barWidth = 4.dp.toPx()
                    val left = if (zoneHere == DropZone.BEFORE) 0f else size.width - barWidth
                    drawRoundRect(
                        color = indicatorColor,
                        topLeft = Offset(left, size.height * 0.12f),
                        size = Size(barWidth, size.height * 0.76f),
                        cornerRadius = CornerRadius(barWidth / 2f),
                    )
                }
                null -> Unit
            }
        }
}
