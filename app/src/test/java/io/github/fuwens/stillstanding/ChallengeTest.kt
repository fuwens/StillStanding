package io.github.fuwens.stillstanding

import io.github.fuwens.stillstanding.content.Progress
import io.github.fuwens.stillstanding.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class ChallengeTest {
    private fun level(id:Int)=StackGame(challenge=checkNotNull(Challenges.find(id)))
    private fun play(g:StackGame,cm:Float=0f,turn:Boolean=false){
        assertEquals(Phase.MOVE,g.phase)
        val sign=g.sign
        g.advance(g.crossing+cm*.01f*sign/g.speed)
        if(turn)g.turnBlock()
        assertEquals(cm,g.offset*100,.001f)
        val actual=g.moving
        assertTrue(g.drop())
        assertFalse(g.drop())
        assertEquals(actual,g.failedBox?:g.top)
        g.preview
        g.advance(.49f)
        assertEquals(0,g.points)
        assertEquals(0,g.combo)
    }
    private fun trial(g:StackGame) {
        assertEquals(Phase.LOAD,g.phase)
        val before=g.tower.toList()
        assertEquals(g.top.z+.16f,g.moving.z,.00001f)
        assertEquals(g.top.x,g.moving.x,.00001f)
        val p=g.moving
        g.advance(.6f)
        g.turnBlock(); g.swap()
        assertFalse(g.drop())
        g.pause(); g.advance(20f)
        assertEquals(p,g.moving)
        assertEquals(.6f,g.elapsed,.00001f)
        assertEquals(before,g.tower)
        g.pause();g.advance(.76f)
        assertEquals(p,g.failedBox?:g.top)
        g.advance(2f)
        assertEquals(Phase.END,g.phase)
        val result=g.tower.toList()
        repeat(3){g.advance(2f);assertFalse(g.drop())}
        assertEquals(result,g.tower)
    }
    @Test fun introAndDepth(){
        for(i in 1..2){
            val g=level(i)
            repeat(i+2){
                assertEquals(if(i==1)it==2 else it%2==1,g.depth)
                assertEquals(it==i+1,g.finalPreview)
                play(g)
            }
            assertTrue(g.cleared)
            assertEquals(i+2,g.count)
            g.orbit(45f);g.advance(1f);assertEquals(45f,g.yaw,0f)
            g.replayFall()
            assertEquals(Phase.END,g.phase)
        }
    }
    @Test fun beamOrientationMatters(){
        for(turn in listOf(true,false)){
            val g=level(3)
            play(g)
            assertTrue(g.trialPreview)
            play(g,turn=turn);trial(g)
            assertEquals(turn,g.cleared)
            if(!turn){
                assertEquals(3,g.balance.layer)
                assertEquals(-.05f,g.balance.margin,.00001f)
            }
        }
    }
    @Test fun swapOnceOrMissHeight(){
        for(swap in listOf(0,3,4)){
            val g=level(4)
            for(i in 1..4){
                assertEquals(i>=3 && !g.swapped,g.canSwap)
                if(i==swap){
                    g.turnBlock()
                    val start=g.moving
                    g.swap();g.swap()
                    assertEquals(start.copy(face=Face.PIER,turns=0),g.moving)
                    assertFalse(g.canSwap)
                }
                play(g)
            }
            assertEquals(mapOf(0 to 39,3 to 49,4 to 44)[swap],g.heightCm)
            assertEquals(if(swap==0)Outcome.SHORT else Outcome.CLEAR,g.result)
            assertNull(g.failedBox)
            assertEquals(4,g.count)
            assertEquals(Phase.END,g.phase)
        }
    }
    @Test fun leaningTower(){
        val g=level(5)
        assertEquals(3,g.count);assertEquals(26,g.heightCm)
        assertEquals(Face.PIER,g.face)
        play(g);assertEquals(2,g.balance.layer)
        assertEquals(-.02728f,g.balance.margin,.00001f)
        g.advance(2f);g.replayFall();g.advance(2f)
        assertEquals(Outcome.COLLAPSE,g.result)
        val retry=level(5)
        assertEquals(g.tower,retry.tower)
        play(retry,-13f/Track.SHALLOW.dx)
        assertTrue(retry.cleared)
        assertEquals(.02610f,retry.balance.margin,.00001f)
    }
    @Test fun finalChallengeAndTimingTolerance(){
        for(case in 0..243){
            val g=level(6)
            var digits=case
            repeat(5){
                val error=if(case==243)0 else (digits%3-1)*2
                digits/=3
                play(g,(if(it==0)-13f else 0f)+error,it==4 && case!=243)
            }
            trial(g)
            if(case==243){
                assertEquals(9,g.balance.layer)
                assertEquals(Outcome.COLLAPSE,g.result)
            }else{
                assertTrue(g.cleared)
                assertEquals(9,g.count)
            }
        }
    }
    @Test fun demoShortcutPreservesPlaybackAndLastPreview(){
        for(t in listOf(0f,1f,2.3f)){
            val g=StackGame(true)
            g.advance(t)
            g.skipToFinalDrop()
            assertEquals(8,g.count)
            assertEquals(82,g.points)
            assertEquals(Phase.MOVE,g.phase)
            assertEquals(Face.BOX,g.preview.face)
            assertTrue(g.finalPreview)
            assertFalse(g.canSkipDemo)
            g.advance(4f)
            assertEquals(7,g.balance.layer)
            assertEquals(Phase.FALL,g.phase)
        }
        val normal=level(1)
        normal.skipToFinalDrop()
        assertEquals(0,normal.count)
    }
    @Test fun rescueMatchesDemo(){
        val demo=StackGame(true)
        repeat(1900){demo.advance(.02f)}
        val g=level(7)
        assertEquals(demo.count,g.count)
        g.tower.forEachIndexed{i,p->
            val q=demo.tower[i]
            assertEquals(q.x,p.x,.00001f);assertEquals(q.z,p.z,.00001f)
            assertEquals(q.copy(x=p.x,z=p.z),p)
        }
        assertTrue(g.depth)
        play(g,8.5f);assertEquals(7,g.balance.layer)
        assertEquals(demo.balance.margin,g.balance.margin,.00001f)
        val saved=level(7)
        play(saved)
        assertTrue(saved.cleared);assertEquals(9,saved.count)
    }
    @Test fun impossibleFixedAxisEndsWithoutDropping(){
        val g=StackGame(challenge=Challenge(10,"test","","",
            listOf(Move(Face.BOX,Track.Z)),listOf(Pane(x=.18f),Pane(x=.27f))))
        assertFalse(hasLanding(g.tower,g.face,g.track))
        assertEquals(Outcome.BLOCKED,g.result)
        assertFalse(g.drop())
    }
    @Test fun progressTracksFirstClearAndIgnoresReplays(){
        var p=Progress().begin(5).begin(5).complete(5)
        assertEquals(2,p.attempts[5])
        assertEquals(6,p.resumeId)
        p=p.begin(5).complete(5)
        assertEquals(2,p.attempts[5])
        for(i in 1..7)p=p.begin(i).complete(i)
        assertEquals(6,p.completed);assertEquals(7,p.cleared.size)
    }
}
