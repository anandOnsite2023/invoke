package org.invokevirtual.launcher.data

import org.invokevirtual.launcher.system.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCanvasDragTest {
    private fun key(name: String) = AppKey("com.$name", "Main", 0L)
    private fun app(name: String) = CanvasBlock.AppTile(id = name, appKey = key(name))

    private val maps = app("maps")
    private val mail = app("mail")
    private val chat = app("chat")
    private val widget = CanvasBlock.WidgetBlock(id = "widget", appWidgetId = 3)
    private val folder = CanvasBlock.FolderTile(id = "folder", title = "Work", apps = listOf(key("docs")))
    private val home = listOf(maps, mail, chat, widget, folder)

    private fun List<CanvasBlock>.ids() = map { it.id }

    @Test
    fun movesBeforeAndAfterATarget() {
        assertEquals(
            listOf("mail", "chat", "maps", "widget", "folder"),
            home.withBlockMovedNextTo("maps", "chat", after = true).ids(),
        )
        assertEquals(
            listOf("chat", "maps", "mail", "widget", "folder"),
            home.withBlockMovedNextTo("chat", "maps", after = false).ids(),
        )
        assertEquals(
            listOf("maps", "mail", "chat", "folder", "widget"),
            home.withBlockMovedNextTo("widget", "folder", after = true).ids(),
        )
    }

    @Test
    fun movingOntoItselfOrAnUnknownBlockChangesNothing() {
        assertSame(home, home.withBlockMovedNextTo("maps", "maps", after = true))
        assertSame(home, home.withBlockMovedNextTo("maps", "missing", after = true))
        assertSame(home, home.withBlockMovedNextTo("missing", "maps", after = true))
    }

    @Test
    fun droppingAnAppOnAnAppMakesAFolderInTheTargetsPlace() {
        val result = home.withBlockMergedInto("chat", "maps", newFolderId = "new") { "item$it" }

        assertEquals(listOf("new", "mail", "widget", "folder"), result.ids())
        val created = result.first() as CanvasBlock.FolderTile
        assertEquals(listOf(key("maps"), key("chat")), created.apps)
        assertEquals(listOf("item0", "item1"), created.items.map { it.id })
    }

    @Test
    fun droppingAnAppOnAFolderAddsItAndRemovesTheTile() {
        val result = home.withBlockMergedInto("mail", "folder", newFolderId = "unused") { "item$it" }

        assertEquals(listOf("maps", "chat", "widget", "folder"), result.ids())
        val grown = result.last() as CanvasBlock.FolderTile
        assertEquals(listOf(key("docs"), key("mail")), grown.apps)
        assertEquals("Work", grown.title)
    }

    @Test
    fun anAppAlreadyInTheFolderIsNotAddedTwice() {
        val docsTile = CanvasBlock.AppTile(id = "docs", appKey = key("docs"))
        val result = (home + docsTile).withBlockMergedInto("docs", "folder", "unused") { "item$it" }

        assertEquals(listOf(key("docs")), (result.last() as CanvasBlock.FolderTile).apps)
        assertFalse(result.any { it.id == "docs" })
    }

    @Test
    fun onlyAppsMergeAndOnlyIntoAppsOrFolders() {
        assertTrue(canMergeBlocks(maps, mail))
        assertTrue(canMergeBlocks(maps, folder))
        assertFalse(canMergeBlocks(maps, widget))
        assertFalse(canMergeBlocks(folder, maps))
        assertFalse(canMergeBlocks(maps, maps))
        assertSame(home, home.withBlockMergedInto("maps", "widget", "new") { "item$it" })
        assertSame(home, home.withBlockMergedInto("folder", "maps", "new") { "item$it" })
    }

    @Test
    fun theMiddleOfATargetMergesAndItsEdgesReorder() {
        assertEquals(DropZone.BEFORE, dropZoneFor(0.1f, canMerge = true))
        assertEquals(DropZone.MERGE, dropZoneFor(0.5f, canMerge = true))
        assertEquals(DropZone.AFTER, dropZoneFor(0.9f, canMerge = true))
        assertEquals(DropZone.BEFORE, dropZoneFor(0.4f, canMerge = false))
        assertEquals(DropZone.AFTER, dropZoneFor(0.6f, canMerge = false))
    }
}
