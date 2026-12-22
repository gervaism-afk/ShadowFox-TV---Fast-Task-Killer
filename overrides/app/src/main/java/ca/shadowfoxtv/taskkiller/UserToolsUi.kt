package ca.shadowfoxtv.taskkiller

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AppFilterDialog(
    query: String,
    filter: AppListFilter,
    onDismiss: () -> Unit,
    onApply: (String, AppListFilter) -> Unit
) {
    var search by rememberSaveable { mutableStateOf(query) }
    var selected by rememberSaveable { mutableStateOf(filter) }
    val configuration = LocalConfiguration.current
    val television = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
    val initialFocus = remember { FocusRequester() }
    fun apply() = onApply(search.trim(), selected)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(.92f),
        containerColor = Color(0xFF0A2030), titleContentColor = Color.White, textContentColor = Color.White,
        shape = CutCornerShape(topEnd=12.dp,bottomStart=12.dp), tonalElevation = 0.dp,
        title = { Text("Filter apps", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = (configuration.screenHeightDp * .55f).dp)
                .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Find apps by name, then choose which group to show.", color = Color(0xFFAAC0CD), fontSize = 13.sp)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("App name or package") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { apply() })
                )
                Text("SHOW", color = Color(0xFF67CDE3), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                AppListFilter.entries.forEach { option ->
                    ToolAction(
                        if (option == selected) "✓ ${option.label}" else option.label,
                        if (option == filter) Modifier.focusRequester(initialFocus) else Modifier
                    ) { selected = option }
                }
                if (television) LaunchedEffect(Unit) { initialFocus.requestFocus() }
            }
        },
        confirmButton = { ConsoleAction("Apply",Modifier.widthIn(max=150.dp)) { apply() } },
        dismissButton = {
            ConsoleAction("Clear filters",Modifier.widthIn(max=190.dp)) { onApply("", AppListFilter.ALL) }
        }
    )
}

@Composable
internal fun AboutCleanerDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(.92f),
        containerColor = Color(0xFF0A2030), titleContentColor = Color.White, textContentColor = Color.White,
        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp), tonalElevation = 0.dp,
        title = { Text("About ShadowFox Ultra Cleaner", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * .53f).dp)
                .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("App created and developed by Mandy Gervais",
                        color = Color(0xFF70D6E9), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Version ${BuildConfig.VERSION_NAME}  •  Build ${BuildConfig.VERSION_CODE}",
                        color = Color(0xFFE3EDF2), fontSize = 13.sp)
                }
                AppsHelpEntry("CLEANUP", "Monitor memory and storage, scan your TV and manage apps. Standard mode clears ShadowFox’s own cache. On supported rooted devices, you can also clear eligible apps’ caches.")
                AppsHelpEntry("HELP", "Open Settings › Health alerts and support to preview a support report before sharing it.\nShadowFox TV  •  shadowfoxtv.ca")
            }
        },
        confirmButton = { ConsoleAction("Close", Modifier.widthIn(max = 150.dp), onClick = onDismiss) }
    )
}

@Composable
internal fun AppsHelpDialog(onDismiss: () -> Unit) {
    val entries = listOf(
        "APPS" to "Open your apps, pin favorites, and protect important apps from cleanup. The list contains launchable apps Android makes visible to ShadowFox.",
        "FILTER" to "Search by app name or package name, or limit the list to Favorites or Protected apps. Select Apply to see the matches. Clear Filters restores the full list for your current system-app visibility setting.",
        "LAUNCH" to "Opens the selected app normally. TV apps open their TV interface when one is available.",
        "FAVORITE / UNFAVORITE" to "Pins or unpins an app at the top of the list. Favorites are saved between sessions. Favoriting does not protect an app from cleanup.",
        "PROTECT / UNPROTECT" to "Protect keeps an app out of ShadowFox's app-stop and third-party cache-cleanup targets where these actions are supported. Unprotect removes your custom exemption; built-in safety rules still apply.",
        "STREAM" to "Requests background cleanup while protecting the selected player, then opens it. Supported rooted devices can perform additional cleanup. Results appear above the app list when you return.",
        "SETTINGS" to "Opens the selected app's Android settings. Available storage, permission, and force-stop controls depend on your device.",
        "UNINSTALL" to "Opens Android's uninstall confirmation. System apps do not show this button.",
        "RUNNING / IDLE" to "Running means Android reported an active process. Idle means ShadowFox did not detect one; it does not guarantee the app is completely closed.",
        "GOOGLE TV STREAMER" to "Google TV Streamer uses standard, non-root mode. Stream can request background cleanup and open your player, but cannot force-stop other apps or silently clear their private caches."
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(.92f),
        containerColor = Color(0xFF0A2030), titleContentColor = Color.White, textContentColor = Color.White,
        shape = CutCornerShape(topEnd=12.dp,bottomStart=12.dp), tonalElevation = 0.dp,
        title = { Text("Apps guide", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * .55f).dp)
                    .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { (title, description) ->
                    AppsHelpEntry(title, description)
                }
            }
        },
        confirmButton = { ConsoleAction("Close",Modifier.widthIn(max=150.dp),onClick=onDismiss) }
    )
}

