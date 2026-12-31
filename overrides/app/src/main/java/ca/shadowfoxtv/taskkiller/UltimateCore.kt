package ca.shadowfoxtv.taskkiller

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.MediaDrm
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class UltimateSnapshot(
    val mode: String,
    val root: Boolean,
    val health: Int,
    val ramUsedPercent: Int,
    val freeRam: Long,
    val freeStorage: Long,
    val runningApps: Int,
    val temperatureStatus: String,
    val network: String,
    val totalRam: Long = 0, val totalStorage: Long = 0
)

data class ManagedApp(
    val packageName: String,
    val label: String,
    val running: Boolean,
    val protected: Boolean,
    val system: Boolean,
    val locked: Boolean = false
)

data class NetworkReport(
    val connected: Boolean,
    val transport: String,
    val pingMs: Int,
    val dnsMs: Int,
    val verdict: String
)

data class StorageReport(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val appCacheBytes: Long
)

data class DeviceReport(
    val manufacturer: String,
    val model: String,
    val android: String,
    val sdk: Int,
    val abi: String,
    val rootMode: String,
    val widevine: String,
    val thermal: String
)

class UltimateManager(private val context: Context) {
    companion object {
        @Volatile private var processCapabilities: DeviceCapabilities? = null
    }
    private val app = context.applicationContext
    private val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val pm = app.packageManager
    private val prefs = app.getSharedPreferences("shadowfox_v6", Context.MODE_PRIVATE)
    @Volatile private var cachedCapabilities: DeviceCapabilities? = null
    @Volatile private var cachedLaunchableApps: List<ManagedApp>? = null

    fun capabilities(): DeviceCapabilities = cachedCapabilities ?: processCapabilities ?: DeviceCapabilityDetector.detect(app).also { detected ->
        cachedCapabilities = detected
        processCapabilities = detected
    }

    fun cachedCapabilities(): DeviceCapabilities? = cachedCapabilities ?: processCapabilities
    fun appContext(): Context = app

    fun protectedPackages(): Set<String> = prefs.getStringSet("protected", emptySet())?.toSet().orEmpty() + setOf("com.shadowfoxtv")

    fun setProtected(pkg: String, value: Boolean) {
        val next = protectedPackages().toMutableSet()
        if (value) next += pkg else next -= pkg
        prefs.edit().putStringSet("protected", next).apply()
    }

    suspend fun snapshot(): UltimateSnapshot = withContext(Dispatchers.IO) {
        // First paint must never wait for a root shell probe. Use the cached capability
        // once available; root-aware actions still call capabilities() when required.
        val caps = cachedCapabilities()
        val mem = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        val usedPct = if (mem.totalMem > 0) (((mem.totalMem - mem.availMem) * 100) / mem.totalMem).toInt() else 0
        // Keep the first dashboard paint fast on low-power TV sticks.
        // Root process enumeration can be expensive, so do not block RAM/storage/network
        // telemetry on a shell scan. Active-app detail is refreshed by the Apps/optimizer path.
        val running = runCatching {
            am.runningAppProcesses?.count { it.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE } ?: 0
        }.getOrDefault(0)
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val storage = StorageReport(stat.totalBytes, stat.availableBytes, stat.totalBytes - stat.availableBytes, 0L)
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork
        val capsNow = active?.let(cm::getNetworkCapabilities)
        val networkLabel = DeviceReadings.network(
            capsNow?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
            capsNow?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        )
        val thermal = thermalStatus()
        val storageFreePct = if (storage.totalBytes > 0) (storage.freeBytes * 100 / storage.totalBytes).toInt() else 0
        var score = 100
        score -= ((usedPct - 65).coerceAtLeast(0) * 2).coerceAtMost(28)
        score -= ((20 - storageFreePct).coerceAtLeast(0) * 2).coerceAtMost(24)
        if (networkLabel != "ONLINE") score -= 20
        if (running > 20) score -= ((running - 20) / 2).coerceAtMost(10)
        UltimateSnapshot(
            mode = caps?.modeLabel ?: "DETECTING MODE",
            root = caps?.rooted ?: false,
            health = DeviceReadings.health(score, thermal),
            ramUsedPercent = usedPct,
            freeRam = mem.availMem,
            freeStorage = storage.freeBytes,
            runningApps = running,
            temperatureStatus = thermal,
            network = networkLabel,
            totalRam = mem.totalMem, totalStorage = storage.totalBytes
        )
    }

    suspend fun smartOptimize(): ProCleanupResult = runOptimization(CleanupAction.SMART)

    suspend fun runOptimization(action: CleanupAction): ProCleanupResult = withContext(Dispatchers.IO) {
        val result = ShadowFoxProEngine(app).perform(action)
        appendHistory("$action | ${result.summary}")
        result
    }

    fun optimizerDiagnostics(): List<String> = ShadowFoxProEngine(app).readRecentDiagnostics(20)

