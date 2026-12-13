package io.inkrush.space.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.SkeletonPoseComponent
import com.pico.spatial.core.ecs.animation.AnimationPlayConfig
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.art.place
import io.inkrush.space.game.Hit
import kotlin.math.*

class Actor(val model: Entity, private val index: Int) {
    private val skeleton = model.findSkeletonRootEntity(true).first()
    private val clips = skeleton.getAnimationResources().associateBy { it.getName() }
    private val reaction = clips.getValue("Impact").repeat(0)
    private val spit = clips.getValue("Spit").repeat(0)
    private var attacking = 0f
    private var recoil = 0f
    private val pose = SkeletonPoseComponent()
    private var visible = false
    private var hurt = 0f
    private var bursting = false
    private val eyes: List<Pair<String,V>>
    private var focus = V.ZERO

    init {
        val skin = model.findSkinnedMeshEntity(true).first()
        skin.components.set(pose)
        eyes = pose.getJointNames().filter { it.startsWith("Eye") }.map {
            it to checkNotNull(pose.getJointTransform(it)).position
        }
        model.enabled = false
    }

    private fun hover() {
        val playback = skeleton.playAnimation(clips.getValue("Hover"), AnimationPlayConfig(.08f))
        playback.setTime(index*.637f % 2.9f)
        playback.setSpeed(.93f+.057f*(index%5))
    }

    fun update(dt: Float, alive: Boolean, at: V, radius: Float, yaw: Float, roll: Float,
               hit: Hit? = null, attention: V? = null, charging: Boolean=false) {
        val show = alive || hit!=null || (bursting && hurt>.166f)
        if (visible != show) {
            model.enabled = show
            visible = show
            if (!show) {
                skeleton.stopAllAnimations()
                attacking = 0f
                hurt = 0f
                bursting = false
            } else hover()
        }
        if (!visible) return
        if (charging && attacking<=0f && hit?.popped!=true) {
            attacking = 1f
            skeleton.playAnimation(spit,AnimationPlayConfig(.045f))
        }
        if (hit!=null) {
            recoil = .117f
            if (hit.popped) {
                attacking = 0f
                hurt = .375f
                bursting = true
                skeleton.playAnimation(reaction,AnimationPlayConfig(.025f))
            }
        }
        if (attacking>0f) {
            attacking -= dt
            if (attacking<=0f && alive) hover()
        }
        val pop = if (bursting) ((hurt-.166f)/.089f).coerceIn(.01f,1f) else 1f
        hurt -= dt
        recoil = max(0f,recoil-dt)
        val kick = sin(recoil*26.85f)
        model.place(at+V.BACK*(kick*.078f),radius*pop*(1f-.09f*kick),yaw,roll+kick*5.6f)
        val look = if (attention == null) V.ZERO else
            V((attention.x*2.5f).coerceIn(-1f,1f),((attention.y+.12f)*3f).coerceIn(-1f,1f),0f)*.062f
        focus += (look-focus)*(1f-exp(-dt*12f))
    }

    fun afterAnimation() {
        if (!visible) return
        if (focus.length()>.001f) for ((name,p) in eyes) pose.setJointPosition(name,p+focus)
    }
}
