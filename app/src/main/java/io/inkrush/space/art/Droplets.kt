package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*
import io.inkrush.space.game.Drop

// Cap angular size close to the eyes, even when a pop drifts past the player.
fun projectedRadius(radius: Float,depth: Float) = min(radius,max(0f,depth)*.038f)

class Sphere {
    private val slices = 10
    private val rings = 6
    val normals = List(slices*rings+2) { index ->
        when (index) {
            0 -> -V.UP
            slices*rings+1 -> V.UP
            else -> {
                val a = TAU*((index-1)%slices)/slices
                val b = TAU*(1+(index-1)/slices)/(2*(rings+1))-TAU*.25f
                V(cos(a)*cos(b),sin(b),sin(a)*cos(b))
            }
        }
    }

    fun indices(amount: Int): ShortArray {
        val n = normals.size
        val result = ShortArray(amount*(n-2)*6)
        var k = 0
        fun triangle(a: Int,b: Int,c: Int) {
            result[k++] = a.toShort()
            result[k++] = b.toShort()
            result[k++] = c.toShort()
        }
        for (base in 0 until amount*n step n) for (x in 0 until slices) {
            var a = base+1+x
            var b = base+1+(x+1)%slices
            triangle(base,a,b)
            repeat(rings-1) {
                triangle(a,a+slices,b)
                triangle(b,a+slices,b+slices)
                a += slices
                b += slices
            }
            triangle(a,base+n-1,b)
        }
        return result
    }
}

class Droplets(root: Entity) {
    private val sphere = Sphere()
    private val count = sphere.normals.size
    private val paint = PaintMesh(root,"Drops",132*count,sphere.indices(132),cuts=intArrayOf(28*count,72*count))
    private val nx = FloatArray(count) { sphere.normals[it].x }
    private val ny = FloatArray(count) { sphere.normals[it].y }
    private val nz = FloatArray(count) { sphere.normals[it].z }
    private val rimLight = FloatArray(count) { max(0f,-ny[it]-.29f)*.15f }
    private val shade = FloatArray(count)
    private val gleam = FloatArray(count)

    init {
        // Broad softbox, a small white reflection and a blue rim from the sea.
        sphere.normals.forEachIndexed { i,n ->
            shade[i] = .29f+.73f*max(.025f,.72f*n.y-.34f*n.x+.54f*n.z)+.18f*abs(n.y)
            gleam[i] = max(0f,-.43f*n.x+.46f*n.y+.78f*n.z).pow(34)*1.54f +
                .29f*max(0f,.5f*n.x-.72f*n.y+.47f*n.z).pow(16)
        }
    }

    fun add(p: V,radius: Float,rgb: Int,v: V=V.ZERO) = add(p.x,p.y,p.z,radius,rgb,v.x,v.y,v.z)
    fun add(d: Drop) = add(d.x,d.y,d.z,d.radius,d.rgb,d.vx,d.vy,d.vz)

    private fun add(x: Float,y: Float,z: Float,radius: Float,rgb: Int,vx: Float,vy: Float,vz: Float) {
        val r = projectedRadius(radius,-z)
        if (r<=.0001f) return
        val cr = (rgb shr 16)/255f
        val cg = (rgb shr 8 and 255)/255f
        val cb = (rgb and 255)/255f
        val speed = sqrt(vx*vx+vy*vy+vz*vz)
        val inv = if (speed>.001f) 1f/speed else 0f
        val ux=vx*inv
        val uy=vy*inv
        val uz=vz*inv
        val stretch = min(.68f,.092f*speed)
        for (i in 0 until count) {
            val q = ux*nx[i]+uy*ny[i]+uz*nz[i]
            val s = r*(1f-.21f*stretch+.25f*stretch*q)
            val tail = r*stretch*q*(1f-.31f*q)
            val light = shade[i]
            val glow = gleam[i]
            val rim = rimLight[i]
            paint.vertex(x+nx[i]*s+ux*tail,y+ny[i]*s+uy*tail,z+nz[i]*s+uz*tail,
                cr*cr*light+glow+.3f*rim,cg*cg*light+glow+.66f*rim,cb*cb*light+.91f*glow+rim,1f)
        }
    }

    fun submit() = paint.submit()
}
