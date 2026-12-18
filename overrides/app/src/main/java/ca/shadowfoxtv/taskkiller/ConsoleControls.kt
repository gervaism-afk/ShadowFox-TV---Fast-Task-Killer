package ca.shadowfoxtv.taskkiller

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text

private val ControlInk = Color(0xFFF0F7FC)
private val ControlDim = Color(0xFF93ADBE)
private val ControlCyan = Color(0xFF00E5FF)

private fun Modifier.consolePlate(primary: Boolean): Modifier = drawWithContent {
    drawContent()
    if(primary) {
        val cut=10.dp.toPx()
        val line=1.dp.toPx()
        drawLine(Color(0xFF81B9C8),Offset(0f,line/2),Offset(size.width-cut,line/2),line)
        drawLine(Color(0xFF81B9C8),Offset(size.width-cut,line/2),Offset(size.width-line/2,cut),line)
        drawLine(Color(0xFF020B12),Offset(cut,size.height-line/2),Offset(size.width,size.height-line/2),line)
    }
}

/** Separate remote focus from the selected tab. */
internal fun Modifier.consoleFocus(focused: Boolean, selected: Boolean = false, nav: Boolean = false): Modifier = drawWithContent {
    drawContent()
    if (focused) drawRect(ControlCyan.copy(alpha=.18f))
    if (nav && selected && !focused) {
        val w = 26.dp.toPx()
        drawLine(ControlCyan, Offset((size.width-w)/2, size.height-1.dp.toPx()),
            Offset((size.width+w)/2, size.height-1.dp.toPx()), 2.dp.toPx())
    }
    if (focused) {
        val width=if(nav) 54.dp.toPx() else (size.width*.30f).coerceAtMost(90.dp.toPx())
        val start=if(nav) (size.width-width)/2 else 12.dp.toPx()
        val from=Offset(start,size.height-2.dp.toPx());val to=Offset(start+width,size.height-2.dp.toPx())
        drawLine(ControlCyan.copy(alpha=.10f),from,to,6.dp.toPx(),StrokeCap.Round)
        drawLine(ControlCyan.copy(alpha=.85f),from,to,3.dp.toPx(),StrokeCap.Round)
    }
}

@Composable
internal fun ConsoleTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction=remember { MutableInteractionSource() }
    Row(modifier.heightIn(min=38.dp).onFocusChanged { focused=it.isFocused }
        .consoleFocus(focused,selected,nav=true)
        .selectable(selected=selected,interactionSource=interaction,indication=null,role=Role.Tab,onClick=onClick).padding(horizontal=6.dp,vertical=9.dp),
        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        InstrumentIcon(label, if(selected || focused) ControlCyan else ControlDim, Modifier.size(15.dp))
        Spacer(Modifier.width(7.dp))
        Text(label,color=if(selected || focused) ControlInk else ControlDim,fontSize=11.sp,lineHeight=16.sp,
            fontWeight=if(selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
internal fun ConsoleAction(label: String, modifier: Modifier = Modifier, enabled: Boolean = true,
    primary: Boolean = false, subtitle: String? = null, selected: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction=remember { MutableInteractionSource() }
    val shape = CutCornerShape(topEnd=10.dp,bottomStart=10.dp)
    val surface = if(primary || selected) Brush.linearGradient(listOf(Color(0xFF246276),Color(0xFF123A4D),Color(0xFF081D2B)))
        else if (subtitle != null) Brush.linearGradient(listOf(Color(0xFF1C324B),Color(0xFF101F35))) else Brush.linearGradient(listOf(Color(0x101C394B),Color(0x1010202B)))
    Row(modifier.heightIn(min=if(primary || subtitle != null) 62.dp else 44.dp).onFocusChanged { focused=it.isFocused }
        .consoleFocus(focused).clip(shape).background(surface).consolePlate(primary).semantics { this.selected=selected }
        .clickable(interactionSource=interaction,indication=null,enabled=enabled,role=Role.Button,onClick=onClick).padding(horizontal=if(primary) 15.dp else 12.dp,vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(primary) 12.dp else 9.dp)) {
        InstrumentIcon(label, if(!enabled) ControlDim.copy(alpha=.45f) else if(primary || focused) ControlCyan else ControlDim,
            Modifier.size(if(primary) 28.dp else 22.dp))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(label,color=if(enabled) ControlInk else ControlDim.copy(alpha=.45f),
                fontSize=if(primary) 14.sp else 12.sp,lineHeight=18.sp,fontWeight=FontWeight.SemiBold)
            if(subtitle!=null) Text(subtitle,color=ControlDim,fontSize=10.sp,lineHeight=13.sp)
        }
        if(primary) Text("›",color=ControlCyan,fontSize=26.sp,lineHeight=26.sp,fontWeight=FontWeight.Light)
    }
}

@Composable
internal fun ConsoleToolDeck(wide: Boolean, busy: Boolean, rooted: Boolean, manual: Boolean, run: (CleanupAction) -> Unit) {
    if(wide) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ConsoleAction("Smart optimize",Modifier.weight(1.4f),!busy,primary=true,subtitle=if(manual) "Scan + own cache" else "Memory + cache") { run(CleanupAction.SMART) }
        ConsoleAction(if(manual) "Manage apps" else "RAM booster",Modifier.weight(1f),!busy,subtitle=if(manual) "Android app settings" else "Memory tools") { run(CleanupAction.RAM) }
        ConsoleAction("System scan",Modifier.weight(1f),!busy,subtitle="Inspect your device") { run(CleanupAction.SCAN) }
        ConsoleAction("Cache clean",Modifier.weight(1f),!busy,subtitle=if(rooted) "Eligible app caches" else "ShadowFox cache only") { run(CleanupAction.CACHE) }
    } else Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        ConsoleAction("Smart optimize",Modifier.fillMaxWidth(),!busy,primary=true,subtitle=if(manual) "Scan + own cache" else "Memory + cache") { run(CleanupAction.SMART) }
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            ConsoleAction(if(manual) "Manage apps" else "RAM booster",Modifier.weight(1f),!busy) { run(CleanupAction.RAM) }
            ConsoleAction("System scan",Modifier.weight(1f),!busy) { run(CleanupAction.SCAN) }
        }
        ConsoleAction("Cache clean",Modifier.fillMaxWidth(),!busy,subtitle=if(rooted) "Eligible app caches" else "ShadowFox cache only") { run(CleanupAction.CACHE) }
    }
}
