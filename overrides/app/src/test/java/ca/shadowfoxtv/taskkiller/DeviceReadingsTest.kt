package ca.shadowfoxtv.taskkiller

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceReadingsTest {
    private val r = DeviceReadings
    @Test fun thermalLimits() {
        assertEquals(50, r.health(100, "HOT"))
        assertEquals(20, r.health(100, "CRITICAL"))
        assertEquals(12, r.health(12, "CRITICAL"))
        assertEquals(95, r.health(95, "NORMAL"))
    }
    @Test fun internetRequiresValidation() {
        assertEquals("ONLINE", r.network(true, true))
        assertEquals("UNVERIFIED", r.network(true, false))
        assertEquals("OFFLINE", r.network(false, false))
        assertEquals("OFFLINE", r.network(false, true))
    }
    @Test fun smallAmounts() {
        assertEquals("1 B", r.size(1))
        assertEquals("1023 B", r.size(1023))
        assertEquals("1.0 KB", r.size(1024))
        assertEquals("128.5 KB", r.size(131584))
        assertEquals("1.0 MB", r.size(1048576))
        assertEquals("1.00 GB", r.size(1073741824))
    }
    @Test fun historyReportsPartialAndEmpty() {
        assertEquals("128.0 KB cleared", r.cleanup(131072, true))
        assertEquals("128.0 KB cleared • cleanup incomplete", r.cleanup(131072, false))
        assertEquals("Cleanup incomplete", r.cleanup(0, false))
        assertEquals("No measurable cache reduction", r.cleanup(0, true))
    }
}
