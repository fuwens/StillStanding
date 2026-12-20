package io.github.fuwens.stillstanding.game

import io.github.fuwens.stillstanding.domain.model.Face
import io.github.fuwens.stillstanding.domain.model.Pane
import io.github.fuwens.stillstanding.domain.model.Section
import com.pico.spatial.core.ecs.resource.BoxOption
import com.pico.spatial.core.ecs.resource.PrimitiveBoxTopology
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MaterialTextureParameter
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import java.io.Closeable

/** Cached per scene. A preview never reuses an Entity or a material from the stage. */
internal class BlockAssets(private val keep:(Resource)->Unit) {
    private fun material(image:android.graphics.Bitmap):UnlitMaterial{
        val texture=TextureResource.create(image).also(keep)
        return UnlitMaterial.create(BlendingMode.OPAQUE).also(keep).apply {
            setBaseColor(Color4.WHITE)
            setBaseColorTextureParameter(MaterialTextureParameter(texture))
        }
    }
    private fun solid(rgb:Int)=UnlitMaterial.create(BlendingMode.OPAQUE).also(keep).apply{
        setBaseColor(Color4.fromSRGBHex("#%06X".format(rgb and 0xffffff)))
    }
    inner class Finish(face:Face){
        val front=material(artwork(face))
        val marked=material(artwork(face,marked=true))
        val side=material(artwork(face,true))
        val light=solid(shade(face,.39f))
        val dark=solid(shade(face,-.43f))
    }
    private val finishes=mutableMapOf<Face,Finish>()
    private val shapes=mutableMapOf<Section,MeshResource>()
    fun finish(face:Face)=finishes.getOrPut(face){Finish(face)}
    fun mesh(s:Section)=shapes.getOrPut(s){
        MeshResource.createBox(BoxOption(Vector3(s.w,s.h,s.d))
            .setTopology(PrimitiveBoxTopology.STANDARD).setSplitFaces(true).setCornerRadius(minOf(.009f,s.h*.4f))).also(keep)
    }
}

private fun Entity.transform()=components[TransformComponent::class.java]!!

/** A single rounded mesh per section. No second skin at the top, bottom or sides. */
internal class BlockModel(parent:Entity,private val assets:BlockAssets) {
    val root=Entity().also{parent.addChild(it)}
    private val bodies=List(2){Entity().also{root.addChild(it)}}
    fun style(piece:Pane){
        val finish=assets.finish(piece.face)
        root.transform().quaternion=Quat(Vector3(0f,1f,0f),piece.turns*Math.PI.toFloat()/2)
        val parts=piece.face.geometry.sections
        val marked=parts.maxBy{it.h}
        for((i,node) in bodies.withIndex()){
            node.enabled=i<parts.size
            val section=parts.getOrNull(i) ?: continue
            val front=if(section==marked) finish.marked else finish.front
            // STANDARD split-face order is +X, -X, +Y, -Y, +Z, -Z.
            val mats=arrayOf<Material>(finish.side,finish.side,finish.light,finish.dark,front,finish.front)
            node.components.set(ModelComponent(assets.mesh(section),mats))
            node.transform().position=Vector3(0f,section.y,0f)
        }
    }
}

/** Fixed view low enough to show the foot under a wider upper section. */
internal class PreviewScene(piece:Pane,extent:Float,showcase:Boolean=false):Closeable {
    val root=Entity()
    private val assets=mutableListOf<Resource>()
    private fun own(asset:Resource){asset.toGlobal();assets+=asset}
    init {
        val library=BlockAssets(::own)
        if(showcase){
            val faces=listOf(Face.BOX,Face.PEDESTAL,Face.PLATFORM,Face.BEAM)
            val gap=.049f
            var y=-(faces.sumOf{it.geometry.height.toDouble()}.toFloat()+gap*faces.lastIndex)/2
            faces.forEach{face ->
                val block=BlockModel(root,library)
                block.style(Pane(face=face))
                block.root.transform().position=Vector3(0f,y+face.geometry.height/2,0f)
                y+=face.geometry.height+gap
            }
        }else BlockModel(root,library).style(piece)
        root.transform().apply{
            if(showcase) position=Vector3(-extent*.46f,0f,0f)
            scaleBy(extent/.46f)
            quaternion=Quat(Vector3(1f,0f,0f),.29f)*Quat(Vector3(0f,1f,0f),.52f)
        }
    }
    override fun close(){
        root.destroy()
        assets.asReversed().forEach{it.close()}
        assets.clear()
    }
}
