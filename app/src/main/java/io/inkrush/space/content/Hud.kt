package io.inkrush.space.content

import android.graphics.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3 as V
import io.inkrush.space.art.*
import io.inkrush.space.game.*
import kotlin.math.*

private class Ticket(parent: Entity, width: Float, private val px: Int, private val py: Int) {
    private val material = UnlitMaterial.create(BlendingMode.MASKED).apply {
        setApplyToneMapping(false)
        setOpacityThreshold(.46f)
    }
    val node = parent.child(ModelEntity(MeshResource.createPlane(width,width*py/px),material))
    var visible: Boolean
        get() = node.selfEnabled
        set(value) { if (value!=node.selfEnabled) node.enabled = value }
    private var key = ""
    private val presets = mutableMapOf<String,TextureResource>()
    private fun render(draw: Canvas.()->Unit): TextureResource {
        val image = Bitmap.createBitmap(px,py,Bitmap.Config.ARGB_8888)
        Canvas(image).draw()
        return TextureResource.create(image)
    }
    fun prepare(id: String,draw: Canvas.()->Unit) {
        // The SDK releases a displaced texture automatically unless retained.
        presets[id]=render(draw).apply { toGlobal() }
    }
    fun print(id: String,draw: Canvas.()->Unit) {
        if (id==key) return
        key=id
        material.setBaseColorTexture(presets[id] ?: render(draw))
    }
    fun show(id: String) {
        if (id==key) return
        key=id
        material.setBaseColorTexture(presets.getValue(id))
    }
    fun close() = presets.values.forEach { it.close() }
}

private const val NIGHT = 0x231d43
private const val CREAM = 0xfff7e3
private const val GOLD = 0xffc56a
private val blackface = Typeface.create("sans-serif-black",Typeface.BOLD)
private fun paint(rgb: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rgb or Color.BLACK }
private fun Canvas.text(s: String,x: Float,y: Float,sz: Float,rgb: Int=CREAM) {
    val brush = paint(rgb).apply {
        textSize = sz
        textAlign = Paint.Align.CENTER
        typeface = blackface
        isFakeBoldText = true
    }
    drawText(s,x,y-(brush.ascent()+brush.descent())*.5f,brush)
}
private fun Canvas.plate(accent: Int) {
    val w = width.toFloat()
    val h = height.toFloat()
    drawRoundRect(6f,8f,w-6f,h,h*.5f,h*.5f,paint(NIGHT))
    drawRoundRect(7f,2f,w-7f,h-8f,h*.5f,h*.5f,paint(accent))
    drawRoundRect(12f,7f,w-12f,h-13f,h*.5f,h*.5f,paint(NIGHT))
    for (x in listOf(h*.4f,w-h*.4f)) drawCircle(x,h*.49f,h*.066f,paint(accent))
}

