package ca.shadowfoxtv.taskkiller

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val DialInk = Color(0xFFF2F7FC)
private val DialMuted = Color(0xFF8DA5B8)
private val Ice = Color(0xFF4BDDF5)
private val Copper = Color(0xFFFFA15C)
private val DialShape = RoundedCornerShape(20.dp)

private fun storageLabel(value: Long): String = if (value >= 1073741824L)
    String.format(Locale.US, "%.1f GB", value / 1073741824.0)
else String.format(Locale.US, "%.0f MB", value.coerceAtLeast(0) / 1048576.0)

@Composable
private fun InstrumentDial(title: String, value: Int?, detail: String, accent: Color, modifier: Modifier) {
    val position by animateFloatAsState((value ?: 0).coerceIn(0, 100) / 100f,
        animationSpec = tween(650), label = title)
    Column(modifier.background(Brush.verticalGradient(listOf(Color(0xFF142532), Color(0xFF0B151F))), DialShape)
        .border(1.dp, Color(0xFF2B4150), DialShape).padding(12.dp)
        .semantics(mergeDescendants = true) { contentDescription = "$title: ${value?.let { "$it percent used" } ?: "Reading"}. $detail" },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max = 208.dp).aspectRatio(1.13f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension * .43f
                val hub = Offset(size.width / 2, size.height * .49f)
                fun polar(r: Float, angle: Float): Offset {
                    val radians = Math.toRadians(angle.toDouble())
                    return hub + Offset(cos(radians).toFloat() * r, sin(radians).toFloat() * r)
                }
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .07f), Color(0xFF09131D)), hub, radius), radius, hub)
                drawCircle(Color(0xFF263C4B), radius + 5.dp.toPx(), hub, style = Stroke(1.dp.toPx()))
                val origin = hub - Offset(radius, radius)
                val bounds = Size(radius * 2, radius * 2)
                drawArc(Color(0xFF223747), 135f, 270f, false, origin, bounds, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
                if (value != null) {
                    drawArc(accent.copy(alpha = .10f), 135f, 270f * position, false, origin, bounds,
                        style = Stroke(17.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(accent, 135f, 270f * position, false, origin, bounds,
                        style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                }
                for (tick in 0..40) {
                    val angle = 135f + tick * 6.75f
                    val major = tick % 5 == 0
                    drawLine(if (value != null && tick / 40f <= position) accent else Color(0xFF557080),
                        polar(radius * if (major) .73f else .80f, angle), polar(radius * .87f, angle),
                        if (major) 1.6.dp.toPx() else .8.dp.toPx(), StrokeCap.Round)
                }
                if (value != null) {
                    val angle = 135f + 270f * position
                    drawLine(Color(0xFF03080D), polar(radius * -.10f, angle) + Offset(0f, 3.dp.toPx()),
                        polar(radius * .66f, angle) + Offset(0f, 3.dp.toPx()), 5.dp.toPx(), StrokeCap.Round)
                    drawLine(DialInk, polar(radius * -.10f, angle), polar(radius * .66f, angle), 2.dp.toPx(), StrokeCap.Round)
                }
                drawCircle(Color(0xFF354D5D), 7.dp.toPx(), hub)
                drawCircle(accent, 3.dp.toPx(), hub)
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value?.let { "$it%" } ?: "—", color = DialInk, fontSize = 33.sp, fontWeight = FontWeight.Light)
                Text("IN USE", color = DialMuted, fontSize = 9.sp, letterSpacing = 2.sp)
            }
        }
        Text(detail, color = DialMuted, fontSize = 11.sp)
    }
}

@Composable
internal fun DashboardDials(snapshot: UltimateSnapshot?, profile: String, wide: Boolean) {
    val storageUsed = snapshot?.takeIf { it.totalStorage > 0 }?.let {
        ((1.0 - it.freeStorage.coerceIn(0, it.totalStorage).toDouble() / it.totalStorage) * 100).toInt().coerceIn(0, 100)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("YOUR DEVICE, AT A GLANCE", color = DialInk, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold)
            if (wide) Text(profile, color = DialMuted, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InstrumentDial("MEMORY", snapshot?.ramUsedPercent,
                snapshot?.let { "${storageLabel(it.freeRam)} available" } ?: "Reading memory…", Ice, Modifier.weight(1f))
            InstrumentDial("STORAGE", storageUsed,
                snapshot?.let { "${storageLabel(it.freeStorage)} available" } ?: "Reading storage…", Copper, Modifier.weight(1f))
            if (wide) DeviceSignals(snapshot, Modifier.weight(.85f).align(Alignment.CenterVertically))
        }
        if (!wide) DeviceSignals(snapshot, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DeviceSignals(snapshot: UltimateSnapshot?, modifier: Modifier) {
    Column(modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SYSTEM STATUS", color = DialMuted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text(snapshot?.network ?: "CHECKING", color = if (snapshot?.network == "ONLINE") Color(0xFF83DFBA) else DialMuted,
            fontSize = 25.sp, fontWeight = FontWeight.Light)
        HorizontalSignal("THERMAL", snapshot?.temperatureStatus ?: "Reading…")
        HorizontalSignal("ACCESS", snapshot?.mode ?: "Checking…")
        Text("Live device readings\nUpdates every 15 seconds", color = DialMuted, fontSize = 10.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun HorizontalSignal(label: String, value: String) {
    Column(Modifier.fillMaxWidth().border(1.dp, Color(0xFF213443), RoundedCornerShape(10.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = DialMuted, fontSize = 9.sp, letterSpacing = 1.5.sp)
        Text(value, color = DialInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
