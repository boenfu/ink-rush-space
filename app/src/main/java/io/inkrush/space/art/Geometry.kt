package io.inkrush.space.art

import com.pico.spatial.core.math.Color4

const val BLACK = 0x210e37
const val CYAN = 0x10f5df
const val MILK = 0xfff9ec
const val TAU = 6.2831853f

fun color(rgb: Int): Color4 =
    Color4((rgb shr 16)/255f, (rgb shr 8 and 255)/255f, (rgb and 255)/255f, 1f)

