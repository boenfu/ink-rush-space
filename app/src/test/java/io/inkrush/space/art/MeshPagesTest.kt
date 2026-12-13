package io.inkrush.space.art

import org.junit.Assert.*
import org.junit.Test

class MeshPagesTest {
    @Test fun onlySubmitCompletePagesThatContainInk() {
        val pages = MeshPages(30, null, intArrayOf(6,18))
        assertEquals(listOf(6,12,12), pages.map { it.vertices })
        assertEquals(listOf(0,6,18), pages.map { it.first })
        fun sent(vertices: Int) = pages.filter { it.active(vertices) }.sumOf { it.vertices }
        assertEquals(0,sent(0))
        assertEquals(6,sent(6))
        assertEquals(18,sent(9))
        assertEquals(30,sent(30))
        for (part in pages) assertArrayEquals(ShortArray(part.vertices) { it.toShort() },part.indices)
    }

    @Test fun dropIndicesAreLocalAndKeepEveryTriangle() {
        val ball=Sphere()
        val n=ball.normals.size
        val indices=ball.indices(132)
        val pages=MeshPages(132*n,indices,intArrayOf(n*28,n*72))
        val rebuilt=pages.flatMap { page ->
            page.indices.map { (it.toInt() and 65535) + page.first }
        }
        assertArrayEquals(indices,ShortArray(rebuilt.size) { rebuilt[it].toShort() })
        for (page in pages) assertArrayEquals(ball.indices(page.vertices/n),page.indices)
    }

    @Test(expected = IllegalArgumentException::class)
    fun neverSplitATriangle() { MeshPages(6,null,intArrayOf(4)) }

    @Test fun aSmallerFrameCannotRevealOldInkWhenAPageReturns() {
        val data=FloatArray(18)
        val pages=MeshPages(18,null,intArrayOf(6,12))
        for (count in listOf(18,3,0,12,3,15)) {
            data.fill(9f,0,count)
            pages.finish(data,count)
            for (i in data.indices) assertEquals(if (i<count) 9f else 0f,data[i],0f)
        }
    }
}
