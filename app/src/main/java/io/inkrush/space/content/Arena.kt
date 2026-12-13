package io.inkrush.space.content

import android.content.Context
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.EulerAngles
import android.util.Log
import io.inkrush.space.BuildConfig
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.art.*
import io.inkrush.space.game.*
import kotlin.math.*

class Arena(private val root: Entity, context: Context) {
    private val scores = context.getSharedPreferences("scores",Context.MODE_PRIVATE)
    val game=Round(if (BuildConfig.REPLAY) 0 else scores.getInt("best",0))
    private val controls = Controls(game,
        !BuildConfig.REPLAY && autoGuide(scores.getBoolean("guideSeen",false),scores.getBoolean("trained",false),game.best),
        if (!BuildConfig.REPLAY && scores.getBoolean("shootRight",false)) Grip.RIGHT else Grip.LEFT)
    val inMenu get() = controls.choices.isNotEmpty()
    val grip get() = controls.grip
    private val feedback = Feedback()
    private val hud = Hud(root)
    private val effects = InkEffects(root)
    private val visor=Visor(root)
    private val festival=Festival(root)
    private val town = Waterfront(root)
    val sound = Soundscape(root,context)
    private val timings=FrameTimings()
    private val actors = mutableListOf<Actor>()
    private val lobby = root.child()
    private val guests = mutableListOf<Actor>()
    var ready = false
        private set

    suspend fun populate() {
        root.child(harbor())
        effects.populate(root)
        festival.populate(root)
        town.populate()
        root.child(Entity.loadSuspend("asset://stage.glb"))
        val cast = Kind.entries.associateWith { kind ->
            val model = Entity.loadSuspend("asset://${kind.name.lowercase()}.glb")
            lobby.child(model)
            model
        }
        for (foe in game.foes) {
            val copy = cast.getValue(foe.kind).clone(Entity.CloneOptions(true,true))
            actors += Actor(root.child(checkNotNull(copy)),actors.size+2)
        }
        for ((kind,model) in cast) {
            if (kind == Kind.DJ || kind == Kind.KING) guests += Actor(model,guests.size)
            else model.destroy()
        }
        hud.prepare()
        ready = true
    }

    fun close() { sound.close(); hud.close() }

    fun afterAnimation() {
        if (!ready) return
        actors.forEach { it.afterAnimation() }
        guests.forEach { it.afterAnimation() }
    }

    private val title = lobby.sticker(TextureResource.load("title.png"),2.36f,.91f)
    private var time = 0f

    fun frame(dt: Float, input: HandsFrame, eye: V, facing: Quat, gaze: Ray?,headPointer: Boolean) {
        if (time==0f && controls.lesson.active && !BuildConfig.REPLAY) scores.edit().putBoolean("guideSeen",true).apply()
        val yaw=EulerAngles.degreeToRadian(facing.toEulerAngles().yaw)
        time += dt
        val before = game.phase
        val oldGrip = grip
        val shot = controls.update(dt,input,eye,yaw,gaze)
        if (BuildConfig.REPLAY && controls.menu.confirmed!=null) Log.i("InkRush","Gaze ${controls.menu.confirmed}")
        if (grip!=oldGrip) {
            if (BuildConfig.REPLAY) Log.i("InkRush","Selected $grip")
            else scores.edit().putBoolean("shootRight",grip==Grip.RIGHT).apply()
        }
        feedback.update(dt,shot)
        effects.update(dt,game,input,controls,shot,feedback)
        visor.update(if (game.phase==Phase.PLAY) game.attack.stain else null,eye,facing)
        town.update(effects.tide)
        festival.update(game,feedback)
        sound.update(dt,game,controls,shot,before!=Phase.END && game.phase==Phase.END,effects.landing,feedback,eye,yaw)
        if (before != game.phase) {
            if (game.phase==Phase.PLAY) timings.reset()
            if (before==Phase.PLAY) Log.i("InkFrame","round $timings")
            if (BuildConfig.BENCH) {
                val bytes=android.os.Debug.getRuntimeStat("art.gc.bytes-allocated")
                val gc=android.os.Debug.getRuntimeStat("art.gc.gc-count")
                Log.i("InkPerf","MEM ${game.phase} $bytes $gc")
            }
            Log.i("InkRush","Phase ${game.phase}, score ${game.score}")
            if (game.newRecord && !BuildConfig.REPLAY) {
                scores.edit().putInt("best",game.best).apply()
            }
        }
        if (controls.loaded != null) Log.i("InkRush","Charged ${game.ink}")
        if (BuildConfig.REPLAY && shot != null) Log.i("InkRush","Hits ${shot.hits.size}, score ${game.score}")
        hud.update(dt,game,controls,input,headPointer,feedback)
        val welcome = game.phase == Phase.TITLE || game.phase == Phase.END || game.phase==Phase.SELECT
        val showLobby = welcome || controls.lesson.active
        if (lobby.selfEnabled!=showLobby) lobby.enabled = showLobby
        if (lobby.selfEnabled) {
            val lesson = controls.lesson.active || controls.settings || game.phase==Phase.SELECT
            if (title.selfEnabled!=(game.phase!=Phase.END)) title.enabled=game.phase!=Phase.END
            title.place(V(0f,(if(lesson) 1.1f else .694f)+.025f*sin(time*1.8f),-3.5f),
                if(lesson) .59f else if (game.phase==Phase.END) .7f else 1f)
        }
        guests.forEachIndexed { i, guest ->
            val side = if (i==0) -1f else 1f
            val jump=if(game.newRecord && game.resultAge<3.4f) abs(sin(5.54f*game.resultAge)) else 0f
            guest.update(dt,lobby.selfEnabled,V(side*2.16f,.105f+.104f*sin(time*2f+i)+.39f*jump, -4.15f),.391f + if (i==0 && sound.speaking) .012f*(1f+sin(time*21f)) else 0f,
                -side*32f+7f*sin(time),(9f+21f*jump)*side+5f*cos(time*1.8f),attention=if(game.newRecord) V(0f,.35f,-3f) else input.pen?.point ?: input.trigger?.point)
        }
        game.foes.forEachIndexed { i,f ->
            val d = eye-f.at
            val turn = atan2(d.x,d.z)*360f/TAU
            actors[i].update(dt,!welcome && (f.hp>0 || feedback.waiting(f)),f.at,f.radius,turn+4f*sin(time+i),7f*sin(time*2f+i),
                feedback.impacts.firstOrNull { it.foe===f }, charging=game.phase==Phase.PLAY && game.attack.charging===f)
        }
    }

    fun suspendTimings() {
        if (timings.all.samples>0 && game.phase==Phase.PLAY) Log.i("InkFrame","pause $timings")
        timings.pause()
    }

    fun noteFrame(start: Long,elapsedUs: Int) {
        if (game.phase!=Phase.PLAY) return
        if (controls.paused) {
            timings.pause()
            return
        }
        val alive=game.foes.count { it.hp>0 }
        val bursts=effects.tide.bursts.size
        val firing=feedback.flights.isNotEmpty()
        timings.frame(start/1000,elapsedUs,alive,firing,bursts>0,game.laser.active)
        if (BuildConfig.BENCH) {
            Log.i("InkPerf","$start $elapsedUs ${game.seconds} $alive ${PaintMesh.sent} $bursts ${if (firing) 1 else 0} ${game.laser.remaining}")
        }
    }
}
