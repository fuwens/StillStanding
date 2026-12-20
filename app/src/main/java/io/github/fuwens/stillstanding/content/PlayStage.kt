package io.github.fuwens.stillstanding.content
import io.github.fuwens.stillstanding.domain.model.*

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import com.pico.spatial.core.ecs.Entity
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.fuwens.stillstanding.game.*
import com.pico.spatial.tracking.controller.ControllerTrackingProvider
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.launch

internal const val PAD_SCALE=1.45f
internal const val GAME_STAGE="WindowStackStage"
internal const val SCORE="StackScore"
internal const val PREVIEW="StackRadar"
internal const val LAUNCHER="YourPlanarWindowContainer"

@Composable internal fun SidePanel(id:String,body:@Composable ()->Unit){
    val marker=remember{Entity()}
    Box(contentAlignment=Alignment.Center){
        SpatialView(modifier=Modifier.size(1.dp)){content,_ ->
            content.addEntity(marker)
            Match.panels[id]=marker
        }
        body()
    }
    DisposableEffect(marker){
        onDispose{
            Match.panels.remove(id,marker)
            marker.destroy()
        }
    }
}

internal object Match {
    val panels=mutableMapOf<String,Entity>()
    var game by mutableStateOf(StackGame())
    var frame by mutableIntStateOf(0)
    var best by mutableIntStateOf(0)
    var record by mutableIntStateOf(0)
    var silent by mutableStateOf(false)
    var exit by mutableStateOf(false)
    var selecting by mutableStateOf(false)
    var progress by mutableStateOf(Progress())
        private set
    private var prefs:android.content.SharedPreferences?=null
    private fun store(value:Progress){
        progress=value
        prefs?.let(value::save)
    }
    var running=false
    var table:TowerScene?=null
    var adjusting by mutableStateOf(false)
        private set
    fun adjust(enabled:Boolean){
        if(enabled && (game.phase==Phase.FALL || !running || exit))return
        adjusting=enabled
        if(enabled)stopAudio()
        stick=0f
        stickAt=0L
        frame++
    }
    fun recenter(useInitial:Boolean=false){
        if(!running || exit || game.phase==Phase.FALL)return
        game.faceFront()
        table?.recenter(useInitial)
        stick=0f
        stickAt=0L
        frame++
    }
    fun shift(dx:Float=0f,dy:Float=0f,dz:Float=0f){
        if(adjusting && running && !exit)table?.shift(dx,dy,dz)
    }
    @Volatile var stick=0f
    @Volatile var stickAt=0L
    fun turnBlock(){
        game.turnBlock()
        frame++
    }
    fun replay(){
        game.replayFall()
        frame++
    }
    var sound:ToneGenerator?=null
    var audio:TowerAudio?=null
    private fun stopAudio(){
        audio?.stop()
        sound?.stopTone()
    }
    private fun cue(c:Cue){
        if(silent)return
        val g=game
        val p=when(c){
            Cue.LOAD -> g.moving
            Cue.FALL -> g.failedBox?:g.top
            else -> g.top
        }
        val origin=if(g.challenge==null)g.heightBelow((g.count-8).coerceAtLeast(0)) else 0f
        val y=if(c==Cue.FALL)g.heightBelow(g.balance.layer) else g.surfaceHeight
        if(audio?.play(c,p.x,(y-origin).coerceAtLeast(0f),p.z)==true)return
        Log.w("StackTower","Audio fallback $c")
        sound?.startTone(when(c){
            Cue.CLEAR,Cue.PERFECT -> ToneGenerator.TONE_PROP_ACK
            Cue.FALL -> ToneGenerator.TONE_PROP_NACK
            else -> ToneGenerator.TONE_PROP_BEEP
        },130)
    }
    private var lastEvent:Phase?=null
    private var secondCue=false
    private var impact=false
    fun load(context:Context){
        this.prefs=context.getSharedPreferences("challenges.v1",0).also{ progress=Progress.read(it) }
        val prefs=context.getSharedPreferences("stack",0)
        best=prefs.getInt("best",0)
        record=prefs.getInt("height",0)
        silent=prefs.getBoolean("mute",false)
    }
    fun mute(context:Context){
        silent=!silent
        if(silent)stopAudio()
        context.getSharedPreferences("stack",0).edit().putBoolean("mute",silent).apply()
    }
    fun start(demo:Boolean=false,level:Challenge?=null){
        adjusting=false
        game=StackGame(demo,level)
        if(level!=null)store(progress.begin(level.id))
        stopAudio()
        stick=0f
        stickAt=0L
        lastEvent=null
        exit=false
        frame++
    }
    fun swap(){ game.swap(); frame++ }
    fun retry(){ start(game.demo,game.challenge) }
    fun primary(){
        val g=game
        if(g.phase!=Phase.END)return
        when {
            g.demo -> start(level=Challenges.rescue)
            g.cleared -> start(level=Challenges.find(checkNotNull(g.challenge).id+1))
            else -> retry()
        }
    }
    fun leave(picker:Boolean=false){
        selecting=picker
        exit=true
    }
    fun suspendPlay(){
        if(running && !exit && game.canPause && !game.paused)toggle()
    }
    fun drop(){
        if(running && !exit && !adjusting && table?.placed==true && game.drop()) frame++
    }
    fun toggle(){
        game.pause()
        if(game.paused)stopAudio()
        frame++
    }
    fun tick(dt:Float,context:Context){
        if(adjusting)return
        val g=game
        val liveStick=if(android.os.SystemClock.uptimeMillis()-stickAt<200)stick else 0f
        if(dt>1.5f && lastEvent!=null)suspendPlay()
        g.advance(dt.coerceIn(0f,.08f),liveStick)
        if(!g.paused && g.phase==Phase.LOAD && !secondCue && g.elapsed>=.68f){
            secondCue=true
            cue(Cue.LOAD)
        }
        if(lastEvent!=g.phase){
            lastEvent=g.phase
            impact=false
            Log.i("StackTower","phase=${g.phase} layers=${g.count} score=${g.points} top=${g.top} demo=${g.demo} level=${g.challenge?.id} result=${g.result}")
            if(g.phase==Phase.LOAD){
                secondCue=false
                cue(Cue.LOAD)
            }
            if(g.cleared){
                store(progress.complete(checkNotNull(g.challenge).id))
                cue(Cue.CLEAR)
            }
            if(g.phase==Phase.LAND || g.phase==Phase.FALL){
                if(g.endless && (best<g.points || record<g.count)){
                    best=maxOf(best,g.points)
                    record=maxOf(record,g.count)
                    context.getSharedPreferences("stack",0).edit().putInt("best",best).putInt("height",record).apply()
                }
            }
            frame++
        }
        if(!impact && !g.paused && g.elapsed>=.16f && (g.phase==Phase.LAND || g.phase==Phase.FALL)){
            impact=true
            cue(when{
                g.phase==Phase.FALL -> Cue.FALL
                g.combo>0 -> Cue.PERFECT
                else -> Cue.LAND
            })
        }
    }
}
@Composable
fun PlayStage(){
    val nav=LocalSpatialNavigator.current
    val context=LocalContext.current
    val holder=remember{arrayOfNulls<TowerScene>(1)}
    val scope=rememberCoroutineScope()
    SpatialView(modifier=Modifier.size(1.dp),attachments={
        AttachmentPanel(id="pad",alignment=AttachmentPanelComponent.Alignment.CENTER){
            com.pico.spatial.ui.design.PicoTheme { StageControls() }
        }
    }) { content, attachments ->
        val scene=TowerScene {
            val left=Match.panels[SCORE]
            val right=Match.panels[PREVIEW]
            if(left!=null && right!=null)left to right else null
        }
        holder[0]=scene
        content.addEntity(scene.space)
        Match.table=scene
        Match.audio=scene.audio.also{it.prepare()}
        attachments.entity("pad")?.let{
            it.components[TransformComponent::class.java]?.setPosition(Vector3(0f,-.235f,.27f))
            it.components[TransformComponent::class.java]?.scaleBy(PAD_SCALE)
            scene.root.addChild(it)
        }
        scene.draw(Match.game)
        nav.openWindowContainer(SCORE,"points")
        nav.openWindowContainer(PREVIEW,"map")
        scope.launch { kotlinx.coroutines.delay(620); if(!Match.exit) nav.closeWindowContainer(LAUNCHER) }
    }
    LaunchedEffect(Match.exit){
        if(Match.exit){
            nav.closeWindowContainer(SCORE,"points")
            nav.closeWindowContainer(PREVIEW,"map")
            nav.openWindowContainer(LAUNCHER)
            nav.closeStage()
        }
    }
    LaunchedEffect(Unit) {
        var before=withFrameNanos{it}
        while(true){
            val now=withFrameNanos{it}
            val dt=(now-before)/1e9f
            before=now
            if(holder[0]!=null && !Match.exit){
                if(holder[0]?.placed==true)Match.tick(dt,context)
                holder[0]?.draw(Match.game)
            }
        }
    }
    DisposableEffect(Unit){
        Match.running=true
        Match.sound=runCatching{ToneGenerator(AudioManager.STREAM_MUSIC,40)}.getOrNull()
        val provider=ControllerTrackingProvider()
        val handler=Handler(Looper.getMainLooper())
        var down=false
        val listener=ControllerTrackingProvider.ControllerActionListener { data ->
            // Triggers select spatial UI (including Drop). Only A/X bypass the pointer.
            Match.stick=data.right.thumbstickValue.x
            Match.stickAt=android.os.SystemClock.uptimeMillis()
            val pressed=data.right.aButtonPressed || data.left.xButtonPressed
            if(pressed && !down) handler.post { Match.drop() }
            down=pressed
        }
        provider.addControllerActionListener(listener)
        provider.start()
        onDispose{
            Match.running=false
            if(Match.table===holder[0]){Match.table=null;Match.adjust(false)}
            Match.stick=0f
            handler.removeCallbacksAndMessages(null)
            provider.removeControllerActionListener(listener)
            provider.stop()
            Match.audio=null
            Match.sound?.release()
            Match.sound=null
            holder[0]?.close()
            holder[0]=null
        }
    }
}
