package ca.shadowfoxtv.taskkiller

/** Keep discovery limited to operations that can use the process/package information. */
internal object CleanupPolicy {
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
