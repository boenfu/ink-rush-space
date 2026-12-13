package io.inkrush.space

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3 as V
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.eye.EyeTrackingProvider
import com.pico.spatial.tracking.hand.HandAim
import com.pico.spatial.tracking.hand.HandJoint.Index
import com.pico.spatial.tracking.hand.HandPose
import com.pico.spatial.tracking.hand.HandTrackingProvider
import io.inkrush.space.game.*

class StageInput(private val arena: Entity) {
    private val tracking = HandTrackingProvider()
    private val eyes=EyeTrackingProvider()
    private var stamp=0L
    private var stale=0f
    val headPointer get() = eyes.supportState==DataProvider.SupportState.WITHOUT_PERMISSION ||
        eyes.supportState==DataProvider.SupportState.DEVICE_NOT_SUPPORTED
    fun start() { tracking.start(); eyes.start() }
    fun stop() { eyes.stop(); tracking.stop() }

    fun gaze(head: Ray,dt: Float): Ray? {
        if (headPointer) return head
        if (eyes.state!=DataProvider.State.STARTED) return null
        val data=eyes.latestData
        stale=if (data.timestamp==stamp) stale+dt else 0f
        stamp=data.timestamp
        if (stamp<=0 || stale>.10f) return null
        val pose=data.eyePose
        return Ray(arena.convertPositionFrom(pose.position,null),
            arena.convertRotationFrom(pose.rotation,null).rotateVector(V.BACK))
    }

    private fun HandPose.tip(): Tip {
        val thumb = this[Index.THUMB_TIP].position
        val index = this[Index.INDEX_TIP].position
        return Tip(arena.convertPositionFrom((thumb+index)*.5f,null), (thumb-index).length())
    }

    private fun HandPose.fist(): V? {
        val palm=this[Index.PALM].position
        if (!isFist(this[Index.WRIST].position,this[Index.MIDDLE_PROXIMAL].position,palm,
                this[Index.INDEX_TIP].position,this[Index.MIDDLE_TIP].position,
                this[Index.RING_TIP].position,this[Index.LITTLE_TIP].position)) return null
        return arena.convertPositionFrom(palm,null)
    }

    private fun HandAim?.direction(): V? {
        if (this==null || !isReady) return null
        return arena.convertRotationFrom(aimPose.rotation,null).rotateVector(V.BACK)
    }

    fun sample(dt: Float, game: Round, grip: Grip): HandsFrame {
        if (tracking.state != DataProvider.State.STARTED) {
            return HandsFrame(null,null,null,tracking.supportState == DataProvider.SupportState.WITHOUT_PERMISSION)
        }
        val data = tracking.latestData
        return grip.frame(data.left?.tip(),data.right?.tip(),
            if (grip==Grip.LEFT) data.leftAim.direction() else null,
            if (grip==Grip.RIGHT) data.rightAim.direction() else null,
            if (game.laser.ready || game.laser.active) claspCenter(data.left?.fist(),data.right?.fist()) else null)
    }
}