// Reuse the same glyphs for every score, combo and ammo change. Only
// texture coordinates are uploaded during sustained fire.
private class Digits(root: Entity) {
    private val slots = 52
    private val bank = root.child()
    private val atlas = TextureResource.create(Bitmap.createBitmap(1344,128,Bitmap.Config.ARGB_8888).apply {
        val paper = Canvas(this)
        repeat(10) { paper.text(it.toString(),48f+it*96f,64f,97f) }
        for (i in 0..1) {
            val x = 960f+96f*i
            val color = if(i==0) CYAN else 0x605980
            paper.drawCircle(x+48f,64f,42f,paint(color))
            if(i==0) paper.drawCircle(x+35f,53f,13f,paint(CREAM))
            paper.drawRoundRect(x+194f,8f,x+286f,120f,20f,20f,paint(if(i==0) GOLD else 0x514a6f))
        }
    })
    private val mesh = PaintMesh(bank,"Counters",slots*4,ShortArray(slots*6) {
        (it/6*4+intArrayOf(0,1,2,2,3,0)[it%6]).toShort()
    },atlas=atlas)
    private var last = ""
    private fun glyph(id: Int,x: Float,y: Float,z: Float,w: Float,h: Float) {
        fun point(a: Float,b: Float) {
            mesh.texel(x+(a-.5f)*w,y+(b-.5f)*h,z,(id+a)/14f,b)
        }
        point(0f,0f)
        point(1f,0f)
        point(1f,1f)
        point(0f,1f)
    }
    private fun number(value: Int,x: Float,y: Float,z: Float,height: Float) {
        val digits = value.toString()
        val w = height*.75f
        var cx = x-(digits.length-1)*w*.344f
        for (c in digits) {
            glyph(c-'0',cx,y,z,w,height)
            cx += w*.688f
        }
    }
    fun display(game: Round,active: Boolean,elite: Foe?) {
        if (game.phase==Phase.END) {
            if(!bank.selfEnabled) bank.enabled=true
            val t=((game.resultAge-.16f)/1.29f).coerceIn(0f,1f)
            val value=if(t==1f) game.score else (game.score*(1-(1-t).pow(3))).toInt()
            val key="end$value"
            if(key==last) return
            last=key
            if(game.resultAge>.12f) number(value,0f,.161f,-2.544f,.363f)
            else last=""
            mesh.submit()
            return
        }
        if (bank.selfEnabled!=active) bank.enabled=active
        if (!active) return
        val seconds = ceil(game.seconds).toInt()
        val shield = game.attack.shield
        val laser=game.laser
        val bonus=laser.tail>0f && !laser.active
        val key = "$bonus/${game.score}/${game.streak}/${game.ammo}/$seconds/$shield/${elite?.hp}/${elite?.armor}"
        if (key==last) return
        last=key
        number(game.score,-.48f,.911f,-2.52f,.145f)
        number(game.multiplier,.042f,.911f,-2.52f,.145f)
        if (game.countdown==0) number(seconds,.454f,.911f,-2.52f,.145f)
        if (game.ammo>0) number(game.ammo,-.365f,-.971f,-2.452f,.096f)
        number(game.streak,.006f,-.971f,-2.452f,.096f)
        for (i in 0..2) glyph(if(i<shield) 10 else 11,.39f+i*.087f,-.971f,-2.452f,.078f,.097f)
        if (bonus) {
            number(laser.pops,-.267f,-.784f,-2.457f,.116f)
            number(laser.points,.335f,-.784f,-2.457f,.116f)
        }
        if (elite!=null) {
            val total = if (elite.armor>0) 3 else elite.kind.hp
            val left = if (elite.armor>0) elite.armor else elite.hp
            val bars = min(total,12)
            val lit = (bars*left+total-1)/total
            val w = .52f/bars
            for (i in 0 until bars) glyph(if(i<lit) 12 else 13,-.236f+w*(i+.5f),1.181f,-2.52f,w*.9f,.078f)
        }
        mesh.submit()
    }
}

