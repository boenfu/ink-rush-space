package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*

data class Tip(val point: V, val gap: Float)
data class HandsFrame(val pen: Tip?, val trigger: Tip?, val aim: V?, val needPermission: Boolean = false,val clasp: V? = null)

enum class Grip(val side: Float,val shooter: String,val artist: String) {
    LEFT(-1f,"左手","右手"), RIGHT(1f,"右手","左手");

    fun frame(left: Tip?,right: Tip?,leftAim: V?,rightAim: V?,clasp: V?=null) =
        if (this==LEFT) HandsFrame(right,left,leftAim,clasp=clasp) else HandsFrame(left,right,rightAim,clasp=clasp)
}

class Controls(private val game: Round, firstTime: Boolean = false, initial: Grip = Grip.LEFT) {
    var grip = initial
        private set
    var settings = false
        private set
    val menu=GazeMenu()
    private val main=listOf(Choice.GUIDE,Choice.START,Choice.SETTINGS)
    private val hands=listOf(Choice.LEFT,Choice.RIGHT,Choice.HOME)
    private val skip=listOf(Choice.SKIP)
    private val home=listOf(Choice.HOME)
    private val results=listOf(Choice.EXIT,Choice.AGAIN)
    val choices: List<Choice> get() = when {
        lesson.active -> skip
        settings -> hands
        game.phase==Phase.TITLE -> main
        game.phase==Phase.SELECT -> home
        game.phase==Phase.END && game.resultAge>=1.75f -> results
        else -> emptyList()
    }
    var lesson = Lesson(firstTime)
        private set
    val pen = Pen()
    private val trigger = Pinch()
    private var armed = false
    var ray: Ray? = null
        private set
    var paused = false
        private set
    var loaded: Ink? = null
        private set

    private fun resetHands() {
        pen.sample(null,1f)
        trigger.update(1f)
        armed=false
        ray=null
    }

    private fun select(action: Choice) {
        resetHands()
        settings=action==Choice.SETTINGS
        when (action) {
            Choice.SETTINGS -> Unit
            Choice.LEFT -> grip=Grip.LEFT
            Choice.RIGHT -> grip=Grip.RIGHT
            Choice.GUIDE -> lesson=Lesson(true)
            Choice.START,Choice.AGAIN -> game.chooseInk()
            Choice.EXIT,Choice.HOME,Choice.SKIP -> {
                game.leavePractice()
                lesson=Lesson(false)
            }
        }
    }

    fun update(dt: Float,input: HandsFrame,head: V,yawRadians: Float,gaze: Ray?=null): Shot? {
        val (drawing,shooting,aim) = input
        loaded = null
        paused = game.phase==Phase.PLAY && drawing==null && shooting==null
        game.tick(dt,!paused,head,input.clasp)
        val action=menu.update(dt,gaze,if (pen.path.isEmpty()) choices else emptyList())
        if (action!=null) {
            select(action)
            return null
        }
        if (settings || game.phase==Phase.END) {
            resetHands()
            return null
        }
        if (game.laser.active || game.laser.hold>0f) {
            resetHands()
            return if (!paused && game.laser.active) game.fire(game.laser.ray) else null
        }
        loaded = pen.sample(if(game.phase!=Phase.PRACTICE) drawing?.point else null,drawing?.gap ?: 1f)
        val wasLesson = lesson.active
        val wasDown = trigger.down
        trigger.update(shooting?.gap ?: 1f)
        if (shooting==null) armed = false
        else if (!trigger.down || game.phase==Phase.PLAY) armed = true
        ray = if (shooting==null) null else aimRay(dt,shooting,aim,head,yawRadians,wasDown)
        val practice = lesson.update(dt,game,input,pen,loaded,ray,trigger.down,armed)
        if (wasLesson || lesson.active) return practice
        loaded?.let { game.load(it) }
        if (armed && trigger.down) return game.fire(checkNotNull(ray))
        return null
    }

    private fun aimRay(dt: Float, tip: Tip, aim: V?, head: V, yaw: Float, wasDown: Boolean): Ray {
        val offset = .15f*grip.side
        val shoulder = head + V(offset*cos(yaw),-.15f,-offset*sin(yaw))
        val dir = (aim ?: (tip.point-shoulder)).normalize()
        val prev = ray ?: return Ray(tip.point,dir)
        if (!wasDown && trigger.down) return prev
        val alpha = 1f - exp(-dt*21f)
        return Ray(prev.origin+(tip.point-prev.origin)*alpha,
            (prev.direction+(dir-prev.direction)*alpha).normalize())
    }
}
