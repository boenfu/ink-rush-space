package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.abs

fun autoGuide(seen: Boolean,trained: Boolean,best: Int) = !seen && !trained && best==0

// Rendering and eye-ray tests share the same positions in the anchored stage.
enum class Choice(val label: String,x: Float,y: Float=-.47f) {
    GUIDE("新手教学",-.87f), START("开始游戏",0f), SETTINGS("惯用手",.87f),
    LEFT("左手射击",-.48f,-.18f), RIGHT("右手射击",.48f,-.18f),
    SKIP("跳过教学",.96f,-.89f), HOME("回到首页",0f,-.92f),
    AGAIN("再来一局",.46f,-.55f), EXIT("回到首页",-.46f,-.55f);

    val position=V(x,y,-2.55f)
    fun contains(p: V,margin: Float) =
        abs(position.x-p.x)<.394f+margin && abs(position.y-p.y)<.163f+margin
}

class GazeMenu {
    var focus: Choice?=null
        private set
    var progress=0f
        private set
    var confirmed: Choice?=null
        private set
    private var away=0f
    private var cooldown=0f

    fun update(dt: Float,ray: Ray?,buttons: List<Choice>): Choice? {
        confirmed=null
        cooldown-=dt
        val point=if (ray!=null && ray.direction.z<-.05f && ray.origin.z> -2.55f)
            ray.origin+ray.direction*((-2.55f-ray.origin.z)/ray.direction.z) else null
        val hovered=if (point==null || cooldown>0f) null
            else buttons.firstOrNull { it.contains(point,if(it==focus) .036f else 0f) }
        if (hovered==null) {
            away+=dt
            if (away<.09f && focus in buttons) return null
        } else away=0f
        if (hovered!=focus) {
            focus=hovered
            progress=0f
        }
        if (hovered==null) return null
        progress+=dt/.72f
        if (progress<1f) return null
        focus=null
        progress=0f
        cooldown=.25f
        confirmed=hovered
        return hovered
    }
}
