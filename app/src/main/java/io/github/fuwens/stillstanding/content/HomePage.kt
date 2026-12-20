package io.github.fuwens.stillstanding.content
import io.github.fuwens.stillstanding.domain.model.*

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import io.github.fuwens.stillstanding.R
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import io.github.fuwens.stillstanding.game.*
import com.pico.spatial.ui.platform.containers.*
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import kotlinx.coroutines.launch
import kotlin.math.*

internal val mint=Color(0xff6ef0ca) // design-style: fixed-figma-color Still Standing emulator preview, mint actions
internal val mist=Color(0xffb5c9db) // design-style: fixed-figma-color Still Standing emulator preview, mist labels
private val ink=Color(0xff0b1426) // design-style: fixed-figma-color Still Standing emulator preview, ink contrast
internal val shell=Brush.linearGradient(listOf(Color(0xff111e36),Color(0xff0c192d),Color(0xff173c48))) // design-style: fixed-figma-color Still Standing emulator preview, navy to teal gradient
internal val light=Color.White.copy(alpha=.10f)
@Composable internal fun Label(value:String,size:Int=24,color:Color=Color.White,bold:Boolean=false){
    BasicText(value, style=TextStyle(color=color,fontSize=size.sp,fontWeight=if(bold)FontWeight.Bold else FontWeight.Medium))
}
@Composable internal fun Key(label:String,accent:Boolean=false,enabled:Boolean=true,action:()->Unit){
    Box(Modifier.graphicsLayer { alpha=if(enabled) 1f else .50f }.clip(RoundedCornerShape(36.dp)).background(if(accent) mint else light)
        .spatialHoverEffect(enabled=enabled).clickable(enabled=enabled,onClick=action).padding(horizontal=17.dp, vertical=13.dp), contentAlignment=Alignment.Center) {
        Label(label,24,if(accent)ink else Color.White,true)
    }
}
@Composable fun HomePage(){
    val nav=LocalSpatialNavigator.current
    val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    fun open(demo:Boolean=false,level:Challenge?=null){
        if(busy)return
        busy=true
        Match.start(demo,level)
        scope.launch{
            try{
                failed=nav.openStage(GAME_STAGE,style=StageStyle.Mixed) !is OpenStageResult.Allowed
            }finally{busy=false}
        }
    }
    if(Match.selecting){
        ChallengeMenu(busy,failed){open(level=it)}
        return
    }
    val progress=Match.progress
    Row(Modifier.fillMaxSize().background(shell).padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(13.dp)){
            Label("S T I L L    S T A N D I N G",22,mint,true)
            Label(stringResource(R.string.app_name),63,Color.White,true)
            Label("看准时机，搭稳整座塔。",22,mist)
            Label("关卡  ${progress.completed}/6    ·    无尽最高  ${Match.record} 层",21,mint,true)
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                val title=when{
                    busy -> "进入中…"
                    progress.attempts.isEmpty() -> "搭第一座塔"
                    progress.cleared.size==7 -> "重温挑战"
                    progress.resume.id==7 -> "继续 · 救塔"
                    else -> "继续 · ${progress.resume.name}"
                }
                Key(title,true,!busy){ open(level=progress.resume) }
                Key("选关",enabled=!busy){ Match.selecting=true }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Key("无尽挑战",enabled=!busy){open()}
                Key("观看演示",enabled=!busy){open(demo=true)}
            }
            if(failed)Label("空间开启失败，请重试",22,Color.Yellow)
        }
        Box(Modifier.width(205.dp).height(350.dp),contentAlignment=Alignment.Center){
            Canvas(Modifier.fillMaxSize()){
                val w=size.width;val h=size.height
                drawCircle(Brush.radialGradient(listOf(mint.copy(alpha=.21f),Color.Transparent),center,w*.5f),w*.5f)
                repeat(3){ i->
                    drawOval(mint.copy(alpha=.45f-i*.13f),Offset(w*(.12f-i*.045f),h*(.78f-i*.025f)),Size(w*(.76f+i*.09f),h*(.16f+i*.05f)),style=Stroke(2.dp.toPx()))
                }
            }
            Miniature(Pane(),showcase=true)
        }
    }
}

@Composable internal fun Panel(body:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(34.dp)).background(shell)
        .border(1.dp,light,RoundedCornerShape(34.dp)).padding(16.dp),
        verticalArrangement=Arrangement.SpaceEvenly,content=body)
}
@Composable private fun Miniature(piece:Pane,showcase:Boolean=false) {
    val extent=LocalPhysicalLengthConverter.current.dpToLength(if(showcase)132.dp else 158.dp,LengthUnit.Meters)
    val holder=remember{arrayOfNulls<PreviewScene>(1)}
    SpatialView(modifier=Modifier.fillMaxSize()) { content,_ ->
        val scene=PreviewScene(piece,extent,showcase)
        holder[0]=scene
        content.addEntity(scene.root)
    }
    DisposableEffect(Unit){onDispose{ holder[0]?.close();holder[0]=null }}
}

