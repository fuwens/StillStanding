package io.github.fuwens.stillstanding.domain.model

import io.github.fuwens.stillstanding.domain.model.Face.*
import io.github.fuwens.stillstanding.domain.model.Track.*

/** Unit tangents in turntable space. Travel and speed are distances along the track. */
enum class Track(val dx:Float, val dz:Float, val title:String, val travel:Float=TRAVEL) {
    X(1f,0f,"左右"), Z(0f,1f,"前后"),
    RISING(.70710678f,-.70710678f,"左前 ↔ 右后",.34f),
    FALLING(.70710678f,.70710678f,"左后 ↔ 右前",.34f),
    SHALLOW(.8660254f,-.5f,"左前 ↔ 右后",.31f);

    fun at(origin:Pane,offset:Float)=origin.copy(x=origin.x+offset*dx,z=origin.z+offset*dz)
}

data class Move(val face:Face,val track:Track=X,val cmPerSecond:Int=12,val fromPositive:Boolean=false)

data class Challenge(
    val id:Int, val name:String, val goal:String, val success:String,
    val moves:List<Move>, val seed:List<Pane> = emptyList(),
    val trial:Boolean=false, val targetCm:Int=0, val swapFrom:Int=0
) {
    val total=seed.size+moves.size+if(trial) 1 else 0
    val title get()=if(id==7) "加演 · $name" else "0$id  $name"
}

object Challenges {
    private val leaning=listOf(Pane(face=PEDESTAL),Pane(x=.04f),Pane(x=.21f,face=BEAM))
    // One source for the recorded demonstration and the handover position.
    val demo=listOf(Move(BOX),Move(BEAM),Move(PIER,Z),Move(PEDESTAL),
        Move(BOX,Z),Move(BEAM),Move(PLATFORM,Z),Move(PEDESTAL),Move(BOX,Z))
    val offsets=listOf(0f,.045f,-.065f,-.055f,.04f,.048f,.089f,.055f,.085f)
    fun demoTurns(i:Int)=if(i==1) 1 else 0
    private val checkpoint=demo.dropLast(1).runningFoldIndexed(Pane(base=true)) { i,top,m ->
        m.track.at(Pane(top.x,top.z,m.face,demoTurns(i)),offsets[i])
    }.drop(1)

    val all=listOf(
        Challenge(1,"第一座塔","搭稳 3 层","第一座塔站稳了",
            listOf(Move(BOX,X,16),Move(BOX,X,20,true),Move(PIER,Z,23))),
        Challenge(2,"侧身看","搭稳 4 层 · 转塔看深度","四层站稳",
            listOf(Move(BOX,X,21,true),Move(BEAM,Z,25),Move(PIER,X,24),Move(BOX,Z,29,true))),
        Challenge(3,"横梁试载","梁心前方 16 cm 试载","横梁接住了方墩",
            listOf(Move(BOX,Z,25,true),Move(BEAM,RISING,33)),trial=true),
        Challenge(4,"够到云线","4 块至少 44 cm","抵达云线",
            listOf(Move(BOX,FALLING,28),Move(PLATFORM,Z,32,true),
                Move(BEAM,RISING,30,true),Move(PEDESTAL,X,36)),
            targetCm=44,swapFrom=3),
        Challenge(5,"扶住偏塔","加一块方墩，稳住整塔","下层也撑住了",
            listOf(Move(PIER,SHALLOW,34,true)),leaning),
        Challenge(6,"封顶验收","梁心前方 16 cm 试载","九层封顶，验收通过",
            listOf(Move(PIER,X,35,true),Move(BOX,Z,37),Move(PEDESTAL,FALLING,34,true),
                Move(PLATFORM,RISING,40),Move(BEAM,Z,43,true)),leaning,trial=true),
        Challenge(7,"救回第九层","接手演示，放稳平箱","这一次，第七层撑住了",
            listOf(Move(BOX,Z,29)),checkpoint)
    )
    fun find(id:Int)=all.firstOrNull{it.id==id}
    val rescue get()=all.last()
}
