package io.inkrush.space.content

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import io.inkrush.space.BuildConfig
import com.pico.spatial.core.ecs.ChannelAudioComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.art.child
import io.inkrush.space.game.*

// Leave room for a beam, a shattering target and a splash on the same beat.
private const val EFFECTS_GAIN = .62f
private const val BEAM_GAIN = .89f
private const val BATTLE_GAIN = .4f

internal val EFFECTS = listOf(
    "pen","charge","wave","fan","volt","basic","pop","ping","water","retry","bubble","shield",
    "parry","break","full","fuse","laser","smash","select","tick","chime","record","splat",
    "alert","enter","finish"
)

class Soundscape(root: Entity,context: Context) {
    private val backing = root.child().apply { components.set(ChannelAudioComponent(volume=1f)) }
    private val surf = backing.prepareAudio(AudioResource.load("surf","asset://audio/surf.wav"))
    private val tide = backing.prepareAudio(AudioResource.load("tide","asset://audio/tide.wav"))
    private var musicPaused = false
    // Short overlapping transients are decoded once. This avoids seeking or
    // waiting on the spatial audio service for every hit during rapid fire.
    private val effects = SoundPool.Builder().setMaxStreams(16).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val samples = EFFECTS.associateWith { name ->
        context.assets.openFd("audio/$name.wav").use { fd -> effects.load(fd,1) }
    }
    private var eye = V.ZERO
    private var yaw = 0f

    private var music: AudioPlayerController? = null
    private val speech = root.child().apply { components.set(ChannelAudioComponent(volume=.93f)) }
    private val phrases = Prompt.entries.flatMap { cue -> Grip.entries.map { cue.audio(it) } }
        .distinct().associateWith { AudioResource.load("guide_$it","asset://voice/$it.wav").apply { toGlobal() } }
    private var line: String? = null
    private var narrator: AudioPlayerController? = null
    private var repeated = false
    val speaking get() = narrator?.isPlaying()==true

    private fun trace(name: String,gain: Float,speed: Float=1f) {
        if (BuildConfig.REPLAY) Log.i("InkMix","$name $gain $speed")
    }

    private fun soundtrack(playing: Boolean,paused: Boolean) {
        val next = if (playing) tide else surf
        if (music!==next) {
            music?.stop()
            music = next
            val level = if (playing) BATTLE_GAIN else .24f
            next.setLoop(!playing)
            next.setVolume(level)
            val track = if (playing) "tide" else "surf"
            if (next.play()) trace("audio/$track",level) else Log.w("InkRush","Music did not start: $track")
        }
        if (musicPaused!=paused) {
            musicPaused=paused
            if (paused) next.pause() else next.resume()
            if (laserStream!=0) {
                if (paused) effects.pause(laserStream) else effects.resume(laserStream)
            }
        }
    }

    private fun guide(controls: Controls) {
        val lesson = controls.lesson
        val cue = if (controls.settings) null else lesson.prompt?.audio(controls.grip)
        val repeat = cue!=null && lesson.age>13f && !repeated
        // Make momentary changes in aim silent. Never layer two instructions.
        if (cue==line && !repeat || cue!=null && lesson.age<.16f) return
        narrator?.apply { stop(); close() }
        narrator = null
        repeated = repeat
        line = cue
        surf.setVolume(if (cue==null) .24f else .09f)
        if (cue==null) {
            trace("quiet",0f)
            return
        }
        narrator = speech.prepareAudio(phrases.getValue(cue)).apply {
            if (play()) trace("voice/$cue",.93f)
            else Log.w("InkRush","Could not play $cue")
        }
    }

    fun pause() {
        music?.pause()
        narrator?.pause()
        effects.autoPause()
    }

    fun resume() {
        if (!musicPaused) music?.resume()
        narrator?.resume()
        effects.autoResume()
        if (musicPaused) effects.pause(laserStream)
    }

    private var tick=0
    private var charged=false
    private var fusing=false
    private var emitting=false
    private var laserStream=0
    private var warning: Foe? = null
    private var firing = 0
    private var penDown = false
    private var waterDelay = 0f
    private val pitch = floatArrayOf(.89f,1f,1.122f,1.189f,1.335f,1.498f)

    private fun play(name: String, p: V, gain: Float, speed: Float = 1f) {
        val volume = gain*EFFECTS_GAIN
        val pan = balance(p,eye,yaw)
        val priority = when (name) {
            "laser" -> 3
            "alert","enter","finish","record" -> 2
            else -> 1
        }
        val stream=effects.play(samples.getValue(name),
            volume*(1f-pan.coerceAtLeast(0f)),volume*(1f+pan.coerceAtMost(0f)),priority,0,speed)
        if (name=="laser") laserStream=stream
        if (stream!=0) trace("audio/$name",volume,speed) else Log.w("InkRush","Could not play $name")
    }

