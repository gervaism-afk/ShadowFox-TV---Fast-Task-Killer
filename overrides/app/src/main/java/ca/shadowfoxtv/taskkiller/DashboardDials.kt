package ca.shadowfoxtv.taskkiller

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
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
    Column(modifier.padding(horizontal=8.dp,vertical=6.dp)
        .semantics(mergeDescendants = true) { contentDescription = "$title: ${value?.let { "$it percent used" } ?: "Reading"}. $detail" },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            InstrumentIcon(title, accent, Modifier.size(16.dp))
            Text(title, color = accent, fontSize = 12.sp,lineHeight=16.sp,fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
        Box(Modifier.fillMaxWidth().height(208.dp), contentAlignment = Alignment.Center) {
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
                // Serrated metal bezel and recessed fasteners are fixed artwork.
                for(index in 0 until 72) {
                    val angle=index*5f
                    drawLine(if(index%3==0) Color(0xFFB8D3DD).copy(alpha=.65f) else Color(0xFF17303F),
                        polar(radius*1.105f,angle),polar(radius*1.14f,angle),.7.dp.toPx())
                }
                for(angle in listOf(0f,90f,180f,270f)) {
                    val bolt=polar(radius*1.085f,angle)
                    drawCircle(Color(0xFF07121B),1.7.dp.toPx(),bolt)
                    drawLine(Color(0xFFBCD5E0),bolt-Offset(.8.dp.toPx(),.8.dp.toPx()),bolt+Offset(.8.dp.toPx(),.8.dp.toPx()),.45.dp.toPx())
                }
                drawCircle(Color(0xFF020A10), radius * 1.06f, hub)
                drawCircle(accent, radius * 1.04f, hub, style = Stroke(1.dp.toPx()))
                drawCircle(Brush.radialGradient(listOf(lerp(jewel, accent, .35f).copy(alpha=.85f), Color(0xFF03111F)),
                    hub - Offset(radius * .28f, radius * .66f), radius * 1.7f), radius * 1.02f, hub)
                drawCircle(accent.copy(alpha = .50f), radius * .95f, hub, style = Stroke(.7.dp.toPx()))
                drawCircle(accent.copy(alpha=.23f), radius * .54f, hub, style = Stroke(.6.dp.toPx()))
                for(ring in listOf(.40f,.44f,.48f)) {
                    drawCircle(accent.copy(alpha=.13f),radius*ring,hub,style=Stroke(.35.dp.toPx()))
                }
                for(index in 0 until 48) {
                    val angle=index*7.5f
                    drawLine(accent.copy(alpha=.16f),polar(radius*.49f,angle),polar(radius*.52f,angle),.45.dp.toPx())
                }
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
                for (tick in 0..100) {
                    val angle = 135f + tick * 2.7f
                    val major = tick % 10 == 0
                    val medium=tick%5==0
                    drawLine(if (value != null && tick / 100f <= position) Color.White else accent.copy(alpha=.65f),
                        polar(radius * if (major) .75f else if(medium) .81f else .87f, angle), polar(radius * .93f, angle),
                        if (major) 1.3.dp.toPx() else if(medium) .8.dp.toPx() else .45.dp.toPx(), StrokeCap.Round)
                }
                scalePaint.color = android.graphics.Color.rgb(232, 249, 255)
                for (mark in 0..100 step 10) {
                    scalePaint.textSize=(if(mark==50 || mark==0 || mark==100) 8.sp else 7.sp).toPx()
                    val point = polar(radius * if (mark == 0 || mark == 100) 1.27f else .63f, 135f + 2.7f * mark)
                    drawContext.canvas.nativeCanvas.drawText(mark.toString(), point.x,
                        point.y - (scalePaint.ascent() + scalePaint.descent()) / 2, scalePaint)
                }
                // This inset is the measured complement of the main reading: percentage free.
                val inset=polar(radius*.47f,155f)
                val subRadius=radius*.22f
                drawCircle(metal,subRadius*1.09f,inset)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF13384A),Color(0xFF020A11)),inset,subRadius),subRadius,inset)
                for(tick in 0..10) {
                    val angle=Math.toRadians((135+tick*27).toDouble())
                    val ray=Offset(cos(angle).toFloat(),sin(angle).toFloat())
                    drawLine(accent.copy(alpha=.7f),inset+ray*subRadius*.73f,inset+ray*subRadius*.88f,.5.dp.toPx())
                }
                if(value!=null) {
                    val angle=Math.toRadians((135+270*(1-position)).toDouble())
                    drawLine(Color.White,inset,inset+Offset(cos(angle).toFloat(),sin(angle).toFloat())*subRadius*.65f,.7.dp.toPx(),StrokeCap.Round)
                }
                drawCircle(accent,1.2.dp.toPx(),inset)
                scalePaint.textSize=4.5.sp.toPx()
                scalePaint.color=android.graphics.Color.rgb(144,183,200)
                drawContext.canvas.nativeCanvas.drawText("FREE",inset.x,inset.y-subRadius*.30f,scalePaint)
                scalePaint.textSize=6.sp.toPx()
                scalePaint.color=android.graphics.Color.WHITE
                drawContext.canvas.nativeCanvas.drawText(value?.let { "${100-it.coerceIn(0,100)}%" } ?: "—",inset.x,inset.y+subRadius*.65f,scalePaint)
                // Engraved scale legend and fine index bars add detail without inventing readings.
                val legend=polar(radius*.43f,25f)
                scalePaint.textSize=5.sp.toPx()
                scalePaint.color=android.graphics.Color.rgb(196,218,230)
                drawContext.canvas.nativeCanvas.drawText(if(title=="MEMORY") "RAM" else "DATA",legend.x,legend.y-3.dp.toPx(),scalePaint)
                drawContext.canvas.nativeCanvas.drawText("0—100%",legend.x,legend.y+4.dp.toPx(),scalePaint)
                for(index in 0..6) {
                    val x=legend.x+(index-3)*2.4.dp.toPx()
                    drawLine(accent.copy(alpha=.45f),Offset(x,legend.y+7.dp.toPx()),Offset(x,legend.y+if(index%3==0) 11.dp.toPx() else 9.dp.toPx()),.5.dp.toPx())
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
        Text(detail, color = DialInk, fontSize = 11.sp,lineHeight=16.sp)
    }
}

