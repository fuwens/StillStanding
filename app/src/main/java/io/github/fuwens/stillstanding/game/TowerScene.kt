package io.github.fuwens.stillstanding.game
import io.github.fuwens.stillstanding.domain.model.*

import com.pico.spatial.core.ecs.AnchorComponent
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialTextureParameter
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.PhysicsVelocityComponent
import com.pico.spatial.core.ecs.RigidBodyComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.simulation.RigidBodyMode
import com.pico.spatial.core.ecs.simulation.MassProperties
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import java.io.Closeable
import kotlin.math.*

private val UP=Vector3(0f,1f,0f)
private const val HOVER=.072f
private fun Entity.pose()=components[TransformComponent::class.java]!!
private fun Entity.at(x:Float,y:Float,z:Float) { pose().setPosition(Vector3(x,y,z)) }
private fun Entity.size(x:Float,y:Float,z:Float) { pose().setScaleVector(Vector3(x,y,z)) }

class TowerScene(private val panels:()->Pair<Entity,Entity>?) : Closeable {
    private val resources=mutableListOf<Closeable>()
    private fun <T:Resource> keep(value:T)=value.also{ it.toGlobal(); resources.add(it) }
    // Sample the headset on entry and on explicit recenter only. The turntable
    // and the control bar then share a stationary, gravity-aligned coordinate frame.
    private val headset=HMDTrackingProvider().apply{start()}
    val space=Entity()
    val root=Entity().apply{
        setName("StillStandingTable")
        space.addChild(this)
        at(0f,-10f,0f) // Keep the table out of view until the first usable pose.
    }
    private val started=android.os.SystemClock.uptimeMillis()
    private var placement=TablePlacement()
    private var applied:TablePlacement?=null
    private var fallback=false
    private var initial:TablePlacement?=null
    private var sample:TablePlacement?=null
    private var sampleTime=0L
    val placed get()=applied!=null

    private fun aligned(origin:TablePlacement):TablePlacement? {
        val (left,right)=panels()?:return null
        // Each window has its own coordinate system. Convert via the stage entity.
        fun position(marker:Entity)=space.convertPositionTo(marker.convertPositionTo(Vector3.ZERO,space),null)
        val l=position(left)
        val r=position(right)
        return origin.betweenPanels(l.x,l.z,r.x,r.z)
    }

    private fun settled(candidate:TablePlacement?,now:Long):Boolean{
        // The OS animates both windows into place. Only fix the table once.
        val last=sample
        if(candidate==null || last==null ||
            hypot(candidate.worldX-last.worldX,candidate.worldZ-last.worldZ)>.003f){
            sample=candidate
            sampleTime=now
            return false
        }
        return now-sampleTime>=100
    }

    fun recenter(useInitial:Boolean=false){
        // Looking left to click the side panel must not move the table to the left.
        if(useInitial){
            initial?.let{
                placement=aligned(it)?:it
                applyPlacement()
                return
            }
        }
        val pose=headset.latestData?.hmdPose
        // The provider can return a placeholder at the stage origin before tracking starts.
        if(pose==null || pose.position==Vector3.ZERO){
            if(applied==null){
                if(android.os.SystemClock.uptimeMillis()-started<1500)return
                placement=TablePlacement()
                fallback=true
                space.components.set(AnchorComponent(trackingMode=AnchorComponent.TrackingMode.ONCE))
            }
            placement=placement.copy(side=0f,lift=0f,nearer=0f)
        }else{
            val eye=pose.position
            val forward=pose.rotation.rotateVector(Vector3(0f,0f,-1f))
            placement=placement.recentered(eye.x,eye.y,eye.z,forward.x,forward.z)
            if(initial==null){
                val now=android.os.SystemClock.uptimeMillis()
                val centered=aligned(placement)
                if(!settled(centered,now) && now-started<1500)return
                if(centered!=null)placement=centered
                initial=placement
                android.util.Log.i("StackTower","Table aligned between windows=${centered!=null}")
            }
            if(fallback)space.components.remove(AnchorComponent::class.java)
            fallback=false
            applied=null
        }
        applyPlacement()
    }
    fun shift(dx:Float,dy:Float,dz:Float){
        if(!placed)return
        placement=placement.shifted(dx,dy,dz)
        applyPlacement()
    }
    private fun applyPlacement(){
        val p=placement
        if(applied==p)return
        val transform=root.pose()
        val position=Vector3(p.worldX,p.worldY,p.worldZ)
        val rotation=Quat(UP,p.yaw)
        transform.position=if(fallback)position else space.convertPositionFrom(position,null)
        transform.quaternion=if(fallback)rotation else space.convertRotationFrom(rotation,null)
        applied=p
    }
    private val box=keep(MeshResource.createBox(Vector3(1f,1f,1f)))
    private val plane=keep(MeshResource.createPlane(1f,1f,.055f))
    private val disk=keep(MeshResource.createCylinder(1f,.5f))
    private fun solid(rgb:Int,alpha:Float=1f)=keep(UnlitMaterial.create(
        if(alpha==1f) BlendingMode.OPAQUE else BlendingMode.TRANSPARENT
    )).apply{
        setBaseColor(Color4.fromSRGBHex("#%06X".format(rgb)))
        if(alpha<1f)setOpacity(alpha)
    }
    private val assets=BlockAssets{keep(it)}
    private val shapes=mutableMapOf<Geometry,List<ShapeResource>>()
    private fun shapesFor(b:Pane)=shapes.getOrPut(b.geometry){
        b.geometry.sections.map { s ->
            val boxShape=keep(ShapeResource.createBox(Vector3(s.w,s.h,s.d)))
            if(s.y==0f) boxShape else keep(boxShape.offsetByTranslation(Vector3(0f,s.y,0f)))
        }
    }
    private val friction=keep(PhysicsMaterialResource(.62f,.45f,.09f))
    private fun model(parent:Entity,material:UnlitMaterial,mesh:MeshResource=box)=Entity().apply{
        components.set(ModelComponent(mesh, material))
        parent.addChild(this)
    }
    private val gold=solid(0xFFDA85)
    private val navy=solid(0x15233C)
    private val pale=solid(0xD9FFF8)