@Composable fun PreviewPanel(){
    val g=Match.game
    Match.frame
    if(g.failedBox!=null){
        Review(g,g.phase==Phase.END)
        return
    }
    if(g.phase==Phase.END){
        val next=g.challenge?.let{Challenges.find(it.id+1)}
        Panel{
            Label(if(g.cleared)"搭建完成" else "再试一次",29,mint,true)
            if(g.cleared && next!=null){
                Label("下一关",21,mist)
                Label(next.name,30,Color.White,true)
                Label(next.goal,22,mist)
            }else if(g.cleared){
                Label("演示的结局被你改写了",23,Color.White,true)
                Label("去无尽挑战，看看还能搭多高。",21,mist)
            }else{
                Label(g.message,26,Color.White,true)
                Label(if(g.result==Outcome.SHORT)"第 3 或第 4 手可以把当前块换成高 16 cm 的方墩。" else "上一手让下一块失去了支撑。重试时，留意下层的位置。",22,mist)
            }
            Key("选关"){ Match.leave(true) }
        }
        return
    }
    val piece=g.preview
    val face=piece.face
    val tint=Color(face.tint or android.graphics.Color.BLACK)
    Panel{
        Label(when{g.trialPreview->"自动试载";g.finalPreview->"最后一块";else->"下一块"},28,mint,true)
        Box(Modifier.fillMaxWidth().height(if(g.swapWindow || g.trialPreview)148.dp else 195.dp).clip(RoundedCornerShape(20.dp)).background(ink)){
            Canvas(Modifier.fillMaxSize()){
                drawCircle(Brush.radialGradient(listOf(tint.copy(alpha=.17f),Color.Transparent),center,size.width*.55f),size.width*.55f)
            }
            key(piece){Miniature(piece)}
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
            Label(face.title,28,Color.White,true)
            Label("高 ${(piece.height*100).roundToInt()} cm",21,mist)
        }
        fun dims(s:Section)="${(s.w*100).roundToInt()} × ${(s.d*100).roundToInt()}"
        Label(if(piece.top==piece.bottom) "宽 × 深   ${dims(piece.top)} cm"
            else "底 ${dims(piece.bottom)}   顶 ${dims(piece.top)} cm",20,tint,true)
        if(g.trialPreview)Label("梁心前方 16 cm · 朝底盘白点",18,mist)
        if(g.swapWindow && !Match.adjusting)Key(if(g.swapped)"换块已用" else "当前块换方墩",true,g.canSwap){Match.swap()}
    }
}

@Composable private fun Review(g:StackGame,finished:Boolean){
    var explain by remember(g){mutableStateOf(false)}
    val b=g.balance
    val support=g.tower[b.layer-1]
    val impact=Color(0xffff977c) // design-style: fixed-figma-color Still Standing impact marker
    Panel{
        Label("倒塌复盘",28,mint,true)
        Canvas(Modifier.fillMaxWidth().height(158.dp).clip(RoundedCornerShape(20.dp)).background(ink)){
            val surface=support.top.bounds(support.x,support.z)
            val w=max(abs(b.cx-support.x),support.top.w/2)
            val d=max(abs(b.cz-support.z),support.top.d/2)
            val k=min(size.width/w,size.height/d)*.38f
            fun pos(x:Float,z:Float)=center+Offset((x-support.x)*k,(z-support.z)*k)
            fun area(p:Patch)=Size((p.right-p.left)*k,(p.front-p.back)*k)
            drawRect(mist,pos(surface.left,surface.back),area(surface),style=Stroke(1.5.dp.toPx()))
            if(b.contact){
                val p=b.patch
                val start=pos(p.left,p.back)
                drawRect(mint.copy(alpha=.35f),start,area(p))
                drawRect(mint,start,area(p),style=Stroke(1.dp.toPx()))
            }
            val dot=pos(b.cx,b.cz)
            drawLine(impact,center,dot,2.dp.toPx())
            drawCircle(ink,9.dp.toPx(),dot)
            drawCircle(impact,6.dp.toPx(),dot)
        }
        Label("第 ${b.layer} 层 · 重心偏${b.side}",24,Color.White,true)
        Label(when{
            !explain -> "正面朝下 · 橙点为重心"
            !b.contact -> "两块没有接触，等下一次往返"
            b.layer<=g.count -> "上方积木的合重心越过了下层支撑边缘"
            g.challenge?.trial==true && g.step==g.challenge.moves.size -> "试试把横梁长边转向试载方向"
            else -> "顶块的重心超出接触区"
        },18,mist)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Key(if(explain)"图例" else "看原因"){explain=!explain}
        Key(if(finished)"回放倒塌" else if(g.replay)"回放中" else "倒塌中",true,enabled=finished && !Match.adjusting){Match.replay()}
        }
    }
}

