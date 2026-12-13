package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class EliteTest {
    @Test fun damageBySpeciesAppliesToTheActualHitAndCannotOverkill() {
        val table = mapOf(
            Kind.DJ to listOf(3,1,2,1), Kind.PUNK to listOf(1,3,2,1),
            Kind.PUFF to listOf(4,2,1,1), Kind.MANTA to listOf(2,1,4,1),
            Kind.KING to listOf(2,4,1,1), Kind.ABYSS to listOf(1,2,4,1))
        for ((kind,values) in table) for ((i,ink) in Ink.entries.withIndex()) {
            val game=Round()
            game.load(ink)
            game.foes.forEach { it.reset(9f) }
            val f=game.foes.first { it.kind==kind }
            f.reset(0f)
            f.armor = 0
            assertEquals(ink==kind.weakness,values[i]==values.max())
            val hit=game.fire(Ray(V.ZERO,f.at.normalize()))!!.hits.single()
            assertEquals(kind.hp-values[i],f.hp)
            assertEquals(values[i],hit.damage)
            game.tick(.3f,true)
            f.hp=1
            val pop=game.fire(Ray(V.ZERO,f.at.normalize()))!!.hits.single()
            assertTrue(pop.popped)
            assertEquals(1,pop.damage)
            assertEquals(0,f.hp)
        }
    }

    @Test fun splashAndChainsRespectEachTargetsOwnWeakness() {
        for(ink in listOf(Ink.WAVE,Ink.VOLT)) {
            val game=Round()
            game.load(ink)
            game.foes.forEach { it.reset(9f) }
            val trio=game.foes.take(3)
            trio.forEachIndexed { i,f -> f.reset(0f); f.at=V(.58f*i,0f,-4f) }
            val hits=game.fire(Ray(V.ZERO,V.BACK))!!.hits
            assertEquals(if(ink==Ink.WAVE) listOf(3,1,4) else listOf(2,2,1),hits.map { it.damage })
        }
    }

    @Test fun sixSilhouettesAndTwoEliteEntrances() {
        val game = Round()
        game.load(Ink.WAVE)
        game.fire(Ray(V.ZERO,V.UP))
        val seen = mutableSetOf<Kind>()
        repeat(599) {
            game.tick(.1f,true)
            val alive = game.foes.filter { it.hp>0 }
            seen += alive.map { it.kind }
            assertTrue(alive.count { it.kind.elite } <= 1)
        }
        assertEquals(6,seen.size)
        assertTrue(Kind.ABYSS in seen)
        assertEquals(2,seen.count { it.elite })
    }

    @Test fun rightRuneStripsArmorInOneHitAndOtherInkCanChipIt() {
        for (kind in listOf(Kind.KING,Kind.ABYSS)) {
            val game = Round()
            game.load(Ink.WAVE)
            val boss = game.foes.single { it.kind==kind }
            game.foes.forEach { it.reset(5f) }
            boss.reset(0f)
            fun fire() = game.fire(Ray(V.ZERO,boss.at.normalize()))!!.hits.single()
            val shield = boss.armor
            assertTrue(shield>1)
            assertFalse(fire().popped)
            assertEquals(shield-1,boss.armor)
            assertEquals(kind.hp,boss.hp)
            game.tick(.6f,true)
            game.load(kind.weakness)
            fire()
            assertEquals(0,boss.armor)
            assertEquals(kind.hp,boss.hp)
            game.tick(.6f,true)
            fire()
            assertEquals(kind.hp-4,boss.hp)
        }
    }
}