    private val logo=keep(UnlitMaterial.create(BlendingMode.OPAQUE)).apply{
        val texture=keep(TextureResource.create(baseArtwork()))
        setBaseColor(Color4.WHITE)
        setBaseColorTextureParameter(MaterialTextureParameter(texture))
    }
    
    // The attachment containing controls remains a sibling of the turntable.
    private val turntable=Entity().also{root.addChild(it)}
    val audio=TowerAudio(turntable)
    private val foot=model(turntable,navy,disk).apply{size(.75f,.054f,.75f);at(0f,-.044f,0f)}
    private val rim=model(turntable,gold,disk).apply{size(.735f,.009f,.735f);at(0f,-.013f,0f)}
    private val pad=model(turntable,solid(0x253C58),disk).apply{size(.715f,.016f,.715f);at(0f,-.006f,0f)}
    private val tick=model(turntable,pale).apply{size(.04f,.004f,.026f);at(0f,.004f,.332f)}
    private var renderedYaw=Float.NaN
    private var rimLit=false

    private inner class Slab {
        val group=Entity().also{turntable.addChild(it)}
        private var pane=Pane()
        private val block=BlockModel(group,assets)
        private val plinth=model(group,navy)
        private val baseLip=model(group,gold)
        private val nameplate=model(group,logo,plane)
        private var styled=false
        private var colliding=false
        private var falling=false

        fun style(b:Pane){
            if(styled && pane.face==b.face && pane.turns==b.turns && pane.base==b.base) return
            styled=true
            pane=b
            nameplate.enabled=b.base
            plinth.enabled=b.base
            baseLip.enabled=b.base
            block.root.enabled=!b.base
            if(b.base){
                plinth.size(b.top.w,b.height-.005f,b.top.d)
                plinth.at(0f,-.0025f,0f)
                baseLip.size(b.top.w,.005f,b.top.d)
                baseLip.at(0f,b.height/2-.0025f,0f)
                nameplate.at(0f,-.0025f,b.top.d/2+.001f)
                nameplate.size(b.top.w-.004f,b.height-.009f,1f)
            }else block.style(b)
        }

        fun collide(){
            if(colliding)return
            group.components.set(CollisionComponent(shapesFor(pane),friction))
            colliding=true
        }

        fun release(b:Balance,height:Float){
            collide()
            val geometry=pane.geometry
            val inertia=geometry.inertia
            group.components.set(RigidBodyComponent().apply{
                massProperties=MassProperties(mass=geometry.mass,
                    centerOfMass=Vector3(0f,geometry.centerY,0f),
                    inertia=Vector3(inertia.x,inertia.y,inertia.z))
                rigidBodyMode=RigidBodyMode.DYNAMIC
                isAffectedByGravity=true
                angularDamping=.12f
            })
            val local=Vector3(b.normal.x,0f,b.normal.z)
            val axis=turntable.convertRotationTo(Quat.identity(),null).rotateVector(local)
            // Begin tipping around the failed edge. Contacts and gravity drive the rest.
            val speed=if(b.contact) (.45f+(-b.margin)*6f).coerceAtMost(1.3f) else 0f
            group.components.set(PhysicsVelocityComponent().apply{
                linearVelocity=Vector3(axis.x*speed*(height+geometry.centerY),-.16f,axis.z*speed*(height+geometry.centerY))
                angularVelocity=Vector3(axis.z*speed,0f,-axis.x*speed)
            })
            falling=true
        }

        fun reset(){
            if(falling){
                group.components.remove(PhysicsVelocityComponent::class.java)
                group.components.remove(RigidBodyComponent::class.java)
                falling=false
            }
            if(colliding){
                group.components.remove(CollisionComponent::class.java)
                colliding=false
            }
            group.pose().quaternion=Quat.identity()
        }
    }

