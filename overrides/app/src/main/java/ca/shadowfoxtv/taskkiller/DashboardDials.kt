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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val DialInk = Color(0xFFF2F7FC)
private val DialMuted = Color(0xFF8DA5B8)
private val Ice = Color(0xFF00E5FF)
private val Copper = Color(0xFFFFB52E)
private val DialShape = RoundedCornerShape(20.dp)

private fun storageLabel(value: Long): String = if (value >= 1073741824L)
    String.format(Locale.US, "%.1f GB", value / 1073741824.0)
else String.format(Locale.US, "%.0f MB", value.coerceAtLeast(0) / 1048576.0)

@Composable
private fun InstrumentDial(title: String, value: Int?, detail: String, accent: Color, modifier: Modifier) {
    val jewel = if (title == "MEMORY") Color(0xFF1466FF) else Color(0xFFFF4E11)
    val scalePaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    } }
    val position by animateFloatAsState((value ?: 0).coerceIn(0, 100) / 100f,
        animationSpec = tween(650), label = title)
    Column(modifier.background(Brush.linearGradient(listOf(lerp(Color(0xFF102331), accent, .20f), Color(0xFF101E29), Color(0xFF09131D))), DialShape)
        .border(1.dp, accent.copy(alpha = .55f), DialShape).padding(12.dp)
        .semantics(mergeDescendants = true) { contentDescription = "$title: ${value?.let { "$it percent used" } ?: "Reading"}. $detail" },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            InstrumentIcon(title, accent, Modifier.size(16.dp))
            Text(title, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
        Box(Modifier.fillMaxWidth().height(188.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension * .40f
                val hub = Offset(size.width / 2, size.height * .49f)
                fun polar(r: Float, angle: Float): Offset {
                    val radians = Math.toRadians(angle.toDouble())
                    return hub + Offset(cos(radians).toFloat() * r, sin(radians).toFloat() * r)
                }
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha=.32f), jewel.copy(alpha=.18f), Color.Transparent), hub, radius*1.23f), radius*1.23f, hub)
                drawCircle(Color(0xFF020609), radius * 1.11f, hub + Offset(0f, 4.dp.toPx()))
                val metal = Brush.linearGradient(listOf(Color(0xFFF2FAFF), Color(0xFF506A7C), Color(0xFFD5F3FF),
                    Color(0xFF162D42), Color(0xFF040C15), Color(0xFF6F8CA2), Color(0xFFE8F5FF)),
                    hub - Offset(radius, radius), hub + Offset(radius, radius))
                drawCircle(metal, radius * 1.10f, hub)
                drawCircle(Color(0xFF020A10), radius * 1.06f, hub)
                drawCircle(accent, radius * 1.04f, hub, style = Stroke(1.dp.toPx()))
                drawCircle(Brush.radialGradient(listOf(lerp(jewel, accent, .35f).copy(alpha=.85f), Color(0xFF03111F)),
                    hub - Offset(radius * .28f, radius * .66f), radius * 1.7f), radius * 1.02f, hub)
                drawCircle(accent.copy(alpha = .50f), radius * .95f, hub, style = Stroke(.7.dp.toPx()))
                drawCircle(accent.copy(alpha=.23f), radius * .54f, hub, style = Stroke(.6.dp.toPx()))
                val origin = hub - Offset(radius, radius)
                val bounds = Size(radius * 2, radius * 2)
                drawArc(Color(0xFF1C3442), 135f, 270f, false, origin, bounds, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                if (value != null) {
                    drawArc(accent.copy(alpha = .25f), 135f, 270f * position, false, origin, bounds,
                        style = Stroke(18.dp.toPx(), cap = StrokeCap.Round))
                }
                for (segment in 0..49) {
                    val lit = value != null && segment / 50f < position
                    val light = lerp(jewel, accent, segment / 49f)
                    drawArc(if (lit) light else accent.copy(alpha=.20f), 135f + segment * 5.4f, 3.6f, false, origin, bounds,
                        style = Stroke(6.dp.toPx(), cap = StrokeCap.Butt))
                }
                for (tick in 0..40) {
                    val angle = 135f + tick * 6.75f
                    val major = tick % 5 == 0
                    drawLine(if (value != null && tick / 40f <= position) Color.White else accent.copy(alpha=.65f),
                        polar(radius * if (major) .73f else .80f, angle), polar(radius * .87f, angle),
                        if (major) 1.6.dp.toPx() else .8.dp.toPx(), StrokeCap.Round)
                }
                scalePaint.color = android.graphics.Color.rgb(232, 249, 255)
                scalePaint.textSize = 8.sp.toPx()
                for (mark in listOf(0, 25, 50, 75, 100)) {
                    val point = polar(radius * if (mark == 0 || mark == 100) 1.27f else .63f, 135f + 2.7f * mark)
                    drawContext.canvas.nativeCanvas.drawText(mark.toString(), point.x,
                        point.y - (scalePaint.ascent() + scalePaint.descent()) / 2, scalePaint)
                }
                if (value != null) {
                    val angle = 135f + 270f * position
                    drawLine(Color(0xFF03080D), polar(radius * -.10f, angle) + Offset(0f, 3.dp.toPx()),
                        polar(radius * .66f, angle) + Offset(0f, 3.dp.toPx()), 5.dp.toPx(), StrokeCap.Round)
                    val tip = polar(radius * .78f, angle)
                    val wingA = polar(radius * .07f, angle + 90)
                    val wingB = polar(radius * .07f, angle - 90)
                    val needle = Path().apply { moveTo(tip.x, tip.y); lineTo(wingA.x, wingA.y); lineTo(wingB.x, wingB.y); close() }
                    drawPath(needle, Brush.linearGradient(listOf(Color.White, Color.White, accent), tip, hub))
                }
                drawCircle(Color(0xFF02070B), 10.dp.toPx(), hub + Offset(0f, 2.dp.toPx()))
                drawCircle(metal, 9.dp.toPx(), hub)
                drawCircle(Color(0xFF112530), 6.dp.toPx(), hub)
                drawCircle(accent, 2.dp.toPx(), hub)
                // Static gloss and polished rim reflections; these never simulate telemetry.
                drawOval(Brush.linearGradient(listOf(Color.White.copy(alpha=.32f), Color.White.copy(alpha=.08f), Color.Transparent),
                    hub - Offset(0f, radius), hub),
                    hub - Offset(radius*.86f, radius*.88f), Size(radius*1.72f, radius*.92f))
                drawArc(Color.White.copy(alpha = .9f), 203f, 62f, false,
                    hub - Offset(radius * 1.085f, radius * 1.085f), Size(radius * 2.17f, radius * 2.17f), style = Stroke(1.1.dp.toPx(), cap=StrokeCap.Round))
                drawArc(Color.White.copy(alpha = .6f), 209f, 46f, false,
                    hub - Offset(radius * .92f, radius * .92f), Size(radius * 1.84f, radius * 1.84f), style = Stroke(1.4.dp.toPx(), cap=StrokeCap.Round))
                val sparkle = polar(radius*1.085f, 231f)
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha=.9f), accent.copy(alpha=.3f), Color.Transparent), sparkle, 7.dp.toPx()), 7.dp.toPx(), sparkle)
                drawLine(Color.White.copy(alpha=.7f), sparkle-Offset(5.dp.toPx(), 0f), sparkle+Offset(5.dp.toPx(), 0f), .6.dp.toPx())
                drawLine(Color.White.copy(alpha=.7f), sparkle-Offset(0f, 5.dp.toPx()), sparkle+Offset(0f, 5.dp.toPx()), .6.dp.toPx())
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                .background(Color(0xF007121B), RoundedCornerShape(7.dp))
                .border(.5.dp, accent.copy(alpha=.3f), RoundedCornerShape(7.dp)).padding(horizontal=12.dp, vertical=3.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value?.let { "$it%" } ?: "—", color = accent, fontSize = 27.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
                Text("IN USE", color = DialMuted, fontSize = 8.sp, letterSpacing = 2.sp)
            }
        }
        Text(detail, color = DialInk, fontSize = 11.sp)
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
    Column(modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("SYSTEM STATUS", color = DialMuted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        HorizontalSignal("CONNECTION", snapshot?.network ?: "CHECKING", "network", if (snapshot?.network == "ONLINE") Color(0xFF83DFBA) else DialMuted)
        HorizontalSignal("THERMAL", snapshot?.temperatureStatus ?: "Reading…", "thermal", Copper)
        HorizontalSignal("ACCESS", snapshot?.mode ?: "Checking…", "access", Ice)
        Text("LIVE TELEMETRY  /  15 SEC", color = DialMuted, fontSize = 9.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun HorizontalSignal(label: String, value: String, kind: String, accent: Color) {
    Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(accent.copy(alpha=.10f), Color(0xCC0A1620))), RoundedCornerShape(12.dp))
        .border(1.dp, accent.copy(alpha=.22f), RoundedCornerShape(12.dp)).padding(10.dp),
        verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(34.dp).background(accent.copy(alpha=.10f), RoundedCornerShape(10.dp)), contentAlignment=Alignment.Center) {
            InstrumentIcon(kind, accent, Modifier.size(23.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = DialMuted, fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = 1.5.sp)
            Text(value, color = DialInk, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}
