package io.github.fuwens.stillstanding

import io.github.fuwens.stillstanding.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class StackGameTest {
    private val base=Pane(base=true)

    @Test fun centredAndLocked() {
        val g=StackGame()
        g.advance(2.25f); assertTrue(g.drop()); assertFalse(g.drop())
        assertEquals(12,g.points)
        g.advance(.5f); g.advance(2.25f); g.drop()
        assertEquals(25,g.points); g.advance(.5f); assertTrue(g.depth)
    }

    @Test fun overhangDoesNotCutOrSnap() {
        val g=StackGame()
        g.advance(1.3f)
        val box=g.moving
        assertTrue(box.x<-.1f)
        g.drop()
        assertEquals(10,g.points)
        assertEquals(box,g.top)
        assertEquals(.36f,g.top.top.w,0f)
        assertEquals(.30f,g.top.top.d,0f)
    }

    @Test fun boundsAreSymmetricOnBothAxes() {
        for (sign in listOf(-1f,1f)) {
            assertTrue(balanceOf(listOf(base),Pane(x=.229f*sign)).supported)
            assertFalse(balanceOf(listOf(base),Pane(x=.23f*sign)).supported)
            assertFalse(balanceOf(listOf(base),Pane(z=.171f*sign)).supported)
            assertTrue(balanceOf(listOf(base),Pane(z=.169f*sign)).supported)
        }
    }

    @Test fun unsupportedTopCannotLoadTheRest() {
        val tower=listOf(base,Pane(x=.21f))
        val b=balanceOf(tower,Pane(x=.50f))
        assertEquals(2,b.layer)
        assertFalse(b.supported)
        assertTrue(b.contact)
        assertFalse(balanceOf(tower,Pane(x=.8f)).contact)
    }

    @Test fun stableNeighboursCanToppleLowerJoint() {
        val tower=listOf(base,Pane(x=.18f))
        val b=balanceOf(tower,Pane(x=.32f))
        assertEquals(1,b.layer)
        assertEquals(-.02f,b.margin,.00001f)
        assertFalse(b.supported)
        assertTrue(balanceOf(tower,Pane(x=.04f)).supported)
    }

    @Test fun pauseAndSingleFall() {
        val g=StackGame()
        g.pause(); g.advance(2f); assertFalse(g.drop()); assertEquals(0f,g.elapsed,0f)
        g.pause(); g.drop()
        assertEquals(Phase.FALL,g.phase)
        assertEquals(1,g.balance.layer)
        g.advance(2f)
        assertEquals(Phase.END,g.phase); assertEquals(0,g.count)
        assertEquals(0,g.points)
    }

    @Test fun demoFailsAtJointSevenWithThreeFallingPieces() {
        val g=StackGame(true)
        repeat(1600){g.advance(.02f)}
        assertEquals(8,g.count); assertEquals(Phase.END,g.phase)
        assertEquals(7,g.balance.layer)
        assertEquals(-.009197f,g.balance.margin,.0005f)
        assertEquals(82,g.points)
    }

    @Test fun lowJointStillMattersBeyondRenderPool(){
        val tower=listOf(base,Pane(x=.12f))+List(14){Pane(x=.237f)}
        assertTrue(balanceOf(tower.dropLast(1),tower.last()).supported)
        assertFalse(balanceOf(tower,Pane(x=.277f)).supported)
        assertEquals(1,balanceOf(tower,Pane(x=.277f)).layer)
    }

    @Test fun turnBlockPreservesCentreAndCreatesDifferentSupport(){
        val g=StackGame()
        g.advance(2.25f)
        val first=g.moving
        g.turnBlock()
        assertEquals(first.copy(turns=1),g.moving)
        assertEquals(first.top.d,g.moving.top.w,0f)
        assertEquals(first.top.w,g.moving.top.d,0f)
        assertEquals(first.mass,g.moving.mass,0f)
        g.drop()
        g.turnBlock()
        assertEquals(1,g.top.turns)
        val next=Pane(z=.17f,face=Face.PIER)
        assertFalse(balanceOf(listOf(base,first),next).supported)
        assertTrue(balanceOf(g.tower,next).supported)
    }

    private fun placeCentre(g:StackGame){
        g.advance(g.crossing)
        assertTrue(g.drop())
        assertEquals(Phase.LAND,g.phase)
        g.advance(.5f)
    }

    @Test fun previewTracksActualSuccessorAcrossLanding(){
        val g=StackGame()
        val seen=mutableListOf<Face>()
        repeat(30) {
            seen+=g.face
            val next=g.preview
            repeat(4){g.turnBlock()}
            assertEquals(next,g.preview)
            g.advance(g.crossing)
            assertTrue(g.drop())
            assertEquals(Phase.LAND,g.phase)
            assertEquals(next,g.preview)
            g.advance(.5f)
            assertEquals(next.face,g.face)
            assertEquals(next.turns,g.turns)
        }
        assertEquals(listOf(Face.BOX,Face.BEAM,Face.PIER,Face.PEDESTAL),seen.take(4))
        assertEquals(6,seen.indexOf(Face.PLATFORM))
        assertTrue(seen.zipWithNext().none{it.first==it.second})
        seen.drop(10).chunked(5).forEach{assertEquals(Face.entries.toSet(),it.toSet())}
    }

    @Test fun constantTravelAndGradualAcceleration(){
        val g=StackGame()
        repeat(30){ i ->
            assertEquals(.27f,kotlin.math.abs(g.offset),.00001f)
            if(i<10) assertEquals(.12f,g.speed,0f)
            if(i==10) assertEquals(.126f,g.speed,.00001f)
            assertEquals(0f,g.yaw,0f)
            placeCentre(g)
        }
        assertEquals(.21f,g.speed,0f)
    }

    @Test fun squareRotationIsDisabled(){
        val g=StackGame()
        repeat(2){placeCentre(g)}
        assertEquals(Face.PIER,g.face)
        g.turnBlock()
        assertEquals(0,g.turns)
    }

    @Test fun allSectionsSitFlushAndShareARotation(){
        for(f in Face.entries) {
            var y=-f.geometry.height/2
            val a=f.geometry
            val b=f.rotated
            for(s in a.sections){
                assertEquals(y,s.y-s.h/2,.000001f)
                y+=s.h
            }
            assertEquals(a.height/2,y,.000001f)
            assertEquals(a.mass,b.mass,.00001f)
            assertEquals(a.inertia.x,b.inertia.z,.00001f)
            assertEquals(a.inertia.z,b.inertia.x,.00001f)
            assertEquals(a.inertia.y,b.inertia.y,.00001f)
            assertEquals(a.bottom.d,b.bottom.w,0f)
            assertEquals(a.top.w,b.top.d,0f)
        }
    }

    @Test fun twoStageMassAndCentreFollowTheActualProfile(){
        val lower=Face.PEDESTAL.geometry
        val upper=Face.PLATFORM.geometry
        assertEquals(1.2024f,lower.mass,.00001f)
        assertEquals(1.4436f,upper.mass,.00001f)
        assertEquals(-.00964072f,lower.centerY,.00001f)
        assertEquals(.01147132f,upper.centerY,.00001f)
    }

    @Test fun heightsRemainConsistentDuringRotationAndRenderPoolReuse(){
        val g=StackGame()
        assertEquals(listOf(9,6,16,11,13), Face.entries.map { Math.round(it.geometry.height*100) })
        var total=.10f
        repeat(35){
            val h=g.moving.height
            g.turnBlock()
            assertEquals(h,g.moving.height,.000001f)
            assertEquals(total,g.surfaceHeight,.000001f)
            placeCentre(g)
            total+=h
            val i=g.count
            val first=(i-8).coerceAtLeast(0)
            val visibleHeight=g.tower.drop(first).sumOf{it.height.toDouble()}.toFloat()
            assertEquals(visibleHeight,g.surfaceHeight-g.heightBelow(first),.00001f)
            assertEquals(g.layerCenter(i-1)+g.tower[i-1].height/2,g.layerCenter(i)-h/2,.000001f)
            assertEquals(total,g.layerCenter(i)+h/2,.000001f)
        }
    }

    @Test fun startAndResetAreFrontFacingAndDropsPreserveManualYaw(){
        val g=StackGame()
        assertEquals(0f,g.yaw,0f)
        g.orbit(-45f)
        placeCentre(g)
        assertEquals(-45f,g.yaw,.001f)
        g.resetView()
        g.advance(.5f)
        assertEquals(0f,g.yaw,.001f)
        assertEquals(0f,StackGame(true).yaw,0f)
    }

    @Test fun realTopAndFootDetermineContact(){
        val platform=Pane(face=Face.PLATFORM)
        val pedestal=Pane(face=Face.PEDESTAL)
        assertEquals(Patch(-.12f,.12f,-.11f,.11f),platform.contactWith(pedestal))
        assertEquals(Patch(-.18f,.18f,-.15f,.15f),pedestal.contactWith(platform))
        val next=Pane(x=.14f)
        assertTrue(balanceOf(listOf(platform),next).supported)
        assertFalse(balanceOf(listOf(pedestal),next).supported)
        assertFalse(balanceOf(listOf(pedestal),platform.copy(x=.25f)).contact)
    }

    @Test fun beamRotationDoublesNextDepthInterval(){
        val beam=Pane(face=Face.BEAM)
        val incoming=Pane(z=.165f)
        assertFalse(balanceOf(listOf(beam),incoming).supported)
        assertTrue(balanceOf(listOf(beam.copy(turns=1)),incoming).supported)
        assertEquals(2f,beam.top.w/beam.top.d,.00001f)
    }

    @Test fun tallPierOutweighsThinBeamAndTipsLowerJoint(){
        val tower=listOf(base,Pane(x=.18f))
        val heavy=Pane(x=.29f,face=Face.PIER)
        val b=balanceOf(tower,heavy)
        assertTrue(balanceOf(tower,heavy.copy(face=Face.BEAM)).supported)
        assertEquals(1,b.layer)
        assertFalse(b.supported)
        assertEquals((.18f*1.458f+.29f*1.6224f)/(1.458f+1.6224f),b.cx,.00001f)
    }

    @Test fun axisCanRescueOverloadedTower(){
        val tower=listOf(base,Pane(x=.18f),Pane(x=.27f))
        assertFalse(hasLanding(tower,Face.BOX,Track.Z))
        assertTrue(hasLanding(tower,Face.BOX,Track.X))
    }

    @Test fun orbitDoesNotChangeTimingOrOutcome(){
        val a=StackGame()
        val b=StackGame()
        repeat(8){a.orbit(45f)}
        a.advance(2.1f)
        b.advance(2.1f)
        assertEquals(360f,a.yaw,.001f)
        a.advance(.35f,-1f)
        b.advance(.35f)
        assertEquals(323.25f,a.yaw,.001f)
        assertEquals(a.moving,b.moving)
        a.drop()
        b.drop()
        assertEquals(a.balance,b.balance)
        assertEquals(a.points,b.points)
        a.resetView()
        a.advance(.4f)
        assertEquals(360f,a.yaw,.001f)
    }

    @Test fun pauseAndReplayLockInputAndPreserveResult(){
        val g=StackGame()
        g.orbit(45f)
        g.advance(.25f)
        g.pause()
        g.resetView()
        g.turnBlock()
        g.advance(1f,-1f)
        g.pause()
        g.advance(0f)
        assertEquals(45f,g.yaw,0f)
        assertEquals(0,g.turns)
        g.drop()
        val failure=g.failedBox
        val b=g.balance
        repeat(2){
            assertEquals(Phase.FALL,g.phase)
            g.orbit(90f)
            g.turnBlock()
            g.pause()
            assertFalse(g.drop())
            g.advance(2f,1f)
            assertEquals(Phase.END,g.phase)
            assertEquals(45f,g.yaw,0f)
            assertEquals(failure,g.failedBox)
            assertEquals(b,g.balance)
            assertEquals(0,g.points)
            g.replayFall()
        }
    }
}
