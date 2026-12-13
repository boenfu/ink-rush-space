package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*

const val STAIN_DURATION=1.4f
class Stain(val color: Int,val direction: V,val heavy: Boolean,var age: Float=0f)

// Only one bubble can threaten the player at a time. The attacker can be
// popped during the wind-up. After launch its bubble travels independently.
class Attack {
    var stain: Stain?=null
        private set
    var charging: Foe? = null
        private set
    var orb: V? = null
        private set
    var clock = 0f
        private set
    var shield = 3
        private set
    var damage = 0
        private set
    var impact: V? = null
        private set
    var color = 0xffffff
        private set
    var launchedAt: V? = null
        private set
    private var delay = 3f
    private var turn = 0
    private var power = 1
    private var recover = 0f
    private var origin = V.ZERO
    private var destination = V.ZERO
    private var aim = V.ZERO
    private var duration = 1f

    fun tick(dt: Float, foes: List<Foe>,eye: V) {
        stain?.let {
            it.age+=dt
            if(it.age>=STAIN_DURATION) stain=null
        }
        damage = 0
        impact = null
        launchedAt = null
        if (shield<3) {
            recover -= dt
            if (recover<=0f) shield = 3
        }
        clock += dt
        val from = charging
        if (from!=null) {
            if (from.hp==0) {
                charging = null
                delay = 1.25f
            } else if (clock>=.75f) {
                origin = from.at+(eye-from.at).normalize()*from.radius
                aim = eye
                destination = eye+(origin-eye).normalize()*1.8f
                duration = if (power==2) .93f else 1.18f
                orb = origin
                charging = null
                clock = 0f
                launchedAt = origin
            }
        } else if (orb!=null) {
            val t = (clock/duration).coerceAtMost(1f)
            val arc = sin(t*3.14159f)
            orb = origin+(destination-origin)*t+V(arc*(if(turn%2==0) .32f else -.32f),arc*.34f,0f)
            if (t>=1f) {
                impact = destination
                orb = null
                if ((eye-aim).length()<.36f) {
                    damage = min(shield,power)
                    if (damage>0) stain=Stain(color,(origin-eye).normalize(),power==2)
                    shield -= damage
                    recover = if(shield==0) 2.25f else 5.7f
                }
                delay = 2.25f
            }
        } else {
            delay -= dt
            if (delay>0f) return
            var best: Foe? = null
            for (k in foes.indices) {
                val f = foes[(turn+k)%foes.size]
                if(f.hp<=0 || f.age<1.15f || abs(f.at.x-eye.x) > .61f*(eye.z-f.at.z)) continue
                if(best==null) best = f
                if(f.kind.elite && turn%2==1) {
                    best = f
                    break
                }
            }
            if (best==null) return
            turn++
            charging = best
            power = if(best.kind.elite) 2 else 1
            color = best.kind.pigment
            clock = 0f
        }
    }

    fun targeted(ray: Ray): Boolean {
        val delta = (orb ?: return false)-ray.origin
        val d = V.dot(delta,ray.direction)
        return d>0f && (delta-ray.direction*d).length()<.19f+.041f*d
    }

    fun intercept() {
        orb = null
        delay = 1.8f
    }
}
