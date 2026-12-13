package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.game.*
import kotlin.math.*

class InkEffects(root: Entity) {
    val tide = Tide()
    val landing get() = tide.landing
    private val water = Water(root)
    private val cannon = Cannon(root)
    private val ink = PaintMesh(root,"Ink",18000,cuts=intArrayOf(1024*3,2560*3,4608*3))
    private val drops = Droplets(root)
    private val lamps = mutableListOf<Entity>()
    private var tint = CYAN
    private var sprayTime = 0f
    private var damageTime = 1f
    private var struck = V.ZERO

    suspend fun populate(root: Entity) {
        val buoy = Entity.loadSuspend("asset://buoy.glb")
        repeat(6) { i ->
            val obj = if (i==0) buoy else checkNotNull(buoy.clone(Entity.CloneOptions(true,true)))
            lamps += root.child(obj)
        }
    }

    private val stroke=InkStroke()
    private val outline=BurstOutline()

    private fun strokeMesh(n: Int,width: Float,rgb: Int,taper: Boolean,flat: Boolean) {
        val r=(rgb shr 16)/255f
        val g=(rgb shr 8 and 255)/255f
        val b=(rgb and 255)/255f
        val start=ink.count
        stroke.edges(n,width,taper,flat) { lx,ly,lz,rx,ry,rz ->
            val k=ink.vertex(lx,ly,lz,r*r*.64f,g*g*.64f,b*b*.64f,1f)
            ink.vertex(rx,ry,rz,r*r*1.18f,g*g*1.18f,b*b*1.18f,1f)
            if (k!=start) ink.quad(k-2,k-1,k+1,k)
        }
    }

    private inline fun ribbon(n: Int,width: Float,rgb: Int,taper: Boolean=false,point: (Float)->V) {
        for (i in 0..n) stroke.point(i,point(i.toFloat()/n))
        strokeMesh(n,width,rgb,taper,false)
    }

    private fun arc(p: V,r: Float,w: Float,c: Int,start: Float,length: Float,flat: Boolean=false) {
        val n=max(6,(length*7).toInt())
        stroke.arc(p,r,start,length,flat,n)
        strokeMesh(n,w,c,length<TAU,flat)
    }

    private fun brackets(p: V,r: Float,w: Float,c: Int,phase: Float) {
        repeat(4) { arc(p,r,w,c,phase+TAU*(it-.3f)/4f,TAU*.15f) }
    }

    private fun glint(at: V,r: Float,color: Int=MILK) {
        val k = ink.vertex(at,color,1.22f)
        for (i in 0..8) {
            val a = i*TAU/8f
            val width = if (i%2==0) r else .24f*r
            ink.vertex(at.x+.74f*cos(a)*width,at.y+sin(a)*width,at.z,color)
            if (i>0) ink.triangle(k,k+i,k+i+1)
        }
    }

    // A rounded paint crown bulges towards the viewer, then softens into
    // the free-falling drops. Each ring uses a different radial profile.
    private fun burst(b: Burst) {
        val t = (b.age-BURST_AT)/.46f
        if (t !in 0f..1f) return
        val front = (-b.p).normalize()
        val right = V.cross(V.UP,front).normalize()
        val up = V.cross(front,right)
        val size = b.size*(.53f+2.7f*sqrt(t))*(1f-t).pow(1.21f)
        val pos = b.p+front*(size*.33f)-V.UP*(t*t*.89f)
        val count = SECTORS
        outline.update(t,b.p.x,b.p.y)
        val center = ink.vertex(pos+front*size,b.rgb,1.23f)
        for (ring in 1..5) {
            val theta = ring*TAU/16f
            val u = sin(theta)
            val z = cos(theta)
            for (j in 0..count) {
                val x = outline.x[j]
                val y = outline.y[j]
                val lobes = outline.lobes[j]
                val radius = size*u*(1f+(.38f+.29f*t)*u*u*u*lobes)
                val depth = size*(z+.24f*lobes*u)
                val shine = -.42f*x*u+.59f*y*u+.7f*z
                val k = ink.vertex(
                    pos.x+(right.x*x+up.x*y)*radius+front.x*depth,
                    pos.y+(right.y*x+up.y*y)*radius+front.y*depth,
                    pos.z+(right.z*x+up.z*y)*radius+front.z*depth,
                    if (shine>.949f) 0xffecd7 else b.rgb,.29f+.88f*max(.01f,shine)+.21f*u)
                if (j>0) {
                    if (ring==1) ink.triangle(center,k-1,k)
                    else ink.quad(k-count-2,k-1,k,k-count-1)
                }
            }
        }
        val wave = b.size*(.81f+1.67f*sqrt(t))
        for (i in 0..5) {
            val a = TAU*i/6f + b.p.x
            val r = wave*(1f+.12f*sin(a*7f))
            arc(pos,r,.038f*(1f-t),if(i%2==0) MILK else b.rgb,a+t,.72f*(1f-t))
            glint(pos+(right*cos(a)+up*sin(a))*r+front*.07f,b.size*.27f*sin(TAU*.5f*t))
        }
    }

