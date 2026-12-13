package io.inkrush.space

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.game.*
import kotlin.math.*

// Emulator only. The synthetic fingertips go through the real recognition,
// aim, lesson, scoring and animation paths.
class StageInput(arena: Entity) {
    private var time = 0f
    private var resultTime = 0f
    private var readyTime = 0f
    fun start() {}
    fun stop() {}

    val headPointer=false
    fun gaze(head: Ray,dt: Float): Ray? {
        if (BuildConfig.BENCH) return null
        val button=when {
            resultTime>7f && resultTime<8.1f -> Choice.GUIDE
            resultTime>5f && resultTime<6.1f -> Choice.EXIT
            time in 1.7f..2.66f || time in 5.24f..6.2f -> Choice.SETTINGS
            time in 3.42f..4.38f -> Choice.RIGHT
            time in 6.88f..7.9f -> Choice.LEFT
            time in 8.97f..10f -> Choice.START
            else -> return null
        }
        return Ray(head.origin,(button.position-head.origin).normalize())
    }

    fun sample(dt: Float, game: Round, grip: Grip): HandsFrame {
        time += dt
        if (game.phase==Phase.END || resultTime>0f) resultTime+=dt
        val start=if (BuildConfig.BENCH) 3f else 10.85f
        if (time<start || resultTime in .001f..10f) return HandsFrame(null,null,null)
        // Bring the two closed palms together, then sweep across the lane.
        readyTime = if(game.laser.ready) readyTime+dt else 0f
        if (game.laser.active || readyTime>1.15f) {
            val u=if(game.laser.active) 1f-game.laser.remaining/LASER_DURATION else 0f
            val x=.27f*sin(6.283f*u)
            val center=V(x,-.17f+.039f*sin(12.566f*u),-.41f)
            val l=center-V.RIGHT*.055f
            val r=center+V.RIGHT*.055f
            return grip.frame(Tip(l,.038f),Tip(r,.038f),V.BACK,V.BACK,claspCenter(l,r))
        }
        val t = if (resultTime>0f) resultTime-42.7f else time-start
        val practice = t<0f
        val beat = if (practice) resultTime-15.2f else t%4.8f
        val hand = V(.19f*grip.side,-.18f,-.5f)
        val intercept = !BuildConfig.BENCH && game.seconds in 13f..38f && game.attack.clock>.46f
        val target = game.attack.orb?.takeIf { intercept } ?: game.foes.filter { it.hp>0 && (BuildConfig.BENCH || it.age>.52f) }.minByOrNull {
            if (it.kind.elite && it.age>1.7f) -1f else abs(it.at.x)*.47f-it.at.z
        }?.at ?: V(0f,0f,-4f)
        val a = if (practice) ((beat-1f)/2.05f).coerceIn(0f,1f) else (beat/1.38f).coerceAtMost(1f)
        val p = when (if(practice) 0 else (t/4.8f).toInt()%3) {
            0 -> V(cos(6.283f*a),sin(6.283f*a),0f)
            1 -> V(2*a-1f,2f*abs(2*a-1f)-1f,0f)
            else -> when {
                a < .3f -> V(a/.15f-1f,1f,0f)
                a > .7f -> V((a-.7f)/.15f-1f,-1f,0f)
                else -> V(1f-(a-.3f)*5f,1f-(a-.3f)*5f,0f)
            }
        }
        val draw = if(practice) beat in 0f..5.08f else beat<1.4f
        val fire = when {
            practice -> resultTime in 29.2f..29.7f
            BuildConfig.BENCH && t<19.2f -> beat in 2.1f..2.2f && t<3f
            BuildConfig.BENCH -> beat in 2.1f..4.2f
            t in 4.9f..7.5f || t in 17f..21f -> false
            t in 22f..31.5f || t in 39f..47f -> true
            else -> beat in 2.1f..4.74f
        }
        val pen = Tip(V(-.154f*grip.side,-.045f,-.48f)+p*(if(BuildConfig.BENCH) .09f else .017f), if(draw) .018f else .072f)
        val aim = if(BuildConfig.BENCH && t<19.2f) V(0f,4f,-3f) else if(practice) target+V(1.23f,-.47f,0f)*((25.68f-resultTime)*.6f).coerceIn(0f,1f) else target
        return HandsFrame(pen,Tip(hand,if(fire) .017f else .076f),aim-hand)
    }
}
