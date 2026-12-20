package io.github.fuwens.stillstanding.ui.score

import android.app.Application
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import io.github.fuwens.stillstanding.content.*
import io.github.fuwens.stillstanding.domain.model.Phase

class ScoreViewModel(app:Application):AndroidViewModel(app) {
    fun current():ScoreUiState {
        Match.frame
        val g=Match.game
        return ScoreUiState(g.points,g.count,Match.best,g.paused,g.demo,
            g.phase==Phase.END,g.phase==Phase.FALL,if(g.challenge!=null || g.demo || g.paused)g.instruction else g.message,Match.silent,
            g.challenge,g.progressText,g.primaryText,g.cleared,g.failedBox!=null)
    }
    val scores=snapshotFlow{current()}
    fun dispatch(event:ScoreEvent) {
        when(event){
            ScoreEvent.PauseOrRestart -> if(Match.game.phase==Phase.END) Match.primary() else Match.toggle()
            ScoreEvent.Exit -> Match.leave()
            ScoreEvent.Mute -> Match.mute(getApplication())
        }
    }
}
