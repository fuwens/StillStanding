package io.github.fuwens.stillstanding.domain.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

const val TRAVEL = .27f
private const val DENSITY = 150f // kg/m³, same toy material for every piece
private const val EPS = .00001f

data class Point(val x: Float, val z: Float)
data class Patch(val left: Float, val right: Float, val back: Float, val front: Float) {
    fun intersect(q: Patch) = Patch(max(left,q.left),min(right,q.right),max(back,q.back),min(front,q.front))
    val exists get() = left < right && back < front
}

/** One solid section, in metres relative to the centre of its layer. */
data class Section(val w:Float, val d:Float, val h:Float, val y:Float=0f) {
    val mass = w*d*h*DENSITY
    fun bounds(x:Float,z:Float) = Patch(x-w/2,x+w/2,z-d/2,z+d/2)
}

data class Inertia(val x:Float,val y:Float,val z:Float)

class Geometry(parts:List<Section>) {
    val height=parts.sumOf{it.h.toDouble()}.toFloat()
    // Generate all section offsets from their heights, including mirrored profiles.
    val sections:List<Section>
    init {
        var bottomY=-height/2
        sections=parts.map {
            val centered=it.copy(y=bottomY+it.h/2)
            bottomY+=it.h
            centered
        }
    }
    val bottom=sections.first()
    val top=sections.last()
    val mass=sections.sumOf { it.mass.toDouble() }.toFloat()
    val centerY=sections.sumOf { (it.y*it.mass).toDouble() }.toFloat()/mass
    // Parallel-axis theorem. All sections share the same horizontal centre.
    val inertia = sections.fold(Inertia(0f,0f,0f)) { sum,s ->
        val offset=(s.y-centerY)*(s.y-centerY)
        Inertia(
            sum.x+s.mass*((s.h*s.h+s.d*s.d)/12f+offset),
            sum.y+s.mass*(s.w*s.w+s.d*s.d)/12f,
            sum.z+s.mass*((s.w*s.w+s.h*s.h)/12f+offset)
        )
    }
}

enum class Face(val title:String, val tint:Int, vararg parts:Section) {
    BOX("平箱",0x489DFF,Section(.36f,.30f,.09f)),
    BEAM("横梁",0x21D5BE,Section(.44f,.22f,.06f)),
    PIER("方墩",0xFFCA42,Section(.26f,.26f,.16f)),
    PEDESTAL("台座",0xAD80FF,Section(.36f,.30f,.04f),Section(.24f,.22f,.07f)),
    PLATFORM("展台",0xFF9145,Section(.24f,.22f,.08f),Section(.36f,.30f,.05f));

    val geometry=Geometry(parts.toList())
    val rotated=Geometry(parts.map{it.copy(w=it.d,d=it.w)})
    val canTurn=parts.any{it.w!=it.d}
}

private val baseGeometry=Geometry(listOf(Section(.46f,.34f,.10f)))

data class Pane(
    val x:Float=0f, val z:Float=0f, val face:Face=Face.BOX,
    val turns:Int=0, val base:Boolean=false
) {
    val geometry get()=when {
        base -> baseGeometry
        turns%2==0 -> face.geometry
        else -> face.rotated
    }
    val height get()=geometry.height
    val mass get()=geometry.mass
    val top get()=geometry.top
    val bottom get()=geometry.bottom
    fun contactWith(below:Pane)=bottom.bounds(x,z).intersect(below.top.bounds(below.x,below.z))
}

data class Balance(
    val layer:Int, val cx:Float, val cz:Float, val patch:Patch,
    val margin:Float, val normal:Point
) {
    val supported get()=margin>EPS
    val contact get()=patch.exists
    val side get()=if(normal.z!=0f) {
        if(normal.z<0) "后" else "前"
    } else if(normal.x<0) "左" else "右"
}

fun balanceOf(tower:List<Pane>,incoming:Pane):Balance {
    var sx=0.0
    var sz=0.0
    var mass=0.0
    var weakest:Balance?=null
    for(i in tower.size downTo 1){
        val above=if(i==tower.size) incoming else tower[i]
        sx+=above.x*above.mass
        sz+=above.z*above.mass
        mass+=above.mass
        val x=(sx/mass).toFloat()
        val z=(sz/mass).toFloat()
        val p=above.contactWith(tower[i-1])
        val m=min(min(x-p.left,p.right-x),min(z-p.back,p.front-z))
        if(weakest==null || m<weakest.margin){
            val normal=when(m){
                x-p.left -> Point(-1f,0f)
                p.right-x -> Point(1f,0f)
                z-p.back -> Point(0f,-1f)
                else -> Point(0f,1f)
            }
            weakest=Balance(i,x,z,p,m,normal)
            if(i==tower.size && !weakest.supported) return weakest
        }
    }
    return checkNotNull(weakest)
}

// Project every joint's permissible load back to the incoming centre.
// Intersect the admissible rectangle with the actual line segment, including both
// signs of diagonal motion. Merely overlapping its bounding box is not sufficient.
internal fun hasLanding(tower:List<Pane>,face:Face,track:Track):Boolean {
    val top=tower.last()
    val m=face.geometry.mass.toDouble()
    val c=top.top.bounds(top.x,top.z)
    var left=(c.left+EPS).toDouble()
    var right=(c.right-EPS).toDouble()
    var back=(c.back+EPS).toDouble()
    var front=(c.front-EPS).toDouble()
    var mass=m
    var sx=0.0
    var sz=0.0
    for(i in tower.lastIndex downTo 1){
        val b=tower[i]
        mass+=b.mass
        sx+=b.x*b.mass
        sz+=b.z*b.mass
        val p=b.contactWith(tower[i-1])
        left=max(left,((p.left+EPS)*mass-sx)/m)
        right=min(right,((p.right-EPS)*mass-sx)/m)
        back=max(back,((p.back+EPS)*mass-sz)/m)
        front=min(front,((p.front-EPS)*mass-sz)/m)
    }
    var low=-track.travel.toDouble()
    var high=track.travel.toDouble()
    fun clip(origin:Float,dir:Float,lo:Double,hi:Double):Boolean{
        if(lo>=hi)return false
        if(dir==0f)return origin>lo && origin<hi
        val a=(lo-origin)/dir
        val b=(hi-origin)/dir
        low=max(low,min(a,b))
        high=min(high,max(a,b))
        return low<high
    }
    return clip(top.x,track.dx,left,right) && clip(top.z,track.dz,back,front)
}
