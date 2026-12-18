package ca.shadowfoxtv.taskkiller

/** Keep discovery limited to operations that can use the process/package information. */
internal object CleanupPolicy {
    fun restrictedRamAction(action: CleanupAction, rooted: Boolean, sdk: Int): Boolean =
        !rooted && sdk >= 34 && action == CleanupAction.RAM

    fun needsAppDiscovery(action: CleanupAction, rooted: Boolean, sdk: Int): Boolean =
        rooted || action == CleanupAction.SCAN || (action.stopsApps && sdk < 34)
}
