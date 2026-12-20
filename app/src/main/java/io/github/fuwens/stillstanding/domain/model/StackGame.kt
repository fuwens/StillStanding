package io.github.fuwens.stillstanding.domain.model

import kotlin.math.*

enum class Phase { MOVE, LAND, LOAD, FALL, END }
enum class Outcome { CLEAR, COLLAPSE, SHORT, BLOCKED }

class StackGame(val demo:Boolean=false,val challenge:Challenge?=null) {
    init { require(!demo || challenge==null) }
    private val placed=mutableListOf(Pane(base=true)).apply { addAll(challenge?.seed.orEmpty()) }
    val tower:List<Pane> get()=placed
    private val elevations=placed.runningFold(0f){h,p -> h+p.height}.toMutableList()
    fun heightBelow(index:Int)=elevations[index]
    fun layerCenter(index:Int)=heightBelow(index)+tower[index].height/2
    val surfaceHeight get()=elevations.last()
    val heightCm get()=((surfaceHeight-tower.first().height)*100).roundToInt()
    val top get()=placed.last()
    val count get()=placed.lastIndex
    val step get()=count-(challenge?.seed?.size?:0)
    val endless get()=!demo && challenge==null
    var points=0
        private set
    var combo=0
        private set
    var phase=Phase.MOVE
        private set
    var result:Outcome?=null
        private set
    val cleared get()=result==Outcome.CLEAR
    var paused=false
        private set
    var elapsed=0f
        private set
    var failedBox:Pane?=null
        private set
    var message=""
        private set
    var track=challenge?.moves?.first()?.track?:Track.X
        private set
    val depth get()=track==Track.Z
    var turns=0
        private set
    var replay=false
        private set
    var yaw=0f
        private set
    private var targetYaw=0f
    private var failureYaw=0f
    val canLook get()=phase==Phase.MOVE || phase==Phase.LAND || phase==Phase.LOAD || cleared
    val canPause get()=canLook && phase!=Phase.END
    val canDrop get()=!demo && phase==Phase.MOVE && !paused
    private var swappedAt=-1
    val swapped get()=swappedAt>=0
    val swapWindow get()=challenge!=null && challenge.swapFrom>0 &&
        step+1 in challenge.swapFrom..challenge.moves.size && phase==Phase.MOVE
    val canSwap get()=canDrop && swapWindow && !swapped

    fun swap(){
        if(!canSwap)return
        swappedAt=step
        turns=0
        checkRoute()
    }
    fun orbit(degrees:Float){
        if(canLook && !paused) targetYaw+=degrees
    }
    fun resetView(){
        if(canLook && !paused) targetYaw=360f*round(yaw/360f)
    }
    fun faceFront(){
        if(phase==Phase.FALL)return
        yaw=0f
        targetYaw=0f
        failureYaw=0f
    }
    fun turnBlock(){
        if(canDrop && face.canTurn) turns=(turns+1)%4
    }
    val canSkipDemo get()=demo && !paused && canPause && count<Challenges.demo.lastIndex
    fun skipToFinalDrop(){
        if(!canSkipDemo)return
        // Fast-forward the same recording so rotations, score and support geometry match playback.
        repeat(Challenges.demo.size * 2){
            if(phase==Phase.MOVE && count==Challenges.demo.lastIndex)return
            if(phase!=Phase.MOVE && phase!=Phase.LAND)return
            advance(if(phase==Phase.MOVE)2*crossing else .5f)
        }
    }
    fun replayFall(){
        if(phase!=Phase.END || failedBox==null)return
        replay=true
        yaw=failureYaw
        targetYaw=yaw
        elapsed=0f
        phase=Phase.FALL
    }
    private val bag=Challenges.demo.map{it.face}.toMutableList().apply{add(Face.PIER)}
    private fun piece(i:Int):Face {
        if(challenge!=null){
            if(i==swappedAt)return Face.PIER
            return challenge.moves.getOrNull(i)?.face ?: if(challenge.trial) Face.PIER else top.face
        }
        while(bag.size<=i) {
            val batch=Face.entries.shuffled().toMutableList()
            if(batch.first()==bag.last()) batch.add(batch.removeAt(0))
            bag.addAll(batch)
        }
        return bag[i]
    }
    val face get()=piece(step)
    private val nextIndex get()=if(phase==Phase.MOVE)step+1 else step
    private fun initialTurns(i:Int)=if(demo) Challenges.demoTurns(i) else 0
    val trialPreview get()=challenge?.trial==true && nextIndex>=challenge.moves.size
    val finalPreview get()=if(demo) nextIndex>=Challenges.demo.size else challenge!=null && !challenge.trial && nextIndex>=challenge.moves.size
    val preview get()=if(finalPreview) {
        if(phase==Phase.MOVE) Pane(face=face,turns=turns) else top.copy(x=0f,z=0f)
    }else Pane(face=piece(nextIndex),turns=initialTurns(nextIndex))
    private val length get()=if(depth) top.top.d else top.top.w
    private val move get()=challenge?.moves?.getOrNull(step)
    val speed get()=move?.let{it.cmPerSecond/100f} ?: (.12f+.006f*(count-9).coerceAtLeast(0)).coerceAtMost(.21f)
    val crossing get()=track.travel/speed
    val sign get()=if(move?.fromPositive ?: (step%2!=0)) -1 else 1
    val offset get()=track.travel*(1f-abs(elapsed/crossing%4f-2f))*sign
    val moving get()=if(phase==Phase.LOAD) Pane(top.x,top.z+.16f,Face.PIER)
        else track.at(Pane(top.x,top.z,face,turns),offset)
    var balance=balanceOf(tower,moving)
        private set

