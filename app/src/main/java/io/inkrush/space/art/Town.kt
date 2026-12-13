package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.game.SEA
import io.inkrush.space.game.Tide
import kotlin.math.*
import kotlin.random.Random

private const val SLATE = 0x404367
private const val WINDOW = 0xffd298
private const val CORAL = 0xdb7363

// Bake all stationary silhouettes, roofs, lit windows and reflections into
// a single vertex-colored mesh. Moving props use their own transforms.
private class Town {
    private val points = arrayListOf<V>()
    private val colors = arrayListOf<Color4>()
    private val indices = arrayListOf<Int>()
    private val random = Random(351)
    private val palette = mutableMapOf<Int,Color4>()
    fun build() = MeshModel(points,indices,colors=colors)

    private fun corner(p: V,rgb: Int) {
        points.add(p)
        colors.add(palette.getOrPut(rgb) {
            fun channel(n: Int) = ((rgb shr n and 255)/255f).pow(2.2f)
            Color4(channel(16),channel(8),channel(0),1f)
        })
    }
    private fun face(a: V,b: V,c: V,d: V,rgb: Int,top: Int=rgb) {
        val k = points.size
        corner(a,rgb); corner(b,rgb); corner(c,top); corner(d,top)
        indices.add(k); indices.add(k+1); indices.add(k+2)
        indices.add(k+2); indices.add(k+3); indices.add(k)
    }
    private fun triangle(a: V,b: V,c: V,rgb: Int) {
        val k = points.size
        corner(a,rgb); corner(b,rgb); corner(c,rgb)
        indices.add(k); indices.add(k+1); indices.add(k+2)
    }
    fun beam(a: V,b: V,w: Float,c: Int) {
        val axis = V.cross(b-a,V.FORWARD).normalize()*w
        face(a-axis,a+axis,b+axis,b-axis,c)
    }
    private fun rect(p: V,x: V,y: V,c: Int,top: Int=c) = face(p-x-y,p+x-y,p+x+y,p-x+y,c,top)

    private fun reflection(p: V,rgb: Int) {
        val side = V.cross(p,V.UP).normalize()
        val toward = V(p.x,0f,p.z).normalize()
        for (i in 0..8) {
            val d = .28f+i*.231f+i*i*.077f
            if (d>hypot(p.x,p.z)-12.3f) break
            val center = V(p.x,SEA,p.z)-toward*d+side*(random.nextFloat()*.36f-.18f)
            rect(center,side*(.051f+.19f*random.nextFloat()),toward*(.056f+i*.014f),
                if(i<2) rgb else if(i<5) 0xa08282 else 0x786d81)
        }
    }

    fun cottages() {
        val walls = intArrayOf(0x746984,0x616887,0x576786,0x716985,0x61728e)
        val roofs = intArrayOf(0x544d69,0xae665f,0x484663,0x756079)
        repeat(184) { i ->
            val a = TAU*i/184
            if (i in 0..5 || i in 175..183 || i in 11..17 || i in 30..34 || i in 67..75 || i in 99..109 || i in 160..164) return@repeat
            val normal = V(sin(a),0f,-cos(a))
            val side = V(cos(a),0f,sin(a))
            val r = 29f+3.1f*sin(7*a)+random.nextFloat()*1.65f
            val p = normal*r+V.UP*SEA
            val w = .44f+random.nextFloat()*.37f
            val front = p-normal*.36f
            val rows = if (abs(sin(a))<.5f) 1+random.nextInt(2) else 1+random.nextInt(4)
            val height = .28f+rows*.325f
            val right = side*w
            val up = V.UP*height
            val roof = front+up
            val ridge = roof+V.UP*(w*if (i%4==0) .08f else .48f)
            val wall = walls.random(random)
            rect(front+up*.5f,right,up*.5f,SLATE,wall)
            face(front+right,p+right+normal,p+right+up+normal,roof+right,0x48496a)
            triangle(roof-right,roof+right,ridge,wall)
            val shade = roofs.random(random)
            for (s in listOf(-1,1)) {
                val eave = roof+right*(s*1.13f)
                face(eave-normal*.075f,ridge-normal*.075f,ridge+normal,eave+normal,shade)
                face(eave-normal*.08f,ridge-normal*.08f,ridge-normal*.08f-V.UP*.075f,eave-normal*.08f-V.UP*.075f,shade)
            }
            repeat(rows) { j ->
                for (k in -1..1) {
                    val pane = front-normal*.019f+side*(k*w*.54f)+V.UP*(.38f+.32f*j)
                    rect(pane,side*(w*.119f),V.UP*.075f,
                        if (random.nextInt(10)<5) WINDOW else 0x40405f)
                }
            }
            if (i%3==1) {
                val awning = front-normal*.09f+V.UP*.58f
                rect(awning,side*(w*.93f),V.UP*.086f,0x463f5a,if(i%2==0) CORAL else 0x5ab6ab)
                rect(awning+V.UP*.09f,side*(w*.93f),V.UP*.02f,WINDOW)
            }
            if(i%5==0) {
                val spire = roof-right*.67f
                rect(spire,side*.059f,V.UP*.52f,SLATE)
                rect(spire+V.UP*.52f,side*.078f,V.UP*.064f,0xff9873)
                reflection(front,WINDOW)
            }
        }
    }

