package org.invokevirtual.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlanceSummaryTest {
    private val idle = LiveSystemGlance(batteryPercent = 84, isCharging = false, nextAlarmLabel = "7:00 AM")
    private val charging = idle.copy(isCharging = true)

    @Test
    fun combinesAlarmAndBattery() {
        assertEquals("7:00 AM · 84%", glanceSummary(idle, showBattery = true, alarmText = "7:00 AM"))
        assertEquals(
            "7:00 AM · Charging 84%",
            glanceSummary(charging, showBattery = true, alarmText = "7:00 AM"),
        )
    }

    @Test
    fun showsOnlyWhatIsEnabled() {
        assertEquals("7:00 AM", glanceSummary(charging, showBattery = false, alarmText = "7:00 AM"))
        assertEquals("84% battery", glanceSummary(idle, showBattery = true, alarmText = null))
        assertEquals("Charging · 84%", glanceSummary(charging, showBattery = true, alarmText = null))
    }

    @Test
    fun nothingEnabledGivesNoLine() {
        assertNull(glanceSummary(idle, showBattery = false, alarmText = null))
    }
}