    init { checkRoute() }
    fun pause(){ if(canPause)paused=!paused }
    fun advance(dt:Float,stick:Float=0f) {
        if(paused)return
        val delta=dt.coerceAtLeast(0f)
        if(canLook){
            if(abs(stick)>.18f)targetYaw=yaw+stick.coerceIn(-1f,1f)*105f*delta
            yaw+=(targetYaw-yaw).coerceIn(-195f*delta,195f*delta)
        }
        if(phase==Phase.END)return
        elapsed+=delta
        when(phase) {
            Phase.MOVE -> if(demo && count<Challenges.offsets.size) {
                val tap=crossing*(1f+sign*Challenges.offsets[count]/TRAVEL)
                if(elapsed>=tap){elapsed=tap;commit(moving)}
            }
            Phase.LAND -> if(elapsed>=.48f) next()
            Phase.LOAD -> if(elapsed>=1.35f) commit(moving)
            Phase.FALL -> if(elapsed>=1.9f)phase=Phase.END
            Phase.END -> Unit
        }
    }

    private fun finish(outcome:Outcome,text:String){
        message=text
        result=outcome
        phase=Phase.END
    }
    private fun next(){
        elapsed=0f
        turns=initialTurns(step)
        if(challenge!=null && step>=challenge.moves.size){
            if(count<challenge.total){
                phase=Phase.LOAD
                message="方墩即将自动落下"
            }else if(heightCm<challenge.targetCm){
                finish(Outcome.SHORT,"还差 ${challenge.targetCm-heightCm} cm")
            }else finish(Outcome.CLEAR,challenge.success)
            return
        }
        phase=Phase.MOVE
        track=when{
            demo -> Challenges.demo[step].track
            challenge!=null -> challenge.moves[step].track
            count>=2 && count%2==0 -> Track.Z
            else -> Track.X
        }
        if(endless && !hasLanding(tower,face,track)){
            val other=if(depth) Track.X else Track.Z
            if(hasLanding(tower,face,other))track=other
        }
        checkRoute()
    }
    // Keep authored axes fixed. A prior off-centre placement may leave no legal next move.
    private fun checkRoute(){
        if(challenge!=null && !hasLanding(tower,face,track) &&
            !(canSwap && hasLanding(tower,Face.PIER,track))){
            finish(Outcome.BLOCKED,"下一块已无支撑点")
        }
    }
    fun drop():Boolean {
        if(!canDrop)return false
        commit(moving)
        return true
    }
    private fun commit(box:Pane){
        balance=balanceOf(tower,box)
        if(!balance.supported){
            failureYaw=yaw
            failedBox=box
            message=when{
                !balance.contact -> "积木落空"
                balance.layer==count+1 -> "顶块向${balance.side}倾覆"
                else -> "第 ${balance.layer} 层向${balance.side}失衡"
            }
            result=Outcome.COLLAPSE
            phase=Phase.FALL
        }else{
            if(challenge==null){
                val perfect=abs(offset)<=length*.07f
                val add=if(perfect)12+combo.coerceAtMost(3) else 10
                combo=if(perfect)combo+1 else 0
                points+=add
                message=if(perfect)"完美 × $combo   +$add" else "落稳   +$add"
            }else message="落稳"
            elevations.add(surfaceHeight+box.height)
            placed+=box
            phase=Phase.LAND
        }
        elapsed=0f
    }
}