@Composable
internal fun DashboardDials(snapshot: UltimateSnapshot?, profile: String, wide: Boolean) {
    val storageUsed = snapshot?.takeIf { it.totalStorage > 0 }?.let {
        ((1.0 - it.freeStorage.coerceIn(0, it.totalStorage).toDouble() / it.totalStorage) * 100).toInt().coerceIn(0, 100)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("PERFORMANCE DECK", color = DialMuted, fontSize = 10.sp,lineHeight=16.sp,letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold)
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
        Text("SYSTEM STATUS", color = DialMuted, fontSize = 10.sp,lineHeight=14.sp,letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        HorizontalSignal("CONNECTION", snapshot?.network ?: "CHECKING", "network", if (snapshot?.network == "ONLINE") Color(0xFF83DFBA) else DialMuted)
        HorizontalSignal("THERMAL", snapshot?.temperatureStatus ?: "Reading…", "thermal", Copper)
        HorizontalSignal("ACCESS", snapshot?.mode ?: "Checking…", "access", Ice)
        Text("LIVE TELEMETRY  /  15 SEC", color = DialMuted, fontSize = 9.sp,lineHeight=12.sp,letterSpacing = 1.sp)
    }
}

@Composable
private fun HorizontalSignal(label: String, value: String, kind: String, accent: Color) {
    Row(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(34.dp).background(accent.copy(alpha=.12f), CircleShape), contentAlignment=Alignment.Center) {
            InstrumentIcon(kind, accent, Modifier.size(23.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = DialMuted, fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = 1.5.sp)
            Text(value, color = DialInk, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}
