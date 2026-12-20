package io.github.fuwens.stillstanding.ui.score

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.fuwens.stillstanding.R
import io.github.fuwens.stillstanding.content.*
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator

@Composable fun ScoreScreen(){
    val model=viewModel<ScoreViewModel>()
    val g by model.scores.collectAsState(initial=model.current())
    val nav=LocalSpatialNavigator.current
    Panel{
        val level=g.level
        if(level!=null){
            Label(level.title,27,mint,true)
            Label(level.goal,21,mist)
            Label(g.progress,37,Color.White,true)
        }else{
            val title=when{
                g.falling -> "倒塌复盘"
                g.end && g.demo -> "演示结束"
                g.end -> "本局结束"
                g.paused -> "暂停中"
                g.demo -> "自动演示"
                else -> stringResource(R.string.app_name)
            }
            Label(title,27,mint,true)
            Label("${g.points} 分",if(g.points>=1000)48 else 56,Color.White,true)
            Label("已搭 ${g.count} 层    ·    最佳 ${g.best} 分",22,mist)
        }
        if(Match.adjusting)Label("调整桌面中 · 已冻结",21,mint,true)
        else Label(g.message.ifEmpty{"看准时机，叠上第一层"},22,if(g.clear)mint else Color(0xffffd597),true) // design-style: fixed-figma-color Still Standing emulator preview, gold result
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            if(Match.adjusting)Key("完成移动",true){Match.adjust(false)}
            else Key(when{g.end->g.action; g.paused->"继续"; else->"暂停"},true,enabled=!g.falling){
                model.dispatch(ScoreEvent.PauseOrRestart)
            }
            Key("首页"){model.dispatch(ScoreEvent.Exit)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            if(!Match.adjusting)Key("移动桌面",enabled=!g.falling){Match.adjust(true)}
            Key("桌面居中",enabled=!g.falling){Match.recenter(useInitial=true)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Key(if(g.silent)"已静音" else "声音开"){model.dispatch(ScoreEvent.Mute)}
            Key(when{g.failed->"复盘窗";g.end->"结果窗";else->"预览窗"}){nav.openWindowContainer(PREVIEW,"map")}
        }
    }
}
