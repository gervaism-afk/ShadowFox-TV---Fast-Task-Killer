package ca.shadowfoxtv.taskkiller

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val Night = Color(0xFF080F17)
private val Panel = Color(0xFF12212D)
private val Cyan = Color(0xFF43DFF5)
private val Amber = Color(0xFFFF9B42)
private val Muted = Color(0xFFB6C9D8)
private val Ink = Color(0xFFF2F8FD)
private val Tabs = listOf("Dashboard", "Optimize", "Streaming", "Applications", "Device Center", "Settings")

private fun bytes(value: Long): String = if (value >= 1073741824L)
    String.format(Locale.US, "%.2f GB", value / 1073741824.0)
else String.format(Locale.US, "%.0f MB", value.coerceAtLeast(0) / 1048576.0)

@Composable
private fun Action(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.onFocusChanged { focused = it.isFocused }
            .border(if (focused) 3.dp else 1.dp, if (focused) Amber else if (selected) Cyan else Color(0xFF294457), shape),
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = if (selected || focused) Cyan else Panel,
            contentColor = if (selected || focused) Night else Ink,
            disabledContainerColor = Color(0xFF17222D), disabledContentColor = Muted),
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
    ) {
        if (label in Tabs || label in listOf("Smart optimize", "RAM booster", "System scan", "Cache clean")) {
            InstrumentIcon(label, if (!enabled) Muted else if (selected || focused) Night else Cyan, Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Section(title: String, modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    Column(modifier.background(Panel, RoundedCornerShape(14.dp))
        .border(1.dp, Color(0xFF264256), RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Cyan, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        body()
    }
}

@Composable
private fun Detail(value: String) { Text(value, color = Muted, fontSize = 13.sp) }

@Composable
internal fun PerformanceCenter(context: ComponentActivity, initialTab: String = "Dashboard") {
    val manager = remember { UltimateManager(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val lifecycle = context.lifecycle
    var tab by rememberSaveable { mutableStateOf(initialTab.takeIf { it in Tabs } ?: "Dashboard") }
    var snapshot by remember { mutableStateOf<UltimateSnapshot?>(null) }
    var result by remember { mutableStateOf<ProCleanupResult?>(null) }
    var status by remember { mutableStateOf("Ready") }
    var busy by remember { mutableStateOf(false) }
    var appList by remember { mutableStateOf<List<ManagedApp>?>(null) }
    var network by remember { mutableStateOf<NetworkReport?>(null) }
    var device by remember { mutableStateOf<DeviceReport?>(null) }
    var storage by remember { mutableStateOf<StorageReport?>(null) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    var diagnostics by remember { mutableStateOf<List<String>>(emptyList()) }
    var maintenance by remember { mutableStateOf(manager.maintenanceEnabled()) }
    var showTools by remember { mutableStateOf(false) }
    var protectedOnly by rememberSaveable { mutableStateOf(false) }
    val profile = if (isGoogleTvStreamer(Build.MANUFACTURER, Build.MODEL)) "Google TV Streamer • standard mode"
        else if ((Build.MANUFACTURER + " " + Build.MODEL + " " + Build.BRAND).contains("tanix", true)) "Tanix • lightweight profile"
        else "${Build.MANUFACTURER} ${Build.MODEL}"

    suspend fun refreshHistory() {
        history = withContext(Dispatchers.IO) { manager.history() }
        diagnostics = withContext(Dispatchers.IO) { manager.optimizerDiagnostics() }
    }
    fun start(action: CleanupAction, player: String? = null) {
        if (busy) return
        busy = true
        result = null
        status = "Working • ${action.name.lowercase(Locale.US)}"
        scope.launch {
            val started = android.os.SystemClock.elapsedRealtime()
            try {
                result = if (player == null) manager.runOptimization(action) else manager.streamingOptimize(player)
                status = "Finished in ${(android.os.SystemClock.elapsedRealtime() - started) / 1000.0}s"
                snapshot = manager.snapshot()
                if (tab == "Device Center") storage = withContext(Dispatchers.IO) { manager.storageReport() }
                if (tab == "Applications") appList = manager.apps()
                refreshHistory()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Could not finish. Please retry." }
            finally { busy = false }
        }
    }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshot = manager.snapshot()
            refreshHistory()
            launch { withContext(Dispatchers.IO) { manager.capabilities() }; snapshot = manager.snapshot() }
            while (true) {
                delay(15000)
                if (!busy) snapshot = manager.snapshot()
            }
        }
    }
    LaunchedEffect(tab) {
        when (tab) {
            "Applications", "Streaming" -> appList = manager.apps()
            "Device Center" -> {
                storage = withContext(Dispatchers.IO) { manager.storageReport() }
                device = withContext(Dispatchers.IO) { manager.deviceReport() }
                refreshHistory()
            }
            "Settings" -> refreshHistory()
        }
    }
    BackHandler(tab != "Dashboard") { tab = "Dashboard" }
    if (showTools) UserToolsDialog(manager) { showTools = false }
    BoxWithConstraints(Modifier.fillMaxSize().background(Night).instrumentBackdrop().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 720.dp
        Column(Modifier.widthIn(max = 1200.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.shadowfox_logo), "ShadowFox", Modifier.size(52.dp))
                Column(Modifier.weight(1f)) {
                    Text("SHADOWFOX ULTRA CLEANER", color = Ink, fontWeight = FontWeight.Black, fontSize = if (wide) 23.sp else 16.sp)
                    Text("PERFORMANCE IN FOCUS  •  ${BuildConfig.VERSION_NAME}", color = Cyan, fontSize = 11.sp, letterSpacing = 1.sp)
                }
                if (wide) Text(snapshot?.mode ?: "Checking capabilities", color = Amber, fontSize = 12.sp)
            }
            Tabs.chunked(if (wide) 6 else 3).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    group.forEach { name -> Action(name, Modifier.weight(1f), selected = name == tab) { tab = name } }
                }
            }
            if (busy || result != null || status != "Ready") {
                Section("Optimization result", Modifier.fillMaxWidth()) {
                    Detail(status)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cyan)
                    result?.let {
                        Text(it.summary, color = Ink, fontSize = 13.sp)
                        Detail("${it.attemptedApps} attempted • ${it.verifiedStopped} observed stopped • ${bytes(it.storageFreedBytes)} storage change")
                    }
                    if (!busy) Action("Dismiss") { result = null; status = "Ready" }
                }
            }
            key(tab) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)) {
                    when (tab) {
                        "Dashboard", "Optimize" -> {
                            item {
                                DashboardDials(snapshot, profile, wide)
                            }
                            item {
                                if (wide) {
                                        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Action("Smart optimize", Modifier.weight(1.15f), !busy, selected = true) { start(CleanupAction.SMART) }
                                            Action("RAM booster", Modifier.weight(1f), !busy) { start(CleanupAction.RAM) }
                                            Action("System scan", Modifier.weight(1f), !busy) { start(CleanupAction.SCAN) }
                                            Action("Cache clean", Modifier.weight(1f), !busy) { start(CleanupAction.CACHE) }
                                        }
                                } else {
                                  Section("Quick actions", Modifier.fillMaxWidth()) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Action("RAM booster", Modifier.weight(1f), !busy) { start(CleanupAction.RAM) }
                                        Action("Smart optimize", Modifier.weight(1f), !busy) { start(CleanupAction.SMART) }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Action("System scan", Modifier.weight(1f), !busy) { start(CleanupAction.SCAN) }
                                        Action("Cache clean", Modifier.weight(1f), !busy) { start(CleanupAction.CACHE) }
                                    }
                                    Text("Memory + cache cleanup • Android controls which apps can be stopped", color = Muted, fontSize = 10.sp)
                                  }
                                }
                            }
                        }
                        "Streaming" -> {
                            item {
                                Section("Streaming readiness", Modifier.fillMaxWidth()) {
                                    Detail("Prepare a player without clearing its cache. Protect frequently used players in Applications.")
                                    Action("Run network diagnostics", enabled = !busy) {
                                        busy = true; status = "Testing connection"
                                        scope.launch {
                                            try { network = manager.networkReport(); status = "Ready" }
                                            catch (e: CancellationException) { throw e }
                                            catch (_: Exception) { status = "Network check failed" }
                                            finally { busy = false }
                                        }
                                    }
                                    network?.let { Detail("${it.transport} • TCP latency: ${if (it.pingMs < 0) "unavailable" else "${it.pingMs} ms"} • DNS: ${if (it.dnsMs < 0) "unavailable" else "${it.dnsMs} ms"}") }
                                }
                            }
                            items(appList.orEmpty(), key = { it.packageName }) { app ->
                                Section(app.label, Modifier.fillMaxWidth()) {
                                    Action("Prepare and launch", enabled = !busy) { start(CleanupAction.RAM, app.packageName) }
                                }
                            }
                        }
                        "Applications" -> {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Action(if (protectedOnly) "Protected only" else "All apps", selected = protectedOnly) { protectedOnly = !protectedOnly }
                                    Action("Refresh") { scope.launch { appList = manager.apps(true) } }
                                }
                                if (appList == null) Detail("Loading visible applications…")
                            }
                            items(appList.orEmpty().filter { !protectedOnly || it.protected }, key = { it.packageName }) { app ->
                                Section(app.label, Modifier.fillMaxWidth()) {
                                    Detail(app.packageName + if (app.system) " • System" else "")
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Action("Launch", Modifier.weight(1f)) { if (!manager.launch(app.packageName)) status = "App could not be opened" }
                                        Action(if (app.protected) "Unprotect" else "Protect", Modifier.weight(1f), !busy) {
                                            manager.setProtected(app.packageName, !app.protected)
                                            scope.launch { appList = manager.apps() }
                                        }
                                        Action("Settings", Modifier.weight(1f)) { runCatching { manager.openSettings(app.packageName) } }
                                    }
                                }
                            }
                        }
                        "Device Center" -> {
                            item {
                                Section("Hardware and storage", Modifier.fillMaxWidth()) {
                                    Detail(profile)
                                    device?.let { Detail("Android ${it.android} • SDK ${it.sdk} • ${it.abi}"); Detail("Widevine ${it.widevine} • ${it.thermal} • ${it.rootMode}") }
                                    storage?.let { Detail("${bytes(it.freeBytes)} free of ${bytes(it.totalBytes)} • ShadowFox cache ${bytes(it.appCacheBytes)}") }
                                    Action("Clear cache", enabled = !busy) { start(CleanupAction.CACHE) }
                                }
                            }
                            item {
                                Section("Optimizer diagnostics", Modifier.fillMaxWidth()) {
                                    if (diagnostics.isEmpty()) Detail("No optimizer run recorded yet.")
                                    diagnostics.takeLast(8).forEach { Detail(it) }
                                }
                            }
                        }
                        "Settings" -> {
                            item {
                                Section("Beta channel and maintenance", Modifier.fillMaxWidth()) {
                                    Detail("Isolated test build. Production updates are disabled; install newer beta artifacts manually.")
                                    Action(if (maintenance) "Daily own-cache maintenance: on" else "Daily own-cache maintenance: off") {
                                        maintenance = !maintenance; manager.scheduleMaintenance(maintenance)
                                    }
                                    Action("Health alerts and support") { showTools = true }
                                    Detail("ShadowFox TV • shadowfoxtv.ca")
                                }
                            }
                            item {
                                Section("Maintenance history", Modifier.fillMaxWidth()) {
                                    if (history.isEmpty()) Detail("No history yet.")
                                    history.take(12).forEach { Detail(it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
