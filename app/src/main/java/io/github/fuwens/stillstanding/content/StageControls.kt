package io.github.fuwens.stillstanding.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.fuwens.stillstanding.domain.model.*
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator

internal val StackGame.primaryText get()=when{
    demo -> "换我救塔"
    endless -> "再来一局"
    !cleared -> "重试本关"
    challenge?.id==6 -> "救回第九层"
    challenge?.id==7 -> "挑战无尽"
    else -> "下一关"
}
internal val StackGame.progressText get()=when{
    challenge==null -> "已搭 $count 层"
    challenge.targetCm>0 -> "$heightCm / ${challenge.targetCm} cm"
    else -> "$count / ${challenge.total} 层"
}
internal val StackGame.instruction get()=when{
    paused -> "已暂停"
    phase==Phase.END || phase==Phase.FALL -> message
    phase==Phase.LOAD -> "自动试载 · 方墩即将落下"
    phase==Phase.LAND -> message
    demo -> "自动演示 · 结束后可以救塔"
    challenge?.id==1 && count==0 -> "按 A / X 或点「落下」"
    challenge?.id in 1..2 && depth -> "前后移动 · 可转塔观察"
    challenge?.id==4 && canSwap -> "${track.title} · 可换方墩"
    challenge?.id==4 && !swapped -> "${track.title} · 后两手可换块"
    challenge?.trial==true && face==Face.BEAM -> "${track.title} · 横梁可转"
    challenge?.id==6 && step==0 -> "再搭 5 块，通过试载"
    else -> "${face.title} · ${track.title}移动"
}

@Composable fun StageControls(){
    val nav=LocalSpatialNavigator.current
    val g=Match.game
    Match.frame
    val end=g.phase==Phase.END
    val level=g.challenge
    Column(Modifier.background(shell,RoundedCornerShape(34.dp)).padding(10.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
        if(Match.adjusting){
            PlacementControls()
            return@Column
        }
        val status=when{
            end && g.cleared -> "通过  ·  ${g.message}"
            end || g.phase==Phase.FALL || g.paused || g.phase==Phase.LOAD -> g.instruction
            level!=null -> "${level.goal}   ·   ${g.progressText}   ·   ${g.instruction}"
            else -> "${g.progressText}   ·   ${g.instruction}"
        }
        Label(status,19,if(end && !g.cleared)Color.White else mint,true)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
            when{
                end -> {
                    if(g.cleared){
                        Key("左转"){g.orbit(-45f)}
                        Key("回正"){g.resetView()}
                        Key("右转"){g.orbit(45f)}
                        Key("重试"){Match.retry()}
                    }
                    Key(g.primaryText,true){Match.primary()}
                    if(g.failedBox!=null) Key("回放"){Match.replay()}
                    Key("选关"){Match.leave(true)}
                }
                g.phase==Phase.FALL -> {
                    if(g.demo)Key("换我救塔",true){Match.start(level=Challenges.rescue)}
                    else Key("重试",true){Match.retry()}
                }
                g.paused -> {
                    Key("继续",true){Match.toggle()}
                    Key("重新开始"){Match.retry()}
                    Key("选关"){Match.leave(true)}
                }
                else -> {
                    Key("左转"){g.orbit(-45f)}
                    Key("回正"){g.resetView()}
                    Key("右转"){g.orbit(45f)}
                    if(g.demo){
                        if(g.canSkipDemo)Key("跳到第九层"){g.skipToFinalDrop();Match.frame++}
                        Key("换我救塔",true){Match.start(level=Challenges.rescue)}
                    }else {
                        Key("转块 90°",enabled=g.canDrop && g.face.canTurn){Match.turnBlock()}
                        if(g.canSwap)Key("换方墩"){Match.swap()}
                        Key(if(g.phase==Phase.LOAD)"试载中" else "落下",true,g.canDrop){Match.drop()}
                    }
                    Key("暂停"){Match.toggle()}
                }
            }
            if(g.phase!=Phase.FALL)Key("移动"){Match.adjust(true)}
            Key(if(level==null)"计分" else "任务"){nav.openWindowContainer(SCORE,"points")}
            Key("首页"){Match.leave()}
        }
    }
}

@Composable private fun PlacementControls(){
    val context=LocalContext.current
    val converter=LocalPhysicalLengthConverter.current
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Box(Modifier.width(335.dp).height(58.dp).background(light,RoundedCornerShape(30.dp))
            .spatialHoverEffect().pointerInput(context,converter){
                val metresPerPixel=converter.dpToLength(1f.toDp(),LengthUnit.Meters)*PAD_SCALE
                detectSpatialDragGesture(context){event ->
                    val delta=event.dragAmount
                    Match.shift(delta.x*metresPerPixel,-delta.y*metresPerPixel,delta.z*metresPerPixel)
                }
            },contentAlignment=Alignment.Center){
            Label("━  按住这里拖动  ━",22,mint,true)
        }
        Key("面向我"){Match.recenter()}
        Key("完成",true){Match.adjust(false)}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
        Key("左移"){Match.shift(dx=-.05f)}
        Key("右移"){Match.shift(dx=.05f)}
        Key("升高"){Match.shift(dy=.05f)}
        Key("降低"){Match.shift(dy=-.05f)}
        Key("拉近"){Match.shift(dz=.05f)}
        Key("推远"){Match.shift(dz=-.05f)}
    }
}
