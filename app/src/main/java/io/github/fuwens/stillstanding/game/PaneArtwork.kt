package io.github.fuwens.stillstanding.game

import android.graphics.*
import io.github.fuwens.stillstanding.domain.model.Face

internal fun shade(face:Face,k:Float):Int {
    val rgb=face.tint
    fun channel(v:Int)=(if(k<0) v*(1+k) else v+(255-v)*k).toInt()
    return Color.rgb(channel(Color.red(rgb)),channel(Color.green(rgb)),channel(Color.blue(rgb)))
}

/** A single satin finish across each solid section, with no grid seams. */
fun artwork(face:Face,side:Boolean=false,marked:Boolean=false):Bitmap {
    val bitmap=Bitmap.createBitmap(512,128,Bitmap.Config.ARGB_8888)
    val c=Canvas(bitmap)
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    val tone=if(side) -.21f else 0f
    p.shader=LinearGradient(0f,0f,0f,128f,
        intArrayOf(shade(face,.40f+tone),shade(face,.10f+tone),shade(face,tone),
            shade(face,-.09f+tone),shade(face,-.36f+tone)),
        floatArrayOf(0f,.08f,.36f,.88f,1f),Shader.TileMode.CLAMP)
    c.drawPaint(p)
    p.shader=LinearGradient(0f,0f,512f,75f,
        intArrayOf(0x29ffffff,0x02ffffff,0x1bffffff,0x00ffffff,0x14132044),
        floatArrayOf(0f,.34f,.48f,.67f,1f),Shader.TileMode.CLAMP)
    c.drawPaint(p)
    if(marked){
        // Paint the three window dots into the face instead of overlaying a quad.
        val band=face.geometry.sections.maxBy{it.h}
        val sx=bitmap.width/band.w
        val sy=bitmap.height/band.h
        p.shader=null
        for(i in 0..2){
            val x=(.034f+.021f*i)*sx
            val y=bitmap.height*.44f
            val rx=.0054f*sx
            val ry=.0054f*sy
            p.color=0x48132943
            c.drawOval(x-rx,y-ry+.002f*sy,x+rx,y+ry+.002f*sy,p)
            p.color=0xf2ffffff.toInt()
            c.drawOval(x-rx,y-ry,x+rx,y+ry,p)
        }
    }
    return bitmap
}

fun baseArtwork():Bitmap {
    val bitmap=Bitmap.createBitmap(960,240,Bitmap.Config.ARGB_8888)
    val c=Canvas(bitmap)
    c.drawColor(0xff15233c.toInt())
    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=0xffffda85.toInt()
        textAlign=Paint.Align.CENTER
        textSize=60f
        typeface=Typeface.DEFAULT_BOLD
    }
    c.drawText("STILL STANDING",480f,145f,p)
    c.drawRoundRect(20f,210f,940f,219f,5f,5f,p)
    return bitmap
}
