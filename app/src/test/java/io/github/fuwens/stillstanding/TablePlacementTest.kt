package io.github.fuwens.stillstanding

import io.github.fuwens.stillstanding.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class TablePlacementTest {
    private fun close(a:Float,b:Float)=assertEquals(a,b,.00001f)

    @Test fun defaultMatchesFivePushesAndThreeRaisesFromVersion12(){
        val table=TablePlacement()
        close(0f,table.worldX)
        close(-1.52f-5*.05f,table.worldZ)
        close(-.435f+3*.05f,table.worldY)
        val moved=table.shifted(.05f,.05f,-.05f)
        val reset=moved.recentered(0f,0f,0f,0f,-1f)
        close(table.worldX,reset.worldX)
        close(table.worldY,reset.worldY)
        close(table.worldZ,reset.worldZ)
    }

    @Test fun followsHorizontalHeadingOnly(){
        val p=TablePlacement()
        for(i in -6..6){
            val theta=i*PI.toFloat()/6
            for(length in listOf(.2f,.5f,1f)){
                val table=p.recentered(.4f,1.65f,-.6f,-sin(theta)*length,-cos(theta)*length)
                close(.4f-1.77f*sin(theta),table.worldX)
                close(-.6f-1.77f*cos(theta),table.worldZ)
                close(1.365f,table.worldY)
            }
        }
    }
    @Test fun nearVerticalViewKeepsLastUsableHeading(){
        val p=TablePlacement(yaw=1.7f)
        close(p.yaw,p.recentered(0f,0f,0f,.01f,.02f).yaw)
        assertEquals(p,p.recentered(Float.NaN,1f,0f,.5f,0f))
    }
    @Test fun nudgeUsesTableAxesEvenAfterQuarterTurn(){
        val p=TablePlacement().recentered(0f,1f,0f,-1f,0f)
        val moved=p.shifted(.1f,.05f,.12f)
        close(-1.65f,moved.worldX)
        close(.765f,moved.worldY)
        close(-.1f,moved.worldZ)
        assertEquals(p,moved.recentered(0f,1f,0f,-1f,0f))
    }
    @Test fun equalSpacingRegardlessOfHeadDirectionAndWindowYaw(){
        for(i in -6..6){
            val angle=i*PI.toFloat()/6
            val c=cos(angle)
            val s=sin(angle)
            fun x(side:Float)=.2f+c*side-s*1.1f
            fun z(side:Float)=.4f-s*side-c*1.1f
            val start=TablePlacement(.2f,1.6f,.4f,angle+.22f)
            val p=checkNotNull(start.betweenPanels(x(-.52f),z(-.52f),x(.78f),z(.78f)))
            fun distance(side:Float)=hypot(p.worldX-x(side),p.worldZ-z(side))
            close(distance(-.52f),distance(.78f))
            close(.2f+c*.13f-s*1.77f,p.worldX)
            close(.4f-s*.13f-c*1.77f,p.worldZ)
            close(start.worldY,p.worldY)
            close(c,cos(p.yaw));close(s,sin(p.yaw))
        }
    }
    @Test fun ignoresUnplacedAndReversedPanels(){
        val p=TablePlacement()
        assertNull(p.betweenPanels(0f,0f,0f,0f))
        assertNull(p.betweenPanels(1f,-1f,-1f,-1f))
        assertNull(p.betweenPanels(Float.NaN,-1f,1f,-1f))
        assertNull(p.betweenPanels(-100f,-1f,100f,-1f))
    }
    @Test fun clampAndIgnoreInvalidDeltas(){
        val p=TablePlacement().shifted(99f,-99f,99f)
        close(.5f,p.side);close(-.25f,p.lift);close(.3f,p.nearer)
        assertEquals(p,p.shifted(Float.NaN,1f,0f))
        val other=p.shifted(-99f,99f,-99f)
        close(-.5f,other.side);close(.35f,other.lift);close(-.6f,other.nearer)
    }
    @Test fun recenterWhilePausedClearsPendingOrbitWithoutAlteringGame(){
        val g=StackGame(challenge=Challenges.find(6))
        g.orbit(90f);g.advance(.2f);g.pause()
        val piece=g.moving
        val snapshot=g.tower.toList()
        g.faceFront();g.advance(1f)
        assertTrue(g.paused);close(0f,g.yaw)
        assertEquals(piece,g.moving)
        assertEquals(snapshot,g.tower)
        g.pause();g.advance(.4f)
        close(0f,g.yaw)
    }
}
