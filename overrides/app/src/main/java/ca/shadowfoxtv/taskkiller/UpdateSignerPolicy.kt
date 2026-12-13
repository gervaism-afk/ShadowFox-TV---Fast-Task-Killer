package ca.shadowfoxtv.taskkiller

/** Unknown signer data never authorizes an update, including on Fire OS. */
internal fun matchingUpdateSigners(installed: Set<String>, downloaded: Set<String>): Boolean =
    installed.isNotEmpty() && downloaded.isNotEmpty() && installed == downloaded
