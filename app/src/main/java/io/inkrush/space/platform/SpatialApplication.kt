package io.inkrush.space.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import io.inkrush.space.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
