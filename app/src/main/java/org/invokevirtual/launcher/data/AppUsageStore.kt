package org.invokevirtual.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.invokevirtual.launcher.system.AppKey
import kotlin.math.pow

private val Context.appUsageDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "invoke_app_usage",
)

/**
 * How often an app was launched, as of [updatedAtMs].
 * Each launch adds 1 and the score halves every [AppUsageStore.HALF_LIFE_MS], so recent habits win.
 */
data class AppUsage(
    val app: AppKey,
    val score: Double,
    val updatedAtMs: Long,
)

/**
 * Launch counts behind the drawer's suggested apps row.
 * Counted by the launcher itself, so it needs no usage-stats permission, and excluded from cloud backup.
 */
class AppUsageStore(private val context: Context) {
    private object Keys {
        val USAGE = stringPreferencesKey("app_usage_v1")
    }

    val usage: Flow<List<AppUsage>> = context.appUsageDataStore.data.map { prefs ->
        decodeUsage(prefs[Keys.USAGE].orEmpty())
    }

    suspend fun recordLaunch(app: AppKey, nowMs: Long = System.currentTimeMillis()) {
        context.appUsageDataStore.edit { prefs ->
            val updated = withLaunch(decodeUsage(prefs[Keys.USAGE].orEmpty()), app, nowMs)
            prefs[Keys.USAGE] = encodeUsage(updated)
        }
    }

    suspend fun clear() {
        context.appUsageDataStore.edit { it.remove(Keys.USAGE) }
    }

    companion object {
        const val HALF_LIFE_MS = 7L * 24 * 60 * 60 * 1000
        const val MAX_TRACKED_APPS = 64
        private const val RECORD_SEP = '\u001E'
        private const val FIELD_SEP = '\u001F'

        internal fun scoreAt(usage: AppUsage, atMs: Long): Double {
            // A clock set backwards must not inflate the score.
            val elapsed = (atMs - usage.updatedAtMs).coerceAtLeast(0L)
            return usage.score * 0.5.pow(elapsed.toDouble() / HALF_LIFE_MS)
        }

        internal fun withLaunch(current: List<AppUsage>, app: AppKey, nowMs: Long): List<AppUsage> {
            val previous = current.firstOrNull { it.app == app }
            val launched = AppUsage(
                app = app,
                score = (previous?.let { scoreAt(it, nowMs) } ?: 0.0) + 1.0,
                updatedAtMs = nowMs,
            )
            return (current.filterNot { it.app == app } + launched)
                .sortedByDescending { scoreAt(it, nowMs) }
                .take(MAX_TRACKED_APPS)
        }

        /** The most used of [available], best first. Uninstalled and hidden apps drop out. */
        internal fun suggest(usage: List<AppUsage>, available: Set<AppKey>, limit: Int): List<AppKey> {
            // Every score decays at the same rate, so ranking at any shared instant gives the same order.
            val atMs = usage.maxOfOrNull { it.updatedAtMs } ?: return emptyList()
            return usage
                .filter { it.app in available }
                .sortedWith(
                    compareByDescending<AppUsage> { scoreAt(it, atMs) }
                        .thenByDescending { it.updatedAtMs },
                )
                .take(limit)
                .map { it.app }
        }

        internal fun encodeUsage(usage: List<AppUsage>): String =
            usage.joinToString(RECORD_SEP.toString()) { entry ->
                listOf(
                    entry.app.packageName,
                    entry.app.className,
                    entry.app.userSerial,
                    entry.score,
                    entry.updatedAtMs,
                ).joinToString(FIELD_SEP.toString())
            }

        internal fun decodeUsage(raw: String): List<AppUsage> {
            if (raw.isEmpty()) return emptyList()
            return raw.split(RECORD_SEP).mapNotNull { record ->
                val parts = record.split(FIELD_SEP)
                if (parts.size < 5) return@mapNotNull null
                val serial = parts[2].toLongOrNull() ?: return@mapNotNull null
                val score = parts[3].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
                    ?: return@mapNotNull null
                val updatedAtMs = parts[4].toLongOrNull() ?: return@mapNotNull null
                AppUsage(AppKey(parts[0], parts[1], serial), score, updatedAtMs)
            }
        }
    }
}