    private fun flight(shot: Shot,fx: Flight) {
        val age = fx.age
        if (age>=.34f) return
        val color = shot.ink.rgb
        val start = shot.lines.first().start
        if (age<.16f) {
            val t = age/.16f
            val p = start+(shot.lines.first().end-start).normalize()*.105f
            repeat(3) { arc(p,.024f+.058f*sqrt(t),.005f*(1f-t),color,it*TAU/3+t,1.59f) }
        }
        shot.lines.forEachIndexed { i,line ->
            val delta = line.end-line.start
            val axis = V.cross(delta,V.UP).normalize()
            if (shot.ink==Ink.VOLT) {
                val begin = if(i==0) 0f else fx.arrival(i-1)
                val t = ((age-begin)/.146f)
                if (t !in 0f..1f) return@forEachIndexed
                val lead = min(1f,(age-begin)/(fx.arrival(i)-begin))
                fun zap(f: Float): V {
                    val u = lead*f
                    val wiggle = sin(TAU*.5f*u)*(.075f*sin(u*33f+i)+.032f*sin(u*79f+t*6f))
                    return line.start+delta*u+axis*wiggle+V.UP*(wiggle*.86f)
                }
                ribbon(24,.029f*(1f-t),color,true) { zap(it) }
                ribbon(24,.011f*(1f-t),MILK,true) { zap(it)+V.FORWARD*.014f }
                glint(zap(1f),projectedRadius(.115f*(1f-t),-zap(1f).z))
            } else {
                val t = age/fx.arrival(0)
                if (t>=2.2f) return@forEachIndexed
                val head = min(1f,t)
                val tail = max(0f,(t-.46f)/1.74f)
                val fan = shot.ink==Ink.FAN || shot.ink==Ink.BASIC
                val w = (if(fan) .031f else .05f)*(1f-tail)*(.19f+.81f*head)
                val bend = V.UP*(if(fan && i!=0) .23f else .12f)+axis*(when(i){1 -> .21f; 2 -> -.21f; else -> -.078f})
                fun curve(f: Float): V {
                    val u = tail+(head-tail)*f
                    return line.start+delta*u+bend*(4f*u*(1f-u))
                }
                ribbon(22,w,color,true) { curve(it) }
                ribbon(22,w*.32f,MILK,true) { curve(it)+V.FORWARD*(w*.52f)+V.UP*(w*.18f) }
                if (t<1.06f) drops.add(curve(1f),w*1.83f,color,delta)
                if (!fan) {
                    ribbon(28,w*.21f,0xffedab,true) {
                        val a = it*TAU*1.55f+age*25f
                        curve(it)+(V.UP*sin(a)+axis*cos(a))*(.081f*sin(.5f*TAU*it))
                    }
                }
            }
        }
        if (shot.ink==Ink.WAVE && shot.hits.isNotEmpty() && age>fx.arrival(0)) {
            val t = (age-fx.arrival(0))/.25f
            for (i in 0..4) arc(shot.lines[0].end,1.41f*sqrt(t),.032f*(1f-t),color,TAU*i/5+t*.5f,.99f)
        }
    }