// One pre-painted sheet for six weak point badges and twelve damage numbers.
// Anchoring the quads to the target keeps their stereo depth when leaning.
private class Marks(root: Entity) {
    private val atlas = TextureResource.create(Bitmap.createBitmap((6+FINALE_DAMAGE)*128,128,Bitmap.Config.ARGB_8888).apply {
        val c = Canvas(this)
        for (ink in listOf(Ink.WAVE,Ink.FAN,Ink.VOLT)) for (match in 0..1) {
            val x = 64f+128*(ink.ordinal+3*match)
            c.drawCircle(x,64f,61f,paint(NIGHT))
            c.drawCircle(x,64f,54f,paint(ink.rgb))
            if (match==0) c.drawCircle(x,64f,47f,paint(NIGHT))
            c.text(ink.glyph,x,57f,if(ink==Ink.WAVE) 78f else 82f,if(match==0) CREAM else NIGHT)
        }
        for (d in 1..FINALE_DAMAGE) {
            val x = 64f+128*(5+d)
            val size=if (d>=10) 57f else 78f
            for (i in 0..7) c.text("−$d",x+7*cos(i*TAU/8),59f+7*sin(i*TAU/8),size,NIGHT)
            c.text("−$d",x,59f,size,if(d>=3) GOLD else CREAM)
        }
    })
    private val quads = 4*9  // Badges and overlapping impacts including delayed chains.
    private val mesh = PaintMesh(root,"Weak points",quads*4,ShortArray(quads*6) {
        (it/6*4+intArrayOf(0,1,2,2,3,0)[it%6]).toShort()
    },atlas=atlas)
    private fun stamp(id: Int,p: V,w: Float) {
        val side = V.cross(p,V.UP).normalize()*w
        fun point(a: Float,b: Float) {
            val v=p+side*(a-.5f)+V.UP*((b-.5f)*w)
            mesh.texel(v.x,v.y,v.z,(id+a)/(6+FINALE_DAMAGE),b)
        }
        point(0f,0f)
        point(1f,0f)
        point(1f,1f)
        point(0f,1f)
    }
    fun display(game: Round,feedback: Feedback) {
        if (game.phase==Phase.PLAY || game.phase==Phase.READY) {
            for(f in game.foes) if(f.hp>0 && f.age>.36f) {
                val ink=f.kind.weakness
                val w=f.at.length()*.052f
                val match=game.ink==ink
                val top=f.at+V.UP*(f.radius*1.44f+w*.53f)
                stamp(ink.ordinal+(if(match) 3 else 0),top,if(match) w*1.14f else w)
            }
            for(flight in feedback.flights) for(i in 0 until flight.arrived) {
                val hit=flight.shot.hits[i]
                val t=(flight.age-flight.arrival(i))/.16f
                if (t>=1f || hit.damage==0) continue
                val r=hit.foe.kind.radius
                val right=V.cross(hit.at,V.UP).normalize()
                val center=hit.at+right*(r*1.38f)+V.UP*(r*(.45f+1.41f*t))
                stamp(5+hit.damage,center,hit.at.length()*(if(hit.damage>=3) .079f else .058f)*(1-t*t*.76f))
            }
        }
        mesh.submit()
    }
}

private fun Canvas.button(choice: Choice,hot: Boolean) {
    val primary=choice==Choice.START || choice==Choice.AGAIN
    val base=when {
        hot -> 0xffd268
        primary -> 0x36e9d3
        choice==Choice.GUIDE -> 0xff8295
        else -> 0x96bbff
    }
    val fill=if(hot || primary) base else NIGHT
    val lettering=if(hot || primary) NIGHT else CREAM
    fun box(l: Float,t: Float,r: Float,b: Float,radius: Float,c: Int) =
        drawRoundRect(l,t,r,b,radius,radius,paint(c))
    box(6f,8f,506f,196f,77f,NIGHT)
    box(9f,2f,503f,179f,74f,if(hot) CREAM else base)
    box(16f,9f,496f,172f,69f,fill)
    box(54f,14f,451f,20f,4f,if(hot || primary) CREAM else 0x514d79)
    drawCircle(100f,91f,58f,paint(if(hot || primary) NIGHT else base))
    val icon=if(hot || primary) base else NIGHT
    when(choice) {
        Choice.START,Choice.AGAIN -> drawPath(Path().apply {
            moveTo(86f,57f); lineTo(136f,91f); lineTo(86f,125f); close()
        },paint(icon))
        Choice.SETTINGS -> {
            val ink=paint(icon)
            for (i in -1..1) {
                val y=91f+i*21f
                drawRoundRect(67f,y-4,133f,y+4,4f,4f,ink)
                drawCircle(if(i==0) 116f else 85f,y,10f,ink)
            }
        }
        Choice.GUIDE -> text("?",100f,86f,84f,icon)
        Choice.LEFT, Choice.RIGHT -> text(if(choice==Choice.LEFT) "L" else "R",100f,87f,74f,icon)
        else -> {
            val ink=paint(icon).apply { strokeWidth=10f; strokeCap=Paint.Cap.ROUND }
            val sign=if(choice==Choice.SKIP) 1 else -1
            drawLine(74f,91f,126f,91f,ink)
            for(i in listOf(-1,1)) drawLine(100f,91f+i*26f,100f+sign*26f,91f,ink)
        }
    }
    text(choice.label,307f,88f,66f,lettering)
}

