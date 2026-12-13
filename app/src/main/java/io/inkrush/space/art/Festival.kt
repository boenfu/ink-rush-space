package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.game.*
import kotlin.math.*

// One transient mesh for the cannon's last wave or the harbor victory parade.
class Festival(root: Entity) {
    private val group=root.child().apply { enabled=false }
    private val spark=PaintMesh(group,"Festival",5300,transparent=true,triangles=4100)
    private val palette=intArrayOf(0xffc03f,0xff548d,CYAN,MILK,0xff8c43,0x9d91ff)
    private val gold=palette[0]
    private lateinit var cup: Entity

    suspend fun populate(root: Entity) {
        cup=root.child(Entity.loadSuspend("asset://trophy.glb")).apply { enabled=false }
    }

    private fun put(p: V,c: Int,a: Float): Int {
        val r=(c shr 16)/255f
        val g=(c shr 8 and 255)/255f
        val b=(c and 255)/255f
        return spark.vertex(p.x,p.y,p.z,r*r,g*g,b*b,a)
    }
    private fun streak(p: V,q: V,w: Float,c: Int,alpha: Float,tail: Float=0f) {
        val n=V.cross(q-p,V.BACK).normalize()*w
        val k=put(p-n,c,tail)
        put(p+n,c,tail)
        put(q+n*.26f,MILK,alpha)
        put(q-n*.26f,c,alpha)
        spark.quad(k,k+1,k+2,k+3)
    }
    private fun star(p: V,r: Float,c: Int,alpha: Float) {
        val k=put(p,MILK,alpha)
        for(i in 0..8) {
            val a=i*TAU/8
            val w=if(i%2==0) r else r*.32f
            val j=put(p+V(w*cos(a),w*sin(a)*1.23f,0f),c,alpha)
            if(i>0) spark.triangle(k,j-1,j)
        }
    }

    private fun firework(p: V,age: Float,r: Float,c: Int) {
        if(age !in .001f..1.36f) return
        val glow=min(1f,(1.36f-age)*1.65f)
        val drift=1f-exp(-age*3.2f)
        for(i in 0..35) {
            val a=i*2.4f
            val length=r*(.77f+.21f*sin(37f*i))
            val d=V(cos(a),sin(a),sin(a*7)*.48f)*length
            val q=p+d*drift-V.UP*(.73f*age*age)
            streak(q-d*(.036f+.35f*(1f-drift))+V.UP*(.171f*age),q,.022f,c,glow)
            star(q,.035f+.032f*abs(sin(a+age*13f)),if(i%3==0) MILK else c,glow)
        }
    }

    private fun victory(t: Float) {
        val p=V(0f,1.03f+.043f*sin(4f*t),-2.92f)
        val t0=max(0f,t-.33f)
        val rise=1f-exp(-5f*t0)*cos(9f*t0)
        cup.place(p-V.UP*(.19f*(1-rise)),max(.001f,.491f*rise),yaw=-207f*exp(-5*t0)+19f*sin(t0*2.24f),roll=4f*sin(t0*3))
        val flash=min(1f,t*4f)
        for(i in 0..31) {
            val a=i*TAU/32+t*.28f
            val d=V(cos(a),sin(a),0f)
            val center=p+V.BACK*.36f
            val r=(if(i%2==0) 1.63f else .96f)*flash
            streak(center+d*.165f,center+d*max(.18f,r),.044f,gold,0f,.51f*flash)
        }
        for(i in 0..10) {
            val a=t*.56f+i*TAU/11
            val d=V(cos(a),sin(a),.54f*sin(a*3))
            star(p+d*(.5f+.124f*cos(a*4+t)),flash*(.038f+.021f*sin(6*t+i)),if(i%2==1) MILK else gold,.96f)
        }
        firework(V(-3.94f,2.13f,-6.3f),t-.17f,1.65f,gold)
        firework(V(4.15f,1.87f,-6.8f),t-.56f,1.89f,CYAN)
        firework(V(-2.64f,3.46f,-6.42f),t-1.43f,1.43f,palette[1])
        firework(V(2.89f,3.35f,-6.23f),t-1.61f,1.6f,gold)
        for(j in 0..151) {
            val u=t-(j%3)*.43f
            if(u<0f || u>3.7f) continue
            val sign=if(j%2==0) -1f else 1f
            val a=TAU*(j*.618f)
            val px=sign*(2.56f-u*(.31f+.74f*cos(a)))+.19f*sin(4*u+a)
            val h=-1.23f+u*(4.05f+1.35f*sin(13*a))-u*u*1.69f
            val z=-3.52f+.5f*sin(a*4)+.42f*u
            if(abs(px)<.393f*(-z) && h<.6f) continue
            val p0=V(px,h,z)
            val x=V(cos(a+u*7),sin(a+u*7),.14f)*(.058f+.019f*sin(a))
            val y=V(-x.y,x.x,0f)*(.47f*cos(u*11+a))
            val c=palette[j%6]
            val k=put(p0-x-y,c,.98f)
            put(p0+x-y,c,.91f)
            put(p0+x+y,c,.96f)
            put(p0-x+y,MILK,.85f)
            spark.quad(k,k+1,k+2,k+3)
        }
    }

