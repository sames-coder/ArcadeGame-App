package dev.samandar.arcadegame.game

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.ceil

data class Vec2(val x: Float, val y: Float) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(scale: Float) = Vec2(x * scale, y * scale)

    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)
}

data class Projectile(
    var position: Vec2,
    var velocity: Vec2,
)

data class Zombie(
    var x: Float,
    var hp: Int = 100,
    var isAttacking: Boolean = false,
    var attackTimer: Float = 0f,
)

class GameEngine {
    companion object {
        const val DEFENSE_MAX_HP = 100
        const val ZOMBIE_MAX_HP = 100
        const val HEADSHOT_SCORE = 20
        const val BODY_KILL_SCORE = 10

        private const val SPAWN_INTERVAL_SECONDS = 3f
        private const val ATTACK_INTERVAL_SECONDS = 1f
        private const val ATTACK_DAMAGE = 10
    }

    var width = 0f
        private set
    var height = 0f
        private set
    var density = 1f
        private set

    var defenseHp = DEFENSE_MAX_HP
        private set
    var score = 0
        private set
    var isGameOver = false
        private set

    val zombies = mutableListOf<Zombie>()
    var projectile: Projectile? = null
        private set
    var aimPosition: Vec2? = null
        private set

    private var spawnTimer = 0f
    private var aiming = false

    val groundY: Float get() = height * 0.84f
    val slingAnchor: Vec2 get() = Vec2(max(168f * density, width * 0.2f), groundY - 108f * density)
    val defenseRight: Float get() = 92f * density
    val zombieBodyWidth: Float get() = 54f * density
    val zombieBodyHeight: Float get() = 92f * density
    val zombieHeadRadius: Float get() = 22f * density
    val projectileRadius: Float get() = 14f * density
    val maxPull: Float get() = 142f * density

    private val gravity: Float get() = 700f * density
    private val launchScale: Float get() = 5.15f
    private val zombieSpeed: Float get() = 42f * density
    private val knockback: Float get() = 30f * density

    fun resize(width: Float, height: Float, density: Float) {
        this.width = width
        this.height = height
        this.density = density
    }

    fun startAiming(touch: Vec2): Boolean {
        if (isGameOver || projectile != null || touch.distanceTo(slingAnchor) > 105f * density) {
            return false
        }
        aiming = true
        updateAim(touch)
        return true
    }

    fun updateAim(touch: Vec2) {
        if (!aiming) return

        // A small amount of forward movement feels natural, but the pouch remains mostly behind
        // the fork so the launch direction stays readable and Angry-Birds-like.
        val constrainedTouch = Vec2(min(touch.x, slingAnchor.x + 18f * density), touch.y)
        val delta = constrainedTouch - slingAnchor
        val distance = hypot(delta.x, delta.y)
        aimPosition = if (distance <= maxPull || distance == 0f) {
            constrainedTouch
        } else {
            slingAnchor + delta * (maxPull / distance)
        }
    }

    fun releaseAim() {
        if (!aiming) return
        aiming = false

        val pullPosition = aimPosition ?: return
        val pull = slingAnchor - pullPosition
        if (hypot(pull.x, pull.y) >= 12f * density) {
            projectile = Projectile(
                position = slingAnchor,
                velocity = pull * launchScale,
            )
        }
        aimPosition = null
    }

    fun cancelAim() {
        aiming = false
        aimPosition = null
    }

    fun trajectoryPoints(count: Int = 22, stepSeconds: Float = 0.085f): List<Vec2> {
        val pullPosition = aimPosition ?: return emptyList()
        val velocity = (slingAnchor - pullPosition) * launchScale
        return List(count) { index ->
            val time = (index + 1) * stepSeconds
            Vec2(
                x = slingAnchor.x + velocity.x * time,
                y = slingAnchor.y + velocity.y * time + 0.5f * gravity * time * time,
            )
        }.takeWhile { it.x in 0f..width && it.y <= groundY }
    }