    private fun sights(controls: Controls,game: Round,input: HandsFrame) {
        val path = controls.pen.path
        if (path.isNotEmpty()) {
            if (path.size>1) {
                ribbon(path.lastIndex,.0022f,CYAN) { path[(it*path.lastIndex).roundToInt()] }
                ribbon(path.lastIndex,.00073f,MILK) { path[(it*path.lastIndex).roundToInt()]+V.FORWARD*.0025f }
            }
            drops.add(path.last(),.004f,MILK)
        } else if (input.pen!=null && controls.lesson.prompt==Prompt.PINCH) {
            drops.add(input.pen.point,.007f,CYAN)
        }
        val ray = controls.ray ?: return
        if (game.phase==Phase.TITLE || game.phase==Phase.SELECT || game.phase==Phase.END || controls.lesson.prompt==Prompt.HIT) return
        val blocking = game.phase==Phase.PLAY && game.attack.targeted(ray)
        val target = if(blocking) null else game.target(ray)
        val color = if (blocking) 0xffca56 else game.ink.rgb
        drops.add(ray.origin,.011f,color)
        val center = if(blocking) checkNotNull(game.attack.orb) else target?.at ?: ray.origin + ray.direction*3.3f
        val r = if(blocking) .203f else if (target==null) .082f else target.radius*1.41f
        val turn = tide.clock*.41f
        brackets(center,r,.02f,BLACK,turn)
        brackets(center+V.FORWARD*.018f,r,.01f,color,turn)
        if (target==null) glint(center,.026f)
        for (i in 1..6) {
            val p = ray.origin+(center-ray.origin)*(.083f*i+.063f*(tide.clock*1.86f%1f))
            drops.add(p,.002f+.00086f*i,if(i%3==0) MILK else color)
        }
        for (i in 0 until min(6,game.ammo)) {
            val a = TAU*i/6f+tide.clock*1.7f
            drops.add(ray.origin+V(.032f*cos(a),.032f*sin(a),-.037f),.0053f,color)
        }
    }

    // A pair of soft gloves seen from the player's side. The index curls
    // toward the thumb, while the three smaller fingers remain extended.
    private fun mitten(center: V,side: Float,open: Float,cuff: Int) {
        fun part(cx: Float,cy: Float,cz: Float,rx: Float,ry: Float,rz: Float,
                 lean: Float=0f,curl: Float=0f,c: Int=MILK) {
            val slices = 12
            for (j in 0..8) {
                val v = (j-4)*TAU/16
                val y = sin(v)
                val radius = cos(v)
                for (i in 0..slices) {
                    val a = TAU*i/slices
                    val x = radius*cos(a)
                    val z = radius*sin(a)
                    val q = V(side*(cx+x*rx+lean*y+curl*y*y),cy+ry*y,cz+rz*z)
                    val k = ink.vertex(center+q,c,.37f+.65f*max(0f,.7f*z+.49f*y-.39f*x*side))
                    if(i>0 && j>0) ink.quad(k-slices-2,k-1,k,k-slices-1)
                }
            }
        }
        part(.034f,-.146f,0f,.104f,.073f,.068f,c=BLACK)
        part(.034f,-.13f,.008f,.107f,.065f,.07f,c=cuff)
        part(.038f,-.03f,0f,.126f,.135f,.071f)
        for (j in 0..2) {
            part(.156f-.058f*j,.073f+.022f*j,-.01f,
                .032f,.09f+.016f*j,.037f,.033f-.013f*j)
        }
        val gap = .086f*open
        part(-.042f,.082f+.018f*open,.014f,.039f,.108f+.016f*open,.04f,-.043f,-.029f)
        part(-.114f,.145f+gap*.38f,.022f,.042f,.064f+gap*.28f,.04f,.002f,.022f)
        part(-.092f,-.009f-gap*.25f,.032f,.049f,.107f-gap*.27f,.048f,-.05f,.019f)
        if (open<.15f) glint(center+V(-side*.134f,.088f,.104f),.059f,0xffc756)
    }