private class LobbyMenu(root: Entity) {
    private val items=Choice.entries.associateWith { c ->
        Ticket(root,.789f,512,204).apply {
            prepare("idle") { button(c,false) }
            prepare("hot") { button(c,true) }
        }
    }
    private val progress=PaintMesh(root,"Dwell",100,triangles=96)
    fun close() = items.values.forEach { it.close() }
    fun update(controls: Controls) {
        val menu=controls.menu
        for ((c,button) in items) {
            button.visible=c in controls.choices
            if (!button.visible) continue
            val hot=menu.focus==c
            button.show(if(hot) "hot" else "idle")
            button.node.place(c.position,if(hot) 1.05f else 1f)
            if (!hot) continue
            val center=c.position+V(-.252f,.017f,.01f)
            for (i in 0..48) {
                val a=TAU*(.25f-i*menu.progress/48f)
                val dir=V(cos(a),sin(a),0f)
                val j=progress.vertex(center+dir*.091f,MILK)
                progress.vertex(center+dir*.111f,MILK)
                if (i>0) progress.quad(j-2,j-1,j+1,j)
            }
        }
        progress.submit()
    }
}

private fun Canvas.count(number: Int) {
    val hue=if(number<=3) 0xff6079 else GOLD
    for(j in 0..2) {
        val color=when(j) {0->NIGHT; 1->CREAM; else->hue}
        val scale=1f-j*.074f
        val path=Path()
        repeat(32) { i ->
            val radius=(if(i%2==0) 150f else 123f)*scale
            val a=TAU*i/32
            val x=160f+cos(a)*radius
            val y=160f+sin(a)*radius
            if(i==0) path.moveTo(x,y) else path.lineTo(x,y)
        }
        path.close()
        drawPath(path,paint(color))
    }
    drawCircle(160f,160f,92f,paint(NIGHT))
    text(number.toString(),160f,151f,if(number==10) 112f else 164f,CREAM)
}

class Hud(root: Entity) {
    private val marks = Marks(root)
    private val digits = Digits(root)
    private val navigation=LobbyMenu(root)
    private val clock=Ticket(root,.44f,320,320)
    private val result=Ticket(root,2.0f,1080,492)
    private val top = Ticket(root,1.73f,864,122)
    private val guide = Ticket(root,1.69f,920,108)
    private val bottom = Ticket(root,1.58f,868,104)
    private val energy = Ticket(root,1.36f,844,84)
    private val boss = Ticket(root,1.59f,864,112)
    private val badges = Ink.entries.filter { it!=Ink.BASIC }.map { type ->
        Ticket(root,.46f,296,296).apply {
            print(type.name) {
                val c = type.rgb
                drawCircle(148f,139f,129f,paint(NIGHT))
                drawCircle(148f,135f,121f,paint(CREAM))
                drawCircle(148f,135f,115f,paint(c))
                drawCircle(148f,135f,103f,paint(NIGHT))
                text(type.glyph,148f,125f,156f,c)
                drawRoundRect(12f,199f,284f,285f,42f,42f,paint(NIGHT))
                drawRoundRect(20f,205f,276f,276f,36f,36f,paint(c))
                text("${type.label} ×${type.rounds}",148f,239f,45f,NIGHT)
            }
        }
    }
    fun close() { top.close(); navigation.close(); clock.close(); guide.close(); bottom.close(); boss.close(); energy.close() }