    fun shore() {
        // Separate headlands keep a clear center channel and let the sunset
        // through between the two towers. Tall pines break the roof line.
        for ((start,end) in listOf(-1.4f to -.61f,-.52f to -.25f,.19f to .35f,.68f to 1.57f)) {
            val n = ((end-start)*120).roundToInt()
            var last = V.ZERO
            for (j in 0..n) {
                val a = start+(end-start)*j/n
                val axis = V(sin(a),0f,-cos(a))
                val x = V(cos(a),0f,sin(a))
                val crest = sin(TAU*.5f*j/n)
                val h = .12f+crest*(.76f+.45f*sin(a*28f)+.36f*random.nextFloat())
                val top = axis*(26.5f+1.55f*cos(13*a))+V.UP*(SEA+h)
                if (j>0) face(last-V.UP*2f,top-V.UP*2f,top,last,0x384264,0x4c5874)
                if(j%3==1) {
                    val tall = V.UP*(.25f+crest*random.nextFloat()*.91f)
                    val foot = top-V.UP*.14f
                    for(k in 0..2) {
                        val root = foot+tall*(k*.24f)
                        val radius = .35f-.061f*k
                        triangle(root-x*radius,root+x*radius,root+tall*.85f,if(j%2==1) 0x384863 else 0x445475)
                    }
                }
                last = top
            }
        }
    }

