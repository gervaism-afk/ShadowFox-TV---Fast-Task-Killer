package ca.shadowfoxtv.taskkiller

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.launch
import java.util.Locale

private val UBG = Color(0xFF03111D)
private val UPANEL = Color(0xE60A2030)
private val UCYAN = Color(0xFF00E5FF)
private val UORANGE = Color(0xFFFF7A00)
private val UWHITE = Color(0xFFF7FBFF)
private val UMUTED = Color(0xFF9AABB8)
private val UGREEN = Color(0xFF77C943)
private val UMETAL_TOP = Color(0xFF12334A)
private val UMETAL_MID = Color(0xFF0A2030)
private val UMETAL_BOTTOM = Color(0xFF04131F)
private val UMETAL_EDGE = Color(0xFF00E5FF)

class UltimateCenterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideBars()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = UBG, surface = UPANEL)) {
                val density = LocalDensity.current
                val television = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
                // Retain the readability boost on low-density TVs. High-density
                // configurations already render larger text and need no extra boost.
                val tvTextScale = if (television) (1.35f / density.density).coerceIn(1f, 1.35f) else 1f
                val textDensity = Density(density.density, density.fontScale * tvTextScale)
                val textStyle = LocalTextStyle.current
                CompositionLocalProvider(
                    LocalDensity provides textDensity,
                    LocalTextStyle provides if (television) textStyle.copy(lineHeight = TextUnit.Unspecified) else textStyle
                ) {
                    PerformanceCenter(this@UltimateCenterActivity, when (intent.getStringExtra("shadowfox_tab")) { "APPS" -> "Applications"; "NETWORK" -> "Streaming"; "SYSTEM" -> "Device Center"; else -> "Optimize" })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideBars()
    }

    private fun hideBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

// TV_V6_ULTIMATE_REBUILD_693
private enum class UltimateTab { OPTIMIZE, APPS, NETWORK, SYSTEM }

private val UltimateTab.label: String
    get() = when (this) {
        UltimateTab.OPTIMIZE -> "Optimize"
        UltimateTab.APPS -> "Apps"
        UltimateTab.NETWORK -> "Network"
        UltimateTab.SYSTEM -> "System"
    }

@Composable
private fun UltimateCenter(manager: UltimateManager, requestedTab: String?, onClose: () -> Unit) {
    val initialTab = remember(requestedTab) { runCatching { UltimateTab.valueOf(requestedTab ?: "OPTIMIZE") }.getOrDefault(UltimateTab.OPTIMIZE) }
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var snapshot by remember { mutableStateOf<UltimateSnapshot?>(null) }
    val scope = rememberCoroutineScope()
    val firstTabFocus = remember { FocusRequester() }
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val hasTelevisionUi = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
    val isTablet = !hasTelevisionUi && configuration.smallestScreenWidthDp >= 600
    val useLargeScreenUi = hasTelevisionUi || isTablet
    val isPhone = !useLargeScreenUi && configuration.smallestScreenWidthDp < 600

    fun refresh() { scope.launch { snapshot = manager.snapshot() } }
    LaunchedEffect(Unit) {
        // Paint cheap local telemetry immediately; root detection runs independently
        // so slow su probes on TV sticks cannot hold the whole dashboard hostage.
        manager.disableAutomaticMaintenance()
        snapshot = manager.snapshot()
        if (hasTelevisionUi) firstTabFocus.requestFocus()
        launch(kotlinx.coroutines.Dispatchers.IO) {
            manager.capabilities()
            snapshot = manager.snapshot()
        }
        // Pre-warm launchable app metadata while the Optimize tab is visible so APPS opens immediately.
        launch(kotlinx.coroutines.Dispatchers.IO) { manager.apps() }
        while (true) {
            kotlinx.coroutines.delay(5000)
            snapshot = manager.snapshot()
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF0B3550), Color(0xFF052238), UBG)))
    ) {
        val compactTelevision = hasTelevisionUi && landscape && maxHeight <= 600.dp
        val side = if (isPhone) 10.dp else 18.dp
        val top = if (isPhone) 6.dp else 14.dp
        val contentMax = when {
            compactTelevision -> 900.dp
            landscape && !isPhone -> 1240.dp
            landscape -> 1180.dp
            else -> 620.dp
        }
        val contentWidth = minOf(maxWidth - (side * 2), contentMax)

        // Keep the entire command surface centered as one bounded canvas. Using
        // fillMaxSize after width() allowed the child to reclaim the parent width on TV.
        Column(
            Modifier.width(contentWidth).align(Alignment.TopCenter).padding(top = if (isPhone && !landscape) 28.dp else top, bottom = 6.dp)
        ) {
            if (landscape) {
                Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(UMETAL_TOP, UMETAL_MID, UMETAL_BOTTOM)), RoundedCornerShape(10.dp)).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrandHeader(snapshot, Modifier.weight(1f), compact = true, isPhone = isPhone)
                    Box(Modifier.weight(.72f), contentAlignment = Alignment.Center) {
                        UltimateWeatherBadge(manager.appContext())
                    }
                    UltimateButton("REFRESH") { refresh() }
                    Spacer(Modifier.width(8.dp))
                    UltimateButton("BACK") { onClose() }
                }
            } else {
                if (isPhone) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        BrandHeader(snapshot, Modifier.weight(1f), compact = true, isPhone = true)
                        UltimateButton("REFRESH") { refresh() }
                        Spacer(Modifier.width(6.dp))
                        UltimateButton("BACK") { onClose() }
                    }
                } else {
                    BrandHeader(snapshot, Modifier.fillMaxWidth(), compact = false, isPhone = false)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        UltimateButton("REFRESH") { refresh() }
                        Spacer(Modifier.width(8.dp))
                        UltimateButton("BACK") { onClose() }
                    }
                }
            }

            Spacer(Modifier.height(if (isPhone) 4.dp else 10.dp))
            Row(Modifier.fillMaxWidth().border(1.dp, Color(0x3349B9D5), RoundedCornerShape(13.dp)).background(Brush.verticalGradient(listOf(Color(0xCC0B2A3D), Color(0xDD061722), Color(0xEE020B11))), RoundedCornerShape(13.dp)).padding(if (isPhone) 5.dp else 6.dp), horizontalArrangement = Arrangement.spacedBy(if (isPhone) 5.dp else 8.dp)) {
                UltimateTab.entries.forEachIndexed { index, item ->
                    UltimateTabButton(
                        item.label,
                        item == tab,
                        Modifier.weight(1f).then(if (index == 0 && hasTelevisionUi) Modifier.focusRequester(firstTabFocus) else Modifier)
                    ) { tab = item }
                }
            }
            Spacer(Modifier.height(if (isPhone && !landscape) 6.dp else if (landscape) 8.dp else 10.dp))

            when (tab) {
                UltimateTab.OPTIMIZE -> OptimizeScreen(manager, snapshot, ::refresh, landscape, isPhone, compactTelevision)
                UltimateTab.APPS -> AppsScreen(manager, landscape, isPhone)
                UltimateTab.NETWORK -> NetworkScreen(manager, landscape)
                UltimateTab.SYSTEM -> SystemScreen(manager, snapshot, ::refresh, landscape)
            }
        }
    }
}

