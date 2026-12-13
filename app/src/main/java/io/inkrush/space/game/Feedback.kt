package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*

fun balance(source: V,eye: V,yaw: Float): Float {
    val dx = source.x-eye.x
    val dz = source.z-eye.z
    return .74f*(dx*cos(yaw)-dz*sin(yaw))/max(.1f,hypot(dx,dz))
}

class Flight(val shot: Shot) {
    var age = 0f
    var arrived = 0
    fun arrival(i: Int) = if (shot.laser) .032f else if (shot.ink==Ink.VOLT) .066f+.056f*i else .096f
}

class Feedback {
    val flights = mutableListOf<Flight>()
    val impacts = mutableListOf<Hit>()
    var parry: Shot? = null
        private set

    fun waiting(foe: Foe): Boolean {
        for (fx in flights) for (i in fx.arrived until fx.shot.hits.size) {
            if (fx.shot.hits[i].foe===foe) return true
        }
        return false
    }

    fun update(dt: Float, fired: Shot?) {
        impacts.clear()
        parry = null
        for (fx in flights) {
            val last = fx.age
            fx.age += dt
            val hits = fx.shot.hits
            if (fx.shot.parried && last<fx.arrival(0) && fx.age>=fx.arrival(0)) parry = fx.shot
            while (fx.arrived<hits.size && fx.age>=fx.arrival(fx.arrived)) impacts += hits[fx.arrived++]
        }
        flights.removeAll { it.age>=.34f }
        if (fired!=null) flights += Flight(fired)
    }
}
