package com.example.myspatial.ui.score

import com.example.myspatial.domain.model.Challenge

data class ScoreUiState(
    val points:Int, val count:Int, val best:Int, val paused:Boolean,
    val demo:Boolean, val end:Boolean, val falling:Boolean, val message:String, val silent:Boolean,
    val level:Challenge?,val progress:String,val action:String,val clear:Boolean,val failed:Boolean
)
sealed interface ScoreEvent {
    data object PauseOrRestart:ScoreEvent
    data object Exit:ScoreEvent
    data object Mute:ScoreEvent
}
