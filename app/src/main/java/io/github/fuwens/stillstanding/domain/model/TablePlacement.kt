package io.github.fuwens.stillstanding.domain.model

import kotlin.math.*

private const val DEFAULT_DISTANCE_M=1.77f
private const val BELOW_EYE_LEVEL_M=.285f

/** Y-up, metres. The table has a stationary frame independent of the player's orbit. */
data class TablePlacement(
    val x:Float=0f, val y:Float=0f, val z:Float=0f, val yaw:Float=0f,
    val side:Float=0f, val lift:Float=0f, val nearer:Float=0f
){
    val worldX get()=x+cos(yaw)*side+sin(yaw)*(nearer-DEFAULT_DISTANCE_M)
    val worldY get()=y-BELOW_EYE_LEVEL_M+lift
    val worldZ get()=z-sin(yaw)*side+cos(yaw)*(nearer-DEFAULT_DISTANCE_M)

    fun recentered(px:Float,py:Float,pz:Float,forwardX:Float,forwardZ:Float):TablePlacement {
        if(!px.isFinite() || !py.isFinite() || !pz.isFinite())return this
        // Project the camera's -Z ray onto the floor. Looking straight up/down has
        // no usable heading, so preserve the last stable azimuth in that case.
        val heading=if(hypot(forwardX,forwardZ)>.15f) atan2(-forwardX,-forwardZ) else yaw
        return TablePlacement(px,py,pz,heading)
    }
    // Project the starting eye position onto the horizontal perpendicular
    // bisector. Elevation and forward distance are independent of side spacing.
    fun betweenPanels(lx:Float,lz:Float,rx:Float,rz:Float):TablePlacement? {
        val dx=rx-lx
        val dz=rz-lz
        val width=hypot(dx,dz)
        if(width !in .4f..4f)return null
        val rightX=dx/width
        val rightZ=dz/width
        val offset=((lx+rx)*.5f-x)*rightX+((lz+rz)*.5f-z)*rightZ
        // Reject coincident, reversed or still unplaced system windows.
        val depth=((lx+rx)*.5f-x)*rightZ-((lz+rz)*.5f-z)*rightX
        if(depth !in .25f..4f || abs(offset)>.9f)return null
        return TablePlacement(x+offset*rightX,y,z+offset*rightZ,atan2(-rightZ,rightX))
    }
    fun shifted(dx:Float,dy:Float,dz:Float):TablePlacement {
        if(!dx.isFinite() || !dy.isFinite() || !dz.isFinite())return this
        return copy(side=(side+dx).coerceIn(-.50f,.50f),
            lift=(lift+dy).coerceIn(-.25f,.35f),nearer=(nearer+dz).coerceIn(-.60f,.30f))
    }
}
