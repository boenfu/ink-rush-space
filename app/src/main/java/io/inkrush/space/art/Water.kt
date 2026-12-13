package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import io.inkrush.space.game.SEA
import io.inkrush.space.game.Tide
import kotlin.math.*

private const val NX = 81
private const val NZ = 65
private const val STEP = .227f

class Water(root: Entity) {
    private val mesh = PaintMesh(root,"Tide",NX*NZ,ShortArray((NX-1)*(NZ-1)*6).apply {
        var i = 0
        for (z in 1 until NZ) for (x in 1 until NX) {
            val k = z*NX+x
            for (v in intArrayOf(k-NX-1,k-NX,k,k,k-1,k-NX-1)) this[i++] = v.toShort()
        }
    },transparent=true)
    private val wave = FloatArray(NX*NZ)
    private val dye = FloatArray(NX*NZ)
    private val shade = IntArray(NX*NZ)
    private var last = -1f
    // sin(a+b) lets the whole surface share four time-dependent terms.
    private val phaseA = FloatArray(NX*NZ) { ((it%NX-NX/2)*1.83f+(it/NX-NZ+10)*2.19f)*STEP }
    private val phaseB = FloatArray(NX*NZ) { ((it%NX-NX/2)*2.3f-(it/NX-NZ+10)*3.24f)*STEP }
    private val sinA = FloatArray(NX*NZ) { sin(phaseA[it])*.051f }
    private val cosA = FloatArray(NX*NZ) { cos(phaseA[it])*.051f }
    private val sinB = FloatArray(NX*NZ) { sin(phaseB[it])*.024f }
    private val cosB = FloatArray(NX*NZ) { cos(phaseB[it])*.024f }

    fun update(tide: Tide) {
        val t = tide.clock
        if (t-last < 1f/28f) return
        last = t
        wave.fill(0f)
        dye.fill(0f)
        for (s in tide.splashes) {
            val cx = s.p.x/STEP+NX/2
            val cz = s.p.z/STEP+NZ-10
            val r = s.radius
            val range = max(r,if (s.age<1.62f) s.front+.29f else 0f)/STEP
            val strength = s.strength
            val outer = range*range
            for (iz in max(0,(cz-range).toInt())..min(NZ-1,(cz+range).toInt())) {
                for (ix in max(0,(cx-range).toInt())..min(NX-1,(cx+range).toInt())) {
                    val k = iz*NX+ix
                    val dx = ix-cx
                    val dz = iz-cz
                    val sq = dx*dx+dz*dz
                    if(sq>outer) continue
                    val d = sqrt(sq)*STEP
                    wave[k] += s.height(d)
                    if(d>=r) continue
                    val ink = (1f-d/r)*strength
                    if (ink>dye[k]) {
                        dye[k] = ink
                        shade[k] = s.rgb
                    }
                }
            }
        }
        val ca = cos(t*2.7f)
        val sa = sin(t*2.7f)
        val cb = cos(t*1.73f)
        val sb = sin(t*1.73f)
        for (iz in 0 until NZ) {
            val z = (iz-NZ+10)*STEP
            for (ix in 0 until NX) {
                val x = (ix-NX/2)*STEP
                val k = iz*NX+ix
                val edge = (min(min(ix,NX-1-ix),min(iz,NZ-1-iz))*.16f).coerceAtMost(1f)
                val height = wave[k].coerceIn(-.14f,.22f)
                val swell = sinA[k]*ca+cosA[k]*sa+sinB[k]*cb-cosB[k]*sb
                val light = max(0f,(swell-.037f)*6f+height*1.2f)
                val ink = (dye[k]*1.08f).coerceAtMost(.53f)
                val rgb = shade[k]
                val red = (rgb shr 16)/255f
                val green = (rgb shr 8 and 255)/255f
                val blue = (rgb and 255)/255f
                mesh.vertex(x,SEA+swell+height,z,
                    .038f+light*.56f+ink*red*red,
                    .094f+light*.75f+ink*green*green,
                    .203f+light*.92f+ink*blue*blue,
                    edge*(.154f+light+ink*.67f).coerceAtMost(.96f))
            }
        }
        mesh.submit()
    }
}
