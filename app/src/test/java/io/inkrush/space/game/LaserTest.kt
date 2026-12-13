package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class LaserTest {
    private val game=Round()
    private val controls=Controls(game)
    private val mid=V(0f,-.18f,-.44f)
    private val open=Tip(mid,.07f)
    private val pinched=Tip(mid,.015f)
    private fun frame(join: V?=mid,t: Float=.02f) =
        controls.update(t,HandsFrame(open,open,V.BACK,clasp=join),V.ZERO,0f)

    private fun charge() {
        game.load(Ink.WAVE)
        repeat(LASER_COST+1) {
            game.tick(.14f,true)
            game.foes.forEach { it.reset(12f) }
            val target=game.foes.first()
            target.reset(0f)
            target.at=V(0f,0f,-6f)
            game.fire(Ray(V.ZERO,V.BACK))
        }
        assertTrue(game.laser.ready)
        assertEquals(8,game.laser.energy)
    }

    @Test fun fistRequiresCurledFingersAndTwoNearbyPalms() {
        val wrist=V(0f,-.05f,0f)
        val n=V(0f,.045f,0f)
        val folded=V(.02f,0f,-.029f)
        val straight=V(.026f,.115f,0f)
        assertTrue(isFist(wrist,n,V.ZERO,folded,folded,folded,straight))
        assertFalse(isFist(wrist,n,V.ZERO,folded,straight,straight,straight))
        assertFalse(isFist(V.ZERO,V.ZERO,V.ZERO,V.ZERO,V.ZERO,V.ZERO,V.ZERO))
        assertNull(claspCenter(mid,null))
        assertNull(claspCenter(mid,mid+V.RIGHT*.24f))
        assertEquals(mid,claspCenter(mid-V.RIGHT*.064f,mid+V.RIGHT*.064f))
    }
    @Test fun onlyMatchingDamageInBattleChargesPerTarget() {
        game.practice(Ink.VOLT)
        game.fire(Ray(V.ZERO,V.BACK))
        assertEquals(0,game.laser.energy)
        game.leavePractice()
        game.load(Ink.WAVE)
        game.fire(Ray(V.ZERO,V.UP))
        game.tick(.16f,true)
        assertEquals(0,game.laser.energy)
        game.foes.take(3).forEachIndexed { i,f -> f.at=V(.55f*i,0f,-5f) }
        assertEquals(3,game.fire(Ray(V.ZERO,V.BACK))!!.hits.size)
        assertEquals(2,game.laser.energy)
        game.tick(.2f,true)
        game.load(Ink.BASIC)
        val boss=game.foes.single { it.kind==Kind.ABYSS }
        game.foes.forEach { it.reset(10f) }
        boss.reset(0f)
        game.fire(Ray(V.ZERO,boss.at.normalize()))
        assertEquals(2,game.laser.energy)
        game.tick(.2f,true)
        game.load(Ink.VOLT)
        assertTrue(game.fire(Ray(V.ZERO,boss.at.normalize()))!!.hits.single().shieldBroken)
        assertEquals(3,game.laser.energy)
        repeat(17) { frame() }
        assertFalse(game.laser.active)
    }
    @Test fun pinchesShortContactsAndTrackingLossCannotSpendEnergy() {
        charge()
        repeat(24) { controls.update(.02f,HandsFrame(pinched,pinched,V.UP),V.ZERO,0f) }
        repeat(8) { frame() }
        frame(null)
        repeat(9) { frame() }
        controls.update(.02f,HandsFrame(null,null,null),V.ZERO,0f)
        repeat(6) { frame() }
        assertTrue(game.laser.ready)
        assertFalse(game.laser.active)
        assertFalse(controls.settings)
    }
    @Test fun beamSweepsPiercesAndCannotRechargeItself() {
        charge()
        val ammo=game.ammo
        repeat(16) { frame() }
        assertTrue(game.laser.active)
        assertEquals(0,game.laser.energy)
        game.foes.forEach { it.reset(10f) }
        game.tick(.12f,true)
        val targets=game.foes.take(3)
        targets.forEachIndexed { i,f ->
            f.reset(0f)
            f.at=V(if(i==2) 3f else 0f,-.18f,-3f-i)
        }
        val boss=game.foes.single { it.kind==Kind.ABYSS }
        boss.reset(0f)
        boss.at=V(0f,-.18f,-7f)
        val pulse=game.fire(game.laser.ray)!!
        assertTrue(pulse.laser)
        assertEquals(listOf(targets[0],targets[1],boss),pulse.hits.map { it.foe })
        assertTrue(pulse.hits.last().shieldBroken)
        assertEquals(0,boss.armor)
        assertEquals(0,game.laser.energy)
        val remaining=game.laser.remaining
        repeat(40) { controls.update(.02f,HandsFrame(null,null,null),V.ZERO,0f) }
        assertEquals(remaining,game.laser.remaining,0f)
        repeat(10) { frame(mid+V.RIGHT*.175f) }
        assertTrue(game.laser.ray.direction.x>.25f)
        repeat(155) { frame() }
        assertFalse(game.laser.active)
        assertEquals(ammo,game.ammo)
        assertEquals(0,game.laser.energy)
    }

    @Test fun laserPopsIncomingBubbleAndRestoresNormalFireAfterward() {
        charge()
        for (i in 0..245) {
            game.tick(.02f,true)
            if (game.attack.orb!=null) break
        }
        assertNotNull(game.attack.orb)
        val shots=(0..28).mapNotNull { frame() }
        assertTrue(shots.any { it.laser && it.parried })
        assertNull(game.attack.orb)
        assertEquals(3,game.attack.shield)
        repeat(155) { frame(null) }
        assertFalse(game.laser.active)
        val ammo=game.ammo
        val next=controls.update(.02f,HandsFrame(open,pinched,V.BACK),V.ZERO,0f)
        assertFalse(next!!.laser)
        assertEquals(ammo-1,game.ammo)
    }

    @Test fun endAndNextRoundClearBeamAndEnergy() {
        charge()
        repeat(16) { frame() }
        game.tick(60f,true)
        assertEquals(Phase.END,game.phase)
        assertFalse(game.laser.active)
        game.load(Ink.FAN)
        assertEquals(0,game.laser.energy)
    }

    @Test fun finalWaveHitsTheWholeBayOnceAndItsComboMatchesAwardedPoints() {
        charge()
        repeat(15) { frame() }
        val target=game.foes[2]
        val boss=game.foes.last()
        while(game.laser.remaining>.33f) frame()
        game.foes.forEach { it.reset(12f) }
        target.reset(0f)
        boss.reset(0f)
        val start=game.score
        val points=game.laser.points
        val pops=game.laser.pops
        val shots=(1..14).mapNotNull {
            game.tick(.02f,true,V.ZERO,mid)
            target.at=V(4f,0f,-4f)
            boss.at=V(-4f,0f,-4f)
            game.fire(game.laser.ray)
        }
        val hit=shots.single { it.finale }
        assertEquals(0,target.hp)
        assertEquals(2,hit.hits.size)
        assertTrue(hit.hits.last().shieldBroken)
        assertEquals(Kind.ABYSS.hp-12,boss.hp)
        assertEquals(0,boss.armor)
        assertEquals(hit.hits.sumOf { it.points },game.score-start)
        assertEquals(game.score-start,game.laser.points-points)
        assertEquals(pops+1,game.laser.pops)
        val held=game.streak
        game.tick(.12f,true)
        game.fire(Ray(V.ZERO,V.UP))
        assertEquals(held,game.streak)
        game.tick(1.2f,true)
        game.fire(Ray(V.ZERO,V.UP))
        assertEquals(0,game.streak)
        assertEquals(0,game.laser.energy)
    }
}