    private fun demonstrate(lesson: Lesson,grip: Grip) {
        val t = tide.clock
        val p = V(0f,-.091f,-2.16f)
        when (lesson.prompt) {
            Prompt.HELLO,Prompt.HANDS,Prompt.PINCH,Prompt.OPEN -> {
                for (i in listOf(-1,1)) {
                    if (lesson.prompt==Prompt.PINCH && i.toFloat()==grip.side || lesson.prompt==Prompt.OPEN && i.toFloat()!=grip.side) continue
                    val both = lesson.prompt==Prompt.HELLO || lesson.prompt==Prompt.HANDS
                    val center = if(both) p+V(.274f*i,.019f,0f) else p
                    val open = if(both || lesson.prompt==Prompt.OPEN) 1f else max(0f,sin(3.5f*t))
                    mitten(center,i.toFloat(),open,if(i<0) CYAN else 0xffbe60)
                }
            }
            Prompt.DRAW,Prompt.SMALL,Prompt.CLOSE,Prompt.RELEASE -> {
                val u = if(lesson.prompt==Prompt.RELEASE) 1f else min(1f,lesson.age%2.45f/1.83f)
                val r = .082f
                for (i in 0..19) arc(p,r,.004f,0xfff2bc,TAU*i/20f,.19f)
                arc(p,r,.009f,CYAN,0f,u*TAU)
                drops.add(p+V(cos(u*TAU),sin(u*TAU),0f)*r,.029f,MILK)
            }
            Prompt.HIT -> for (i in 0..8) {
                val a = TAU*i/9f+t*.47f
                glint(p+V(cos(a)*.39f,sin(a)*.2f,0f),.025f*(1f+sin(t*4+i)),0xffcf77)
            }
            else -> Unit
        }
    }

    private fun beam(laser: Laser) {
        if (!laser.active && laser.hold==0f) return
        val (p,d)=laser.ray
        val side=V.cross(d,V.UP).normalize()
        val up=V.cross(side,d)
        fun radial(a: Float) = side*cos(a)+up*sin(a)
        val t=LASER_DURATION-laser.remaining
        val edge=0xff6aa7
        val gold=0xffdc68
        val muzzle=p+d*.219f-V.UP*.083f
        if (!laser.active) {
            val q=laser.hold/CLASP_TIME
            val r=.117f-.078f*q
            repeat(3) { j ->
                val a=TAU*j/3+q*2.5f
                arc(muzzle,r,.006f,if(j==0) CYAN else gold,a,1.71f)
                glint(muzzle+radial(a)*r,.018f)
            }
            glint(muzzle,.042f*q,gold)
            return
        }
        val force=beamForce(t)
        val reach=9.6f*min(1f,.12f+t*11f)
        val tip=p+d*reach
        val flare=.114f*sqrt(force)
        // Layer the bright core, twisting colored filaments and traveling
        // rings in world space. Flares grow away from the player's eyes.
        fun at(u: Float) = muzzle+(tip-muzzle)*u
        ribbon(16,.074f*force,0x4547cf) { at(it) }
        ribbon(16,.058f*force,CYAN) { at(it)+up*.005f }
        ribbon(16,.033f*force,MILK) { at(it)+up*.012f }
        for(j in 0..3) {
            val c=when(j) { 0 -> gold; 1 -> edge; 2 -> MILK; else -> CYAN }
            ribbon(42,.020f*force,c,true) { u ->
                val a=TAU*(2.66f*u+j*.25f)-t*10f
                at(u)+radial(a)*((.087f+.355f*u)*force)
            }
        }
        for (j in 0..3) {
            val u=(t*1.14f+j*.25f)%1f
            val r=(.098f+.453f*u)*force
            val center=at(u)
            for(k in 0..2) ribbon(11,.009f*force*(1+u),if(k==0) gold else CYAN,true) { q ->
                center+radial((k+q*.84f)*TAU/3-t*4f)*r
            }
        }
        repeat(5) { j ->
            val a=t*7f+TAU*j/5
            val c=if(j%2==0) gold else CYAN
            arc(muzzle,flare,.010f*force,c,a,1.04f)
            glint(muzzle+radial(a)*flare,.013f*force,MILK)
        }
        glint(muzzle,flare*.93f)
        // Branches of electric ink peel away from the core.
        for (j in 0..3) {
            val a=j*(TAU/4)+t*1.57f
            val step=(t*22).toInt()
            fun bolt(u: Float): V {
                val twist=sin(u*47f+step+j)*.44f+sin(u*75f+step*3f)*.31f
                val r=(.139f+.59f*u)*(.86f+twist*.42f)*force
                return at(u)+radial(a+twist)*r
            }
            ribbon(22,.014f,if(j%2==0) CYAN else 0xff5588,true) { bolt(it) }
            ribbon(22,.0057f,MILK,true) { bolt(it)-d*.024f }
        }
        if (t<.38f) {
            val q=t/.38f
            repeat(7) { j ->
                arc(muzzle,.034f+.175f*q,.01f*(1-q),gold,j*TAU/7,.73f)
            }
        }
        repeat(12) { j ->
            val a=2.4f*j+t*3f
            val u=(t*1.65f+j*.413f)%1f
            val off=radial(a)*((.096f+.64f*u)*force)
            ribbon(3,.008f*force,if(j%2==0) MILK else gold,true) { at(u*(.8f+.2f*it))+off }
        }
    }

