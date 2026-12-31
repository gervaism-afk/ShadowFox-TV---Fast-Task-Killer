package ca.shadowfoxtv.taskkiller

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.*

private fun storageLabel(value: Long): String = if (value >= 1073741824L)
    String.format(Locale.US, "%.1f GB", value / 1073741824.0)
else String.format(Locale.US, "%.0f MB", value.coerceAtLeast(0) / 1048576.0)

private val pink = Color(0xFFFF78C6)
private val ice = Color(0xFF68DBFF)

private val white = Color(0xFFF7F8FF)
private val violet = Color(0xFFC388FF)
private val condensed = Typeface.create("sans-serif-condensed",Typeface.BOLD_ITALIC)
private val normal = Typeface.create("sans-serif-condensed",Typeface.ITALIC)

@Composable
internal fun DashboardDials(snapshot: UltimateSnapshot?, profile: String, wide: Boolean) {
    val storage = snapshot?.takeIf { it.totalStorage>0 }?.let {
        ((1.0-it.freeStorage.toDouble()/it.totalStorage)*100).toFloat().coerceIn(0f,100f)
    }
    val ram = snapshot?.takeIf { it.totalRam>0 }?.let { (100f-100f*it.freeRam/it.totalRam).coerceIn(0f,100f) }
    val score = snapshot?.health?.toFloat()
    val memoryText = snapshot?.let { storageLabel(it.freeRam)+" free" } ?: "Reading…"
    val diskText = snapshot?.let { storageLabel(it.freeStorage)+" free" } ?: "Reading…"
    val memoryTotal = snapshot?.totalRam?.takeIf { it > 0 }?.let { storageLabel(it)+" total" }
    val diskTotal = snapshot?.totalStorage?.takeIf { it > 0 }?.let { storageLabel(it)+" total" }
    val network = snapshot?.network ?: "Checking"
    val thermal = snapshot?.temperatureStatus ?: "Reading"
    val overheated = thermal == "HOT" || thermal == "CRITICAL"
    val ramPos by animateFloatAsState((ram ?: 0).toFloat(),tween(650),label="Memory")
    val diskPos by animateFloatAsState((storage ?: 0).toFloat(),tween(650),label="Storage")
    val scorePos by animateFloatAsState((score ?: 0).toFloat(),tween(650),label="Device health")
    val context = androidx.compose.ui.platform.LocalContext.current
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    fun localTime() = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date())
    var clock by remember(context) { mutableStateOf(localTime()) }
    DisposableEffect(context, owner) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context, intent: android.content.Intent) {
                clock = localTime()
            }
        }
        val filter = android.content.IntentFilter(android.content.Intent.ACTION_TIME_TICK).apply {
            addAction(android.content.Intent.ACTION_TIME_CHANGED)
            addAction(android.content.Intent.ACTION_TIMEZONE_CHANGED)
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) clock = localTime()
        }
        context.registerReceiver(receiver, filter)
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign=Paint.Align.CENTER } }
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().then(if(wide) Modifier.height(296.dp) else Modifier.aspectRatio(.93f))
            .semantics { contentDescription="$clock. Memory ${ram ?: "unknown"} percent used, $memoryText, ${memoryTotal.orEmpty()}. Device health ${score ?: "unknown"} out of 100. Thermal $thermal. Network $network. Storage ${storage ?: "unknown"} percent used, $diskText, ${diskTotal.orEmpty()}." }) {
            val unit = if(wide) min(size.width/764f,size.height/296f) else min(size.width/420f,size.height/450f)
            fun dial(x: Float,y: Float,r: Float,title: String,value: Float?,position: Float,detail: String,total: String? = null) {
                withTransform({
                    translate(center.x+x*unit,y*unit)
                    scale(r*unit/170f,r*unit/170f,Offset.Zero)
                }) { tachometer(paint,title,value,position,detail,clock,total) }
            }
            val dx = if (wide) 263f else 104f
            val side = if (wide) 115f else 103f
            dial(-dx,side+6,side,"MEMORY",ram,ramPos,memoryText,memoryTotal)
            dial(dx,side+6,side,"STORAGE",storage,diskPos,diskText,diskTotal)
            dial(0f,if(wide) 152f else 322f,if(wide) 149f else 129f,"DEVICE HEALTH",score,scorePos,if (overheated) thermal else "100 max")
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.SpaceEvenly,
            verticalAlignment=Alignment.CenterVertically) {
            if(wide) Text(profile,color=ice,fontSize=11.sp)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) { InstrumentIcon("network",ice,Modifier.size(17.dp))
            Text(network,color=white,fontSize=11.sp) }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) { InstrumentIcon("thermal",pink,Modifier.size(17.dp))
            Text(thermal,color=if (overheated) pink else white,fontSize=11.sp) }
            if(wide) Text("REFRESH  /  15 SEC",color=Color(0xFFA0B5D3),fontSize=10.sp,letterSpacing=1.sp)
        }
    }
}


