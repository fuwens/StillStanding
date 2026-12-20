package io.github.fuwens.stillstanding

import io.github.fuwens.stillstanding.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class MovementTest {
    @Test fun speedIsMeasuredAlongThePathAndReversesAtBothEnds(){
        for(level in Challenges.all) for(move in level.moves) {
            val g=StackGame(challenge=level.copy(seed=emptyList(),moves=listOf(move)))
            val start=g.moving
            val s=if(move.fromPositive)-1 else 1
            assertEquals(-s*move.track.travel,g.offset,.000001f)
            g.advance(.1f)
            val p=g.moving
            assertEquals(move.cmPerSecond*.001f,hypot(p.x-start.x,p.z-start.z),.000001f)
            g.advance(g.crossing-.1f)
            assertEquals(g.top.x,g.moving.x,.000001f)
            assertEquals(g.top.z,g.moving.z,.000001f)
            g.advance(g.crossing)
            assertEquals(s*move.track.travel,g.offset,.000001f)
            g.advance(2*g.crossing)
            assertEquals(start.x,g.moving.x,.000001f)
            assertEquals(start.z,g.moving.z,.000001f)
        }
    }
    @Test fun diagonalKeepsItsPhaseOnSwapRotationAndPause(){
        val g=StackGame(challenge=Challenges.find(4))
        repeat(2){g.advance(g.crossing);g.drop();g.advance(.5f)}
        g.advance(.23f)
        val p=g.moving
        assertTrue(p.x>g.top.x && p.z<g.top.z)
        g.turnBlock()
        g.pause();g.advance(12f);g.swap()
        assertFalse(g.swapped)
        g.pause();g.swap()
        assertEquals(p.copy(face=Face.PIER),g.moving)
        g.advance(.1f)
        assertTrue(g.moving.x<p.x && g.moving.z>p.z)
    }
    @Test fun oppositeDiagonalsCanReachDifferentSupportRegions(){
        val tower=listOf(Pane(base=true),Pane(.18f,.12f),Pane(.27f,.21f))
        assertTrue(balanceOf(tower.dropLast(1),tower.last()).supported)
        assertTrue(hasLanding(tower,Face.BOX,Track.FALLING))
        assertFalse(hasLanding(tower,Face.BOX,Track.RISING))
        for(track in Track.entries){
            val top=tower.last()
            val found=(-1000..1000).any{
                balanceOf(tower,track.at(top,track.travel*it/1000f)).supported
            }
            assertEquals(track.name,found,hasLanding(tower,Face.BOX,track))
        }
    }
    @Test fun leaningTowerNeedsDeliberateTimingAndHasAUsableWindow(){
        val g=StackGame(challenge=Challenges.find(5))
        val t=g.crossing*2
        val valid=(0..(t*1000).toInt()).filter{
            val ok=balanceOf(g.tower,g.moving).supported
            g.advance(.001f)
            ok
        }
        assertTrue(valid.size in 350..500)
        assertEquals(valid.last()-valid.first()+1,valid.size)
        assertTrue(valid.first()>1000)
        println("Level 5 valid ms: ${valid.first()}..${valid.last()} (${valid.size})")
    }
    @Test fun everyRouteSurvivesFrameQuantization(){
        for(fps in listOf(30,60,72,90))for(level in Challenges.all){
            val g=StackGame(challenge=level)
            for((i,m) in level.moves.withIndex()){
                if(level.trial && m.face==Face.BEAM)g.turnBlock()
                if(level.id==4 && i==2)g.swap()
                val wanted=if(level.id in 5..6 && i==0)-.13f else 0f
                val target=g.crossing+wanted*g.sign/g.speed/if(wanted!=0f)g.track.dx else 1f
                while(g.elapsed<target)g.advance(1f/fps)
                assertTrue(g.drop())
                while(g.phase==Phase.LAND)g.advance(1f/fps)
            }
            while(g.phase==Phase.LOAD || g.phase==Phase.LAND)g.advance(1f/fps)
            assertTrue("id=${level.id}, fps=$fps",g.cleared)
        }
    }
}