    private fun incoming(attack: Attack) {
        attack.charging?.let { f ->
            val t = (attack.clock/.75f).coerceIn(0f,1f)
            val front = (-f.at).normalize()
            val p = f.at+front*f.radius
            drops.add(p-V.UP*(f.radius*.34f),.016f+.13f*t,attack.color)
            repeat(3) { i ->
                arc(p,f.radius*(2.15f-t),.027f,0xff9465,TAU*i/3+4*t,1.52f)
            }
            glint(f.at+V.RIGHT*(1.64f*f.radius),.082f+.07f*t,0xffd675)
        }
        attack.orb?.let { p ->
            val t = attack.clock*4
            drops.add(p,.155f,attack.color,V.FORWARD*1.6f)
            repeat(2) { i ->
                arc(p,.185f,.011f,0xffbf66,t+i*TAU/2,2.48f)
                val angle = i*TAU/2-t
                drops.add(p+V(cos(angle),sin(angle),-.83f)*.19f,.033f,MILK)
            }
        }
        if (damageTime<.53f) {
            val t = damageTime/.53f
            val r = .24f+.32f*sqrt(t)
            repeat(6) { i ->
                val a = i*TAU/6
                arc(struck,r,.023f*(1f-t),0xff895f,a,.89f)
                glint(struck+V(cos(a),sin(a),0f)*r,.063f*(1f-t),0xffda80)
            }
        }
    }

