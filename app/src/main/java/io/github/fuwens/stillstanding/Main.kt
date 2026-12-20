package io.github.fuwens.stillstanding

import androidx.compose.ui.unit.dp
import io.github.fuwens.stillstanding.content.*
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.*

// The launcher reserves the central span. Both side windows align with its outer edges.
private val sideGap=0.dp
private val sideSize=WindowContainerSize(312.dp,432.dp)

fun mainApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer { PicoTheme { HomePage() } }
    Stage(id = GAME_STAGE) { PicoTheme { PlayStage() } }
    WindowContainer(id=SCORE,form=Form.Planar,
        placement={containers.firstOrNull{it.id==LAUNCHER}?.let{Placement.left(it, sideGap)} ?: Placement.none()},
        defaultSize=sideSize,
        enableMaterialBackground=false) { PicoTheme { SidePanel(SCORE) { io.github.fuwens.stillstanding.ui.score.ScoreScreen() } } }
    WindowContainer(id=PREVIEW,form=Form.Planar,
        placement={containers.firstOrNull{it.id==LAUNCHER}?.let{Placement.right(it, sideGap)} ?: Placement.none()},
        defaultSize=sideSize,
        enableMaterialBackground=false) { PicoTheme { SidePanel(PREVIEW) { PreviewPanel() } } }
}
