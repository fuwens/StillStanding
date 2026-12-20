package io.github.fuwens.stillstanding.game

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.math.Vector3
import java.io.Closeable

enum class Cue { LAND, PERFECT, LOAD, CLEAR, FALL }

/** One mono emitter rides the turntable. Reuse clips and controllers for the entire stage. */
class TowerAudio(parent:Entity):Closeable {
    private val emitter=Entity().apply {
        components.set(ObjectAudioComponent())
        parent.addChild(this)
    }
    private val clips=mutableListOf<AudioResource>()
    private val players=mutableMapOf<Cue,AudioPlayerController>()
    private var active:AudioPlayerController?=null

    fun prepare(){
        for(cue in Cue.entries){
            val key=cue.name.lowercase()
            runCatching {
                val clip=AudioResource.load("standing_$key","asset://audio/$key.wav",LoadType.FROM_ASSETS)
                clip.toGlobal()
                clips+=clip
                check(clip.valid)
                val player=emitter.prepareAudio(clip)
                players[cue]=player
                check(player.valid)
            }.onFailure{Log.w("StackTower","Audio unavailable: $key",it)}
        }
    }
    fun play(cue:Cue,x:Float,y:Float,z:Float):Boolean {
        val player=players[cue]?:return false
        return runCatching {
            stop()
            emitter.components[TransformComponent::class.java]?.setPosition(Vector3(x,y,z))
            active=player
            player.seekTo(0)
            player.play()
        }.getOrDefault(false)
    }
    fun stop(){
        active?.let{runCatching{if(it.isPlaying())it.pause()}}
        active=null
    }
    override fun close(){
        stop()
        players.values.forEach{it.close()}
        clips.forEach{it.close()}
        players.clear()
        clips.clear()
    }
}
