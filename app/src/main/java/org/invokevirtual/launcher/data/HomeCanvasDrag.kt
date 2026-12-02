package org.invokevirtual.launcher.data

/** Where on a target block a dragged block is released. */
enum class DropZone {
    /** Place the dragged block just before the target. */
    BEFORE,

    /** Combine the dragged app with the target app or folder. */
    MERGE,

    /** Place the dragged block just after the target. */
    AFTER,
}

/** Only an app can be dropped into something, and only into another app or a folder. */
internal fun canMergeBlocks(dragged: CanvasBlock, target: CanvasBlock): Boolean =
    dragged is CanvasBlock.AppTile &&
        dragged.id != target.id &&
        (target is CanvasBlock.AppTile || target is CanvasBlock.FolderTile)

/**
 * [fractionX] is how far across the target the drag is, 0 at its start edge and 1 at its end.
 * The middle half merges when [canMerge]; the outer quarters, or each half otherwise, reorder.
 */
internal fun dropZoneFor(fractionX: Float, canMerge: Boolean): DropZone = when {
    !canMerge -> if (fractionX < 0.5f) DropZone.BEFORE else DropZone.AFTER
    fractionX < 0.25f -> DropZone.BEFORE
    fractionX > 0.75f -> DropZone.AFTER
    else -> DropZone.MERGE
}

/** Moves [draggedId] to sit right before or after [targetId]. Unknown ids leave the list as is. */
internal fun List<CanvasBlock>.withBlockMovedNextTo(
    draggedId: String,
    targetId: String,
    after: Boolean,
): List<CanvasBlock> {
    if (draggedId == targetId) return this
    val dragged = firstOrNull { it.id == draggedId } ?: return this
    val rest = filterNot { it.id == draggedId }
    val targetIndex = rest.indexOfFirst { it.id == targetId }
    if (targetIndex == -1) return this
    return rest.toMutableList().apply { add(if (after) targetIndex + 1 else targetIndex, dragged) }
}

/**
 * Drops the app [draggedId] into [targetId]. An app target becomes a new folder holding both, in
 * the target's place; a folder target gains the app. Either way the dragged tile leaves Home.
 * [newFolderId] and [newItemId] supply ids for whatever is created.
 */
internal fun List<CanvasBlock>.withBlockMergedInto(
    draggedId: String,
    targetId: String,
    newFolderId: String,
    newItemId: (Int) -> String,
): List<CanvasBlock> {
    val dragged = firstOrNull { it.id == draggedId } as? CanvasBlock.AppTile ?: return this
    val target = firstOrNull { it.id == targetId } ?: return this
    if (!canMergeBlocks(dragged, target)) return this

    val merged: CanvasBlock = when (target) {
        is CanvasBlock.AppTile -> {
            val apps = listOf(target.appKey, dragged.appKey).distinct()
            CanvasBlock.FolderTile(
                id = newFolderId,
                title = "Folder",
                apps = apps,
                items = apps.mapIndexed { index, appKey ->
                    FolderItem.AppItem(id = newItemId(index), appKey = appKey)
                },
            )
        }
        is CanvasBlock.FolderTile -> if (dragged.appKey in target.apps) {
            target
        } else {
            target.withUpdatedItems(
                target.effectiveItems + FolderItem.AppItem(
                    id = newItemId(0),
                    appKey = dragged.appKey,
                    shape = target.shape,
                ),
            )
        }
        else -> return this
    }
    return mapNotNull { block ->
        when (block.id) {
            draggedId -> null
            targetId -> merged
            else -> block
        }
    }
}
