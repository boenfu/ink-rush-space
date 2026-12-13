package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*
import kotlin.random.Random

const val SEA = -2.03f
const val BURST_AT = .12f

// Integrate in place. A splash may keep a hundred moving particles alive.
class Drop(p: V,v: V,val radius: Float,val rgb: Int,val foam: Boolean) {
    var x=p.x
        private set
    var y=p.y
        private set
    var z=p.z
        private set
    val vx=v.x
    var vy=v.y
        private set
    val vz=v.z

    fun advance(dt: Float) {
        vy -= dt*9.81f
        x += vx*dt
        y += vy*dt
        z += vz*dt
    }
}

private const val WAVE_STEPS=256
private val profile=FloatArray(5*WAVE_STEPS+2) {
    val q=it.toFloat()/WAVE_STEPS-1f
    cos(q*1.95f)/(1f+q*q)
}

class Burst(val p: V, val size: Float, val rgb: Int, var age: Float = 0f)
class Splash(val p: V, val rgb: Int, val power: Float) {
    var age = 0f
    val front get() = age*3.2f
    val radius get() = (.23f + sqrt(age)*.87f)*power
    val strength get() = power * (1f - age/3.6f)
    fun height(distance: Float): Float {
        val q = (front-distance)*3.6f
        if (q < -1f || q > 4f || age>1.62f) return 0f
        val u=(q+1f)*WAVE_STEPS
        val i=u.toInt()
        val shape=profile[i]+(profile[i+1]-profile[i])*(u-i)
        return .138f*power*(1f-age/1.62f)*shape
    }
}

class Tide {
    val bursts = mutableListOf<Burst>()
    val drops = mutableListOf<Drop>()
    val splashes = mutableListOf<Splash>()
    var clock = 0f
        private set
    var landing: V? = null
        private set
    private val random = Random(287)

    fun burst(at: V, rgb: Int, radius: Float) {
        if (bursts.size<24) bursts += Burst(at,radius,rgb)
    }

    fun splash(at: V, rgb: Int, power: Float) {
        if (splashes.size>=22) splashes.removeAt(0)
        splashes += Splash(V(at.x,SEA,at.z),rgb,power)
    }

    fun spray(p: V, rgb: Int, power: Float) {
        splash(p,rgb,power)
        for (i in 0..11) {
            val a = 6.283f*i/12
            val v = V(sin(a)*1.4f,1.6f+random.nextFloat()*2.3f,cos(a)*1.4f)*power
            add(Drop(V(p.x,SEA,p.z),v,.066f*power,if(i%3==0) 0xfff4da else rgb,true))
        }
    }

    private fun add(drop: Drop) {
        if (drops.size<100) drops += drop
    }

    fun wake(x: Float, z: Float): Float {
        var y = 0f
        for (s in splashes) {
            if (s.age<1.62f) y += s.height(hypot(x-s.p.x,z-s.p.z))
        }
        return y.coerceIn(-.17f,.25f)
    }

    fun swell(x: Float,z: Float) = .051f*sin(1.83f*x+2.19f*z+clock*2.7f)+
        .024f*sin(2.3f*x-3.24f*z-clock*1.73f)

    fun tick(dt: Float) {
        landing = null
        clock += dt
        splashes.forEach { it.age += dt }
        splashes.removeAll { it.age>=3.6f }
        for (burst in bursts) {
            val prev = burst.age
            burst.age += dt
            if (prev<BURST_AT && burst.age>=BURST_AT) {
                repeat(15) { i ->
                    val angle = 2.4f*i
                    val v = V(sin(angle),random.nextFloat()*1.95f-.63f,cos(angle))
                    val r = burst.size*(.11f+.28f*random.nextFloat())
                    add(Drop(burst.p,v*(.68f+random.nextFloat()*1.87f),r,burst.rgb,false))
                }
            }
        }
        bursts.removeAll { it.age>.61f }
        for (i in drops.lastIndex downTo 0) {
            val d = drops[i]
            d.advance(dt)
            if (d.vy<0 && d.y<=SEA+swell(d.x,d.z)) {
                drops.removeAt(i)
                if (!d.foam) {
                    val at=V(d.x,d.y,d.z)
                    landing = at
                    val power = (d.radius*7f).coerceIn(.28f,1.15f)
                    splash(at,d.rgb,power)
                    for (s in -1..1 step 2) {
                        val v = V(s*1.35f,1.9f+random.nextFloat(),s*.98f)*power
                        add(Drop(at+V.UP*.052f,v,d.radius*.32f,if(s==1) 0xc9eeff else d.rgb,true))
                    }
                }
            }
        }
    }
}
