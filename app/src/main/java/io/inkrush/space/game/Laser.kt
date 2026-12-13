package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*

const val LASER_COST = 8
const val LASER_DURATION = 3f
const val FINALE_AT = 2.78f
const val FINALE_DAMAGE = 12
const val LASER_TAIL = .89f
const val CLASP_TIME = .24f

// Scale the curl threshold to the tracked hand. A thumb-index pinch alone
// leaves three fingers extended. Allow one uncertain fingertip per fist.
fun isFist(wrist: V,knuckle: V,palm: V,index: V,middle: V,ring: V,little: V): Boolean {
    val size=(knuckle-wrist).length()
    if (size<.045f) return false
    fun curled(tip: V) = if ((tip-palm).length()<size*.76f) 1 else 0
    return curled(index)+curled(middle)+curled(ring)+curled(little)>=3
}

fun claspCenter(left: V?,right: V?): V? =
    if(left!=null && right!=null && (left-right).length()<=.18f) (left+right)*.5f else null

class Laser {
    var points=0
        private set
    var pops=0
        private set
    private var spent=false
    val finaleDue get() = active && remaining<=LASER_DURATION-FINALE_AT && !spent

    fun score(shot: Shot) {
        if (shot.finale) spent=true
        if (shot.parried) points+=shot.parryPoints
        for (hit in shot.hits) {
            points+=hit.points
            if (hit.popped) pops++
        }
    }
    var energy=0
        private set
    var hold=0f
        private set
    var remaining=0f
        private set
    var tail=0f
        private set
    var ray=Ray(V.ZERO,V.BACK)
        private set
    val ready get() = energy==LASER_COST
    val active get() = remaining>0f

    fun charge() {
        if (!active && !ready) energy++
    }

    fun tick(dt: Float,center: V?,eye: V) {
        tail=if (active) LASER_TAIL else max(0f,tail-dt)
        remaining=max(0f,remaining-dt)
        if (center==null || center.z>eye.z-.12f || (!ready && !active)) {
            hold=0f
            return
        }
        val follow=if(active || hold>0f) 1f-exp(-dt*20f) else 1f
        val p=ray.origin+(center-ray.origin)*follow
        val d=p-eye
        ray=Ray(p,V(d.x,(d.y+.18f)*.66f,d.z).normalize())
        if (active) return
        hold+=dt
        if (hold>=CLASP_TIME) {
            energy=0
            hold=0f
            spent=false
            points=0
            pops=0
            remaining=LASER_DURATION
        }
    }

    fun covers(p: V,radius: Float): Boolean {
        val delta=p-ray.origin
        val depth=V.dot(delta,ray.direction)
        return depth in 0f..10f && (delta-ray.direction*depth).length()<=radius+.13f+.082f*depth
    }
}