    fun prepare() {
        top.node.place(V(0f,.91f,-2.56f))
        boss.node.place(V(0f,1.19f,-2.56f))
        for (sprint in listOf(false,true)) {
            top.prepare(if (sprint) "sprint" else "match") {
                plate(GOLD)
                text("分",340f,56f,44f,GOLD)
                text("×",389f,56f,56f,CYAN)
                if (sprint) text("冲刺",703f,56f,47f,0xff8275) else text("秒",747f,56f,44f,GOLD)
            }
        }
        for (n in 1..10) clock.prepare("$n") { count(n) }
        for (n in 0..LASER_COST) {
            energy.prepare("power$n") {
                plate(if(n==LASER_COST) GOLD else 0x8c89c1)
                text("激光",117f,38f,37f)
                for (j in 0 until LASER_COST) {
                    val x = 177f+j*39f
                    drawRoundRect(x,23f,x+33f,53f,8f,8f,paint(if(j<n) GOLD else 0x514975))
                }
                text(if(n==LASER_COST) "双手握拳靠拢" else "命中弱点充能",643f,37f,40f,
                    if(n==LASER_COST) GOLD else CREAM)
            }
        }
        energy.prepare("bonus") {
            plate(GOLD)
            text("击破",134f,39f,43f,GOLD)
            text("只    +",413f,39f,41f,GOLD)
        }
        energy.prepare("blast") { plate(CYAN); text("激光炮    ·    移动双拳横扫",422f,37f,43f,CYAN) }

        for(msg in listOf("墨泡来袭    ·    击碎它或侧身躲开","瞄准墨泡    ·    射击拦截",
            "护盾恢复中    ·    继续射击","画个小圆、V 或 Z，再松手","已暂停 · 抬起双手继续")) {
            guide.prepare(msg) { plate(CYAN); text(msg,460f,49f,51f) }
        }
        for (type in Ink.entries) bottom.prepare(type.name) {
            plate(type.rgb)
            text(type.label,130f,48f,43f,type.rgb)
            if(type==Ink.BASIC) text("∞",234f,47f,55f)
            text("连击",550f,46f,42f)
        }
        for (kind in listOf(Kind.KING,Kind.ABYSS)) for(armored in listOf(true,false)) {
            val color = kind.weakness
            boss.prepare("$kind/$armored") {
                plate(color.rgb)
                text(kind.title,164f,51f,44f)
                val glyph = color.glyph
                text(if(armored) "$glyph 破盾" else "$glyph 强效",686f,51f,43f,color.rgb)
            }
        }
    }

