package ca.shadowfoxtv.taskkiller

import org.junit.Assert.*
import org.junit.Test

class CleanupPolicyTest {
    @Test fun excludesCleanerFamilyAndLaunchers() {
        for (name in listOf("com.shadowfoxtv", "ca.shadowfoxtv.taskkiller.beta", "tv.Example.Launcher")) {
            assertTrue(CleanupPolicy.alwaysProtected(name))
            assertFalse(CleanupPolicy.validTarget(name))
        }
        assertTrue(CleanupPolicy.validTarget("org.localtest.v8qaa"))
        assertTrue(CleanupPolicy.validTarget("tv.example.player_2"))
    }

    @Test fun rejectsUnexpectedPackageOutput() {
        for (value in listOf("", "android", "abc..test", "a/b", "pkg.example/subdir", "app.test name", "??")) {
            assertFalse(CleanupPolicy.validTarget(value))
        }
    }

    @Test fun reportsSingleAndMultipleCandidates() {
        assertEquals("1 eligible app checked", CleanupPolicy.checkedCount(1))
        assertEquals("0 eligible apps checked", CleanupPolicy.checkedCount(0))
        assertEquals("2 eligible apps checked", CleanupPolicy.checkedCount(2))
    }

    @Test fun measuresEligibleFoldersOnly() {
        val paths = setOf("/a/cache", "/b/cache")
        assertEquals(3072L, CleanupPolicy.cacheBytes("1\t/a/cache\n2  /b/cache\n", paths))
        assertEquals(0L, CleanupPolicy.cacheBytes("EMPTY", paths))
        assertNull(CleanupPolicy.cacheBytes("1 /other", paths))
        assertNull(CleanupPolicy.cacheBytes("1 /a/cache\n1 /a/cache", paths))
        assertNull(CleanupPolicy.cacheBytes("timeout", paths))
        assertNull(CleanupPolicy.cacheBytes("", paths))
    }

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
