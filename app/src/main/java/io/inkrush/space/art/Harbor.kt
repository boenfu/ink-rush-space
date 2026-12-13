package io.inkrush.space.art

import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*
import kotlin.random.Random

// A continuous sky, three headlands and the sea share one indexed mesh.
// Silhouettes are geometric at every viewing angle, including the back of the bay.
private class Bay {
    private val points=ArrayList<V>()
    private val color=ArrayList<Color4>()
    private val triangles=ArrayList<Int>()
    private val rng=Random(725)
    private val sun=.32f
    private fun axis(a: Float)=V(sin(a),0f,-cos(a))
    private fun right(a: Float)=V(cos(a),0f,sin(a))
    private fun put(p: V,c: Int,tint: Int=c,weight: Float=0f): Int {
        val t=weight.coerceIn(0f,1f)
        fun channel(n: Int): Float {
            val v=((c shr n and 255)*(1-t)+(tint shr n and 255)*t)/255f
            return v*v
        }
        color.add(Color4(channel(16),channel(8),channel(0),1f))
        points.add(p)
        return points.lastIndex
    }
    private fun tri(i: Int,j: Int,k: Int) {
        triangles.add(i); triangles.add(j); triangles.add(k)
    }
    private fun stitch(last: Int,n: Int) {
        tri(last-n-1,last-n,last)
        tri(last,last-1,last-n-1)
    }
    private fun fleck(p: V,w: V,h: V,c: Int) {
        val i=put(p-w,c)
        put(p+h,c); put(p+w,c); put(p-h,c)
        tri(i,i+1,i+2); tri(i,i+2,i+3)
    }
    private fun dome() {
        // Radial water gradients, then apricot light falling off into a violet zenith.
        val rings=arrayOf(
            floatArrayOf(0f,-2.28f),floatArrayOf(4f,-2.28f),floatArrayOf(9f,-2.28f),
            floatArrayOf(16f,-2.28f),floatArrayOf(27f,-2.28f),floatArrayOf(45f,-2.28f),
            floatArrayOf(60f,-2.28f),floatArrayOf(60f,0f),floatArrayOf(60f,3f),
            floatArrayOf(60f,6f),floatArrayOf(60f,9f),floatArrayOf(60f,12f),
            floatArrayOf(60f,16f),floatArrayOf(60f,21f),floatArrayOf(60f,29f),
            floatArrayOf(60f,43f),floatArrayOf(47f,57f),floatArrayOf(23f,66f),floatArrayOf(0f,69f))
        val shades=intArrayOf(0x17385d,0x164567,0x195875,0x397293,0x607fab,0x958eb6,0xab9ebf,
            0xeaa3a0,0xfdb0a0,0xe8a1ac,0xc696b6,0x928ac3,0x697fbc,0x476db1,0x3057a0,
            0x23468b,0x1b306e,0x181e54,0x18194c)
        val n=232
        for ((j,row) in rings.withIndex()) for(i in 0..n) {
            val a=TAU*i/n
            val u=2f-2f*cos(a-sun)
            val water=j<=6
            val halo=if(water) min(j*.105f,.63f)*exp(-30f*u)
                else .77f*exp(-5f*u-((row[1]-6f)/13f).pow(2))
            val k=put(axis(a)*row[0]+V.UP*row[1],shades[j],if(water) 0xfda783 else 0xffd694,halo)
            if(i>0 && j>0) stitch(k,n+1)
        }
        val p=axis(sun)*49f+V.UP*5.96f
        val c=put(p,0xffffd9)
        for(j in 0..80) {
            val a=TAU*j/80
            val k=put(p+(right(sun)*cos(a)+V.UP*sin(a))*2.47f,0xffefae,0xffffe5,.52f+.5f*sin(a))
            if (j>0) tri(c,k-1,k)
        }
        repeat(320) {
            val a=rng.nextFloat()*TAU
            val b=.31f+rng.nextFloat()*.99f
            val size=.012f+.052f*rng.nextFloat().pow(4)
            val pos=(axis(a)*cos(b)+V.UP*sin(b))*54f
            fleck(pos,right(a)*size,V.UP*size*1.28f,if(it%6==0) 0xe1dbc9 else 0x99b6e1)
        }
    }

