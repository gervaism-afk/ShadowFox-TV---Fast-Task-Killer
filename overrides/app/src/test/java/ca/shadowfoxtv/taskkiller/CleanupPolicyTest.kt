package ca.shadowfoxtv.taskkiller

import org.junit.Assert.*
import org.junit.Test

class CleanupPolicyTest {
    @Test fun modernStandardRamSkipsDiscovery() {
        assertTrue(CleanupPolicy.restrictedRamAction(CleanupAction.RAM, false, 34))
        assertFalse(CleanupPolicy.needsAppDiscovery(CleanupAction.RAM, false, 35))
        assertFalse(CleanupPolicy.restrictedRamAction(CleanupAction.RAM, true, 35))
        assertFalse(CleanupPolicy.restrictedRamAction(CleanupAction.RAM, false, 33))
    }

    @Test fun modernStandardSmartAndCacheOnlyUseOwnCache() {
        for (action in listOf(CleanupAction.SMART, CleanupAction.CACHE)) {
            assertFalse(CleanupPolicy.restrictedRamAction(action, false, 35))
            assertFalse(CleanupPolicy.needsAppDiscovery(action, false, 35))
            assertTrue(CleanupPolicy.needsAppDiscovery(action, true, 35))
        }
    }

    @Test fun scansAndOlderBoostsRetainDiscovery() {
        assertTrue(CleanupPolicy.needsAppDiscovery(CleanupAction.SCAN, false, 35))
        assertTrue(CleanupPolicy.needsAppDiscovery(CleanupAction.RAM, false, 33))
        assertTrue(CleanupPolicy.needsAppDiscovery(CleanupAction.SMART, false, 33))
        assertFalse(CleanupPolicy.needsAppDiscovery(CleanupAction.CACHE, false, 33))
    }
}
