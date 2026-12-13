package io.inkrush.space.content

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class SoundscapeTest {
    @Test fun everyShortCueIncludingEnemyWarningsIsInThePreloadedBank() {
        val audio=File("src/main/assets/audio")
        val cues=audio.listFiles()!!.filter { it.extension=="wav" && it.nameWithoutExtension !in setOf("surf","tide") }
        assertEquals(cues.map { it.nameWithoutExtension }.toSet(),EFFECTS.toSet())
        assertTrue(EFFECTS.containsAll(listOf("alert","enter","finish","laser","smash")))
        for (file in cues) assertTrue(file.name,file.length() in 45L..1_048_576L)
    }
}
