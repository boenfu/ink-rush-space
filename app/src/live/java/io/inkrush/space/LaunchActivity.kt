package io.inkrush.space.platform

import android.content.pm.PackageManager
import android.os.Bundle
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

private val tracking = listOf("com.picovr.permission.HAND_TRACKING","com.picovr.permission.EYE_TRACKING")

class LaunchActivity : SpatialLaunchActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val missing=tracking.filter { checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED }
        if (savedInstanceState==null && missing.isNotEmpty()) requestPermissions(missing.toTypedArray(),1)
    }
}
