package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.game.STAIN_DURATION
import io.inkrush.space.game.Stain
import kotlin.math.*

fun stainAlpha(t: Float)=((STAIN_DURATION-t)/.72f).coerceIn(0f,1f)
fun stainCenter(x: Float,extent: Float,t: Float)=max(.119f+extent+.19f*t*t,x)

// Leave the center open in both eyes. The stain moves with the head but
// stays at a comfortable stereo depth in front of the arena.
class Visor(root: Entity) {
    private val layer=root.child().apply { enabled=false }
    private val film=PaintMesh(layer,"Wet glass",2560,transparent=true,triangles=3840)
    private var side=1f
    private var y=0f
    private var current: Stain?=null
    private var alpha=1f
    private var age=0f
    private var red=0f
    private var green=0f
    private var blue=0f

    fun update(stain: Stain?,eye: V,rotation: Quat) {
        if(layer.selfEnabled!=(stain!=null)) layer.enabled=stain!=null
        if(stain==null) return
        if(current!==stain) {
            current=stain
            val dir=rotation.conjugate().rotateVector(stain.direction)
            side=if(dir.x<0f) -1f else 1f
            y=dir.y.coerceIn(-.22f,.22f)
            val c=stain.color
            red=((c shr 16)/255f).pow(2)
            green=((c shr 8 and 255)/255f).pow(2)
            blue=((c and 255)/255f).pow(2)
        }
        layer.transform.setPosition(eye).setQuaternion(rotation)
        age=stain.age
        alpha=stainAlpha(age)
        val swell=min(1f,.43f+age*9.5f)+.14f*sin(32*age)*exp(-6*age)
        val radius=if(stain.heavy) .284f else .235f
        val cx=.35f+.212f*(1f-exp(-11f*age))
        val cy=y+.013f-.174f*age*age
        spot(cx,cy,radius*swell,1f,116,side)
        for(i in 0..15) {
            val a=i*2.4f
            val r=radius*(1.04f+.76f*abs(sin(i*54f)))*swell
            val x=cx+r*cos(a)
            if(x<.163f) continue
            val q=cy+r*sin(a)-age*age*(.08f+.27f*abs(cos(a)))
            spot(x,q,.011f+.036f*abs(sin(17f*i)),.096f,18,side)
        }
        for(i in 0..4) {
            spot(.41f+.167f*abs(cos(18f*i)),.14f*sin(i*2f)-.31f*age*age+y,
                (if(i==2 && stain.heavy) .128f else .032f+.016f*sin(i*14f))*swell,.105f,20,-side)
        }
        film.submit()
    }

    private fun point(x: Float,y: Float,s: Float,l: Float,glint: Float,a: Float): Int =
        film.vertex(x*s,y,-1.12f,red*l+glint,green*l+glint,blue*l+glint,a*alpha)

    private fun spot(center: Float,cy: Float,r: Float,power: Float,n: Int,s: Float) {
        val cx=stainCenter(center,r*(1.06f+.33f*power),age)
        val k=point(cx,cy,s,1f,.025f,.68f)
        for(j in 0..n) {
            val a=j*TAU/n
            val x=cos(a)
            val y=sin(a)
            val u=.76f*sin(a*5f+cy*3f)+.31f*cos(a*8f)+.34f*cos(a*3f)-.21f*sin(a*2f)
            val edge=r*(1f+.199f*power*u)
            val drip=max(0f,-y).pow(5)*min(age*1.62f,1f)*(.25f+.84f*max(0f,sin(13*a)).pow(2))
            val dx=x*edge
            val dy=y*edge*(1f+.32f*age)-.164f*drip*power
            val light=max(0f,-.46f*x*s+.89f*y)
            val i=point(cx+.79f*dx,cy+.79f*dy,s,.81f,.011f,.84f)
            point(cx+.91f*dx,cy+.91f*dy,s,1.05f,.06f+.67f*light.pow(9),.95f)
            point(cx+dx,cy+dy,s,.26f,.025f,.91f)
            point(cx+1.06f*dx,cy+1.06f*dy,s,.15f,.015f,0f)
            if(j>0) {
                film.triangle(k,i-4,i)
                for(q in i..i+2) film.quad(q-4,q-3,q+1,q)
            }
        }
        fun bead(x: Float,y: Float,w: Float,h: Float) {
            val i=point(x,y,s,.1f,1f,.96f)
            for(j in 0..10) {
                val a=TAU*j/10
                val b=point(x+cos(a)*w,y+sin(a)*h,s,.13f,.96f,.84f)
                if(j>0) film.triangle(i,b-1,b)
            }
        }
        bead(cx-s*.42f*r,cy+.38f*r,.083f*r,.148f*r)
        if(n>32) bead(cx-s*.27f*r,cy+.54f*r,.054f*r,.054f*r)
    }
}
