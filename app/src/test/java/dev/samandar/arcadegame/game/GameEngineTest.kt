package dev.samandar.arcadegame.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GameEngineTest {
    private lateinit var engine: GameEngine

    @Before
    fun setUp() {
        engine = GameEngine().apply { resize(width = 1000f, height = 600f, density = 1f) }
    }

    @Test
    fun `headshot removes zombie and awards twenty points`() {
        engine.addZombieForTest(x = 600f)
        val headY = engine.groundY - engine.zombieBodyHeight - engine.zombieHeadRadius
        engine.setProjectileForTest(Vec2(600f, headY))

        engine.update(0.001f)

        assertTrue(engine.zombies.isEmpty())
        assertEquals(GameEngine.HEADSHOT_SCORE, engine.score)
        assertNull(engine.projectile)
    }

    @Test
    fun `two body shots kill zombie and award ten points`() {
        engine.addZombieForTest(x = 600f)
        val bodyCenter = Vec2(600f, engine.groundY - engine.zombieBodyHeight / 2f)

        engine.setProjectileForTest(bodyCenter)
        engine.update(0.001f)
        assertEquals(50, engine.zombies.single().hp)
        assertEquals(0, engine.score)

        val movedZombieX = engine.zombies.single().x
        engine.setProjectileForTest(Vec2(movedZombieX, bodyCenter.y))
        engine.update(0.001f)

        assertTrue(engine.zombies.isEmpty())
        assertEquals(GameEngine.BODY_KILL_SCORE, engine.score)
    }

    @Test
    fun `aim is clamped and release launches opposite the pull`() {
        val anchor = engine.slingAnchor
        assertTrue(engine.startAiming(anchor))
        engine.updateAim(Vec2(anchor.x - 400f, anchor.y + 200f))

        val clampedAim = requireNotNull(engine.aimPosition)
        assertEquals(engine.maxPull, clampedAim.distanceTo(anchor), 0.01f)

        engine.releaseAim()
        val stone = requireNotNull(engine.projectile)
        assertTrue(stone.velocity.x > 0f)
        assertTrue(stone.velocity.y < 0f)
    }

    @Test
    fun `zombie damages defense every second and restart resets state`() {
        engine.addZombieForTest(x = engine.defenseRight)
        repeat(310) { engine.update(0.034f) }

        assertTrue(engine.isGameOver)
        assertEquals(0, engine.defenseHp)

        engine.restart()

        assertFalse(engine.isGameOver)
        assertEquals(GameEngine.DEFENSE_MAX_HP, engine.defenseHp)
        assertEquals(0, engine.score)
        assertTrue(engine.zombies.isEmpty())
    }
}