    private var time = 0f
    private var retry = 0f
    fun update(dt: Float,game: Round,controls: Controls,input: HandsFrame,headPointer: Boolean,feedback: Feedback) {
        marks.display(game,feedback)
        time += dt
        retry = if (controls.pen.rejected) 1.35f else retry-dt
        val end = game.phase==Phase.END
        val lesson = controls.lesson
        val prompt = lesson.prompt
        val select=game.phase==Phase.SELECT
        val lobby=game.phase==Phase.TITLE && !lesson.active
        val grip = controls.grip
        val artist = grip.artist
        val shooter = grip.shooter
        val panel = controls.settings
        navigation.update(controls)
        val draw = controls.pen.path.isNotEmpty()
        val battle = game.phase==Phase.READY || game.phase==Phase.PLAY
        val count=game.countdown
        clock.visible=count>0
        if (count>0) {
            val age=count-game.seconds
            val scale=1f+.24f*exp(-age*7f)*sin(age*15f)
            val final=count<=5
            clock.show("$count")
            clock.node.place(if(final) V(0f,.574f,-2.47f) else V(1.073f,.918f,-2.56f),
                scale*if(final) 1f else .8f,roll=sin(age*8f)*exp(-age*7f)*14f)
        }
        result.visible=end
        if (end) {
            val t=game.resultAge
            val record=game.newRecord
            val accent=if(record) GOLD else CYAN
            result.node.place(V(0f,.12f,-2.58f),1f-exp(-8*t)*cos(12*t))
            result.print("${game.score}/${game.previousBest}") {
                drawRoundRect(18f,37f,1062f,472f,112f,112f,paint(NIGHT))
                drawRoundRect(22f,23f,1058f,455f,110f,110f,paint(accent))
                drawRoundRect(32f,32f,1048f,446f,102f,102f,paint(NIGHT))
                drawRoundRect(219f,0f,861f,125f,62f,62f,paint(accent))
                text(if(record) "刷新纪录！" else "本局得分",540f,59f,83f,NIGHT)
                val summary=when {
                    record && game.previousBest>0 -> "原纪录   ${game.previousBest}     +${game.score-game.previousBest}"
                    record -> "首个纪录   ·   漂亮！"
                    else -> "最佳纪录   ${game.best}"
                }
                text(summary,540f,365f,55f,accent)
            }
        }
        val laser = game.laser
        energy.visible = battle
        if (battle) {
            energy.node.place(V(0f,-.788f,-2.49f),if(laser.ready) 1f+.06f*game.pulse else 1f)
            energy.show(if(laser.active) "blast" else if(laser.tail>0f) "bonus" else "power${laser.energy}")
        }
        top.visible = battle
        val elite = game.foes.firstOrNull { it.kind.elite && it.hp>0 }
        digits.display(game,battle,elite)
        if (battle) top.show(if(count>0) "sprint" else "match")
        val message = when {
            end -> ""
            panel -> "当前${shooter}射击    ·    注视切换"
            prompt!=null -> prompt.text(grip)
            input.needPermission -> "请在设置中允许手部追踪"
            controls.paused -> "已暂停 · 抬起双手继续"
            retry>0f && !draw -> "画个小圆、V 或 Z，再松手"
            select -> "${artist}画一个图案，松开装弹"
            lobby -> ""
            game.phase==Phase.READY -> "${shooter}瞄准墨鱼，捏合开火"
            game.attack.charging!=null -> "墨泡来袭    ·    击碎它或侧身躲开"
            game.attack.orb!=null -> "瞄准墨泡    ·    射击拦截"
            game.attack.shield==0 -> "护盾恢复中    ·    继续射击"
            else -> ""
        }
        guide.visible = message.isNotEmpty()
        if (message.isNotEmpty()) {
            guide.node.place(V(0f,if(lesson.active) .43f else if(panel || select) .32f else -.569f,-2.45f))
            guide.print(message) { plate(CYAN); text(message,460f,49f,51f) }
        }
        badges.forEachIndexed { i,b ->
            b.visible = (select || lesson.showChoices) && !input.needPermission
            if (b.visible) {
                val showing = prompt==Prompt.OPTIONS && (if(lesson.age<2.35f) i==1 else i==2)
                val side = i-1f
                b.node.place(V(side*.554f,-.10f+.014f*sin(time*2+i),-2.4f),
                    if(showing) 1.15f else 1f,-side*11f,side*5f+1.7f*sin(time*1.5f+i))
            }
        }
        val lessonCaption = when (prompt) {
            Prompt.HELLO,Prompt.HANDS,Prompt.PERMISSION -> "自由练习  ·  AI 配音"
            Prompt.AIM,Prompt.FIRE,Prompt.OPEN -> "03    ${shooter}瞄准    ·    捏合发射"
            Prompt.HIT -> "练习成功！"
            Prompt.OPTIONS,Prompt.READY -> "○ 爆破      V 散射      Z 连锁"
            Prompt.PINCH -> "01    ${artist}捏合"
            else -> "02    ${artist}画圆    ·    松开装弹"
        }
        bottom.visible = !panel && (!end || game.resultAge>=1.75f)
        if (battle) {
            bottom.node.place(V(0f,-.976f,-2.49f))
            bottom.show(game.ink.name)
        } else if (bottom.visible) {
            val info=when {
                lesson.active -> lessonCaption
                select -> "${shooter}瞄准 · 捏住连发"
                headPointer -> "用头部对准选项 · 停留确认"
                end -> "注视选项 · 停留确认"
                else -> "注视选项即可确认    ·    60 秒"
            }
            val y=when {
                lesson.active -> -.59f
                select -> -.536f
                end -> -.912f
                else -> -.862f
            }
            bottom.node.place(V(0f,y,-2.49f),if(lesson.active) .89f else 1f)
            bottom.print(info) { plate(GOLD); text(info,434f,47f,47f) }
        }
        boss.visible = battle && elite!=null
        if (battle && elite!=null) {
            boss.show("${elite.kind}/${elite.armor>0}")
        }
    }
}
