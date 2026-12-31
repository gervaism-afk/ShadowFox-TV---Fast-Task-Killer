package ca.shadowfoxtv.taskkiller

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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

private fun bytes(value: Long) = DeviceReadings.size(value)

@Composable
private fun Action(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit) {
    ConsoleAction(label,modifier,enabled,selected=selected,onClick=onClick)
}

@Composable
private fun Section(title: String, modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    Column(modifier.consoleRule().padding(top=10.dp,bottom=16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Cyan, fontSize = 14.sp,lineHeight=18.sp,fontWeight = FontWeight.SemiBold)
        body()
    }
}

@Composable
private fun Detail(value: String) { Text(value, color = Muted, fontSize = 12.sp,lineHeight=18.sp) }

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal fun PerformanceCenter(context: ComponentActivity, initialTab: String = "Dashboard") {
    val manager = remember { UltimateManager(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val lifecycle = context.lifecycle
    val updater=remember(context) { V8Updater(context) }
    var updateHidden by remember { mutableStateOf(false) }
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
    var showAbout by remember { mutableStateOf(false) }
    var showTools by remember { mutableStateOf(false) }
    var protectedOnly by rememberSaveable { mutableStateOf(false) }
    val preview = BuildConfig.APPLICATION_ID.endsWith(".preview")
    val rooted = snapshot?.root == true
    val manual = !rooted && Build.VERSION.SDK_INT >= 34
    val tabFocus = remember { Tabs.associateWith { FocusRequester() } }
    val windowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val input = androidx.compose.ui.platform.LocalInputModeManager.current
    val television = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) ==
        android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    var focusTab by remember { mutableStateOf(true) }
    LaunchedEffect(tab, windowFocused, focusTab) {
        if (focusTab && windowFocused) {
            if (television) input.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
            tabFocus.getValue(tab).requestFocus()
            focusTab = false
        }
    }
    val dismissFocus = remember { FocusRequester() }
    var reportTitle by remember { mutableStateOf("ShadowFox") }
    fun dismissReport() { result = null; status = "Ready" }
    fun manageApps() {
        dismissReport()
        protectedOnly = false
        tab = "Applications"
        focusTab = true
    }
    LaunchedEffect(updater) { if (!preview) { updater.resumePending();updater.check() } }
    LaunchedEffect(updater.latest?.code) { updateHidden=false }
    DisposableEffect(lifecycle,updater) {
        val observer=LifecycleEventObserver { _,event -> if(!preview && event==Lifecycle.Event.ON_RESUME)updater.resumePending() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val profile = if (isGoogleTvStreamer(Build.MANUFACTURER, Build.MODEL)) "Google TV Streamer • standard mode"
        else if ((Build.MANUFACTURER + " " + Build.MODEL + " " + Build.BRAND).contains("tanix", true)) "Tanix • lightweight profile"
        else "${Build.MANUFACTURER} ${Build.MODEL}"

    suspend fun refreshHistory() {
        history = withContext(Dispatchers.IO) { manager.history() }
        diagnostics = withContext(Dispatchers.IO) { manager.optimizerDiagnostics() }
    }
    fun start(action: CleanupAction, player: String? = null) {
        if (busy) return
        if (player == null && action == CleanupAction.RAM && manual) {
            manageApps()
            return
        }
        reportTitle = when(action) {
            CleanupAction.SMART -> "Smart optimize"
            CleanupAction.RAM -> if(player == null) "RAM booster" else "Streaming"
            CleanupAction.SCAN -> "System scan"
            CleanupAction.CACHE -> "Cache clean"
        }
        busy = true
        result = null
        status = "Working • ${action.name.lowercase(Locale.US)}"
        scope.launch {
            val started = android.os.SystemClock.elapsedRealtime()
            try {
                result = if (player == null) manager.runOptimization(action) else manager.streamingOptimize(player)
                val elapsed = (android.os.SystemClock.elapsedRealtime() - started) / 1000.0
                status = String.format(Locale.US, "Finished in %.1f seconds", elapsed)
                if (player == null && (action == CleanupAction.SCAN || action == CleanupAction.SMART)) {
                    val visible = manager.apps(true)
                    appList = visible
                    val count = visible.count { !it.system }
                    status += "  •  $count visible user apps"
                }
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
    BackHandler(tab != "Dashboard") { tab = "Dashboard"; focusTab = true }
    if (!preview) {
        var ask by remember { mutableStateOf(!InstallReports.answered(context)) }
        LaunchedEffect(Unit) { InstallReports.enqueue(context) }
        if (ask) {
            val declineFocus = remember { FocusRequester() }
            fun choose(yes: Boolean) {
                InstallReports.choose(context, yes)
                ask = false
            }
            AlertDialog(
                onDismissRequest = { choose(false) },
                containerColor = Panel, titleContentColor = Ink,
                title = { Text("Help count Cleaner installs?") },
                text = { Detail("Once per version, send ShadowFox a random code, the version and whether this was an update or a new install. No device ID or account details. Optional. Change this in Settings at any time.") },
                confirmButton = { Action("Allow") { choose(true) } },
                dismissButton = {
                    Action("No thanks", Modifier.focusRequester(declineFocus)) { choose(false) }
                    LaunchedEffect(Unit) { declineFocus.requestFocus() }
                }
            )
        }
    }
    if (showAbout) AboutCleanerDialog { showAbout = false }
    if (showTools) UserToolsDialog(manager) { showTools = false }
    BoxWithConstraints(Modifier.fillMaxSize().background(Night).instrumentBackdrop().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 720.dp
        Column(Modifier.widthIn(max = 1200.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.shadowfox_logo), "ShadowFox", Modifier.size(40.dp))
                Column(Modifier.weight(1f)) {
                    Text("SHADOWFOX TV CLEANER", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = if (wide) 20.sp else 16.sp,lineHeight=24.sp)
                    Text("PERFORMANCE CONSOLE  /  ${BuildConfig.VERSION_NAME}", color = Cyan, fontSize = 9.sp,lineHeight=14.sp,letterSpacing = 1.sp)
                }
                if (wide) Text(snapshot?.mode ?: "Checking capabilities", color = Amber, fontSize = 12.sp)
            }
            Tabs.chunked(if (wide) 6 else 3).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    group.forEach { name -> ConsoleTab(name,selected=name==tab,modifier=Modifier.weight(1f).focusRequester(tabFocus.getValue(name))) { tab=name } }
                }
            }
            if(updater.latest!=null && !updateHidden) {
                Section("ShadowFox TV Cleaner update available",Modifier.fillMaxWidth()) {
                    Detail(updater.status)
                    Row(Modifier.widthIn(max=370.dp).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        ConsoleAction("Update now",Modifier.weight(1.4f),enabled=!busy && !updater.working) { updater.install(snapshot?.root==true) }
                        ConsoleAction("Later",Modifier.weight(1f),enabled=!updater.working) { updateHidden=true }
                    }
                }
            }
            if (busy || result != null || status != "Ready") {
                AlertDialog(
                    onDismissRequest = { if (!busy) dismissReport() },
                    containerColor = Panel, titleContentColor = Ink,
                    title = { Text(reportTitle, fontSize=18.sp) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Detail(status)
                            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color=Cyan)
                            result?.let { report ->
                                Text(report.summary, color=Ink, fontSize=14.sp,lineHeight=20.sp)
                                snapshot?.let { Detail("${bytes(it.freeRam)} RAM available  •  ${bytes(it.freeStorage)} storage free") }
                                if (!report.rootUsed) Detail("For another app, open Applications, select Settings, then use Android’s storage or force stop controls.")
                            }
                        }
                    },
                    confirmButton = {
                        if (!busy) {
                            Action("Dismiss", Modifier.focusRequester(dismissFocus)) { dismissReport() }
                            LaunchedEffect(Unit) { dismissFocus.requestFocus() }
                        }
                    },
                    dismissButton = {
                        if (!busy && result != null) Action("Applications") { manageApps() }
                    }
                )
            }
            key(tab) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)) {
                    when (tab) {
                        "Dashboard", "Optimize" -> {
                            if (tab == "Dashboard") item { DashboardDials(snapshot, profile, wide) }
                            else item {
                                Section("Optimization tools", Modifier.fillMaxWidth()) {
                                    Detail(when {
                                        manager.cachedCapabilities()==null -> "Checking device access…"
                                        rooted -> "Smart optimize stops eligible running apps and clears eligible caches. Protected apps are skipped."
                                        manual -> "Smart optimize scans visible apps and clears ShadowFox’s cache. Use Manage apps for other apps."
                                        else -> "Android decides which background requests to allow. Cache cleaning covers ShadowFox only."
                                    })
                                    snapshot?.let { ConsoleFacts(listOf("Free RAM" to bytes(it.freeRam), "Free storage" to bytes(it.freeStorage), "Access" to it.mode),wide) }
                                }
                            }
                            item { ConsoleToolDeck(wide,busy || snapshot == null || snapshot?.mode == "DETECTING MODE",rooted,manual) { start(it) } }
                            if (tab=="Optimize") item {
                                Section("Recent activity", Modifier.fillMaxWidth()) {
                                    if(history.isEmpty()) Detail("No activity yet. Select System scan to inspect this device.")
                                    history.take(4).forEach { ConsoleLogLine(it) }
                                }
                            }
                        }
                        "Streaming" -> {
                            item {
                                Section("Streaming readiness", Modifier.fillMaxWidth()) {
                                    Detail("Prepare a player without clearing its cache. Protect frequently used players in Applications.")
                                    Action("Run network diagnostics", Modifier.widthIn(max=300.dp), enabled = !busy) {
                                        reportTitle = "Network diagnostics"; busy = true; status = "Testing connection"
                                        scope.launch {
                                            try { network = manager.networkReport(); status = "Ready" }
                                            catch (e: CancellationException) { throw e }
                                            catch (_: Exception) { status = "Network check failed" }
                                            finally { busy = false }
                                        }
                                    }
                                    network?.let { ConsoleFacts(listOf("Connection" to it.transport,
                                        "TCP latency" to if(it.pingMs<0) "Unavailable" else "${it.pingMs} ms",
                                        "DNS lookup" to if(it.dnsMs<0) "Unavailable" else "${it.dnsMs} ms"),wide) }
                                }
                            }
                            items(appList.orEmpty(), key = { it.packageName }) { app ->
                                ConsoleAppLine(context,app,wide,actionsWidth=250.dp) {
                                    Action("Prepare and launch",Modifier.weight(1f),enabled = !busy) { start(CleanupAction.RAM, app.packageName) }
                                }
                            }
                        }
                        "Applications" -> {
                            item {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Action(if (protectedOnly) "Protected only" else "All apps",Modifier.width(if(wide) 180.dp else 150.dp),selected = protectedOnly) { protectedOnly = !protectedOnly }
                                    Action("Refresh",Modifier.width(if(wide) 140.dp else 110.dp)) { scope.launch { appList = manager.apps(true) } }
                                }
                                if (appList == null) Detail("Loading visible applications…")
                                else if (appList.orEmpty().none { !protectedOnly || it.protected }) Detail("No matching apps.")
                                else Detail("Select Settings beside an app to manage its cache or stop it in Android.")
                            }
                            items(appList.orEmpty().filter { !protectedOnly || it.protected }, key = { it.packageName }) { app ->
                                ConsoleAppLine(context,app,wide) {
                                        Action("Launch", Modifier.weight(1f)) { if (!manager.launch(app.packageName)) { reportTitle = "Launch"; status = "App could not be opened" } }
                                        Action(if (app.locked) "Protected" else if (app.protected) "Unprotect" else "Protect", Modifier.weight(1f), !busy && !app.locked) {
                                            manager.setProtected(app.packageName, !app.protected)
                                            scope.launch { appList = manager.apps() }
                                        }
                                        Action("Settings", Modifier.weight(1f)) { runCatching { manager.openSettings(app.packageName) }.onFailure {
                                                reportTitle = "App settings"
                                                status = "Android could not open settings for ${app.label}."
                                            } }
                                }
                            }
                        }
                        "Device Center" -> {
                            item {
                                Section("Hardware and storage", Modifier.fillMaxWidth()) {
                                    Detail(profile)
                                    device?.let { ConsoleFacts(listOf("Android" to "${it.android} / SDK ${it.sdk}","Architecture" to it.abi,
                                        "Widevine" to it.widevine,"Thermal" to it.thermal,"Access" to it.rootMode),wide) }
                                    storage?.let { ConsoleFacts(listOf("Storage available" to "${bytes(it.freeBytes)} / ${bytes(it.totalBytes)}",
                                        "ShadowFox cache" to bytes(it.appCacheBytes)),wide) }
                                    Action(if (rooted) "Clear eligible app caches" else "Clear ShadowFox cache",Modifier.widthIn(max=260.dp),enabled = !busy && device != null && snapshot?.mode != "DETECTING MODE") { start(CleanupAction.CACHE) }
                                }
                            }
                            item {
                                Section("Optimizer diagnostics", Modifier.fillMaxWidth()) {
                                    if (diagnostics.isEmpty()) Detail("No optimizer run recorded yet.")
                                    diagnostics.takeLast(8).forEach { ConsoleLogLine(it) }
                                }
                            }
                        }
                        "Settings" -> {
                            item {
                                Section("App updates",Modifier.fillMaxWidth()) {
                                    Detail("Installed version / ${BuildConfig.VERSION_NAME}")
                                    if (preview) Detail("Standalone preview. Install newer previews manually.")
                                    else {
                                        Detail(updater.status)
                                        Row(Modifier.widthIn(max=if(updater.latest==null) 280.dp else 500.dp).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                            ConsoleAction("Check for updates",Modifier.weight(1.3f),enabled=!updater.working) { updateHidden=false;updater.check() }
                                            if(updater.latest!=null) ConsoleAction("Update now",Modifier.weight(1f),enabled=!busy && !updater.working) { updater.install(snapshot?.root==true) }
                                        }
                                    }
                                }
                            }
                            item {
                                Section("Maintenance and support", Modifier.fillMaxWidth()) {
                                    if (!preview) Detail("Updates are checked when ShadowFox opens. Updates use the signed ShadowFox TV Setup catalogue.")
                                    ConsoleAction("Daily cache maintenance",Modifier.widthIn(max=440.dp),
                                        subtitle=if(maintenance) "On / clears ShadowFox's own cache" else "Off / clears ShadowFox's own cache",selected=maintenance) {
                                        maintenance = !maintenance; manager.scheduleMaintenance(maintenance)
                                    }
                                    Action("Health alerts and support",Modifier.widthIn(max=440.dp)) { showTools = true }
                                    Action("About",Modifier.widthIn(max=440.dp)) { showAbout = true }
                                }
                            }
                            item {
                                if (!preview) {
                                    var enabled by remember { mutableStateOf(InstallReports.enabled(context)) }
                                    Section("Privacy", Modifier.fillMaxWidth()) {
                                        Detail("Share a random code per version and whether Cleaner was installed or updated. Turning this off stops future reports.")
                                        ConsoleAction("Share install counts", Modifier.widthIn(max=440.dp),
                                            subtitle=if (enabled) "On" else "Off", selected=enabled) {
                                            enabled = !enabled
                                            InstallReports.choose(context, enabled)
                                        }
                                    }
                                }
                            }
                            item {
                                Section("Maintenance history", Modifier.fillMaxWidth()) {
                                    if (history.isEmpty()) Detail("No history yet.")
                                    history.take(12).forEach { ConsoleLogLine(it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