    fun bridge() {
        val base = V(2.8f,-1.36f,-26f)
        fun at(t: Float,y: Float) = base+V(14.25f*t,y,2.3f*t)
        // The western abutment lands in a pine-covered breakwater.
        val foot=at(.017f,-.614f)
        for (i in 0..19) {
            val u=(i-9.5f)*.128f
            val top=.22f+.74f*sqrt(1-u*u/1.68f)+.1f*cos(7f*i)
            val p=foot+V(u,0f,.34f+.063f*cos(2f*i))
            rect(p+V.UP*(top*.5f),V.RIGHT*.074f,V.UP*(top*.5f),0x354263,0x515676)
            if(i%2==1) {
                val tree=p+V.UP*(top-.11f)
                val h=.43f+.17f*cos(3.5f*i)
                triangle(tree-V.RIGHT*.151f,tree+V.RIGHT*.153f,tree+V.UP*h,0x424867)
            }
        }
        reflection(foot,WINDOW)
        for (k in listOf(.085f,.15f,.25f,.55f,.75f)) {
            beam(at(k,-1f),at(k,-.027f),.093f,SLATE)
            beam(at(k,-.92f),at(k,-.54f),.18f,0x414765)
        }
        beam(at(0f,0f),at(1f,0f),.128f,SLATE)
        beam(at(0f,.147f),at(1f,.147f),.032f,WINDOW)
        for (x in listOf(.25f,.75f)) {
            for (d in listOf(-.011f,.011f)) {
                beam(at(x+d,-.51f),at(x+d,3.73f),.087f,0x5e5872)
                beam(at(x+d,3.69f),at(x+d,3.86f),.073f,0xff9b75)
            }
            for (y in listOf(.57f,1.66f,2.88f)) beam(at(x-.01f,y),at(x+.01f,y),.063f,0x6a6077)
            for (l in -1..1) {
                val p=at(x,3.65f+.125f*l)
                rect(p,V.RIGHT*(.43f-.06f*l),V.UP*.057f,if(l==0) WINDOW else SLATE)
            }
            rect(at(x,3.931f),V.RIGHT*.157f,V.UP*.177f,0xffce8b)
            beam(at(x,4.092f),at(x,4.37f),.04f,CORAL)
            reflection(at(x,0f),0xecaa87)
        }
        fun cable(t: Float) = at(t,.36f+3.12f*(abs(t*4f-round(2*t)*2f)).pow(2))
        repeat(72) { i ->
            val u = i/72f
            beam(cable(u),cable(u+1f/72),.029f,0x5e5571)
            if(i%2==0) beam(at(u,.16f),cable(u),.016f,0xebaa85)
            if(i%2==0) rect(cable(u)+V.UP*.043f,V.RIGHT*.035f,V.UP*.044f,0xffec95)
            if(i%4==0) rect(at(u,.232f),V.RIGHT*.044f,V.UP*.059f,0xffdb93)
        }
    }

    fun beacon() {
        val foot = V(-5.88f,SEA,-18.9f)
        val light = foot+V.UP*3.12f
        repeat(12) { i ->
            fun edge(k: Int) = V(cos(TAU*k/12),0f,sin(TAU*k/12))
            val x = edge(i)
            val y = edge(i+1)
            fun side(h: Float,h2: Float,r: Float,r2: Float,c: Int) {
                face(foot+x*r+V.UP*h,foot+y*r+V.UP*h,foot+y*r2+V.UP*h2,foot+x*r2+V.UP*h2,c)
            }
            side(-.22f,.39f,.87f,.61f,SLATE)
            for (j in 0..4) {
                val h = .39f+j*.485f
                val c = if (j%2==0) { if(x.x>.2f) 0xffdfbb else 0xb5a6a3 } else if(x.x>.2f) CORAL else 0x924f62
                side(h,h+.485f,.49f-j*.04f,.45f-j*.04f,c)
            }
            side(2.815f,2.94f,.48f,.48f,SLATE)
            side(2.94f,3.29f,.31f,.31f,0xffec9f)
            side(3.29f,3.64f,.48f,.04f,0x9c4a5d)
        }
        for(i in 0..5) {
            val offset=V(sin(TAU*i/6)*.316f,0f,cos(TAU*i/6)*.316f)
            beam(light+offset-V.UP*.193f,light+offset+V.UP*.193f,.018f,SLATE)
        }
        beam(foot+V.UP*3.62f,foot+V.UP*4f,.025f,SLATE)
        for (i in -1..1) {
            rect(foot+V(.0f,1.67f+i*.49f,.428f),V.RIGHT*.046f,V.UP*.104f,SLATE)
        }
        for (i in 0..7) {
            val angle = i*TAU/8
            val p = foot+V(cos(angle)*.85f,.08f,sin(angle)*.65f)
            triangle(p-V.RIGHT*.47f,p+V.RIGHT*.53f,p+V.UP*(.22f+abs(sin(angle*3))*.21f),SLATE)
        }
        reflection(foot,WINDOW)
    }

    fun harborLights() {
        for(side in listOf(-1,1)) for(i in 0..5) {
            val x=side*((if(side<0) 8.55f else 12.3f)+i*1.82f)
            val z=-15.9f+.86f*sin(2f*i+side)+i*.33f
            reflection(V(x,SEA,z),if(i%2==0) WINDOW else CORAL)
        }
    }
}

fun townMesh() = Town().apply { cottages(); shore(); bridge(); beacon(); harborLights() }.build()