    suspend fun streamingOptimize(targetPackage: String?): ProCleanupResult = withContext(Dispatchers.IO) {
        val protected = protectedPackages().toMutableSet().apply {
            add(app.packageName)
            if (!targetPackage.isNullOrBlank()) add(targetPackage)
        }
        val cleanup = ShadowFoxProEngine(app).perform(CleanupAction.RAM, protected)
        val result = cleanup.copy(summary = "STREAMING MODE • ${cleanup.summary}")
        val finalResult = when {
            targetPackage.isNullOrBlank() -> result
            !launch(targetPackage) -> result.copy(summary = "Player could not be opened. " + result.summary)
            !result.rootUsed && Build.VERSION.SDK_INT >= 34 -> result.copy(
                summary = "Player launch requested. Android manages background apps. Player cache preserved."
            )
            else -> result.copy(summary = "Player launch requested. " + result.summary)
        }
        appendHistory(finalResult.summary)
        finalResult
    }

    suspend fun apps(forceRefresh: Boolean = false): List<ManagedApp> = withContext(Dispatchers.IO) {
        val protected = protectedPackages()
        val running = am.runningAppProcesses
            ?.asSequence()
            ?.filter { it.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE }
            ?.flatMap { it.pkgList.asSequence() }
            ?.toSet()
            .orEmpty()

        // Build the launchable-app metadata once. Opening APPS after the first load only
        // recomputes cheap running/protected state instead of querying and relabelling packages.
        val launchable: List<ManagedApp> = (if (!forceRefresh) cachedLaunchableApps else null) ?: run {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            (pm.queryIntentActivities(launcherIntent, 0) + pm.queryIntentActivities(leanbackIntent, 0))
                .asSequence()
                .mapNotNull { ri ->
                    val ai = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
                    val pkg = ai.packageName
                    ManagedApp(pkg, runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(pkg),
                        false, false, (ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }
                .toList()
                .also { cachedLaunchableApps = it }
        }
        val locked = buildSet {
            add(app.packageName)
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNullTo(this) { it.activityInfo?.packageName }
            pm.queryIntentServices(Intent("android.net.VpnService"), 0).mapNotNullTo(this) { it.serviceInfo?.packageName }
        }
        launchable.filterNot { it.packageName == app.packageName }.map { entry ->
            val fixed = entry.system || entry.packageName in locked || CleanupPolicy.alwaysProtected(entry.packageName)
            entry.copy(running = entry.packageName in running, protected = fixed || entry.packageName in protected, locked = fixed)
        }
    }

    fun launch(pkg: String): Boolean = runCatching {
        val television = app.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
        val intent = if (television) {
            pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        } else {
            pm.getLaunchIntentForPackage(pkg) ?: pm.getLeanbackLaunchIntentForPackage(pkg)
        }
        if (intent == null) false else {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }
    }.getOrDefault(false)

    fun openSettings(pkg: String) {
        app.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun uninstall(pkg: String) {
        app.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    suspend fun freeze(pkg: String, freeze: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!capabilities().rooted || isCritical(pkg)) return@withContext false
        runRoot(if (freeze) "pm disable-user --user 0 ${shellQuote(pkg)}" else "pm enable ${shellQuote(pkg)}").first
    }

    suspend fun networkReport(): NetworkReport = withContext(Dispatchers.IO) {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let(cm::getNetworkCapabilities)
        val connected = network != null && caps != null
        val transport = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Cellular"
            else -> if (connected) "Connected" else "Offline"
        }
        val ping = if (connected) socketLatency("1.1.1.1", 443) else -1
        val dns = if (connected) dnsLatency("cloudflare.com") else -1
        val verdict = when {
            !connected -> "NO INTERNET"
            ping < 0 -> "CONNECTION ISSUE"
            ping <= 45 -> "EXCELLENT"
            ping <= 90 -> "GOOD"
            ping <= 150 -> "FAIR"
            else -> "HIGH LATENCY"
        }
        NetworkReport(connected, transport, ping, dns, verdict)
    }

    fun storageReport(): StorageReport {
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val ownCache = dirSize(app.cacheDir) + (app.externalCacheDir?.let(::dirSize) ?: 0L)
        return StorageReport(total, free, (total - free).coerceAtLeast(0), ownCache)
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        if (!RootShell.isRootAvailable()) return@withContext clearOwnCache()
        val freed = ShadowFoxProEngine(app).clearEligibleCache(protectedPackages())
        appendHistory("CACHE CLEANER • ${DeviceReadings.cleanup(freed, true)}")
        freed
    }

    fun clearOwnCache(): Long {
        val before = storageReport().appCacheBytes
        var complete = true
        for (directory in listOfNotNull(app.cacheDir, app.externalCacheDir)) {
            val files = runCatching { directory.listFiles() }.getOrNull()
            if (files == null) {
                complete = false
                continue
            }
            for (file in files) {
                if (!runCatching { file.deleteRecursively() }.getOrDefault(false)) complete = false
            }
        }
        val after = storageReport().appCacheBytes
        val freed = (before - after).coerceAtLeast(0)
        appendHistory("APP CACHE • ${DeviceReadings.cleanup(freed, complete)}")
        return freed
    }

    fun deviceReport(): DeviceReport = DeviceReport(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
        android = Build.VERSION.RELEASE.orEmpty(),
        sdk = Build.VERSION.SDK_INT,
        abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
        rootMode = capabilities().modeLabel,
        widevine = widevineLevel(),
        thermal = thermalStatus()
    )

    fun history(): List<String> = prefs.getString("history", "")
        .orEmpty().lineSequence().filter { it.isNotBlank() }.toList().takeLast(20).reversed()

    fun scheduleMaintenance(enabled: Boolean) {
        prefs.edit().putBoolean("maintenance", enabled).apply()
        val alarms = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(app, 610, Intent(app, MaintenanceReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (!enabled) {
            alarms.cancel(pi)
        } else {
            alarms.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP, android.os.SystemClock.elapsedRealtime() + 6 * 60 * 60 * 1000L, 24 * 60 * 60 * 1000L, pi)
        }
    }

    fun maintenanceEnabled(): Boolean = prefs.getBoolean("maintenance", false)

    fun disableAutomaticMaintenance() {
        if (maintenanceEnabled()) scheduleMaintenance(false)
    }

    private fun appendHistory(message: String) {
        val stamp = SimpleDateFormat("MMM d HH:mm", Locale.US).format(Date())
        val old = prefs.getString("history", "").orEmpty().lineSequence().filter { it.isNotBlank() }.toList().takeLast(29)
        prefs.edit().putString("history", (old + "$stamp • $message").joinToString("\n")).apply()
    }

    private fun runningPackages(): List<String> = am.runningAppProcesses.orEmpty().flatMap { it.pkgList?.toList().orEmpty() }.distinct()

    private fun isSystem(pkg: String): Boolean = runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 || (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    }.getOrDefault(false)

    private fun isCritical(pkg: String): Boolean {
        if (pkg == app.packageName || pkg == "android" || pkg == "com.android.systemui" || pkg.contains("launcher", true)) return true
        return pkg in setOf("com.google.android.gms", "com.google.android.gsf", "com.android.vending", "com.android.permissioncontroller")
    }

    private fun dnsLatency(host: String): Int = runCatching {
        val start = System.nanoTime()
        java.net.InetAddress.getByName(host)
        ((System.nanoTime() - start) / 1_000_000L).toInt()
    }.getOrDefault(-1)

    private fun socketLatency(host: String, port: Int): Int = runCatching {
        val start = System.nanoTime()
        Socket().use { it.connect(InetSocketAddress(host, port), 1500) }
        ((System.nanoTime() - start) / 1_000_000L).toInt()
    }.getOrDefault(-1)

    private fun thermalStatus(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val p = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        when (p.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "NORMAL"
            PowerManager.THERMAL_STATUS_LIGHT -> "WARM"
            PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
            PowerManager.THERMAL_STATUS_SEVERE -> "HOT"
            PowerManager.THERMAL_STATUS_CRITICAL, PowerManager.THERMAL_STATUS_EMERGENCY, PowerManager.THERMAL_STATUS_SHUTDOWN -> "CRITICAL"
            else -> "UNKNOWN"
        }
    } else "N/A"

    private fun widevineLevel(): String {
        val widevineUuid = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")
        if (!MediaDrm.isCryptoSchemeSupported(widevineUuid)) return "UNAVAILABLE"
        return runCatching {
            val drm = MediaDrm(widevineUuid)
            try {
                val raw = runCatching { drm.getPropertyString("securityLevel") }
                    .getOrElse { String(drm.getPropertyByteArray("securityLevel"), Charsets.UTF_8) }
                    .trim().uppercase(Locale.US)
                when {
                    raw.contains("L1") -> "L1"
                    raw.contains("L2") -> "L2"
                    raw.contains("L3") -> "L3"
                    raw.isBlank() -> "UNAVAILABLE"
                    else -> raw.take(12)
                }
            } finally {
                @Suppress("DEPRECATION")
                drm.release()
            }
        }.getOrDefault("UNAVAILABLE")
    }

    private fun dirSize(file: java.io.File): Long = if (!file.exists()) 0L else if (file.isFile) file.length() else file.listFiles()?.sumOf(::dirSize) ?: 0L

    private fun runRoot(command: String): Pair<Boolean, String> = runCatching {
        val result = RootShell.exec(command, 12)
        result.success to result.output
    }.getOrElse { false to it.message.orEmpty() }

    private fun shellQuote(value: String) = "'" + value.replace("'", "'\\''") + "'"

}

class MaintenanceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        Thread {
            runCatching {
                if (intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED || intent?.action == Intent.ACTION_BOOT_COMPLETED) {
                    InstallReports.enqueue(context)
                }
                val manager = UltimateManager(context)
                if (manager.maintenanceEnabled()) {
                    when (intent?.action) {
                        Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> manager.scheduleMaintenance(true)
                        null -> manager.clearOwnCache()
                    }
                }
            }
            pending.finish()
        }.start()
    }
}
