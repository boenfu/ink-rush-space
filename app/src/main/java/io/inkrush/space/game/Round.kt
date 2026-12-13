package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*

enum class Phase { TITLE, SELECT, PRACTICE, READY, PLAY, END }
enum class Kind(
    val radius: Float, val hp: Int, val points: Int, val pigment: Int,
    private val wave: Int, private val fan: Int, private val volt: Int, val title: String = ""
) {
    DJ   (.32f, 6, 100,0xe94286, 3,1,2),
    PUNK (.29f, 7, 150,0x36d8b7, 1,3,2),
    MANTA(.30f, 8, 220,0x628dff, 2,1,4),
    PUFF (.31f,10, 280,0xffc450, 4,2,1),
    KING (.44f,24, 800,0xff804b, 2,4,1,"金冠团长"),
    ABYSS(.56f,36,1800,0x995cea, 1,2,4,"深海领主");

    val elite = title.isNotEmpty()
    fun damage(ink: Ink) = when (ink) {
        Ink.WAVE -> wave
        Ink.FAN -> fan
        Ink.VOLT -> volt
        Ink.BASIC -> 1
    }
    val weakness = Ink.entries.maxBy { damage(it) }
}

data class Ray(val origin: V, val direction: V)
data class Line(val start: V, val end: V)
data class Hit(val foe: Foe, val at: V, val points: Int, val popped: Boolean, val shieldBroken: Boolean, val damage: Int)
data class Shot(val ink: Ink, val lines: List<Line>, val hits: List<Hit>, val parried: Boolean = false, val laser: Boolean = false,
                val finale: Boolean = false, val parryPoints: Int=0)

class Foe(val kind: Kind, private val lane: Float, private val elevation: Float, val delay: Float) {
    var hp = 0
    var armor = 0
    var at = V.ZERO
    var age = 0f
    private var wave = 0
    val radius get() = kind.radius * if (kind==Kind.PUFF) 1f+.35f*sin(age*2.8f).pow(4) else 1f

    fun reset(delay: Float) {
        hp = 0
        armor = 0
        age = -delay
        wave = 0
        if (delay == 0f) advance(0f, 0f)
    }

    fun retreat() {
        hp = 0
        age = if (kind.elite) -90f else -1.15f
        wave++
    }

    fun advance(dt: Float, progress: Float, eye: V=V.ZERO) {
        age += dt
        if (age < 0f) return
        if (hp == 0) {
            hp = kind.hp
            if (kind.elite) armor = 3
        }
        val pace = (if (kind==Kind.PUNK) .51f else .35f)*(1f+.3f*progress)
        // Approach from the outer lane, then sweep back in a continuous arc.
        var distance = 5.63f+1.61f*cos(age*pace)+.38f*abs(lane)
        val phase = lane*6f + age * 1.6f + wave*2.3f
        var angle = lane + (.055f + .05f*progress)*sin(phase)
        var y = elevation + .19f*sin(phase*1.2f) + .12f*sin(wave*2f)
        when (kind) {
            Kind.PUNK -> y += .33f*abs(sin(age*2.6f))
            Kind.MANTA -> angle += .46f*sin(age*1.25f+lane*3)
            Kind.PUFF -> distance += .17f*sin(phase)
            Kind.KING,Kind.ABYSS -> {
                distance = 5.86f+1.18f*cos(age*.41f)
                angle = .26f*sin(.86f*age)
                if (age < .87f) {
                    val t = age / .87f
                    y = SEA + (y - SEA)*(1f - (1f-t).pow(3)) + .47f*sin(3.14159f*t)
                }
                if (age > 18f && kind==Kind.KING) retreat()
            }
            Kind.DJ -> Unit
        }
        if (age<1.05f && !kind.elite) {
            y -= (y-SEA)*(1f-age/1.05f).pow(3)
        }
        at = V(sin(angle)*distance,y,-cos(angle)*distance)
        keepDistance(eye)
    }

    fun keepDistance(eye: V) {
        val delta = at-eye
        val minimum = 3.76f+(1f-age/4f).coerceIn(0f,1f)*2.72f
        if (delta.z>-.8f) at = eye+V.BACK*minimum
        else if (delta.length()<minimum) at = eye+delta.normalize()*minimum
    }
}

