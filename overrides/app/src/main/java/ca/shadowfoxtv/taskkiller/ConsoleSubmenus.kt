package ca.shadowfoxtv.taskkiller

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun Modifier.consoleRule(): Modifier = drawWithContent {
    drawContent()
    drawLine(Color(0xFF517386).copy(alpha=.25f),Offset(0f,size.height),Offset(size.width,size.height),.5.dp.toPx())
}

@Composable
internal fun ConsoleLogLine(value: String) {
    var focused by remember { mutableStateOf(false) }
    Text(value,color=Color(0xFFB6C9D8),fontSize=11.sp,lineHeight=17.sp,fontFamily=FontFamily.Monospace,
        modifier=Modifier.fillMaxWidth().onFocusChanged { focused=it.isFocused }.consoleFocus(focused).focusable().padding(6.dp))
}

@Composable
internal fun ConsoleFacts(facts: List<Pair<String,String>>, wide: Boolean) {
    Column(verticalArrangement=Arrangement.spacedBy(18.dp)) {
        facts.chunked(if(wide) 3 else 1).forEach { group ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
                group.forEach { (label,value) ->
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(label.uppercase(java.util.Locale.US),color=Color(0xFF93ADBE),fontSize=9.sp,lineHeight=12.sp,letterSpacing=1.3.sp)
                        Text(value,color=Color(0xFFF0F7FC),fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium)
                    }
                }
                repeat((if(wide) 3 else 1)-group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun ConsoleAppLine(context: Context,app: ManagedApp,wide: Boolean,actionsWidth: Dp=420.dp,
    actions: @Composable RowScope.() -> Unit) {
    val icon by produceState<ImageBitmap?>(null,context,app.packageName) {
        value=withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap(72,72).asImageBitmap() }.getOrNull()
        }
    }
    val identity: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            if(icon!=null) Image(icon!!,null,Modifier.size(36.dp))
            else InstrumentIcon("Applications",Color(0xFF00E5FF),Modifier.size(36.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text(app.label,color=Color(0xFFF0F7FC),fontSize=14.sp,lineHeight=18.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(app.packageName,color=Color(0xFF93ADBE),fontSize=9.sp,lineHeight=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                val flags=listOfNotNull(if(app.protected) "Protected" else null,if(app.system) "System" else null)
                if(flags.isNotEmpty()) Text(flags.joinToString(" / "),color=Color(0xFF00C7DB),fontSize=9.sp,lineHeight=12.sp)
            }
        }
    }
    if(wide) Row(Modifier.fillMaxWidth().consoleRule().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        identity(Modifier.weight(1f))
        Row(Modifier.width(actionsWidth),horizontalArrangement=Arrangement.spacedBy(4.dp),content=actions)
    } else Column(Modifier.fillMaxWidth().consoleRule().padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        identity(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp),content=actions)
    }
}