@Composable
private fun AppsHelpEntry(title: String, description: String) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.focusable()
        .consoleFocus(focused).consoleRule()
        .padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Color(0xFF70D6E9), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(description, color = Color(0xFFE3EDF2), fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
internal fun UserToolsDialog(manager: UltimateManager, onDismiss: () -> Unit) {
    val context = manager.appContext()
    val tools = remember { UserToolsManager(context) }
    var settings by remember { mutableStateOf(tools.healthSettings()) }
    var report by rememberSaveable { mutableStateOf<String?>(null) }
    var generating by remember { mutableStateOf(false) }
    var pendingExport by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var health by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val television = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
    val dialogScroll = rememberScrollState()
    LaunchedEffect(report != null) { dialogScroll.scrollTo(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        message = if (granted) "Notifications enabled." else "Notification permission was not granted. You can still check device status here."
        HealthAlerts.settingsChanged(context)
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val contents = pendingExport
            scope.launch {
                val saved = withContext(Dispatchers.IO) { runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(contents) }
                        ?: error("No output stream")
                }.isSuccess }
                message = if (saved) "Support report saved." else "Could not save the report. Try Copy or Share."
            }
        } else message = "Save cancelled. You can still Copy or Share the report."
    }
    fun change(next: HealthSettings) {
        settings = next
        tools.saveHealthSettings(next)
        if ((next.lowStorage || next.heat) && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val free = withContext(Dispatchers.IO) { StatFs(Environment.getDataDirectory().absolutePath).availableBytes / 1048576 }
            val low = settings.lowStorage && free < settings.thresholdMb
            health = "${if (low) "LOW STORAGE • " else ""}$free MB free • Thermal: ${HealthAlerts.thermalLabel(context)}"
            delay(5000)
        }
    }
    val contentHeight = (LocalConfiguration.current.screenHeightDp * .53f).dp
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(.92f),
        containerColor = Color(0xFF0A2030), titleContentColor = Color.White, textContentColor = Color.White,
        shape = CutCornerShape(topEnd=12.dp,bottomStart=12.dp), tonalElevation = 0.dp,
        title = { Text(if (report == null) "Health & support" else "Support report", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = contentHeight).verticalScroll(dialogScroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (report == null) {
                    Text(health, color = Color(0xFFEAF8FC), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().consoleRule().padding(vertical=10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolAction("LOW-STORAGE ALERTS: ${if (settings.lowStorage) "ON" else "OFF"}", Modifier.weight(1f)) { change(settings.copy(lowStorage = !settings.lowStorage)) }
                        ToolAction("WARN BELOW: ${settings.thresholdMb} MB", Modifier.weight(1f)) {
                            val values = listOf(512, 1024, 2048, 4096)
                            change(settings.copy(thresholdMb = values[(values.indexOf(settings.thresholdMb) + 1) % values.size]))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolAction(if (Build.VERSION.SDK_INT >= 29) "HEAT WARNINGS: ${if (settings.heat) "ON" else "OFF"}" else "HEAT WARNINGS: UNAVAILABLE", Modifier.weight(1f), enabled = Build.VERSION.SDK_INT >= 29) {
                            change(settings.copy(heat = !settings.heat))
                        }
                        ToolAction("STORAGE SETTINGS", Modifier.weight(1f)) {
                            if (!tools.openStorageSettings()) message = "Storage settings are unavailable on this device."
                        }
                    }
                    ToolAction(if (generating) "PREPARING REPORT…" else "PREVIEW SUPPORT REPORT", enabled = !generating) {
                        scope.launch {
                            generating = true
                            try { report = tools.supportReport(manager); message = "" }
                            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                            catch (_: Exception) { message = "Could not prepare the support report. Try again." }
                            finally { generating = false }
                        }
                    }
                    Text("Storage is checked periodically and when ShadowFox opens. Heat warnings use Android's thermal status while ShadowFox is open. Settings save automatically.", fontSize = 12.sp)
                    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) Text("System notifications are disabled for ShadowFox.", color = Color(0xFFFF7A00), fontSize = 12.sp)
                } else {
                    Text("Review the report, then choose how to export it. Diagnostic entries may name apps. Nothing is uploaded automatically.", fontSize = 12.sp)
                    if (television && Build.VERSION.SDK_INT >= 29) Text("Save stores a text file in Downloads/ShadowFox on this TV.", fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolAction("COPY", Modifier.weight(1f)) {
                            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                .setPrimaryClip(ClipData.newPlainText("ShadowFox support report", report.orEmpty()))
                            message = "Report copied."
                        }
                        ToolAction("SAVE", Modifier.weight(1f)) {
                            pendingExport = report.orEmpty()
                            if (television && Build.VERSION.SDK_INT >= 29) {
                                val contents = pendingExport
                                scope.launch {
                                    message = "Saving report…"
                                    val saved = tools.saveReportToDownloads(contents)
                                    message = if (saved) "Report saved in Downloads/ShadowFox." else "Could not save the report. Use Copy or Share."
                                }
                            } else {
                                runCatching { save.launch("ShadowFox-support-v${BuildConfig.VERSION_NAME}.txt") }
                                    .onFailure { message = "No file picker available. Use Copy or Share." }
                            }
                        }
                        ToolAction("SHARE", Modifier.weight(1f)) {
                            runCatching {
                                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, "ShadowFox support report")
                                    .putExtra(Intent.EXTRA_TEXT, report)
                                context.startActivity(Intent.createChooser(send, "Share support report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }.onFailure { message = "No sharing app available. Use Copy or Save." }
                        }
                    }
                    if (message.isNotBlank()) Text(message, color = Color(0xFF00E5FF), fontSize = 12.sp)
                    SelectionContainer { Text(report.orEmpty(), fontSize = 12.sp) }
                }
                if (report == null && message.isNotBlank()) Text(message, color = Color(0xFF00E5FF), fontSize = 12.sp)
            }
        },
        confirmButton = { ConsoleAction("Close",Modifier.widthIn(max=150.dp),onClick=onDismiss) },
        dismissButton = if (report != null) ({ ConsoleAction("Back",Modifier.widthIn(max=150.dp)) { report = null; message = "" } }) else null
    )
}

@Composable
private fun ToolAction(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    ConsoleAction(label,modifier.fillMaxWidth(),enabled,onClick=onClick)
}