    private fun cloud(a: Float,h: Float,r: Float,w: Float,height: Float,seed: Int) {
        val n=64
        val root=axis(a)*r+V.UP*h
        val along=right(a)
        val near=height>1.45f
        val light=if(h/r>.46f) 0xb794c1 else if (h/r>.32f) 0xffb1a8 else 0xffd091
        val shadow=if(h/r>.45f) 0x485ea8 else if(near) 0x9883ba else 0xdf94a4
        val mounds=List(10) { Triple(-.85f+it*.188f,.11f+rng.nextFloat()*.24f,.33f+rng.nextFloat()*.69f) }
        for (i in 0..n) {
            val t=2f*i/n-1
            val base=(1-t*t).coerceAtLeast(0f)
            var y=.096f
            for ((x,width,size) in mounds) y=max(y,size*sqrt(max(0f,1-((t-x)/width).pow(2))))
            val top=height*sqrt(base)*y*(.94f+.026f*cos(t*32+seed))
            val foot=-height*base*(.076f+.076f*cos(13*t+seed)+.044f*sin(19*t-seed))
            val p=root+along*(t*w)+V.UP*(.075f*sin(t*3+seed)+.048f*t)
            val j=put(p+V.UP*foot,light)
            put(p+V.UP*(foot+.14f*top),shadow,light,.35f)
            put(p+V.UP*(top*(.77f+.082f*cos(t*18+seed))),shadow,light,.32f)
            put(p+V.UP*top,light,0xffbba8,if(near) .55f else .4f)
            if (i>0) for(k in 1..3) stitch(j+k,4)
        }
        if(height>2f) return
        for(k in 0..3) {
            val p=root+along*(w*(rng.nextFloat()-.48f)*2.2f)-V.UP*(height*(.16f+.055f*k))
            fleck(p,along*(w*rng.nextFloat()*.37f),V.UP*(height*.019f),light)
        }
    }

    private fun islands() {
        for (l in 0..2) {
            val lo=intArrayOf(0xeb9791,0xbd89ab,0x827fa4)[l]
            val hi=intArrayOf(0xbe84a2,0x8574a4,0x4c6594)[l]
            for(i in 0..512) {
                val a=TAU*i/512
                val y=.41f+.17f*cos(a*9+2*l)+.12f*cos(a*21+l)+.067f*sin(a*61)+.032f*cos(a*132)
                val ht=-1.5f+(8.5f-1.48f*l)*y*(.76f-.24f*cos(a*5+.26f*l))
                val radius=45f-5.7f*l+1.24f*sin(11*a)
                val k=put(axis(a)*(radius-2.15f)-V.UP*2.36f,lo)
                put(axis(a)*(radius-1.72f)+V.UP*(ht*.49f-1.06f),lo,hi,.45f+.17f*sin(a*47))
                put(axis(a)*radius+V.UP*ht,hi,lo,.11f+.1f*sin(a*65))
                if(i>0) { stitch(k+1,3); stitch(k+2,3) }
            }
        }
    }
    private fun reflections() {
        repeat(1980) { i ->
            val sunny=i<439
            val a=if(sunny) sun+(rng.nextFloat()-.5f)*.23f else rng.nextFloat()*TAU
            val r=3.26f+27f*rng.nextFloat().pow(1.45f)
            val length=(.04f+.53f*rng.nextFloat().pow(2))*(r*.059f+.47f)
            val width=length*(.049f+.26f*rng.nextFloat())
            val hue=when {
                sunny && r>11f && abs(a-sun)<.054f -> if(i%4==0) 0xffebae else 0xfaba86
                sunny && r>7f -> if(i%2==0) 0xca8999 else 0xa683a6
                i%5==0 -> 0x20618a
                i%3==0 -> 0x599bb2
                else -> 0x307497
            }
            fleck(axis(a)*r-V.UP*(2.238f+.028f*sin(i*2f)),right(a)*length,axis(a)*width,hue)
        }
    }
    fun model(): MeshModel {
        dome()
        repeat(23) { i ->
            val a=TAU*i/23+.02f*sin(i*23f)
            cloud(a,3f+1.44f*sin(i*71f),41f+(i%3)*1.6f,4.7f+1.93f*cos(i*4f),.79f+.31f*cos(i*18f),i)
        }
        repeat(14) { i ->
            val a=TAU*(i+.5f)/14
            cloud(a,10.68f+4.4f*sin(i*36f),42f+(i%2)*3f,6.8f+1.55f*cos(i*14f),3.93f+1.6f*sin(i*8f),i)
        }
        for(a in listOf(.843f,-.827f,2.21f,-1.97f)) {
            cloud(a,21.2f,38f,16.7f,8.81f,15)
            cloud(a,20.4f,35f,13.6f,4.2f,22)
            cloud(a-.088f,31.4f,39f,16.7f,1.91f,11)
        }
        islands()
        reflections()
        return MeshModel(points,triangles,colors=color)
    }
}

fun harborMesh(): MeshModel = Bay().model()
fun harbor()=ModelEntity(MeshResource.createWithMeshModel(model=harborMesh(),name="Evening tide"),pigment())