// Shared 340-unit instrument. The outer sweep and inset scale are concentric.
private fun DrawScope.tachometer(paint: Paint,title: String,value: Float?,position: Float,detail: String,clock: String,total: String?) {
    val o=Offset.Zero
    val health=title=="DEVICE HEALTH"
    fun pt(angle:Float,r:Float):Offset {
        val a=Math.toRadians(angle.toDouble())
        return Offset(cos(a).toFloat()*r,sin(a).toFloat()*r)
    }
    fun ring(r:Float,a:Float,s:Float,w:Float,c:Color,at:Offset=o) {
        drawArc(c,a,s,false,at-Offset(r,r),Size(r*2,r*2),style=Stroke(w))
    }
    fun poly(c:Color,v1:Offset,v2:Offset,v3:Offset,v4:Offset?=null,v5:Offset?=null,v6:Offset?=null) {
        val p=listOfNotNull(v1,v2,v3,v4,v5,v6)
        drawPath(Path().apply {moveTo(p[0].x,p[0].y);for(i in 1 until p.size) lineTo(p[i].x,p[i].y);close()},c)
    }
    fun line(x:Float,y:Float,x2:Float,y2:Float,c:Color,w:Float=1.6f) =
        drawLine(c,Offset(x,y),Offset(x2,y2),w,StrokeCap.Round)
    fun label(s:String,x:Float,y:Float,h:Float,ink:Color,bold:Boolean=false,squeeze:Float=1f,maxWidth:Float=Float.POSITIVE_INFINITY) {
        paint.textSize=h
        paint.typeface=if(bold) condensed else normal
        paint.textScaleX=squeeze
        if (maxWidth.isFinite()) {
            val width = paint.measureText(s)
            if (width > maxWidth) paint.textScaleX *= maxWidth / width
        }
        paint.color=ink.toArgb()
        drawContext.canvas.nativeCanvas.drawText(s,x,y,paint)
    }
    val berry=Color(0xFFFD55A5)
    val cyan=Color(0xFF58C8E4)
    val navy=Color(0xFF040D2C)
    val edge=Brush.verticalGradient(listOf(Color(0xFF0F6687),Color(0xFF23426D),Color(0xFF654370),Color(0xFFF92D59)),-165f,87f)
    drawArc(navy,148f,244f,true,Offset(-168f,-168f),Size(336f,336f))
    drawCircle(navy,135f,o)
    drawArc(edge,149f,242f,false,Offset(-168f,-168f),Size(336f,336f),style=Stroke(6f,cap=StrokeCap.Round))
    drawCircle(Brush.radialGradient(0f to Color(0xFF130932),.67f to navy,.78f to Color(0xFF130B30),
        .91f to Color(0xFF42123E),1f to Color(0xFF0D1737),center=o,radius=134f),134f,o)
    ring(133f,0f,360f,1f,Color(0xFF82386E))
    ring(130f,145f,250f,2f,pink.copy(.7f))
    ring(123f,148f,244f,12f,berry.copy(.12f))
    for(i in 0..40) {
        val a=150f+6f*i
        val major=i%2==0
        val tip=pt(a,if(major) 113f else 120f)
        val l=pt(a-1.65f,129f)
        val r=pt(a+1.65f,129f)
        poly(if(major) pink else pink.copy(.5f),l,r,tip)
        poly(Color(0xFF9E407F),l,pt(a,127f),tip)
        drawLine(white.copy(.55f),r,tip,.85f)
        if(major) {
            val p=pt(a,146f)
            label((i*5/2).toString(),p.x,p.y+5f,15.8f,Color(0xFFE990FF))
        }
    }
    val angle=150f+2.4f*position
    if(value!=null) {
        val light=pt(angle,131f)
        drawCircle(Brush.radialGradient(listOf(Color.White,pink.copy(.58f),Color.Transparent),light,19f),19f,light)
        poly(berry,pt(angle-3.5f,136f),pt(angle+3.5f,136f),pt(angle,84f))
        poly(white,pt(angle-2.6f,136f),pt(angle+2.6f,136f),pt(angle,105f))
    }
    drawCircle(Brush.radialGradient(listOf(Color(0xFF0F0927),Color(0xFF4A0952)),o,43f),43f,o)
    ring(44f,0f,360f,1.1f,violet.copy(.25f))
    for(sign in listOf(-1f,1f)) {
        line(sign*52,-6f,sign*99,-6f,berry.copy(.49f),1f)
        line(sign*99,-6f,sign*85,-25f,berry.copy(.49f),1f)
        for(i in 0..3) {
            val x=sign*(40f+i*8)
            val tint=if(sign>0) Color(0xFF90F883).copy(.88f-i*.18f) else cyan.copy(.09f+i*.02f)
            poly(tint,Offset(x,-57f),Offset(x+8,-57f),Offset(x+16,-41f),Offset(x+8,-25f),Offset(x,-25f),Offset(x+8,-41f))
        }
    }
    label(title,0f,-67f,if(health) 14f else 16f,Color(0xFF90E4FF),true)
    val reading=value?.let { String.format(Locale.US,"%.1f",it) } ?: "—"
    label(reading,-3f,-25f,47f,white,true,if(reading.length>4) .82f else .95f)
    label(if(health) "POINTS" else "% USED",0f,-4f,10.5f,violet)
    if (total == null) {
        label(detail,0f,12f,15f,if (detail == "HOT" || detail == "CRITICAL") pink else Color(0xFFD7BAF8))
    } else {
        label(detail,0f,14f,17f,white,true,maxWidth=94f)
        label(total,0f,33f,17f,ice,true,maxWidth=84f)
    }
    // Six line indicators in the positions of the reference instrument lights.
    val left=cyan.copy(.87f)
    val right=berry.copy(.82f)
    for(x in listOf(-66f,-61f,-56f)) {
        line(x,7f,x,14f,left)
        line(x,14f,x+2,17f,left)
    }
    line(-69f,21f,-52f,21f,left)
    drawRoundRect(left,Offset(-91f,32f),Size(18f,11f),androidx.compose.ui.geometry.CornerRadius(2f),style=Stroke(1.6f))
    for(x in listOf(-87f,-79f)) line(x,30f,x+2,30f,left)
    line(-48f,26f,-48f,40f,left,2f)
    drawCircle(left,3f,Offset(-48f,39f))
    for(i in 0..3) line(-58f+i*5,43f+(i%2)*2,-53f+i*5,45f-(i%2)*2,left)
    ring(6.5f,0f,360f,1.5f,right,Offset(64f,13f))
    ring(10f,134f,92f,1.4f,right,Offset(64f,13f))
    ring(10f,-46f,92f,1.4f,right,Offset(64f,13f))
    line(64f,10f,64f,14f,right)
    drawCircle(right,1f,Offset(64f,17f))
    for(x in listOf(43f,48f,53f)) line(x,44f,x+1,34f,right)
    line(39f,34f,58f,34f,right)
    line(39f,34f,42f,41f,right)
    line(58f,34f,55f,41f,right)
    line(74f,33f,84f,33f,right)
    line(79f,33f,79f,37f,right)
    line(72f,37f,84f,37f,right)
    line(72f,37f,76f,44f,right)
    line(76f,44f,84f,44f,right)
    line(84f,44f,91f,36f,right)
    line(91f,36f,95f,38f,right)
    val base=Offset(0f,145f)
    clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(o,134f)) }) {
        drawCircle(Brush.radialGradient(listOf(Color(0xFF505790),Color(0xFF101942),Color(0xFF172858)),base,87f),87f,base)
        ring(86f,200f,140f,1.6f,cyan.copy(.5f),base)
        ring(73f,200f,140f,8f,pink.copy(.43f),base)
        ring(78f,200f,140f,1.2f,pink,base)
        if (health) label(clock,0f,107f,18f,Color(0xFF90E4FF),true)
    }
}
