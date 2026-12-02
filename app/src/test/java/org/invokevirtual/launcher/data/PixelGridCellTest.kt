package org.invokevirtual.launcher.data

import org.invokevirtual.launcher.system.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

class PixelGridCellTest {
    private val app = AppKey("com.maps", "Main", 0L)

    @Test
    fun appTileBecomesAUniformRoundCell() {
        val styled = CanvasBlock.AppTile(
            id = "a",
            appKey = app,
            span = TileSpan.HERO,
            shape = TileShapePreset.CLOVER,
            tone = TileTone.TERTIARY,
            customBgArgb = 0xFF112233.toInt(),
            customColumns = 3,
            customHeightDp = 200,
        )

        val cell = styled.asPixelGridCell() as CanvasBlock.AppTile

        assertEquals(1, cell.effectiveColumns)
        assertEquals(TileSpan.COMPACT, cell.span)
        assertEquals(TileShapePreset.CIRCLE, cell.shape)
        assertEquals(null, cell.customBgArgb)
        assertFalse(cell.hasCustomSize)
        // Identity is untouched, so edits and launches still reach the saved tile.
        assertEquals(styled.id, cell.id)
        assertEquals(styled.appKey, cell.appKey)
    }

    @Test
    fun foldersShortcutsAndContactsAlsoBecomeOneColumn() {
        val folder = CanvasBlock.FolderTile(id = "f", title = "Work", apps = listOf(app), span = TileSpan.BANNER)
        val shortcut = CanvasBlock.ShortcutTile(
            id = "s", packageName = "com.maps", shortcutId = "home", userSerial = 0L, label = "Home",
            span = TileSpan.WIDE,
        )
        val contact = CanvasBlock.ContactTile(
            id = "c", lookupKey = "k", displayName = "Asha", phoneNumber = "123", customColumns = 4,
        )

        val folderCell = folder.asPixelGridCell() as CanvasBlock.FolderTile
        assertEquals(1, folderCell.effectiveColumns)
        assertEquals(listOf(app), folderCell.apps)
        assertEquals(1, (shortcut.asPixelGridCell() as CanvasBlock.ShortcutTile).effectiveColumns)
        assertEquals(1, (contact.asPixelGridCell() as CanvasBlock.ContactTile).effectiveColumns)
    }

    @Test
    fun widgetsAndSpacersKeepTheirSize() {
        val widget = CanvasBlock.WidgetBlock(id = "w", appWidgetId = 7, customColumns = 4, customHeightDp = 300)
        val spacer = CanvasBlock.SpacerBlock(id = "sp")

        assertSame(widget, widget.asPixelGridCell())
        assertSame(spacer, spacer.asPixelGridCell())
    }
}
