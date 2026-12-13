package io.inkrush.space.art

import org.junit.Assert.*
import org.junit.Test

class HarborTest {
    @Test fun shorelineJoinsSeaAndSurroundsPlayer() {
        val m = harborMesh()
        assertTrue(m.uv0.isNullOrEmpty())
        assertEquals(m.positions.size,m.colors!!.size)
        assertTrue(m.positions.size in 4000..65535)
        assertTrue(m.triangleIndices.size<3*48000)
        assertTrue(m.positions.any { it.y>20f && it.z< -25f })
        assertTrue(m.triangleIndices.all { it in m.positions.indices })
        assertTrue(m.positions.all { it.isFinite() })
        assertTrue(m.positions.any { it.z < -40f })
        assertTrue(m.positions.any { it.z > 40f })
        assertTrue(m.positions.any { it.x > 40f })
        assertTrue(m.positions.any { it.x < -40f })
        assertTrue(m.positions.none { it.y in -2f..3f && it.length() < 12f })
    }
}
