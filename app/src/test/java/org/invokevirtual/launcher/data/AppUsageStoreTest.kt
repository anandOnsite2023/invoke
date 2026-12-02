package org.invokevirtual.launcher.data

import org.invokevirtual.launcher.system.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUsageStoreTest {
    private val day = 24L * 60 * 60 * 1000
    private val maps = AppKey("com.maps", "Main", 0L)
    private val mail = AppKey("com.mail", "Main", 0L)
    private val chat = AppKey("com.chat", "Main", 0L)

    private fun launches(vararg events: Pair<AppKey, Long>): List<AppUsage> =
        events.fold(emptyList()) { usage, (app, atMs) -> AppUsageStore.withLaunch(usage, app, atMs) }

    @Test
    fun moreLaunchesRankHigher() {
        val usage = launches(maps to 0L, mail to 1L, mail to 2L, chat to 3L, mail to 4L, chat to 5L)

        assertEquals(
            listOf(mail, chat, maps),
            AppUsageStore.suggest(usage, setOf(maps, mail, chat), limit = 4),
        )
    }

    @Test
    fun oldHabitsFadeBehindRecentOnes() {
        // Three launches eight weeks ago are worth less than one launch today.
        val usage = launches(maps to 0L, maps to 1L, maps to 2L, mail to 56 * day)

        assertEquals(listOf(mail, maps), AppUsageStore.suggest(usage, setOf(maps, mail), limit = 4))
    }

    @Test
    fun scoreHalvesEveryHalfLife() {
        val usage = AppUsage(maps, score = 4.0, updatedAtMs = 0L)

        assertEquals(2.0, AppUsageStore.scoreAt(usage, AppUsageStore.HALF_LIFE_MS), 1e-9)
        assertEquals(4.0, AppUsageStore.scoreAt(usage, -5 * day), 1e-9)
    }

    @Test
    fun suggestSkipsUnavailableAppsAndRespectsLimit() {
        val usage = launches(maps to 0L, mail to 1L, mail to 2L, chat to 3L)

        assertEquals(listOf(mail), AppUsageStore.suggest(usage, setOf(maps, mail), limit = 1))
        assertEquals(listOf(chat, maps), AppUsageStore.suggest(usage, setOf(maps, chat), limit = 4))
        assertTrue(AppUsageStore.suggest(emptyList(), setOf(maps), limit = 4).isEmpty())
    }

    @Test
    fun trackedAppsAreCapped() {
        val usage = (0 until AppUsageStore.MAX_TRACKED_APPS + 10).fold(emptyList<AppUsage>()) { acc, i ->
            AppUsageStore.withLaunch(acc, AppKey("com.app$i", "Main", 0L), i.toLong())
        }

        assertEquals(AppUsageStore.MAX_TRACKED_APPS, usage.size)
    }

    @Test
    fun encodeDecodeRoundTrips() {
        val usage = launches(maps to 10L, mail to 20L, maps to 30L)

        assertEquals(usage, AppUsageStore.decodeUsage(AppUsageStore.encodeUsage(usage)))
    }

    @Test
    fun decodeDropsMalformedRecords() {
        val good = AppUsageStore.encodeUsage(launches(maps to 10L))

        assertEquals(1, AppUsageStore.decodeUsage("$good\u001Ebroken\u001Fdata").size)
        assertTrue(AppUsageStore.decodeUsage("").isEmpty())
    }
}