    private fun surge(t: Float,laser: Laser,feedback: Feedback) {
        // Fan the final burst from the beam out to the actual victims.
        val ray=laser.ray
        val origin=ray.origin+ray.direction*1.16f
        for (flight in feedback.flights) {
            if (!flight.shot.finale) continue
            val energy=(1f-flight.age/.34f).coerceIn(0f,1f)
            for ((i,hit) in flight.shot.hits.withIndex()) {
                val c=palette[i%6]
                val goal=hit.at-hit.at.normalize()*hit.foe.radius
                for (side in -1..1) {
                    var p=origin
                    for(j in 1..16) {
                        val u=j/16f
                        val arch=sin(TAU*.5f*u)
                        val offset=side*(.21f+.054f*sin(j*23f+24*t))
                        val q=origin+(goal-origin)*u+V(arch*offset,arch*(.36f+offset+.23f*cos(i*7f)),0f)
                        val w=(if(side==0) .058f else .022f)*energy
                        streak(p,q,w,if (side==0) MILK else c,energy,.87f*energy)
                        p=q
                    }
                }
                star(goal,.53f*energy,gold,energy)
            }
        }
        // Skimming waves cross the water independently of the gaze direction.
        for (j in 0..2) {
            val u=t-.069f*j
            if(u<=0f || u>.92f) continue
            val alpha=(1f-u/.92f).pow(2)
            val r=.6f+10.9f*u
            val center=V(0f,SEA+.174f,-5.32f)
            for(i in 0..100) {
                val a=TAU*i/100
                val d=V(sin(a),0f,cos(a))
                val wave=sin(a*13+14*t)+.41f*cos(a*23-t*15)
                val p=center+d*(r+.094f*wave)
                val k=put(p-d*.46f,palette[j],0f)
                put(p+V.UP*(.193f+.164f*wave),palette[j],alpha)
                put(p+d*.17f,MILK,.9f*alpha)
                if(i>0) {
                    spark.quad(k-3,k-2,k+1,k)
                    spark.quad(k-2,k-1,k+2,k+1)
                }
            }
        }
    }

    fun update(game: Round,feedback: Feedback) {
        val record=game.newRecord
        val laser=game.laser
        val finale=game.phase==Phase.PLAY && (laser.active && laser.remaining<=LASER_DURATION-FINALE_AT || !laser.active && laser.tail>0f)
        val visible=record || finale
        if(group.selfEnabled!=visible) group.enabled=visible
        if(cup.selfEnabled!=record) cup.enabled=record
        if(!visible) return
        if(record) victory(game.resultAge)
        else {
            val age=LASER_DURATION-FINALE_AT-(if(laser.active) laser.remaining else laser.tail-LASER_TAIL)
            surge(age,laser,feedback)
        }
        spark.submit()
    }
}
