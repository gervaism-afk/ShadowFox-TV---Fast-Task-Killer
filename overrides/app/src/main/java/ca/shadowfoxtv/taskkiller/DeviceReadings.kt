package ca.shadowfoxtv.taskkiller

import java.util.Locale

internal object DeviceReadings {
    fun health(score: Int, thermal: String): Int = score.coerceIn(0, when (thermal) {
        "CRITICAL" -> 20
        "HOT" -> 50
        else -> 100
    })

    fun network(internet: Boolean, validated: Boolean): String = when {
        !internet -> "OFFLINE"
        !validated -> "UNVERIFIED"
        else -> "ONLINE"
    }

    fun size(bytes: Long): String = when {
        bytes <= 0 -> "0 B"
        bytes < 1024 -> "$bytes B"
        bytes < 1048576 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1073741824 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
        else -> String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
    }

    fun cleanup(freed: Long, complete: Boolean): String = when {
        freed > 0 -> size(freed) + " cleared" + if (complete) "" else " • cleanup incomplete"
        !complete -> "Cleanup incomplete"
        else -> "No measurable cache reduction"
    }
}
