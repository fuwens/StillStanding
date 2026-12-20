package io.github.fuwens.stillstanding.platform

import android.app.Application
import android.content.ComponentCallbacks2
import com.pico.spatial.ui.foundation.dsl.launch
import io.github.fuwens.stillstanding.mainApp
import io.github.fuwens.stillstanding.content.Match

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Match.load(this)
        launch(::mainApp)
    }
    override fun onTrimMemory(level:Int) {
        super.onTrimMemory(level)
        // Switching between the three panels must not pause the stage.
        if(level==ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)Match.suspendPlay()
    }
}