    fun update(dt: Float, game: Round, controls: Controls, shot: Shot?, ended: Boolean, water: V?, feedback: Feedback, eye: V, yaw: Float) {
        this.eye=eye
        this.yaw=yaw
        soundtrack(game.phase==Phase.PLAY,controls.paused)
        guide(controls)
        val drawing = controls.pen.path.isNotEmpty()
        if (drawing && !penDown) play("pen",controls.pen.path.first(),.34f)
        penDown = drawing
        val penAt = V(-.27f*controls.grip.side,0f,-.64f)
        if (controls.pen.rejected) play("retry",penAt,.32f)
        controls.loaded?.let { play("charge",penAt,.52f,pitch[it.ordinal+1]) }
        if (controls.menu.confirmed!=null) play("select",eye,.56f)
        if (ended) {
            if (game.newRecord) play("record",eye,.91f)
            else play("finish",V.BACK,.62f)
        }
        val n=game.countdown
        if(n!=tick && n>0) {
            if(n<=5) play("chime",eye,.69f,pitch[6-n])
            else play("tick",eye,.47f)
        }
        tick=n
        val laser=game.laser
        if (laser.ready && !charged) play("full",eye,.64f)
        val gripping = laser.hold>0f
        if (gripping && !fusing) play("fuse",eye,.76f)
        if (game.phase==Phase.PLAY && (gripping!=fusing || laser.active!=emitting)) {
            val volume = if(gripping) .086f else if(laser.active) .21f else BATTLE_GAIN
            tide.setVolume(volume)
            trace("music",volume)
        }
        if (laser.active && !emitting) play("laser",eye,BEAM_GAIN)
        if (laser.active && laserStream!=0 && !controls.paused) {
            val pan=if(laser.remaining<=LASER_DURATION-FINALE_AT) 0f
                else balance(eye+laser.ray.direction,eye,yaw)
            val v=EFFECTS_GAIN*BEAM_GAIN
            effects.setVolume(laserStream,v*(1f-pan.coerceAtLeast(0f)),v*(1f+pan.coerceAtMost(0f)))
            trace("pan",pan)
        }
        if (!laser.active && emitting) {
            if (ended) effects.stop(laserStream)
            laserStream=0
        }
        charged=laser.ready
        fusing=laser.hold>0f
        emitting=laser.active
        if (shot!=null && !shot.laser) {
            val beat = firing++ % 4
            play(shot.ink.name.lowercase(),shot.lines.first().start,if(beat==0) .39f else .28f,1f+.021f*beat)
        }
        feedback.impacts.maxByOrNull { it.points }?.let { hit ->
            val step = minOf(pitch.lastIndex,(game.streak-1).coerceAtLeast(0)/2)
            if (feedback.impacts.any { it.shieldBroken }) play("break",hit.at,if(laser.active) .33f else .48f)
            if (hit.popped && laser.active) play("smash",hit.at,if(laser.remaining<.23f) .51f else .71f,pitch[step])
            else if (hit.popped) play("pop",hit.at,.66f,pitch[step])
            else if (laser.active) play("ping",hit.at,.32f,1.57f)
            else if (hit.damage>=3) play("ping",hit.at,.46f,1.29f+.041f*(game.streak%4))
            else play("ping",hit.at,.28f,.83f+.052f*(game.streak%5))
        }
        feedback.parry?.let { play("parry",it.lines.first().end,.62f) }
        if (game.phase==Phase.PLAY && !controls.paused) {
            val a = game.attack
            if (a.charging!==warning) {
                warning=a.charging
                warning?.let { play("alert",it.at,.45f) }
            }
            a.launchedAt?.let { play("bubble",it,.55f) }
            if (a.damage>0) {
                play("splat",eye,.78f,if(a.stain?.heavy==true) .81f else 1f)
                play("shield",checkNotNull(a.impact),.38f)
            }
        }
        waterDelay -= dt
        if (water!=null && waterDelay<=0f) {
            play("water",water,.36f,.94f+water.x*.017f)
            waterDelay = .27f
        }
        if (game.phase==Phase.PLAY && !controls.paused) {
            game.foes.firstOrNull { it.kind.elite && it.age in 0f..<dt }?.let {
                play("enter",it.at,.64f)
            }
        }
    }

    fun close() {
        narrator?.close()
        surf.close()
        tide.close()
        effects.release()
        phrases.values.forEach { it.close() }
    }
}
