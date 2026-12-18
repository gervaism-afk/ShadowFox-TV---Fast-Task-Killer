package ca.shadowfoxtv.taskkiller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Static vectors: no bitmap textures or continuous animation on low-power TV devices. */
internal fun Modifier.instrumentBackdrop(): Modifier = drawWithCache {
    val blue = Brush.radialGradient(listOf(Color(0xFF123D50), Color.Transparent),
        Offset(size.width * .25f, size.height * .48f), size.width * .57f)
    val copper = Brush.radialGradient(listOf(Color(0xFF302218), Color.Transparent),
        Offset(size.width * .81f, size.height * .48f), size.width * .42f)
    onDrawBehind {
        drawRect(blue); drawRect(copper)
        val step = 32.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(Color(0xFF6BA4B9).copy(alpha = .035f), Offset(x, 0f), Offset(x, size.height), .5.dp.toPx())
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(Color(0xFF6BA4B9).copy(alpha = .035f), Offset(0f, y), Offset(size.width, y), .5.dp.toPx())
            y += step
        }
        drawLine(Color(0xFF47D7EE).copy(alpha = .3f), Offset(24.dp.toPx(), 0f), Offset(size.width * .48f, 0f), 1.dp.toPx())
    }
}

@Composable
internal fun InstrumentIcon(kind: String, tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, p(x1, y1), p(x2, y2), 1.7f * u, StrokeCap.Round)
        when (kind) {
            "network", "Streaming", "Run network diagnostics" -> {
                for (r in listOf(5f, 9f, 13f)) {
                    drawArc(tint, 220f, 100f, false, p(12f-r, 19f-r), Size(r*2*u, r*2*u), style = Stroke(1.7f*u, cap=StrokeCap.Round))
                }
                drawCircle(tint, 1.6f*u, p(12f, 19f))
            }
            "thermal" -> {
                drawRoundRect(tint, p(9f, 3f), Size(6f*u, 14f*u), androidx.compose.ui.geometry.CornerRadius(3f*u), style=Stroke(1.7f*u))
                drawCircle(tint, 4f*u, p(12f, 18f), style=Stroke(1.7f*u))
                line(12f, 9f, 12f, 18f)
                for (y in listOf(6f, 10f, 14f)) line(18f, y, 20f, y)
            }
            "access", "Settings", "Protect", "Unprotect", "Health alerts and support" -> {
                val path = Path().apply { moveTo(12*u, 2*u); lineTo(21*u, 6*u); lineTo(20*u, 14*u); quadraticBezierTo(18*u, 20*u, 12*u, 22*u); quadraticBezierTo(6*u, 20*u, 4*u, 14*u); lineTo(3*u, 6*u); close() }
                drawPath(path, tint.copy(alpha=.12f)); drawPath(path, tint, style=Stroke(1.6f*u))
                line(8f, 12f, 11f, 15f); line(11f, 15f, 16f, 9f)
            }
            "STORAGE", "Device Center" -> {
                drawRoundRect(tint, p(3f, 4f), Size(18*u, 16*u), androidx.compose.ui.geometry.CornerRadius(3*u), style=Stroke(1.7f*u))
                line(4f, 14f, 20f, 14f); drawCircle(tint, 1*u, p(17f, 17f))
                line(7f, 17f, 10f, 17f)
            }
            "Smart optimize", "Optimize", "RAM booster" -> {
                val path = Path().apply { moveTo(14*u, 2*u); lineTo(5*u, 14*u); lineTo(11*u, 14*u); lineTo(10*u, 22*u); lineTo(20*u, 9*u); lineTo(13*u, 9*u); close() }
                drawPath(path, tint.copy(alpha=.22f)); drawPath(path, tint, style=Stroke(1.6f*u))
            }
            "Cache clean", "Clear cache", "Daily cache maintenance" -> {
                line(8f, 10f, 18f, 20f); line(5f, 13f, 15f, 23f); line(6f, 12f, 16f, 22f)
                line(8f, 10f, 14f, 4f); line(14f, 4f, 18f, 8f); line(18f, 8f, 12f, 14f)
                line(3f, 5f, 7f, 5f); line(5f, 3f, 5f, 7f)
            }
            "Dashboard", "System scan" -> {
                drawArc(tint, 140f, 260f, false, p(2f, 3f), Size(20*u, 20*u), style=Stroke(1.7f*u, cap=StrokeCap.Round))
                line(12f, 13f, 17f, 7f); drawCircle(tint, 2*u, p(12f, 13f))
                line(4f, 9f, 6f, 10f); line(12f, 4f, 12f, 6f)
            }
            "Launch", "Prepare and launch" -> {
                val play=Path().apply { moveTo(8*u,4*u); lineTo(20*u,12*u); lineTo(8*u,20*u); close() }
                drawPath(play,tint.copy(alpha=.18f));drawPath(play,tint,style=Stroke(1.6f*u))
            }
            "Refresh" -> {
                drawArc(tint,40f,295f,false,p(4f,4f),Size(16*u,16*u),style=Stroke(1.7f*u,cap=StrokeCap.Round))
                line(20f,4f,20f,9f);line(15f,9f,20f,9f)
            }
            "Check for updates", "Update now" -> {
                line(12f,3f,12f,15f);line(7f,10f,12f,15f);line(17f,10f,12f,15f)
                line(4f,17f,4f,21f);line(4f,21f,20f,21f);line(20f,21f,20f,17f)
            }
            "Later" -> {
                drawCircle(tint,9*u,p(12f,12f),style=Stroke(1.6f*u))
                line(12f,6f,12f,12f);line(12f,12f,16f,15f)
            }
            "Close" -> { line(6f,6f,18f,18f);line(18f,6f,6f,18f) }
            "Back" -> { line(14f,5f,7f,12f);line(7f,12f,14f,19f);line(7f,12f,21f,12f) }
            else -> {
                drawRoundRect(tint, p(6f, 6f), Size(12*u, 12*u), androidx.compose.ui.geometry.CornerRadius(2*u), style=Stroke(1.7f*u))
                for (v in listOf(8f,12f,16f)) {
                    line(v, 2f, v, 5f); line(v, 19f, v, 22f); line(2f, v, 5f, v); line(19f, v, 22f, v)
                }
                drawRect(tint.copy(alpha=.3f), p(9f, 9f), Size(6*u, 6*u))
            }
        }
    }
}
