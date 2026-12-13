package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.game.*
import kotlin.math.*

fun beamForce(t: Float): Float {
    if (t<0f || t>=LASER_DURATION) return 0f
    val beat=.965f+.124f*cos(TAU*4.8f*t)
    return when {
        t<.055f -> .42f+1.62f*t/.055f
        t<.36f -> beat+(2.04f-beat)*((.36f-t)/.305f).pow(2)
        t<2.49f -> beat
        t<FINALE_AT -> 1f-.61f*(t-2.49f)/.29f
        t<2.83f -> .39f+1.72f*(t-FINALE_AT)/.05f
        else -> 2.11f*sqrt((3f-t)/.17f)
    }
}

// Soft light, ink streaks and pressure fronts in a single transparent draw.
// Keep the geometry away from the eyes and the viewpoint completely stable.
class Cannon(root: Entity) {
    private val layer=root.child().apply { enabled=false }
    private val glow=PaintMesh(layer,"Afterglow",4608,transparent=true,triangles=4608)
    private val blue=0x436cff
    private val pink=0xff5196
    private val sun=0xffc937
    private var side=V.RIGHT
    private var up=V.UP

    private fun dot(p: V,c: Int,a: Float): Int {
        val r=(c shr 16)/255f
        val g=(c shr 8 and 255)/255f
        val b=(c and 255)/255f
        return glow.vertex(p.x,p.y,p.z,r*r,g*g,b*b,a)
    }
    private fun axis(angle: Float) = side*cos(angle)+up*sin(angle)

    private fun shine(center: V,r: Float,c: Int,alpha: Float) {
        val k=dot(center,MILK,alpha)
        for(j in 0..32) {
            val n=axis(TAU*j/32)
            val i=dot(center+n*(r*.39f),c,alpha*.61f)
            dot(center+n*r,c,0f)
            if(j>0) {
                glow.triangle(k,i-2,i)
                glow.quad(i-2,i-1,i+1,i)
            }
        }
    }

    // A broken rim with a sharp leading edge and a fading wake.
    private fun shock(center: V,r: Float,w: Float,phase: Float,c: Int,alpha: Float) {
        for(j in 0..88) {
            val a=TAU*j/88
            val n=axis(a)
            val wave=sin(7*a+phase)*.53f+.47f*sin(11*a-phase)
            val radius=r*(1+.036f*wave)
            val i=dot(center+n*(radius-w*(1+.64f*wave)),blue,0f)
            dot(center+n*(radius-w*.17f),c,alpha*(.67f+.32f*wave))
            dot(center+n*radius,MILK,alpha)
            if(j>0) {
                glow.quad(i-3,i-2,i+1,i)
                glow.quad(i-2,i-1,i+2,i+1)
            }
        }
    }

    private fun spike(center: V,a: Float,start: Float,end: Float,width: Float,c: Int,alpha: Float) {
        val n=axis(a)
        val cross=axis(a+TAU*.25f)*width
        val joint=center+n*(start+.27f*(end-start))
        val i=dot(center+n*start,c,0f)
        dot(joint-cross,c,alpha*.69f)
        dot(joint,MILK,alpha)
        dot(joint+cross,c,alpha*.69f)
        dot(center+n*end,c,0f)
        glow.quad(i,i+1,i+2,i+3)
        glow.quad(i+2,i+1,i+4,i+3)
    }