    private val layers=List(10){Slab()}
    private val mover=Slab()
    private var drawn:StackGame?=null
    private var lastCount=-1
    private var prevPhase:Phase?=null
    private var released=false
    private var measured=false

    fun draw(g:StackGame) {
        if(!placed)recenter()
        if(renderedYaw!=g.yaw){
            renderedYaw=g.yaw
            turntable.pose().quaternion=Quat(UP,g.yaw*PI.toFloat()/180f)
        }
        if (drawn===g && lastCount==g.count && prevPhase==g.phase && (g.phase==Phase.END || g.paused)) return
        val first=if(g.challenge!=null) 0 else (g.tower.size-9).coerceAtLeast(0)
        val visible=g.count-first
        val origin=g.heightBelow(first)
        val surface=g.surfaceHeight-origin
        val land=g.phase==Phase.LAND
        val anim=(g.elapsed/.16f).coerceIn(0f,1f)
        val change=drawn!==g || lastCount!=g.count || prevPhase!=g.phase
        if(change){
            if(drawn!==g || (prevPhase==Phase.END && g.phase==Phase.FALL)){
                layers.forEach{it.reset()}
                mover.reset()
                released=false
                measured=false
            }
            drawn=g;lastCount=g.count;prevPhase=g.phase
            if(g.phase==Phase.END && g.failedBox!=null){
                layers.forEachIndexed{i,s -> if(first+i>=g.balance.layer)s.group.enabled=false }
                mover.group.enabled=false
                return
            }
            layers.forEachIndexed { i,s ->
                val index=first+i
                val b=g.tower.getOrNull(index)
                s.group.enabled=b!=null
                if(b!=null){
                    s.style(b)
                    s.group.at(b.x,g.layerCenter(index)-origin,b.z)
                }
            }
            mover.group.enabled=!land && g.phase!=Phase.END
            if(g.phase==Phase.FALL)mover.style(checkNotNull(g.failedBox))
        }
        // Keep success feedback away from the load-bearing faces.
        val highlight=g.cleared || (land && anim<1f && g.combo>0)
        if(rimLit!=highlight){
            rimLit=highlight
            rim.components.set(ModelComponent(disk,if(highlight)pale else gold))
        }
        if(land) {
            layers[visible].group.at(g.top.x,surface-g.top.height/2+HOVER*(1-anim*anim),g.top.z)
        }
        if(g.phase==Phase.MOVE || g.phase==Phase.LOAD){
            val b=g.moving
            mover.style(b)
            mover.group.at(b.x,surface+b.height/2+HOVER,b.z)
        }
        if(g.phase==Phase.FALL && released && !measured && g.elapsed>.73f) {
            val pose=mover.group.pose()
            android.util.Log.i("StackTower","fall at joint ${g.balance.layer}, incoming position=${pose.position}, rotation=${pose.quaternion}")
            measured=true
        }
        if(g.phase==Phase.FALL && !released){
            val b=checkNotNull(g.failedBox)
            mover.group.at(b.x,surface+b.height/2+HOVER*(1-anim*anim),b.z)
            if(anim>=1f){
                val fault=g.balance.layer
                layers.forEachIndexed {i,s ->
                    val index=i+first
                    if(index<=g.count){
                        if(index<fault)s.collide()
                        else s.release(g.balance,g.layerCenter(index)-g.heightBelow(fault))
                    }
                }
                mover.release(g.balance,g.surfaceHeight+b.height/2-g.heightBelow(fault))
                released=true
            }
        }
    }
    override fun close(){
        audio.close()
        headset.stop()
        space.destroy()
        resources.asReversed().forEach{it.close()}
        resources.clear()
    }
}
