package io.github.fuwens.stillstanding.content

import android.content.SharedPreferences
import io.github.fuwens.stillstanding.domain.model.Challenges

/** Only first-clear attempts are saved. Replaying a completed level cannot overwrite the result. */
data class Progress(
    val resumeId:Int=1,
    val attempts:Map<Int,Int> = emptyMap(),
    val cleared:Set<Int> = emptySet()
) {
    val completed get()=cleared.count{it in 1..6}
    val resume get()=Challenges.find(resumeId) ?: Challenges.all.first()
    fun begin(id:Int)=copy(resumeId=id, attempts=if(id in cleared)attempts
        else attempts+(id to ((attempts[id]?:0)+1)))
    fun complete(id:Int):Progress {
        val done=cleared+id
        val next=Challenges.all.firstOrNull{it.id>id && it.id !in done}
            ?: Challenges.all.firstOrNull{it.id !in done}
        return copy(resumeId=next?.id?:id,cleared=done)
    }
    fun save(prefs:SharedPreferences){
        val editor=prefs.edit().putInt("resume",resumeId)
        for((id,count) in attempts)editor.putInt("tries$id",count)
        editor.putStringSet("done",cleared.map{it.toString()}.toSet()).apply()
    }
    companion object {
        fun read(prefs:SharedPreferences):Progress {
            val ids=Challenges.all.map{it.id}
            val tries=ids.associateWith{prefs.getInt("tries$it",0)}.filterValues{it>0}
            val done=prefs.getStringSet("done",emptySet()).orEmpty()
            return Progress(prefs.getInt("resume",1),tries,ids.filter{it.toString() in done}.toSet())
        }
    }
}