    fun update(rawDeltaSeconds: Float) {
        if (isGameOver || width <= 0f || height <= 0f) return
        val deltaSeconds = min(rawDeltaSeconds, 0.034f)

        spawnTimer += deltaSeconds
        if (spawnTimer >= SPAWN_INTERVAL_SECONDS) {
            spawnTimer -= SPAWN_INTERVAL_SECONDS
            zombies += Zombie(x = width + zombieBodyWidth)
        }

        updateProjectile(deltaSeconds)
        updateZombies(deltaSeconds)
    }

    private fun updateProjectile(deltaSeconds: Float) {
        val stone = projectile ?: return
        val travel = hypot(stone.velocity.x, stone.velocity.y) * deltaSeconds
        val steps = ceil(travel / (projectileRadius * 0.65f)).toInt().coerceIn(1, 8)
        val step = deltaSeconds / steps

        repeat(steps) {
            stone.position += stone.velocity * step + Vec2(0f, 0.5f * gravity * step * step)
            stone.velocity = Vec2(stone.velocity.x, stone.velocity.y + gravity * step)

            if (resolveProjectileCollision(stone)) return
        }

        if (
            stone.position.y + projectileRadius >= groundY ||
            stone.position.x - projectileRadius > width ||
            stone.position.x + projectileRadius < 0f ||
            stone.position.y - projectileRadius > height
        ) {
            projectile = null
        }
    }

    private fun resolveProjectileCollision(stone: Projectile): Boolean {
        val headHit = zombies.firstOrNull { zombie -> collidesWithHead(stone, zombie) }
        if (headHit != null) {
            zombies.remove(headHit)
            score += HEADSHOT_SCORE
            projectile = null
            return true
        }

        val bodyHit = zombies.firstOrNull { zombie -> collidesWithBody(stone, zombie) }
        if (bodyHit != null) {
            bodyHit.hp -= 50
            bodyHit.x += knockback
            bodyHit.isAttacking = false
            bodyHit.attackTimer = 0f
            if (bodyHit.hp <= 0) {
                zombies.remove(bodyHit)
                score += BODY_KILL_SCORE
            }
            projectile = null
            return true
        }
        return false
    }

    private fun updateZombies(deltaSeconds: Float) {
        zombies.forEach { zombie ->
            val stopX = defenseRight + zombieBodyWidth / 2f
            if (zombie.x <= stopX) {
                zombie.x = stopX
                zombie.isAttacking = true
                zombie.attackTimer += deltaSeconds
                while (zombie.attackTimer >= ATTACK_INTERVAL_SECONDS && defenseHp > 0) {
                    zombie.attackTimer -= ATTACK_INTERVAL_SECONDS
                    defenseHp = max(0, defenseHp - ATTACK_DAMAGE)
                }
            } else {
                zombie.x -= zombieSpeed * deltaSeconds
            }
        }

        if (defenseHp <= 0) {
            isGameOver = true
            cancelAim()
            projectile = null
        }
    }

    private fun collidesWithHead(stone: Projectile, zombie: Zombie): Boolean {
        val headCenter = Vec2(zombie.x, groundY - zombieBodyHeight - zombieHeadRadius)
        return stone.position.distanceTo(headCenter) <= projectileRadius + zombieHeadRadius
    }

    private fun collidesWithBody(stone: Projectile, zombie: Zombie): Boolean {
        val left = zombie.x - zombieBodyWidth / 2f
        val right = zombie.x + zombieBodyWidth / 2f
        val top = groundY - zombieBodyHeight
        val closestX = stone.position.x.coerceIn(left, right)
        val closestY = stone.position.y.coerceIn(top, groundY)
        return stone.position.distanceTo(Vec2(closestX, closestY)) <= projectileRadius
    }

    fun restart() {
        defenseHp = DEFENSE_MAX_HP
        score = 0
        isGameOver = false
        zombies.clear()
        projectile = null
        aimPosition = null
        spawnTimer = 0f
        aiming = false
    }

    // Small hooks kept internal so the JVM tests can validate collisions and attacks deterministically.
    internal fun addZombieForTest(x: Float, hp: Int = ZOMBIE_MAX_HP) {
        zombies += Zombie(x = x, hp = hp)
    }

    internal fun setProjectileForTest(position: Vec2, velocity: Vec2 = Vec2(0f, 0f)) {
        projectile = Projectile(position, velocity)
    }
}