class Round(initialBest: Int=0) {
    var best=initialBest
        private set
    var previousBest=initialBest
        private set
    var resultAge=0f
        private set
    val newRecord get() = phase==Phase.END && score>previousBest
    val countdown get() = if (phase==Phase.PLAY && seconds<=10f) ceil(seconds).toInt() else 0

    fun chooseInk() {
        phase=Phase.SELECT
    }

    var laser = Laser()
        private set
    var attack = Attack()
        private set
    var phase = Phase.TITLE
        private set
    var ink = Ink.WAVE
        private set
    var ammo = 0
        private set
    var score = 0
        private set
    var streak = 0
        private set
    var seconds = 60f
        private set
    // Tide has 144 beats per minute, with the first kick 110 ms into the take.
    val pulse: Float get() {
        if (phase!=Phase.PLAY) return 0f
        val beat=(60f-seconds-.11f)*2.4f
        if (beat<0f) return 0f
        return (1f-(beat%1f)*1.5f).coerceAtLeast(0f).pow(2)
    }
    val multiplier get() = min(5, 1 + (streak-1).coerceAtLeast(0)/3)
    val foes = listOf(
        Foe(Kind.DJ,0f,0f,0f), Foe(Kind.PUNK,-.29f,.31f,0f), Foe(Kind.PUFF,.29f,-.32f,0f),
        Foe(Kind.MANTA,-.58f,-.38f,1.2f), Foe(Kind.DJ,.61f,.38f,2.8f),
        Foe(Kind.KING,0f,.47f,9f), Foe(Kind.PUNK,-.79f,.23f,19f),
        Foe(Kind.MANTA,.48f,-.24f,28f), Foe(Kind.ABYSS,0f,.27f,38f)
    )
    private var cooldown = 0f
    private var comboTime = 0f

    fun practice(type: Ink) {
        phase = Phase.PRACTICE
        cooldown = 0f
        ink = type
        ammo = type.rounds
        foes.forEach { it.reset(1f) }
        foes.first { it.kind==Kind.MANTA }.apply {
            reset(0f)
            hp = 1
            age = 6f
            at = V(0f,0f,-4.35f)
        }
    }

    fun leavePractice() {
        phase = Phase.TITLE
        ammo = 0
        streak = 0
        foes.forEach { it.reset(1f) }
    }

    fun load(type: Ink) {
        if (phase == Phase.TITLE || phase == Phase.SELECT || phase == Phase.END) {
            phase = Phase.READY
            score = 0
            streak = 0
            cooldown = 0f
            seconds = 60f
            attack = Attack()
            foes.forEach { it.reset(it.delay) }
            // Ready targets have cleared the water before the clock starts.
            for(f in foes) if (f.hp>0) f.advance(1.05f,0f)
        }
        ink = type
        ammo = type.rounds
    }

    fun tick(dt: Float, tracked: Boolean, eye: V=V.ZERO, clasp: V?=null) {
        if (phase==Phase.READY || phase==Phase.PRACTICE) {
            for (f in foes) if (f.hp>0) f.keepDistance(eye)
        }
        if (phase==Phase.END) resultAge+=dt
        if (phase != Phase.PLAY) return
        val emitting = laser.active
        laser.tick(if(tracked) dt else 0f,if(tracked) clasp else null,eye)
        if (emitting!=laser.active) cooldown=0f
        if (!tracked) return
        seconds = (seconds - dt).coerceAtLeast(0f)
        cooldown = (cooldown-dt).coerceAtLeast(-min(dt,.02f))
        comboTime -= dt
        if (comboTime <= 0f) streak = 0
        if (seconds <= 0f) {
            laser=Laser()
            previousBest=best
            best=max(score,best)
            resultAge=0f
            phase = Phase.END
            return
        }
        for (foe in foes) foe.advance(dt, 1f - seconds/60f,eye)
        attack.tick(dt,foes,eye)
        if(attack.damage>0 && attack.shield==0) streak = 0
    }