    fun update(dt: Float,game: Round,input: HandsFrame,controls: Controls,shot: Shot?,fx: Feedback) {
        tide.tick(dt)
        tint = game.ink.rgb
        for (hit in fx.impacts) {
            if (hit.popped) tide.burst(hit.at,hit.foe.kind.pigment,hit.foe.kind.radius*(if(game.laser.active) 1.37f else 1f))
            if (hit.shieldBroken) tide.burst(hit.at,MILK,.27f)
        }
        sprayTime -= dt
        if (shot!=null && !shot.laser && !shot.parried && shot.hits.isEmpty() && sprayTime<=0f) {
            tide.spray(shot.lines[0].end,shot.ink.rgb,.53f)
            sprayTime = .28f
        }
        damageTime += dt
        if (!controls.paused && game.phase==Phase.PLAY && game.attack.damage>0) {
            struck = checkNotNull(game.attack.impact)
            damageTime = 0f
        }
        if (game.phase==Phase.PLAY && !controls.paused) {
            for (f in game.foes) if (f.age in 0f..<dt && f.hp>0 && f.kind.elite) {
                tide.spray(f.at,f.kind.weakness.rgb,1.9f)
            }
        }
        for (active in fx.flights) if (!active.shot.laser) flight(active.shot,active)
        beam(game.laser)
        cannon.update(game.laser,fx)
        if (shot?.laser==true && (sprayTime<=0f || game.laser.remaining==LASER_DURATION)) {
            val axis=game.laser.ray
            val center=axis.origin+axis.direction*5.4f
            val side=V.cross(axis.direction,V.UP).normalize()*.67f
            val accent=game.laser.remaining==LASER_DURATION || game.laser.remaining<.24f
            for (sign in listOf(-1f,1f)) {
                tide.spray(center+side*sign,if (sign<0) CYAN else 0xffad52,if(accent) 1.67f else .94f)
            }
            sprayTime=.27f
        }
        if(shot?.finale==true) {
            for (i in -3..3) {
                val p=V(i*1.48f,SEA,-5f-.43f*abs(i))
                tide.spray(p,if (i%2==0) 0xff6092 else CYAN,1.88f)
            }
        }
        if (game.phase==Phase.PLAY) incoming(game.attack)
        fx.parry?.let { tide.burst(it.lines.first().end,0x78e0ff,.19f) }
        for (b in tide.bursts) burst(b)
        for (active in fx.flights) {
            val t = (active.age-(if(active.shot.laser) .032f else .093f))/.152f
            if (t !in 0f..1f) continue
            for (hit in active.shot.hits) if (!hit.popped) {
                val core = hit.at-hit.at.normalize()*hit.foe.radius
                for (i in 0..2) {
                    val a = i*TAU/3+active.age*8f
                    glint(core+V(cos(a),sin(a),0f)*(.09f+t*.25f),.081f*(1f-t),active.shot.ink.rgb)
                }
            }
        }
        for (d in tide.drops) drops.add(d)
        val time = tide.clock
        val beat = game.pulse
        for ((i,buoy) in lamps.withIndex()) {
            val j = i%3
            val x = (if (i>=3) 1f else -1f)*(3.42f+.16f*j)
            val z = -4.7f-2.25f*j
            val y = SEA+tide.swell(x,z)+tide.wake(x,z)
            val pos = V(x,y,z)
            buoy.place(pos,roll=3.2f*sin(time*2f+i)+22f*(y-SEA))
            val on = game.phase==Phase.PLAY && game.streak > j*2
            val glow = if (game.laser.active) CYAN else if (game.laser.ready) 0xffd66a else if (on) tint else 0xffd698
            val r = .52f+.115f*((time+j)%1.7f)+beat*.096f
            repeat(3) { arc(pos+V.UP*.046f,r,.012f+.011f*beat,glow,time*.54f+TAU*it/3,1.58f,true) }
            if (on) {
                drops.add(pos+V.UP*1.42f,.058f+.016f*beat,glow)
                arc(pos+V.UP*.96f,.269f+.064f*beat,.012f,glow,time,TAU,true)
            }
        }
        if (game.phase==Phase.READY || game.phase==Phase.PLAY) {
            for (f in game.foes) if (f.hp>0 && f.armor>0) {
                val r = f.radius*1.51f
                brackets(f.at,r,.021f,f.kind.weakness.rgb,-time)
                for (i in 0 until f.armor) {
                    val a = TAU*i/3f+time*2f
                    drops.add(f.at+V(r*cos(a),r*sin(a),.14f),.069f,f.kind.weakness.rgb)
                }
            }
        }
        if (controls.lesson.active && !controls.settings) demonstrate(controls.lesson,controls.grip)
        sights(controls,game,input)
        water.update(tide)
        drops.submit()
        ink.submit()
    }
}
