package io.inkrush.space.content

import android.util.Log
import com.pico.spatial.core.ecs.event.AnimationEvents
import com.pico.spatial.core.math.Vector3
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.event.SceneEvents
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.foundation.content.SpatialView
import io.inkrush.space.StageInput
import io.inkrush.space.game.Ray
import io.inkrush.space.BuildConfig
import io.inkrush.space.art.*

@Composable
fun HomeStage() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val head = remember { HMDTrackingProvider() }
    val root = remember { Entity() }
    val anchor = remember { root.child().apply { enabled = false } }
    val scene = remember { Arena(anchor, context) }
    LaunchedEffect(scene) { scene.populate() }
    val hands = remember { StageInput(anchor) }
    var subscription by remember { mutableStateOf<Cancellable?>(null) }

    var poses by remember { mutableStateOf<Cancellable?>(null) }
    DisposableEffect(Unit) {
        head.start()
        hands.start()
        val observer = LifecycleEventObserver { _,event ->
            when(event) {
                Lifecycle.Event.ON_PAUSE -> {
                    scene.suspendTimings()
                    scene.sound.pause()
                }
                Lifecycle.Event.ON_RESUME -> scene.sound.resume()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            subscription?.cancel()
            poses?.cancel()
            head.stop()
            hands.stop()
            scene.close()
            root.destroy()
        }
    }

    SpatialView { content, _ ->
        content.addEntity(root)
        poses = content.subscribe(AnimationEvents.PostSystemUpdate::class.java) { scene.afterAnimation() }
        subscription = content.subscribe(SceneEvents.Update::class.java) { frame ->
            if (!scene.ready || head.state != DataProvider.State.STARTED) return@subscribe
            val pose = head.latestData.hmdPose
            if (!anchor.selfEnabled) {
                if (pose.position == Vector3.ZERO) return@subscribe
                val origin = root.convertPositionFrom(pose.position,null)
                val yaw = root.convertRotationFrom(pose.rotation,null).toEulerAngles().yaw
                anchor.transform.setPosition(origin).setEulerAngles(EulerAngles(yaw=yaw))
                anchor.enabled = true
                Log.i("InkRush","Stage ready")
                return@subscribe
            }
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@subscribe
            // Reproduce every input and hit across benchmark runs, but measure real wall time.
            val dt = if (BuildConfig.BENCH) 1f/60f else frame.deltaTime.coerceIn(0f,.1f)
            val eye = anchor.convertPositionFrom(pose.position,null)
            val facing=anchor.convertRotationFrom(pose.rotation,null)
            val start = System.nanoTime()
            if (BuildConfig.BENCH) PaintMesh.sent=0
            val input=hands.sample(dt,scene.game,scene.grip)
            val gaze=if (scene.inMenu) hands.gaze(Ray(eye,facing.rotateVector(Vector3.BACK)),dt) else null
            scene.frame(dt,input,eye,facing,gaze,hands.headPointer)
            scene.noteFrame(start,((System.nanoTime()-start)/1000).toInt())
        }
    }
}