    fun target(ray: Ray): Foe? {
        var best: Foe? = null
        var nearest = Float.POSITIVE_INFINITY
        for (foe in foes) {
            if (foe.hp == 0) continue
            val delta = foe.at - ray.origin
            val depth = V.dot(delta, ray.direction)
            if (depth <= 0f || depth >= nearest) continue
            // Extend the apparent radius by about two degrees to absorb pinch jitter.
            if ((delta - ray.direction*depth).length() <= foe.radius + .038f*depth) {
                best = foe
                nearest = depth
            }
        }
        return best
    }

    fun fire(ray: Ray): Shot? {
        if ((cooldown>0f && !laser.finaleDue) || phase==Phase.END || phase==Phase.TITLE || phase==Phase.SELECT) return null
        if (laser.active) return sweep()
        val practice = phase==Phase.PRACTICE
        if (!practice) phase = Phase.PLAY
        val fired = ink
        cooldown += fired.cooldown
        if (ammo>0 && --ammo==0) ink = Ink.BASIC
        if (!practice && attack.targeted(ray)) {
            val at = checkNotNull(attack.orb)
            attack.intercept()
            score += 80*multiplier
            return Shot(fired,listOf(Line(ray.origin,at)),emptyList(),parried=true,parryPoints=80*multiplier)
        }
        val struck = linkedSetOf<Foe>()
        val lines = mutableListOf<Line>()
        fun cast(r: Ray): Foe? {
            val foe = target(r)
            lines += Line(r.origin, foe?.at ?: (r.origin + r.direction*8f))
            if (foe != null) struck += foe
            return foe
        }
        val first = cast(ray)
        when (fired) {
            Ink.BASIC -> Unit
            Ink.FAN -> {
                val offset = V.cross(ray.direction,V.UP).normalize()*.285f
                cast(Ray(ray.origin,(ray.direction+offset).normalize()))
                cast(Ray(ray.origin,(ray.direction-offset).normalize()))
            }
            Ink.WAVE -> if (first != null) {
                foes.filterTo(struck) { it.hp > 0 && (it.at-first.at).length() < 1.55f }
            }
            Ink.VOLT -> if (first != null) {
                var from = first.at
                while (struck.size < 3) {
                    val next = foes.filter { it.hp > 0 && it !in struck }
                        .minByOrNull { (it.at-from).length() } ?: break
                    if ((next.at-from).length() > 2.8f) break
                    lines += Line(from,next.at)
                    struck += next
                    from = next.at
                }
            }
        }
        if (struck.isEmpty() && laser.tail<=0f) streak = 0
        return Shot(fired,lines,struck.map { hit(it,fired,practice) })
    }

    private fun sweep(): Shot {
        val finale=laser.finaleDue
        cooldown=if (finale) .10f else cooldown+.10f
        val ray=laser.ray
        val bubble=attack.orb?.takeIf { finale || laser.covers(it,.19f) }
        val parry=if (bubble==null) 0 else 80*multiplier
        if (bubble!=null) {
            attack.intercept()
            score+=parry
        }
        val hits=foes.filter { it.hp>0 && (finale || laser.covers(it.at,it.radius)) }.map { hit(it,ink,false) }
        val line=Line(ray.origin,bubble ?: ray.origin+ray.direction*10f)
        return Shot(ink,listOf(line),hits,parried=bubble!=null,laser=true,finale=finale,parryPoints=parry).also(laser::score)
    }

    private fun hit(foe: Foe,fired: Ink,practice: Boolean): Hit {
        streak++
        comboTime=3.3f
        val matched=foe.kind.weakness==fired
        if (!practice && matched && !laser.active) laser.charge()
        val armored=foe.armor>0
        val power=if (laser.finaleDue) FINALE_DAMAGE else if (laser.active) 6 else foe.kind.damage(fired)
        val damage=if (armored && !laser.finaleDue) 0 else min(foe.hp,power)
        if (armored) {
            foe.armor=if (matched || laser.active) 0 else foe.armor-1
        }
        foe.hp-=damage
        val broken=armored && foe.armor==0
        val popped=foe.hp==0
        val points=(if (popped) foe.kind.points else if (broken) 200 else 10*max(1,damage))*multiplier
        if (!practice) score+=points
        if (popped) foe.retreat()
        return Hit(foe,foe.at,if (practice) 0 else points,popped,broken,damage)
    }
}