class Waterfront(private val root: Entity) {
    private fun model(data: MeshModel,name: String) =
        ModelEntity(MeshResource.createWithMeshModel(model=data,name=name),pigment())
    private lateinit var whale: Entity
    private val sky=PaintMesh(root,"Seabirds",920,triangles=630)
    private var lastSky=0f
    private val boats = mutableListOf<Entity>()
    private val anchor = listOf(V(-3.95f,SEA,-14.22f),V(3.26f,SEA,-15.56f),V(9.5f,SEA,-14.95f))

    suspend fun populate() {
        root.child(model(townMesh(),"Port"))
        root.child(Entity.loadSuspend("asset://pier.glb"))
        whale=root.child(Entity.loadSuspend("asset://skywhale.glb"))
        val cutter = Entity.loadSuspend("asset://cutter.glb")
        for (i in anchor.indices) {
            val boat=when (i) {
                0 -> cutter
                1 -> Entity.loadSuspend("asset://tug.glb")
                else -> checkNotNull(cutter.clone(Entity.CloneOptions(true,true)))
            }
            boats += root.child(boat)
        }
    }

    fun update(tide: Tide) {
        val t = tide.clock
        if(t-lastSky>=1f/30) {
            lastSky=t
            glimmers(tide)
        }
        val cruise=.031f*t
        whale.place(V(-15.4f+4.3f*sin(cruise),11.47f+.39f*sin(.46f*t),-22.9f-1.23f*cos(cruise)),
            1.27f,yaw=-1f+11f*sin(cruise),roll=4.4f*sin(.59f*t))
        boats.forEachIndexed { i,boat ->
            val p=anchor[i]
            val x=p.x+.62f*sin(.17f*t+4f*i)
            val swell=tide.swell(x,p.z)
            val tilt=tide.swell(x+.32f,p.z)-tide.swell(x-.32f,p.z)
            boat.place(V(x,p.y+swell,p.z),if(i==1) .92f else if(i==2) .66f else .82f,
                23f*sin(.28f*t+2*i)-12f,49f*tilt)
        }
    }

    private fun glimmers(tide: Tide) {
        val t=tide.clock
        for(i in 0..62) {
            val z=-3.31f-11.1f*abs(sin(i*43.72f))
            val x=if (i<35) -.32f*z+1.28f*cos(i*43f) else 6f*sin(i*13f)
            val l=max(0f,sin(1.76f*t+i*61f)).pow(5)
            if(l<.04f) continue
            val h=.083f*l
            val p=V(x,SEA+tide.swell(x,z)+.04f,z)
            val a=sky.vertex(p-V.RIGHT*(2*h),0xffd080)
            sky.vertex(p+V.UP*h*.28f,0xfff6bc)
            sky.vertex(p+V.RIGHT*(2*h),0xffce98)
            sky.vertex(p-V.UP*h*.28f,0xfffbcd)
            sky.quad(a,a+1,a+2,a+3)
        }
        for(i in 0..7) {
            val angle=.037f*t-.21f+.034f*i
            val d=V(sin(angle),0f,-cos(angle))
            val x=V(cos(angle),0f,sin(angle))
            val p=d*(28.8f+1.18f*cos(3.8f*i))+V.UP*(6.14f+.53f*sin(i*31f+t*.64f)+.23f*abs(i-3))
            val beat=sin(6.1f*t+2.45f*i)
            for(sign in -1..1 step 2) {
                val shoulder=p+d*(sign*.268f)+V.UP*(.112f+.083f*beat)
                val tip=p+d*(sign*(.53f-.06f*abs(beat)))+V.UP*(.014f+.34f*beat)-x*.16f
                val j=sky.vertex(p-x*.14f,0x786586)
                sky.vertex(p+x*.11f,MILK)
                sky.vertex(shoulder+x*.025f,MILK)
                sky.vertex(shoulder-x*.128f,0xb58e9a)
                sky.vertex(tip,0x7c617d)
                sky.quad(j,j+1,j+2,j+3)
                sky.triangle(j+2,j+3,j+4)
            }
        }
        sky.submit()
    }
}
