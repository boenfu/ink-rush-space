package io.inkrush.space.game

enum class Prompt(val caption: String, private val handed: Boolean=false) {
    HELLO("嗨，我是小桃！举起双手吧"),
    HANDS("手举高一点，让我看见你的手"),
    PINCH("{画}拇指和食指，轻轻捏住",true),
    DRAW("别松手，画个瓶盖大的小圆"),
    RELEASE("画好啦！松开{画}",true),
    SMALL("{画}捏住，画个小圆试试",true),
    CLOSE("绕回起点，再松开{画}"),
    AIM("移动{射}，瞄准蓝色的小墨鱼",true),
    FIRE("对，就是它！{射}捏一下",true),
    OPEN("松开{射}，再瞄准小墨鱼",true),
    HIT("好准呀！{射}捏住就能连发",true),
    OPTIONS("照着墨鱼头上的图案画，打得更快"),
    READY("选一个图案，第一发才开始计时",true),
    PERMISSION("请先允许手部追踪");

    fun text(grip: Grip) = caption.replace("{画}",grip.artist).replace("{射}",grip.shooter)
    fun audio(grip: Grip) = (if(handed && grip==Grip.LEFT) "left/" else "")+name.lowercase()
}

class Lesson(firstTime: Boolean) {
    var prompt: Prompt? = if (firstTime) Prompt.HELLO else null
        private set
    val active get() = prompt!=null
    var age = 0f
        private set
    private var lost = 0f
    private var offTarget = 0f
    val showChoices get() = prompt==Prompt.OPTIONS || prompt==Prompt.READY

    private fun say(next: Prompt?) {
        if (prompt==next) return
        prompt = next
        age = 0f
    }

    private fun finish(game: Round) {
        game.leavePractice()
        say(null)
    }

    fun update(dt: Float, game: Round, input: HandsFrame, pen: Pen, load: Ink?,
               ray: Ray?, down: Boolean, armed: Boolean): Shot? {
        age += dt
        if (!active) return null
        if (input.needPermission) {
            say(Prompt.PERMISSION)
            return null
        }
        if (prompt==Prompt.PERMISSION) say(Prompt.HELLO)
        if (showChoices && pen.path.isNotEmpty()) {
            finish(game)
            return null
        }
        when (prompt) {
            Prompt.HIT -> if (age>=4.1f) {
                game.leavePractice()
                say(Prompt.OPTIONS)
            }
            Prompt.OPTIONS -> if (age>=4.95f) say(Prompt.READY)
            Prompt.READY -> if (age>=4.8f) finish(game)
            else -> {
                val missing = if (game.phase==Phase.PRACTICE) input.trigger==null else input.pen==null
                lost = if (missing) lost+dt else 0f
                when {
                    lost>1.15f && (prompt!=Prompt.HELLO || age>6f) -> say(Prompt.HANDS)
                    missing -> return null
                    game.phase==Phase.PRACTICE -> {
                        val locked = ray!=null && game.target(ray)!=null
                        offTarget = if (locked) 0f else offTarget+dt
                        if (locked && armed && down) {
                            say(Prompt.HIT)
                            return game.fire(ray!!)
                        }
                        when {
                            down -> say(Prompt.OPEN)
                            locked -> say(Prompt.FIRE)
                            prompt!=Prompt.FIRE || offTarget>.27f -> say(Prompt.AIM)
                        }
                    }
                    load!=null -> {
                        game.practice(load)
                        say(Prompt.AIM)
                    }
                    pen.rejected -> say(if (pen.tooSmall) Prompt.SMALL else Prompt.CLOSE)
                    pen.path.isNotEmpty() -> say(if (pen.circleClosed) Prompt.RELEASE else Prompt.DRAW)
                    prompt==Prompt.HELLO && age<4f -> Unit
                    (prompt==Prompt.SMALL || prompt==Prompt.CLOSE) && age<5f -> Unit
                    else -> say(Prompt.PINCH)
                }
            }
        }
        return null
    }
}