@Composable
private fun UltimateWeatherBadge(context: android.content.Context) {
    val prefs = remember { context.getSharedPreferences("shadowfox_weather", android.content.Context.MODE_PRIVATE) }
    var city by remember { mutableStateOf(prefs.getString("city", "WEATHER") ?: "WEATHER") }
    var temp by remember { mutableStateOf(if (prefs.contains("temp")) "${prefs.getInt("temp", 0)}°C" else "--°C") }
    var code by remember { mutableStateOf(prefs.getInt("code", -1)) }

    // The landing page owns the network refresh. Ultimate Center reads the same
    // cache immediately so opening this screen never adds another network delay.
    LaunchedEffect(Unit) {
        while (true) {
            city = prefs.getString("city", "WEATHER") ?: "WEATHER"
            temp = if (prefs.contains("temp")) "${prefs.getInt("temp", 0)}°C" else "--°C"
            code = prefs.getInt("code", -1)
            kotlinx.coroutines.delay(30_000)
        }
    }

    val symbol = when (code) {
        0 -> "☀"
        1, 2 -> "⛅"
        3 -> "☁"
        45, 48 -> "≋"
        in 51..67, in 80..82 -> "☂"
        in 71..77, in 85..86 -> "❄"
        in 95..99 -> "ϟ"
        else -> "•"
    }
    Row(
        Modifier.background(Color(0xAA071A28), RoundedCornerShape(9.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(symbol, color = if (code in 95..99) UORANGE else UCYAN, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(temp, color = UWHITE, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(city, color = UMUTED, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun BrandHeader(snapshot: UltimateSnapshot?, modifier: Modifier, compact: Boolean, isPhone: Boolean) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.shadowfox_logo),
            contentDescription = "ShadowFox TV",
            contentScale = ContentScale.Fit,
            modifier = Modifier.width(if (isPhone) 62.dp else 84.dp).height(if (isPhone) 46.dp else 60.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("ULTIMATE CENTER", color = Color(0xFFEAFBFF), fontSize = if (isPhone) { if (compact) 16.sp else 18.sp } else 24.sp, fontWeight = FontWeight.Black, maxLines = 1)
            }
            Text(if (isPhone) "ADVANCED CONTROL • MOBILE" else "SHADOWFOX PERFORMANCE COMMAND", color = Color(0xFFC6DCE8), fontSize = if (isPhone) 8.sp else 10.sp, fontWeight = FontWeight.Bold)
            Text(snapshot?.mode ?: "DETECTING DEVICE...", color = if (snapshot?.root == true) UCYAN else UMUTED, fontSize = if (isPhone) 9.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun OptimizeScreen(
    manager: UltimateManager,
    snapshot: UltimateSnapshot?,
    refresh: () -> Unit,
    landscape: Boolean,
    isPhone: Boolean,
    compactTelevision: Boolean
) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("READY") }
    var busy by remember { mutableStateOf(false) }

    val optimizeScroll = remember(landscape) { ScrollState(0) }
    Column(Modifier.fillMaxSize().verticalScroll(optimizeScroll)) {
        MetricGrid(
            listOf(
                Triple("SYSTEM HEALTH", snapshot?.let { "${it.health}/100" } ?: "SCANNING", if ((snapshot?.health ?: 0) >= 75) UGREEN else UORANGE),
                Triple("RAM USED", snapshot?.let { "${it.ramUsedPercent}%" } ?: "SCANNING", UCYAN),
                Triple("ACTIVE APPS", snapshot?.let { "${it.runningApps}" } ?: "SCANNING", UCYAN),
                Triple("NETWORK", snapshot?.network ?: "SCANNING", UCYAN)
            ), landscape, compactPhone = isPhone && !landscape
        )
        Spacer(Modifier.height(if (isPhone && !landscape) 6.dp else 10.dp))
        if (landscape) {
            val primaryHeight = when {
                compactTelevision -> 126.dp
                isPhone -> 146.dp
                else -> 190.dp
            }
            val detailHeight = when {
                compactTelevision -> 105.dp
                isPhone -> 112.dp
                else -> 152.dp
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartOptimizePanel(manager, snapshot?.root == true, status, busy, onBusy = { busy = it }, onStatus = { status = it }, refresh = refresh,
                        modifier = Modifier.heightIn(min = primaryHeight))
                    ThermalPanel(snapshot, Modifier.heightIn(min = detailHeight))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StreamingPanel(Modifier.heightIn(min = primaryHeight))
                    SystemStatusPanel(manager, snapshot, Modifier.heightIn(min = detailHeight))
                }
            }
        } else if (isPhone) {
            SmartOptimizePanelCompact(manager, snapshot?.root == true, status, busy, onBusy = { busy = it }, onStatus = { status = it }, refresh = refresh)
            Spacer(Modifier.height(6.dp))
            StreamingPanelCompact()
            Spacer(Modifier.height(6.dp))
            ThermalPanelCompact(snapshot)
        } else {
            SmartOptimizePanel(manager, snapshot?.root == true, status, busy, onBusy = { busy = it }, onStatus = { status = it }, refresh = refresh)
            Spacer(Modifier.height(10.dp))
            StreamingPanel()
            Spacer(Modifier.height(10.dp))
            ThermalPanel(snapshot)
        }
    }
}

@Composable
private fun SmartOptimizePanelCompact(manager: UltimateManager, rootActive: Boolean, status: String, busy: Boolean, onBusy: (Boolean) -> Unit, onStatus: (String) -> Unit, refresh: () -> Unit) {
    val scope = rememberCoroutineScope()
    UltimatePanelCompact("SMART OPTIMIZE", "Verified root-aware cleanup.", Modifier.height(112.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (rootActive) "ROOT ENGINE ACTIVE" else "STANDARD ENGINE", color = if (rootActive) UGREEN else UCYAN, fontSize = 8.sp, fontWeight = FontWeight.Black)
                Text(status, color = UMUTED, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            UltimateButton(if (busy) "WORKING..." else "OPTIMIZE") {
                if (!busy) scope.launch {
                    onBusy(true); onStatus("SCANNING • CLEANING...")
                    try {
                        onStatus(manager.smartOptimize().summary)
                        refresh()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        onStatus("Cleanup could not finish. Try again.")
                    } finally {
                        onBusy(false)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingPanelCompact() {
    UltimatePanelCompact("STREAMING MODE", "IPTV, movies and high-bitrate playback.", Modifier.height(92.dp)) {
        Text("APPS → STREAM prepares your selected player.", color = UCYAN, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ThermalPanelCompact(snapshot: UltimateSnapshot?) {
    UltimatePanelCompact("DEVICE PERFORMANCE", "Live device condition.", Modifier.height(112.dp)) {
        Text("Thermal: ${snapshot?.temperatureStatus ?: "..."}", color = UWHITE, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text("Free RAM: ${formatUiBytes(snapshot?.freeRam ?: 0)}", color = UCYAN, fontSize = 8.sp, maxLines = 1)
        Text("Free Storage: ${formatUiBytes(snapshot?.freeStorage ?: 0)}", color = UCYAN, fontSize = 8.sp, maxLines = 1)
    }
}

@Composable
private fun SmartOptimizePanel(manager: UltimateManager, rootActive: Boolean, status: String, busy: Boolean, onBusy: (Boolean) -> Unit, onStatus: (String) -> Unit, refresh: () -> Unit,
    modifier: Modifier = Modifier.heightIn(min = 146.dp)) {
    val scope = rememberCoroutineScope()
    UltimatePanel("SMART OPTIMIZE", "Root-aware cleanup with verified results.", modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (rootActive) "ROOT ENGINE ACTIVE" else "STANDARD ENGINE", color = if (rootActive) UGREEN else UCYAN, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Text(status, color = if (status.contains("ROOT") || status.contains("STOPPED")) UGREEN else UMUTED, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            UltimateButton(if (busy) "OPTIMIZING..." else "OPTIMIZE NOW") {
                if (busy) return@UltimateButton
                scope.launch {
                    onBusy(true)
                    onStatus("SCANNING • VERIFYING APPS • CLEANING CACHE...")
                    try {
                        onStatus(manager.smartOptimize().summary)
                        refresh()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        onStatus("Cleanup could not finish. Try again.")
                    } finally {
                        onBusy(false)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingPanel(modifier: Modifier = Modifier.heightIn(min = 146.dp)) {
    UltimatePanel("STREAMING MODE", "Prepare the device for IPTV, movies and high-bitrate playback.", modifier) {
        Text("Open APPS and press STREAM beside your IPTV, VLC, Kodi or movie player.", color = UMUTED, fontSize = 10.sp)
    }
}

@Composable
private fun ThermalPanel(snapshot: UltimateSnapshot?, modifier: Modifier = Modifier) {
    UltimatePanel("DEVICE PERFORMANCE", "Live memory, storage and thermal condition.", modifier) {
        Text("Thermal: ${snapshot?.temperatureStatus ?: "..."}  •  Free RAM: ${formatUiBytes(snapshot?.freeRam ?: 0)}  •  Free Storage: ${formatUiBytes(snapshot?.freeStorage ?: 0)}", color = UWHITE, fontSize = 10.sp)
    }
}

@Composable
private fun SystemStatusPanel(manager: UltimateManager, snapshot: UltimateSnapshot?, modifier: Modifier = Modifier) {
    val device = remember { manager.deviceReport() }
    UltimatePanel("SYSTEM STATUS", "Live device and optimizer environment.", modifier) {
        Text("Android ${device.android} • SDK ${device.sdk}  •  ${if (snapshot?.root == true) "ROOT ACTIVE" else snapshot?.mode ?: "DETECTING MODE"}", color = if (snapshot?.root == true) UGREEN else UWHITE, fontSize = 10.sp)
        Spacer(Modifier.height(4.dp))
        Text("${device.manufacturer} ${device.model} • ${device.abi}", color = UMUTED, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AppsScreen(manager: UltimateManager, landscape: Boolean, isPhone: Boolean) {
    val scope = rememberCoroutineScope()
    val tools = remember { UserToolsManager(manager.appContext()) }
    var favorites by remember { mutableStateOf(tools.favorites()) }
    var apps by remember { mutableStateOf<List<ManagedApp>>(emptyList()) }
    var message by remember { mutableStateOf("Loading apps...") }
    var showSystem by remember { mutableStateOf(!isPhone) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AppListFilter.ALL) }
    var loaded by remember { mutableStateOf(false) }
    val appsScroll = remember(landscape) { ScrollState(0) }
    val isFiltered = query.isNotEmpty() || filter != AppListFilter.ALL
    val visibleApps = remember(apps, favorites, showSystem, query, filter) {
        apps.filter { filter.matches(it, query, favorites, showSystem) }
    }
    if (showHelp) AppsHelpDialog { showHelp = false }
    if (showFilters) {
        AppFilterDialog(query, filter, onDismiss = { showFilters = false }) { nextQuery, nextFilter ->
            query = nextQuery
            filter = nextFilter
            showFilters = false
            scope.launch { appsScroll.scrollTo(0) }
        }
    }
    fun load(status: String? = null) { scope.launch {
        val all = manager.apps()
        favorites = tools.favorites()
        apps = all.sortedWith(compareByDescending<ManagedApp> { it.packageName in favorites }.thenBy { it.system }.thenBy { it.label.lowercase(Locale.getDefault()) })
        val userCount = all.count { !it.system }
        message = status ?: if (isPhone) "$userCount user apps • ${all.size - userCount} system apps" else "${all.size} launchable apps"
        loaded = true
    } }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(message, color = UMUTED, fontSize = 10.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                CompactAction("FILTER", Modifier.width(62.dp)) { showFilters = true }
                Spacer(Modifier.width(6.dp))
                CompactAction("HELP", Modifier.width(64.dp)) { showHelp = true }
                if (isPhone && apps.any { it.system }) {
                    Spacer(Modifier.width(6.dp))
                    CompactAction(if (showSystem) "HIDE SYSTEM" else "SHOW SYSTEM", Modifier.width(94.dp)) {
                        showSystem = !showSystem
                        scope.launch { appsScroll.scrollTo(0) }
                    }
                }
            }
            if (loaded && isFiltered) {
                val searchLabel = if (query.isEmpty()) "" else " • \"$query\""
                Text("${visibleApps.size} matches • ${filter.label}$searchLabel", color = UCYAN, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(6.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(appsScroll), horizontalAlignment = Alignment.CenterHorizontally) {
            if (loaded && visibleApps.isEmpty()) {
                Text(if (isFiltered) "No matching apps. Try another search or change the filter." else "No apps to show.",
                    color = UMUTED, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
            visibleApps.forEach { item ->
                key(item.packageName) {
                    UltimatePanel(if (item.packageName in favorites) "★ ${item.label}" else item.label, "${if (item.system) "SYSTEM • " else ""}${if (item.running) "RUNNING" else "IDLE"} • ${item.packageName}") {
                        if (landscape) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppActions(manager, item, { status -> load(status) }, { message = it }, scope, item.packageName in favorites) {
                                    tools.setFavorite(item.packageName, item.packageName !in favorites)
                                    load()
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CompactAction("LAUNCH", Modifier.weight(1f)) { if (!manager.launch(item.packageName)) message = "Could not open ${item.label}. Try its Android settings." }
                                CompactAction(if (item.protected) "UNPROTECT" else "PROTECT", Modifier.weight(1f)) { manager.setProtected(item.packageName, !item.protected); load() }
                                CompactAction("STREAM", Modifier.weight(1f)) { scope.launch { load(manager.streamingOptimize(item.packageName).summary) } }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CompactAction("SETTINGS", Modifier.weight(1f)) { manager.openSettings(item.packageName) }
                                CompactAction(if (item.packageName in favorites) "UNFAVORITE" else "FAVORITE", Modifier.weight(1f)) {
                                    tools.setFavorite(item.packageName, item.packageName !in favorites)
                                    load()
                                }
                                if (!item.system) CompactAction("UNINSTALL", Modifier.weight(1f)) { manager.uninstall(item.packageName) }
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                }
            }
        }
    }
}

@Composable
private fun AppActions(manager: UltimateManager, item: ManagedApp, load: (String?) -> Unit, setMessage: (String) -> Unit, scope: kotlinx.coroutines.CoroutineScope, favorite: Boolean, toggleFavorite: () -> Unit) {
    UltimateButton("LAUNCH") { if (!manager.launch(item.packageName)) setMessage("Could not open ${item.label}. Try its Android settings.") }
    UltimateButton(if (item.protected) "UNPROTECT" else "PROTECT") { manager.setProtected(item.packageName, !item.protected); load(null) }
    UltimateButton("STREAM") { scope.launch { load(manager.streamingOptimize(item.packageName).summary) } }
    UltimateButton("SETTINGS") { manager.openSettings(item.packageName) }
    UltimateButton(if (favorite) "UNFAVORITE" else "FAVORITE") { toggleFavorite() }
    if (!item.system) UltimateButton("UNINSTALL") { manager.uninstall(item.packageName) }
}

@Composable
private fun NetworkScreen(manager: UltimateManager, landscape: Boolean) {
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<NetworkReport?>(null) }
    var testing by remember { mutableStateOf(false) }
    val tools = remember { UserToolsManager(manager.appContext()) }
    var stabilityTesting by remember { mutableStateOf(false) }
    var stabilityProgress by remember { mutableStateOf(0) }
    var stabilityText by remember { mutableStateOf(tools.lastStabilityReport()) }
    var stabilityJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun test() { scope.launch { testing = true; try { report = manager.networkReport() } finally { testing = false } } }
    LaunchedEffect(Unit) { test() }

    val networkScroll = remember(landscape) { ScrollState(0) }
    Column(Modifier.fillMaxSize().verticalScroll(networkScroll)) {
        MetricGrid(
            listOf(
                Triple("STATUS", report?.verdict ?: "TESTING", if (report?.connected == true) UGREEN else UORANGE),
                Triple("TYPE", report?.transport ?: "...", UCYAN),
                Triple("PING", if ((report?.pingMs ?: -1) >= 0) "${report?.pingMs} ms" else "--", UCYAN),
                Triple("DNS", if ((report?.dnsMs ?: -1) >= 0) "${report?.dnsMs} ms" else "--", UCYAN)
            ), landscape
        )
        Spacer(Modifier.height(10.dp))
        UltimatePanel("CONNECTION DIAGNOSTICS", "Live connectivity, DNS and latency checks using ShadowFox streaming thresholds.") {
            Text(when (report?.verdict) {
                "EXCELLENT" -> "Connection looks excellent for streaming."
                "GOOD" -> "Connection looks healthy."
                "FAIR" -> "Streaming should work, but latency is elevated."
                "HIGH LATENCY" -> "High latency detected. Check Wi-Fi signal, router load or ISP."
                "NO INTERNET" -> "No usable internet connection detected."
                else -> "Run the test to diagnose the connection."
            }, color = UWHITE, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UltimateButton(if (testing) "TESTING..." else "RUN NETWORK TEST", enabled = !testing && !stabilityTesting) { test() }
                UltimateButton(if (stabilityTesting) "CANCEL TEST" else "STABILITY TEST", enabled = !testing) {
                    if (stabilityTesting) stabilityJob?.cancel() else {
                        stabilityTesting = true
                        stabilityProgress = 0
                        stabilityText = ""
                        stabilityJob = scope.launch {
                            try {
                                val result = tools.testStability { done, _ -> stabilityProgress = done }
                                stabilityText = UserToolsManager.stabilityText(result)
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                stabilityText = "Test cancelled."
                                throw cancelled
                            } catch (_: Exception) {
                                stabilityText = "Test could not finish. Check the connection and try again."
                            } finally { stabilityTesting = false }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(if (stabilityTesting) "Testing connection stability: $stabilityProgress / 12…" else stabilityText,
                color = UCYAN, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SystemScreen(manager: UltimateManager, snapshot: UltimateSnapshot?, refresh: () -> Unit, landscape: Boolean) {
    val device = remember { manager.deviceReport() }
    var storage by remember { mutableStateOf(manager.storageReport()) }
    var maintenance by remember { mutableStateOf(manager.maintenanceEnabled()) }
    var message by remember { mutableStateOf("SYSTEM READY") }
    val diagnostics = remember(message) { manager.optimizerDiagnostics() }
    var showUserTools by rememberSaveable { mutableStateOf(false) }
    if (showUserTools) UserToolsDialog(manager) { showUserTools = false }

    if (landscape) {
        // TV layout is intentionally non-scrollable. D-pad focus must never pan or clip a panel.
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricGrid(
                listOf(
                    Triple("MODE", device.rootMode, if (snapshot?.root == true) UGREEN else UCYAN),
                    Triple("ANDROID", "${device.android} / SDK ${device.sdk}", UCYAN),
                    Triple("WIDEVINE", device.widevine, UCYAN),
                    Triple("THERMAL", device.thermal, if (device.thermal == "NORMAL") UGREEN else UORANGE)
                ), true
            )
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UltimatePanel("DEVICE CENTER", "${device.manufacturer} ${device.model} • ${device.abi}", Modifier.weight(1.15f).fillMaxHeight()) {
                    Text("Storage: ${formatUiBytes(storage.usedBytes)} / ${formatUiBytes(storage.totalBytes)} • ${formatUiBytes(storage.freeBytes)} free", color = UWHITE, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Cache: ${formatUiBytes(storage.appCacheBytes)} • Android ${device.android} • Thermal ${device.thermal}", color = UMUTED, fontSize = 8.sp, maxLines = 1)
                    Spacer(Modifier.height(7.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.weight(1f)) { UltimateButton("CLEAR CACHE") { val freed = manager.clearOwnCache(); storage = manager.storageReport(); message = "${formatUiBytes(freed)} CLEARED" } }
                        Box(Modifier.weight(1f)) { UltimateButton(if (maintenance) "AUTO MAINTENANCE: ON" else "AUTO MAINTENANCE: OFF") { maintenance = !maintenance; manager.scheduleMaintenance(maintenance) } }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top) {
                            UltimateButton("CHECK FOR UPDATES") { message = "CHECKING…"; GitHubReleaseUpdater.start(manager.appContext()) { status -> message = status.uppercase(Locale.getDefault()) } }
                            Spacer(Modifier.height(2.dp))
                            Text(message, color = if (message.contains("UP TO DATE") || message.contains("INSTALLED")) UGREEN else UCYAN, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                UltimatePanel("OPTIMIZER DIAGNOSTICS", "Latest verified Smart Optimize results.", Modifier.weight(.85f).fillMaxHeight()) {
                    if (diagnostics.isEmpty()) {
                        Text("Run Smart Optimize once to generate diagnostics.", color = UMUTED, fontSize = 8.sp)
                    } else {
                        diagnostics.takeLast(5).forEach { line ->
                            val raw = line.substringAfter(" | ")
                            val display = when {
                                raw.startsWith("CANDIDATES ") -> "CANDIDATES • " + raw.removePrefix("CANDIDATES ").split(",").count { it.isNotBlank() } + " apps"
                                raw.startsWith("PROTECTED ") -> "PROTECTED • " + raw.removePrefix("PROTECTED ").split(",").count { it.isNotBlank() } + " critical"
                                raw.startsWith("SOURCES ") -> "PROCESS SOURCES • active"
                                raw.startsWith("STOP ") -> {
                                    val pkg = Regex("pkg=([^ ]+)").find(raw)?.groupValues?.getOrNull(1) ?: "app"
                                    val stopped = raw.contains("state=stopped")
                                    "STOP • ${pkg.substringAfterLast('.')} • ${if (stopped) "stopped" else "running"}"
                                }
                                raw.startsWith("RESULT ") -> {
                                    val stopped = Regex("stopped=([^ ]+)").find(raw)?.groupValues?.getOrNull(1) ?: "0"
                                    "RESULT • ${stopped} stopped • verified"
                                }
                                else -> raw.take(46)
                            }
                            Text(display, color = UWHITE, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UltimatePanel("MAINTENANCE HISTORY", message, Modifier.weight(1f).fillMaxHeight()) {
                    val history = manager.history()
                    Text(history.firstOrNull() ?: "No maintenance history yet.", color = if (history.isEmpty()) UMUTED else UWHITE, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.weight(1f).fillMaxHeight().background(Brush.verticalGradient(listOf(UMETAL_TOP, UMETAL_MID, UMETAL_BOTTOM)), RoundedCornerShape(14.dp)).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("HEALTH & SUPPORT", color = UWHITE, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    UltimateButton("OPEN TOOLS") { showUserTools = true }
                }
            }
        }
    } else {
        val systemScroll = remember { ScrollState(0) }
        Column(Modifier.fillMaxSize().verticalScroll(systemScroll)) {
            MetricGrid(
                listOf(
                    Triple("MODE", device.rootMode, if (snapshot?.root == true) UGREEN else UCYAN),
                    Triple("ANDROID", "${device.android} / SDK ${device.sdk}", UCYAN),
                    Triple("WIDEVINE", device.widevine, UCYAN),
                    Triple("THERMAL", device.thermal, if (device.thermal == "NORMAL") UGREEN else UORANGE)
                ), false
            )
            Spacer(Modifier.height(10.dp))
            UltimatePanel("DEVICE CENTER", "${device.manufacturer} ${device.model} • ${device.abi}") {
                Text("Storage: ${formatUiBytes(storage.usedBytes)} used / ${formatUiBytes(storage.totalBytes)} total • ${formatUiBytes(storage.freeBytes)} free", color = UWHITE, fontSize = 10.sp)
                Text("ShadowFox cache: ${formatUiBytes(storage.appCacheBytes)}", color = UMUTED, fontSize = 9.sp)
                Spacer(Modifier.height(8.dp))
                CompactAction("CLEAR SHADOWFOX CACHE", Modifier.fillMaxWidth()) { val freed = manager.clearOwnCache(); storage = manager.storageReport(); message = "${formatUiBytes(freed)} cleared" }
                Spacer(Modifier.height(6.dp))
                CompactAction(if (maintenance) "AUTO MAINTENANCE: ON" else "AUTO MAINTENANCE: OFF", Modifier.fillMaxWidth()) { maintenance = !maintenance; manager.scheduleMaintenance(maintenance) }
                Spacer(Modifier.height(6.dp))
                CompactAction("CHECK FOR UPDATES", Modifier.fillMaxWidth()) { message = "CHECKING FOR UPDATE…"; GitHubReleaseUpdater.start(manager.appContext()) { status -> message = status.uppercase(Locale.getDefault()) } }
                Spacer(Modifier.height(6.dp))
                CompactAction("HEALTH ALERTS & SUPPORT", Modifier.fillMaxWidth()) { showUserTools = true }
            }
            Spacer(Modifier.height(10.dp))
            UltimatePanel("OPTIMIZER DIAGNOSTICS", "Latest verified Smart Optimize results.") {
                diagnostics.takeLast(7).forEach { Text(it.substringAfter(" | "), color = UWHITE, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@Composable
private fun MetricGrid(items: List<Triple<String, String, Color>>, landscape: Boolean, compactPhone: Boolean = false) {
    if (landscape) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { (a,b,c) -> MetricCard(a,b,c,Modifier.weight(1f)) }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.take(2).forEach { (a,b,c) -> MetricCard(a,b,c,Modifier.weight(1f), compactPhone) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.drop(2).forEach { (a,b,c) -> MetricCard(a,b,c,Modifier.weight(1f), compactPhone) }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, color: Color, modifier: Modifier = Modifier, compact: Boolean = false) {
    Column(
        modifier.shadow(2.dp, RoundedCornerShape(12.dp), ambientColor = UCYAN.copy(alpha = .09f), spotColor = UCYAN.copy(alpha = .09f))
            .border(1.dp, Color(0x3349B9D5), RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF12364A), UMETAL_MID, Color(0xFF051723))), RoundedCornerShape(12.dp)).padding(vertical = if (compact) 7.dp else 11.dp, horizontal = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = UMUTED, fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(if (compact) 1.dp else 3.dp))
        Text(value, color = color, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun UltimatePanelCompact(title: String, subtitle: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(13.dp), ambientColor = UCYAN.copy(alpha = .08f), spotColor = UCYAN.copy(alpha = .08f))
            .border(1.dp, Color(0x3349B9D5), RoundedCornerShape(13.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF123449), UMETAL_MID, UMETAL_BOTTOM)), RoundedCornerShape(13.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(title, color = UWHITE, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = UMUTED, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
private fun UltimatePanel(title: String, subtitle: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(15.dp), ambientColor = UCYAN.copy(alpha = .10f), spotColor = UCYAN.copy(alpha = .10f))
            .border(1.dp, Color(0x3349B9D5), RoundedCornerShape(15.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF123449), UMETAL_MID, UMETAL_BOTTOM)), RoundedCornerShape(15.dp)).padding(16.dp)
    ) {
        Text(title, color = UWHITE, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = UMUTED, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(9.dp))
        content()
    }
}

@Composable
private fun UltimateButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val zoom by animateFloatAsState(if (focused) 1.025f else 1f, label = "ultimateButtonFocus")
    Box(
        Modifier.height(40.dp).scale(zoom)
            .shadow(if (focused) 5.dp else 1.dp, RoundedCornerShape(9.dp), ambientColor = if (focused) UCYAN.copy(alpha = .18f) else Color.Transparent, spotColor = if (focused) UCYAN.copy(alpha = .18f) else Color.Transparent)
            .border(1.dp, if (focused) UCYAN else Color(0x335C879B), RoundedCornerShape(9.dp))
            .background(if (focused) Color(0xFF16445A) else Color(0xFF0A2030), RoundedCornerShape(9.dp))
            .onFocusChanged { focused = it.isFocused }.focusable(enabled).clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (!enabled) UMUTED else UWHITE, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun CompactAction(text: String, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val zoom by animateFloatAsState(if (focused) 1.018f else 1f, label = "compactFocus")
    Box(
        modifier.height(38.dp).scale(zoom)
            .shadow(if (focused) 4.dp else 1.dp, RoundedCornerShape(9.dp), ambientColor = if (focused) UCYAN.copy(alpha = .18f) else Color.Transparent, spotColor = if (focused) UCYAN.copy(alpha = .18f) else Color.Transparent)
            .border(1.dp, if (focused) UCYAN else Color(0x335C879B), RoundedCornerShape(9.dp))
            .background(if (focused) Color(0xFF16445A) else Color(0xFF071722), RoundedCornerShape(9.dp))
            .onFocusChanged { focused = it.isFocused }.focusable().clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = UWHITE, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun UltimateTabButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val zoom by animateFloatAsState(if (focused) 1.025f else 1f, label = "tabFocus")
    Box(
        modifier.height(44.dp).scale(zoom)
            .shadow(if (focused) 4.dp else 0.dp, RoundedCornerShape(10.dp), ambientColor = if (focused) UCYAN.copy(alpha = .20f) else Color.Transparent, spotColor = if (focused) UCYAN.copy(alpha = .20f) else Color.Transparent)
            .border(1.dp, if (focused) UCYAN else if (selected) Color(0x8862CBE2) else Color.Transparent, RoundedCornerShape(10.dp))
            .background(if (focused) Color(0xFF16445A) else if (selected) Color(0xFF0B2B3E) else Color(0xFF06141E), RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused }.focusable().clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (focused) UWHITE else if (selected) UCYAN else UMUTED, fontSize = 12.sp, fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium, maxLines = 1) }
}

private fun formatUiBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) String.format(Locale.US, "%.2f GB", mb / 1024.0) else String.format(Locale.US, "%.0f MB", mb)
}

