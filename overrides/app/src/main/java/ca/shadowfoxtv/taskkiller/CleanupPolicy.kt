package ca.shadowfoxtv.taskkiller

/** Keep discovery limited to operations that can use the process/package information. */
internal object CleanupPolicy {
    private val packageId = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
    fun validTarget(pkg: String) = packageId.matches(pkg) && !alwaysProtected(pkg)
    fun checkedCount(count: Int) = if (count == 1) "1 eligible app checked" else "$count eligible apps checked"
    fun alwaysProtected(pkg: String) = pkg.contains("launcher", true) || pkg.contains("shadowfox", true)

    fun cacheBytes(output: String, allowed: Set<String>): Long? {
        if (output.trim() == "EMPTY") return 0L
        val seen = mutableSetOf<String>()
        var total = 0L
        for (line in output.trim().lines()) {
            val fields = line.trim().split(Regex("\\s+"), limit = 2)
            if (fields.size != 2 || fields[1] !in allowed || !seen.add(fields[1])) return null
            val kb = fields[0].toLongOrNull() ?: return null
            if (kb < 0 || kb > (Long.MAX_VALUE - total) / 1024) return null
            total += kb * 1024
        }
        return total
    }

    fun restrictedRamAction(action: CleanupAction, rooted: Boolean, sdk: Int): Boolean =
        !rooted && sdk >= 34 && action == CleanupAction.RAM

    fun needsAppDiscovery(action: CleanupAction, rooted: Boolean, sdk: Int): Boolean =
        rooted || action == CleanupAction.SCAN || (action.stopsApps && sdk < 34)
}
