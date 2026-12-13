package io.inkrush.space.art

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*

// Reuse one centerline for all ribbons. Its longest input is the 256-point pen path.
internal class InkStroke {
    private val x=FloatArray(256)
    private val y=FloatArray(256)
    private val z=FloatArray(256)

    fun point(i: Int,p: V) {
        x[i]=p.x
        y[i]=p.y
        z[i]=p.z
    }

    fun arc(p: V,r: Float,start: Float,length: Float,flat: Boolean,n: Int) {
        val scale=if (flat) 1f else 1f/max(.00001f,sqrt(p.x*p.x+p.z*p.z))
        val ux=if (flat) 1f else -p.z*scale
        val uz=if (flat) 0f else p.x*scale
        val vy=if (flat) 0f else 1f
        val vz=if (flat) V.BACK.z else 0f
        val c=cos(length/n)
        val s=sin(length/n)
        var u=r*cos(start)
        var v=r*sin(start)
        for (i in 0..n) {
            x[i]=p.x+ux*u
            y[i]=p.y+vy*v
            z[i]=p.z+uz*u+vz*v
            val next=u*c-v*s
            v=v*c+u*s
            u=next
        }
    }

    // Cross the tangent with the sightline (or world up on the water).
    inline fun edges(n: Int,width: Float,taper: Boolean,flat: Boolean,
                     pair: (Float,Float,Float,Float,Float,Float)->Unit) {
        for (i in 0..n) {
            val next=min(n,i+1)
            val prev=max(0,i-1)
            val dx=x[next]-x[prev]
            val dy=y[next]-y[prev]
            val dz=z[next]-z[prev]
            val px=x[i]
            val py=y[i]
            val pz=z[i]
            val nx=if (flat) -dz else dy*pz-dz*py
            val ny=if (flat) 0f else dz*px-dx*pz
            val nz=if (flat) dx else dx*py-dy*px
            val w=if (taper) width*sqrt(max(0f,sin(.5f*TAU*i/n))) else width
            val k=w/max(.00001f,sqrt(nx*nx+ny*ny+nz*nz))
            pair(px-nx*k,py-ny*k,pz-nz*k,px+nx*k,py+ny*k,pz+nz*k)
        }
    }
}

internal const val SECTORS=40

internal class BurstOutline {
    val x=FloatArray(SECTORS+1) { cos(TAU*it/SECTORS) }
    val y=FloatArray(SECTORS+1) { sin(TAU*it/SECTORS) }
    private val sin6=FloatArray(SECTORS+1) { sin(TAU*it/SECTORS*6)*.58f }
    private val cos6=FloatArray(SECTORS+1) { cos(TAU*it/SECTORS*6)*.58f }
    private val sin9=FloatArray(SECTORS+1) { sin(TAU*it/SECTORS*9)*.29f }
    private val cos9=FloatArray(SECTORS+1) { cos(TAU*it/SECTORS*9)*.29f }
    private val detail=FloatArray(SECTORS+1) { sin(TAU*it/SECTORS*13)*.13f }
    val lobes=FloatArray(SECTORS+1)

    fun update(t: Float,px: Float,py: Float) {
        val a=.8f*t+px
        val ca=cos(a)
        val sa=sin(a)
        val cb=cos(py)
        val sb=sin(py)
        for (j in lobes.indices) {
            lobes[j]=sin6[j]*ca+cos6[j]*sa+cos9[j]*cb+sin9[j]*sb+detail[j]
        }
    }
}