    fun update(laser: Laser,fx: Feedback) {
        val enabled=laser.active || laser.hold>0f || laser.tail>0f
        if (layer.selfEnabled!=enabled) layer.enabled=enabled
        if(!enabled) return
        val (p,d)=laser.ray
        side=V.cross(d,V.UP).normalize()
        up=V.cross(side,d)
        val mouth=p+d*.219f-V.UP*.083f
        // A short twilight behind the actors separates their colors from the sky.
        val elapsed=LASER_DURATION-laser.remaining
        val shade=when {
            laser.hold>0f -> .32f*laser.hold/CLASP_TIME
            laser.active -> .12f+.2f*max(0f,1-elapsed*4f)+.19f*((elapsed-2.46f)/.3f).coerceIn(0f,1f)
            else -> max(0f,.31f-(LASER_TAIL-laser.tail)*.67f)
        }
        if(shade>0f) {
            val j=dot(V(-18f,-4f,-10.5f),0x201135,shade)
            dot(V(18f,-4f,-10.5f),0x201135,shade)
            dot(V(18f,17f,-10.5f),0x313776,shade)
            dot(V(-18f,17f,-10.5f),0x313776,shade)
            glow.quad(j,j+1,j+2,j+3)
        }
        if (laser.hold>0f) {
            val v=laser.hold/CLASP_TIME
            for(i in 0..27) {
                val a=i*2.4f-v*1.3f
                val r=.028f+.231f*(1f-v)
                spike(mouth,a,r*.21f,r*(1.3f+.52f*cos(i*79f)),.011f,if(i%3==0) pink else CYAN,.85f)
            }
            shine(mouth,.066f+.119f*v,CYAN,.96f)
            glow.submit()
            return
        }
        val t=if(laser.active) LASER_DURATION-laser.remaining else LASER_DURATION+LASER_TAIL-laser.tail
        val phase=if(t>=FINALE_AT) t-FINALE_AT else t
        val kick=max(0f,1f-phase/.58f)
        val force=beamForce(t)
        val focus=p+d*3.25f
        if (kick>0f) {
            val progress=sqrt(1f-kick)
            val wave=mouth+d*(.19f+progress*.74f)
            shock(wave,.13f+1.36f*progress,.145f,phase*13f,if(t>2.7f) pink else CYAN,kick)
            shock(wave,.10f+.9f*progress,.071f,phase*8f,sun,kick)
            for(j in 0..29) {
                val a=j*2.4f+phase*.39f
                val r=.08f+.38f*progress
                spike(wave,a,r*.81f,r*(2.2f+.87f*sin(23f*j)),.023f+.013f*sin(73f*j),if(j%3==0) sun else CYAN,kick)
            }
        }
        if (laser.active) {
            // Radial speed lines travel out from the current aim point.
            repeat(44) { j ->
                val a=2.4f*j+t*.07f
                val s=(j*.4047f+1.8f*t)%1f
                val r=1.2f+2.8f*s
                val color=when (j%5) { 0 -> pink; 1 -> sun; 2 -> MILK; else -> CYAN }
                spike(focus,a,r*(.71f-.36f*kick),r+1.22f,.009f+.034f*kick,color,
                    sin(s*TAU*.5f)*(.33f+.65f*kick))
            }
            val end=p+d*9.3f
            for(sign in listOf(-1,1)) for(j in 0..12) {
                val u=j/12f
                val center=mouth+(end-mouth)*u
                val x=side*(sign*(.138f+u*.357f)*force)
                val k=dot(center,MILK,.73f)
                dot(center+x*.5f,CYAN,.51f)
                dot(center+x,blue,0f)
                if(j>0) {
                    glow.quad(k-3,k-2,k+1,k)
                    glow.quad(k-2,k-1,k+2,k+1)
                }
            }
            shine(mouth-d*.038f,.194f*force,CYAN,.91f)
            shine(mouth-d*.055f,.092f*force,sun,.9f)
            for(j in 0..13) {
                val a=TAU*j/14+t*2f
                spike(mouth-d*.06f,a,.036f,(.139f+.068f*sin(j*17f+t*15))*force,.016f,
                    if(j%2==0) MILK else sun,.94f)
            }
        }
        // Impact flashes attach to the actual contact points, including
        // secondary targets behind the first one.
        for(flight in fx.flights) if(flight.shot.laser) {
            val u=(flight.age-.032f)/.218f
            if (u !in 0f..1f) continue
            for (hit in flight.shot.hits) {
                val center=hit.at-d*hit.foe.radius
                val r=hit.foe.radius*(1.22f+u*1.82f)
                val c=if(hit.shieldBroken) MILK else sun
                shine(center,r,c,1-u)
                repeat(9) { j -> spike(center,j*2.4f+u*.32f,r*.53f,r*1.41f,.076f,c,1-u) }
            }
        }
        glow.submit()
    }
}
