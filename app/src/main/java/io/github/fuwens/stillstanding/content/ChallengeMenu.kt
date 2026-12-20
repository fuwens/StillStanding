package io.github.fuwens.stillstanding.content

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.fuwens.stillstanding.domain.model.*
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

@Composable internal fun ChallengeMenu(busy:Boolean,failed:Boolean,select:(Challenge)->Unit){
    val progress=Match.progress
    Column(Modifier.fillMaxSize().background(shell).padding(22.dp),verticalArrangement=Arrangement.SpaceBetween){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Label("选择关卡",32,Color.White,true)
            Label("已通过  ${progress.completed} / 6",21,mint,true)
            Key("返回",enabled=!busy){ Match.selecting=false }
        }
        for(pair in Challenges.all.take(6).chunked(2)){
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                for(level in pair){
                    val done=level.id in progress.cleared
                    val next=level==progress.resume
                    val shape=RoundedCornerShape(22.dp)
                    Row(Modifier.weight(1f).height(93.dp).clip(shape)
                        .background(if(next)mint.copy(alpha=.13f) else light)
                        .border(1.dp,if(next)mint else light,shape)
                        .spatialHoverEffect(enabled=!busy).clickable(enabled=!busy){select(level)}
                        .padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(11.dp)){
                        TowerBadge(level)
                        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                            Label("0${level.id}  ${level.name}",23,if(next)mint else Color.White,true)
                            Label(if(done)"已通过  ✓" else when(level.id){
                                1 -> "搭稳三层"
                                2 -> "观察深度"
                                3 -> "承受试载"
                                4 -> "挑战 44 cm"
                                5 -> "一手救塔"
                                else -> "九层封顶"
                            },19,if(done)mint else mist)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Key("加演 · 救回第九层",enabled=!busy){select(Challenges.rescue)}
            Label(when{failed->"开启失败，请重试"; 7 in progress.cleared->"已救回  ✓"; else->"接手演示最后一步"},19,mist)
        }
    }
}

@Composable private fun TowerBadge(level:Challenge){
    val icons=listOf(
        listOf(Face.BOX,Face.BOX,Face.PIER),
        listOf(Face.BOX,Face.BEAM,Face.PIER,Face.BOX),
        listOf(Face.BOX,Face.BEAM,Face.PIER),
        listOf(Face.BOX,Face.PLATFORM,Face.PIER,Face.PEDESTAL),
        listOf(Face.PEDESTAL,Face.BOX,Face.BEAM),
        listOf(Face.PEDESTAL,Face.BOX,Face.BEAM,Face.PIER,Face.BOX)
    )
    Canvas(Modifier.size(54.dp,64.dp)){
        val faces=icons[level.id-1]
        val scale=minOf(size.width/.68f,size.height/(faces.sumOf{it.geometry.height.toDouble()}.toFloat()+.09f))
        var y=size.height
        faces.forEachIndexed{i,f ->
            val x=center.x+scale*when{
                level.id>=5 -> listOf(-.08f,-.04f,.11f,-.01f,-.02f)[i]
                level.id==3 && i==2 -> .10f
                else -> 0f
            }
            for(s in f.geometry.sections){
                y-=s.h*scale
                drawRoundRect(Color(f.tint or android.graphics.Color.BLACK),
                    Offset(x-s.w*scale/2,y),Size(s.w*scale,s.h*scale),CornerRadius(1.dp.toPx()))
            }
            y-=.015f*scale
        }
    }
}
