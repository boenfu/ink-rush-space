package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class PanTest {
    @Test fun closeSoundsFollowTheListenerDuringHeadTurns() {
        assertEquals(0f,balance(V.BACK,V.ZERO,0f),.001f)
        val right=balance(V.RIGHT,V.ZERO,0f)
        assertTrue(right in .48f..1f)
        assertEquals(-right,balance(-V.RIGHT,V.ZERO,0f),.001f)
        assertEquals(0f,balance(-V.RIGHT,V.ZERO,1.570796f),.001f)
        assertEquals(0f,balance(V.UP,V.UP,.88f),0f)
    }
}
