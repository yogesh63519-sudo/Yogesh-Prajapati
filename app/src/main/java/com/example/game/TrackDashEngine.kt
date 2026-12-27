package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.audio.SoundEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure Kotlin 3D world simulation engine for Track Dash.
 * Uses world coordinates where:
 *  - X: horizontal (-2.4 left, 0 center, +2.4 right)
 *  - Y: vertical (0 track level, +up)
 *  - Z: depth forward along tracks (0 = player, +Z = ahead into horizon)
 */
class TrackDashEngine(
    private val soundEngine: SoundEngine,
    private val onGameOver: (score: Int, distance: Int, coins: Int) -> Unit
) {
    companion object {
        const val LANE_WIDTH = 2.45f
        const val VIEW_DISTANCE = 148f
        const val DESPAWN_Z = -12f

        const val BASE_SPEED = 24f
        const val MAX_SPEED = 56f
        const val GRAVITY = 42f
        const val JUMP_VELOCITY = 15.2f
        const val FAST_FALL_VELOCITY = -28f
        const val SLIDE_DURATION = 0.72f
        const val TRAIN_HEIGHT = 2.95f
        const val LOW_BARRIER_HEIGHT = 1.25f
        const val HIGH_BARRIER_CLEAR_HEIGHT = 1.22f
        const val RAMP_HEIGHT = 2.95f
        const val COMBO_WINDOW_SEC = 4.2f
        const val MAX_COMBO_MULT = 5
    }

    var phase: GamePhase = GamePhase.START
        private set

    // Timing & world scroll
    var worldTime: Float = 0f
        private set
    var trackScrollZ: Float = 0f
        private set
    var speed: Float = BASE_SPEED
        private set
    var distance: Float = 0f
        private set
    var scoreFloat: Float = 0f
        private set
    var coinsRun: Int = 0
        private set
    var bestScoreBeforeRun: Int = 0

    // Player kinematics
    var targetLane: Int = 0
        private set
    var playerX: Float = 0f
        private set
    var playerY: Float = 0f
        private set
    var playerVelY: Float = 0f
        private set
    var groundY: Float = 0f
        private set
    var isGrounded: Boolean = true
        private set
    var isSliding: Boolean = false
        private set
    var slideTimer: Float = 0f
        private set
    var leanAngle: Float = 0f
        private set
    var runPhase: Float = 0f
        private set
    var invulnTimer: Float = 0f
        private set
    var cameraShake: Float = 0f
        private set
    var crashFlash: Float = 0f
        private set
    var shieldFlash: Float = 0f
        private set
    var hitstopTimer: Float = 0f
        private set
    var lastLaneSwitchTime: Float = -10f
        private set
    var lastLaneSwitchFrom: Int = 0
        private set
    var lastLaneSwitchTo: Int = 0
        private set
    var lastJumpTime: Float = -10f
        private set
    var lastSlideTime: Float = -10f
        private set
    var lastTrickType: String = ""
        private set

    // Power-ups
    var magnetTimer: Float = 0f
        private set
    var shieldTimer: Float = 0f
        private set
    var multiplierTimer: Float = 0f
        private set

    // Combo & Trick scoring
    var comboCount: Int = 0
        private set
    var comboTimer: Float = 0f
        private set
    var maxCombo: Int = 0
        private set
    var tricksLanded: Int = 0
        private set
    var nearMissCount: Int = 0
        private set
    var activeTrickBanner: String = ""
        private set
    var activeTrickPoints: Int = 0
        private set
    var trickBannerTimer: Float = 0f
        private set
    var trickPulseId: Int = 0
        private set
    var coinStreak: Int = 0
        private set
    var coinStreakTimer: Float = 0f
        private set
    var airTime: Float = 0f
        private set
    var startedJumpOnRamp: Boolean = false
        private set

    // Live skin selection
    var currentOutfit: RunnerOutfit = ShopCatalog.outfits.first()
    var currentBoard: HoverboardStyle = ShopCatalog.boards.first()

    // World entities
    val obstacles = ArrayList<Obstacle>(32)
    val coins = ArrayList<Coin>(96)
    val powerUps = ArrayList<PowerUp>(8)
    val buildings = ArrayList<SceneryBuilding>(40)
    val props = ArrayList<SceneryProp>(36)
    val particles = ArrayList<Particle>(120)
    val callouts = ArrayList<FloatingCallout>(24)

    private var nextId = 1
    private var nextSpawnZ = 42f
    private var nextPowerUpDistance = 160f
    private var rng = Random(System.currentTimeMillis())

    // Bright golden-hour urban palette for procedural buildings
    private val buildingPalettes = listOf(
        Triple(Color(0xFF3A7CA5), Color(0xFF285978), Color(0xFFFFD166)),
        Triple(Color(0xFFE07A5F), Color(0xFFB55A42), Color(0xFFFFF3B0)),
        Triple(Color(0xFF457B9D), Color(0xFF2E5670), Color(0xFF00D4FF)),
        Triple(Color(0xFFF29E4C), Color(0xFFC97B2E), Color(0xFF1D3557)),
        Triple(Color(0xFF5D6DBE), Color(0xFF414E91), Color(0xFFFF6B9D)),
        Triple(Color(0xFF2A9D8F), Color(0xFF1D7368), Color(0xFFFFE66D)),
        Triple(Color(0xFFD96B84), Color(0xFFAD4B61), Color(0xFFFFFBF2)),
    )

    init {
        populateInitialScenery()
        populateDemoTrack()
    }

    fun startNewRun(bestScore: Int) {
        bestScoreBeforeRun = bestScore
        phase = GamePhase.PLAYING
        resetRunState()
        populateInitialScenery()
        // Friendly opening chunk with coins so player gets instant gratification
        spawnCoinLine(lane = 0, startZ = 22f, count = 6, spacing = 3.2f, baseY = 0.7f)
        spawnLowBarrierWithCoinArc(lane = 0, z = 48f)
        nextSpawnZ = 70f
        nextPowerUpDistance = 125f
        soundEngine.playButton()
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun returnToStart() {
        phase = GamePhase.START
        resetRunState()
        populateInitialScenery()
        populateDemoTrack()
    }

    private fun resetRunState() {
        speed = BASE_SPEED
        distance = 0f
        scoreFloat = 0f
        coinsRun = 0
        targetLane = 0
        playerX = 0f
        playerY = 0f
        playerVelY = 0f
        groundY = 0f
        isGrounded = true
        isSliding = false
        slideTimer = 0f
        leanAngle = 0f
        invulnTimer = 0f
        cameraShake = 0f
        crashFlash = 0f
        shieldFlash = 0f
        hitstopTimer = 0f
        magnetTimer = 0f
        shieldTimer = 0f
        multiplierTimer = 0f
        comboCount = 0
        comboTimer = 0f
        maxCombo = 0
        tricksLanded = 0
        nearMissCount = 0
        activeTrickBanner = ""
        activeTrickPoints = 0
        trickBannerTimer = 0f
        coinStreak = 0
        coinStreakTimer = 0f
        airTime = 0f
        startedJumpOnRamp = false
        lastTrickType = ""
        obstacles.clear()
        coins.clear()
        powerUps.clear()
        particles.clear()
        callouts.clear()
        nextSpawnZ = 46f
    }

    private fun populateDemoTrack() {
        obstacles.clear()
        coins.clear()
        powerUps.clear()
        spawnCoinLine(0, 18f, 6, 3.2f, 0.7f)
        obstacles.add(Obstacle(nextId++, ObstacleType.TRAIN_STATIONARY, -1, 34f, 22f, TRAIN_HEIGHT, 0f, 0))
        obstacles.add(Obstacle(nextId++, ObstacleType.TRAIN_STATIONARY, 1, 52f, 24f, TRAIN_HEIGHT, 0f, 2))
        obstacles.add(Obstacle(nextId++, ObstacleType.LOW_BARRIER, 0, 74f, 0.8f, LOW_BARRIER_HEIGHT, 0f, 1))
        nextSpawnZ = 92f
    }

    private fun populateInitialScenery() {
        buildings.clear()
        props.clear()
        var z = 2f
        while (z < VIEW_DISTANCE + 20f) {
            spawnBuildingPair(z)
            z += 15f + rng.nextFloat() * 7f
        }
        var pz = 0f
        var count = 0
        while (pz < VIEW_DISTANCE + 20f) {
            props.add(SceneryProp(nextId++, -1, pz, if (count % 2 == 0) 0 else 1))
            props.add(SceneryProp(nextId++, 1, pz, if (count % 2 == 0) 0 else 1))
            if (count % 4 == 2) {
                props.add(SceneryProp(nextId++, 0, pz, 2)) // Overhead gantry
            }
            pz += 18f
            count++
        }
    }

    private fun spawnBuildingPair(z: Float) {
        for (side in intArrayOf(-1, 1)) {
            val palette = buildingPalettes[rng.nextInt(buildingPalettes.size)]
            val width = 5.5f + rng.nextFloat() * 4.5f
            val height = 10f + rng.nextFloat() * 19f
            val depth = 10f + rng.nextFloat() * 6f
            buildings.add(
                SceneryBuilding(
                    id = nextId++,
                    side = side,
                    z = z,
                    width = width,
                    height = height,
                    depth = depth,
                    color = palette.first,
                    shadeColor = palette.second,
                    accentColor = palette.third,
                    windowRows = (height / 3.2f).toInt().coerceIn(3, 8),
                    windowCols = rng.nextInt(2, 5),
                    hasAwning = rng.nextFloat() < 0.45f,
                    hasWaterTower = rng.nextFloat() < 0.35f
                )
            )
        }
    }

    // ─── Input Actions ──────────────────────────────────────────────────────────

    fun moveLeft() {
        if (phase != GamePhase.PLAYING) return
        if (targetLane > -1) {
            lastLaneSwitchFrom = targetLane
            targetLane--
            lastLaneSwitchTo = targetLane
            lastLaneSwitchTime = worldTime
            leanAngle = -0.32f
            soundEngine.playLaneSwitch()
            spawnLaneDust(-1)
            checkImmediateNearMissDodge()
        }
    }

    fun moveRight() {
        if (phase != GamePhase.PLAYING) return
        if (targetLane < 1) {
            lastLaneSwitchFrom = targetLane
            targetLane++
            lastLaneSwitchTo = targetLane
            lastLaneSwitchTime = worldTime
            leanAngle = 0.32f
            soundEngine.playLaneSwitch()
            spawnLaneDust(1)
            checkImmediateNearMissDodge()
        }
    }

    fun jump() {
        if (phase != GamePhase.PLAYING) return
        if (isGrounded || (playerY - groundY) < 0.38f) {
            val wasSliding = isSliding
            isSliding = false
            slideTimer = 0f
            playerVelY = JUMP_VELOCITY
            isGrounded = false
            lastJumpTime = worldTime
            airTime = 0f
            soundEngine.playJump()
            spawnJumpBurst()

            // Quick slide-to-jump cancel awards a slick parkour trick when chaining!
            if (wasSliding) {
                registerTrick("SPRING HOP!", 90, Color(0xFF00F5D4))
            }
        }
    }

    fun slide() {
        if (phase != GamePhase.PLAYING) return
        val wasAirborne = !isGrounded && (playerY - groundY) > 0.7f
        isSliding = true
        slideTimer = SLIDE_DURATION
        lastSlideTime = worldTime
        if (!isGrounded) {
            playerVelY = FAST_FALL_VELOCITY
            if (wasAirborne && airTime > 0.22f) {
                registerTrick("FAST DIVE!", 75, Color(0xFF7BF1FF))
            }
        }
        soundEngine.playSlide()
        spawnSlideSparks()
    }

    // ─── Frame Update ───────────────────────────────────────────────────────────

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        worldTime += dt

        if (phase == GamePhase.PAUSED) return

        if (cameraShake > 0f) cameraShake = max(0f, cameraShake - dt * 3.8f)
        if (crashFlash > 0f) crashFlash = max(0f, crashFlash - dt * 2.5f)
        if (shieldFlash > 0f) shieldFlash = max(0f, shieldFlash - dt * 2.8f)
        if (trickBannerTimer > 0f) trickBannerTimer = max(0f, trickBannerTimer - dt)

        updateParticles(dt)
        updateCallouts(dt)

        if (phase == GamePhase.GAME_OVER) {
            return
        }

        if (hitstopTimer > 0f) {
            hitstopTimer = max(0f, hitstopTimer - dt)
            return
        }

        // Demo mode cruising on Start Screen
        if (phase == GamePhase.START) {
            val demoSpeed = 18f
            trackScrollZ += demoSpeed * dt
            runPhase += demoSpeed * dt * 0.42f
            updateScenery(dt, demoSpeed)
            updateDemoEntities(dt, demoSpeed)
            // Gentle weave in start preview
            val targetDemoX = sin(worldTime * 0.55f) * LANE_WIDTH * 0.45f
            playerX += (targetDemoX - playerX) * min(1f, dt * 4f)
            leanAngle = (targetDemoX - playerX) * 0.08f
            return
        }

        // Active Gameplay progression
        val difficultyFactor = (distance / 1400f).coerceIn(0f, 1f)
        speed = BASE_SPEED + (MAX_SPEED - BASE_SPEED) * difficultyFactor
        val dz = speed * dt
        trackScrollZ += dz
        distance += dz * 0.45f
        runPhase += dz * 0.45f

        // Power-up timers
        if (magnetTimer > 0f) magnetTimer = max(0f, magnetTimer - dt)
        if (shieldTimer > 0f) shieldTimer = max(0f, shieldTimer - dt)
        if (multiplierTimer > 0f) multiplierTimer = max(0f, multiplierTimer - dt)
        if (invulnTimer > 0f) invulnTimer = max(0f, invulnTimer - dt)

        // Combo decay
        if (comboTimer > 0f) {
            comboTimer = max(0f, comboTimer - dt)
            if (comboTimer == 0f) {
                comboCount = 0
                activeTrickBanner = ""
            }
        }
        if (coinStreakTimer > 0f) {
            coinStreakTimer = max(0f, coinStreakTimer - dt)
            if (coinStreakTimer == 0f) coinStreak = 0
        }

        // Score accumulation (base distance * combo multiplier * 2x powerup)
        val totalMult = currentTotalMultiplier()
        scoreFloat += dz * 1.15f * totalMult

        // Smooth lane switching
        val desiredX = targetLane * LANE_WIDTH
        val dx = desiredX - playerX
        playerX += dx * min(1f, dt * 16.5f)
        leanAngle += ((dx * 0.14f).coerceIn(-0.34f, 0.34f) - leanAngle) * min(1f, dt * 12f)

        // Slide timer
        if (isSliding) {
            slideTimer -= dt
            if (rng.nextFloat() < 0.45f) spawnSlideSparks(count = 1)
            if (slideTimer <= 0f) {
                isSliding = false
                slideTimer = 0f
            }
        }

        // Move world entities
        updateScenery(dt, speed)
        updateObstacles(dt, dz)
        updatePlayerVerticalPhysics(dt)
        updateCoins(dt, dz)
        updatePowerUps(dt, dz)

        // Procedural spawning
        nextSpawnZ -= dz
        if (nextSpawnZ <= VIEW_DISTANCE) {
            spawnNextChunk(difficultyFactor)
        }

        // Power-up spawning
        if (distance >= nextPowerUpDistance) {
            spawnPowerUp(VIEW_DISTANCE - 8f)
            nextPowerUpDistance = distance + 135f + rng.nextFloat() * 85f
        }
    }

    private fun updateDemoEntities(dt: Float, demoSpeed: Float) {
        val dz = demoSpeed * dt
        val oIter = obstacles.iterator()
        while (oIter.hasNext()) {
            val o = oIter.next()
            o.z -= dz
            if (o.z + o.length < DESPAWN_Z) oIter.remove()
        }
        val cIter = coins.iterator()
        while (cIter.hasNext()) {
            val c = cIter.next()
            c.z -= dz
            if (c.z < DESPAWN_Z) cIter.remove()
        }
        nextSpawnZ -= dz
        if (nextSpawnZ <= VIEW_DISTANCE) {
            val lane = rng.nextInt(-1, 2)
            obstacles.add(
                Obstacle(
                    nextId++,
                    ObstacleType.TRAIN_STATIONARY,
                    lane,
                    nextSpawnZ + 12f,
                    22f,
                    TRAIN_HEIGHT,
                    0f,
                    rng.nextInt(4)
                )
            )
            val coinLane = if (lane == 0) 1 else 0
            spawnCoinLine(coinLane, nextSpawnZ + 4f, 6, 3.2f, 0.7f)
            nextSpawnZ += 42f
        }
    }

    private fun updateScenery(dt: Float, moveSpeed: Float) {
        val dz = moveSpeed * dt
        var maxBuildingZ = 0f
        for (b in buildings) {
            b.z -= dz
            if (b.z > maxBuildingZ) maxBuildingZ = b.z
        }
        val bIter = buildings.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            if (b.z + b.depth < DESPAWN_Z - 6f) bIter.remove()
        }
        while (maxBuildingZ < VIEW_DISTANCE + 22f) {
            maxBuildingZ += 16f + rng.nextFloat() * 6f
            spawnBuildingPair(maxBuildingZ)
        }

        var maxPropZ = 0f
        for (p in props) {
            p.z -= dz
            if (p.z > maxPropZ) maxPropZ = p.z
        }
        var recycledGantry = false
        val pIter = props.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            if (p.z < DESPAWN_Z) {
                if (p.kind == 2) recycledGantry = true
                pIter.remove()
            }
        }
        if (maxPropZ < VIEW_DISTANCE + 16f) {
            val nextZ = maxPropZ + 18f
            val isLamp = (nextId % 2 == 0)
            props.add(SceneryProp(nextId++, -1, nextZ, if (isLamp) 0 else 1))
            props.add(SceneryProp(nextId++, 1, nextZ, if (isLamp) 0 else 1))
            if (recycledGantry) {
                props.add(SceneryProp(nextId++, 0, nextZ, 2))
            }
        }
    }

    private fun updateObstacles(dt: Float, dz: Float) {
        val iter = obstacles.iterator()
        var supportedY = 0f

        while (iter.hasNext()) {
            val o = iter.next()
            o.z -= dz + o.speed * dt

            if (o.z + o.length < DESPAWN_Z) {
                iter.remove()
                continue
            }

            val laneX = o.lane * LANE_WIDTH
            val xDiff = abs(playerX - laneX)
            val sameLane = xDiff < 1.02f
            val frontZ = o.z
            val backZ = o.z + o.length

            // Check ground support (ramps and train rooftops!)
            if (sameLane && frontZ <= 0.7f && backZ >= -0.7f) {
                when (o.type) {
                    ObstacleType.RAMP -> {
                        val t = ((-frontZ) / o.length).coerceIn(0f, 1f)
                        val rampY = t * RAMP_HEIGHT
                        if (rampY > supportedY) supportedY = rampY
                        if (!o.trickAwarded && t > 0.65f) {
                            o.trickAwarded = true
                            startedJumpOnRamp = true
                            registerTrick("RAMP BOOST!", 120, Color(0xFFFFD13B))
                            spawnStarBurst(playerX, playerY + 0.3f, 0f, Color(0xFFFFD13B), 14)
                        }
                    }
                    ObstacleType.TRAIN_STATIONARY, ObstacleType.TRAIN_MOVING -> {
                        if (playerY >= TRAIN_HEIGHT - 0.85f) {
                            if (TRAIN_HEIGHT > supportedY) supportedY = TRAIN_HEIGHT
                        }
                    }
                    else -> {}
                }
            }

            // Near-miss dodge detection on trains
            if ((o.type == ObstacleType.TRAIN_STATIONARY || o.type == ObstacleType.TRAIN_MOVING) &&
                !o.nearMissAwarded && !o.collided &&
                playerY < TRAIN_HEIGHT - 0.9f
            ) {
                val closeSide = xDiff in 1.15f..2.95f
                val passingFront = frontZ in -2.6f..1.4f
                val switchedRecently = (worldTime - lastLaneSwitchTime) < 0.72f
                val incomingBonus = o.type == ObstacleType.TRAIN_MOVING
                if (closeSide && passingFront && switchedRecently) {
                    o.nearMissAwarded = true
                    nearMissCount++
                    val label = if (incomingBonus) "RAZOR DODGE!" else "NEAR MISS!"
                    val pts = if (incomingBonus) 180 else 135
                    registerTrick(label, pts, if (incomingBonus) Color(0xFFFF4D8D) else Color(0xFF00D4FF))
                    spawnStarBurst(
                        x = (playerX + laneX) * 0.5f,
                        y = playerY + 1.1f,
                        z = 0.6f,
                        color = if (incomingBonus) Color(0xFFFF4D8D) else Color(0xFF00D4FF),
                        count = 12
                    )
                }
            }

            // Barrier Trick Clearance detection (passed safely while jumping/sliding)
            if (!o.trickAwarded && !o.collided && sameLane && backZ < -0.55f && frontZ > -4.5f) {
                when (o.type) {
                    ObstacleType.LOW_BARRIER -> {
                        if (playerY > LOW_BARRIER_HEIGHT - 0.4f) {
                            o.trickAwarded = true
                            val label = if (comboCount >= 2) "MEGA VAULT!" else "VAULT!"
                            registerTrick(label, 100, Color(0xFF4BF07B))
                        }
                    }
                    ObstacleType.HIGH_BARRIER -> {
                        if (isSliding || (worldTime - lastSlideTime) < 0.9f) {
                            o.trickAwarded = true
                            val label = if (comboCount >= 2) "SLICK SLIDE!" else "SLIDE!"
                            registerTrick(label, 110, Color(0xFF00D4FF))
                        }
                    }
                    else -> {}
                }
            }

            // Collision checks (skipped during shield/crash invulnerability)
            if (sameLane && !o.collided && invulnTimer <= 0f) {
                val playerHeight = if (isSliding) 0.92f else 1.82f
                val overlapsZ = frontZ <= 0.52f && backZ >= -0.45f
                if (overlapsZ) {
                    when (o.type) {
                        ObstacleType.LOW_BARRIER -> {
                            if (playerY < LOW_BARRIER_HEIGHT - 0.25f) {
                                handleObstacleHit(o)
                            }
                        }
                        ObstacleType.HIGH_BARRIER -> {
                            val playerHead = playerY + playerHeight
                            if (playerHead > HIGH_BARRIER_CLEAR_HEIGHT + 0.14f && playerY < HIGH_BARRIER_CLEAR_HEIGHT + 1.55f) {
                                handleObstacleHit(o)
                            }
                        }
                        ObstacleType.TRAIN_STATIONARY, ObstacleType.TRAIN_MOVING -> {
                            // Safe if player is clearly standing/landing on top of the train roof
                            if (playerY < TRAIN_HEIGHT - 0.85f) {
                                handleObstacleHit(o)
                            }
                        }
                        ObstacleType.RAMP -> {
                            // Ramps are always safe to ride up!
                        }
                    }
                }
            }
        }

        groundY = supportedY
    }

    private fun checkImmediateNearMissDodge() {
        for (o in obstacles) {
            if ((o.type == ObstacleType.TRAIN_STATIONARY || o.type == ObstacleType.TRAIN_MOVING) &&
                !o.nearMissAwarded && !o.collided && o.lane == lastLaneSwitchFrom
            ) {
                if (o.z in -1.5f..8.2f && playerY < TRAIN_HEIGHT - 0.9f) {
                    o.nearMissAwarded = true
                    nearMissCount++
                    val incoming = o.type == ObstacleType.TRAIN_MOVING
                    val label = if (o.z < 3.6f) {
                        if (incoming) "CLUTCH DODGE!" else "CLOSE CALL!"
                    } else {
                        "NEAR MISS!"
                    }
                    val pts = if (o.z < 3.6f) 200 else 140
                    registerTrick(label, pts, if (incoming) Color(0xFFFF4D8D) else Color(0xFF00D4FF))
                    spawnStarBurst(
                        x = (playerX + o.lane * LANE_WIDTH) * 0.5f,
                        y = playerY + 1.2f,
                        z = max(0.5f, o.z * 0.4f),
                        color = Color(0xFF00D4FF),
                        count = 14
                    )
                    break
                }
            }
        }
    }

    private fun handleObstacleHit(o: Obstacle) {
        o.collided = true
        if (shieldTimer > 0f) {
            // Shield absorbs the crash!
            shieldTimer = 0f
            invulnTimer = 1.65f
            cameraShake = 0.7f
            shieldFlash = 1.0f
            hitstopTimer = 0.06f
            soundEngine.playShieldBreak()
            spawnStarBurst(playerX, playerY + 1.1f, 0.2f, Color(0xFF00D4FF), 26)
            callouts.add(
                FloatingCallout(
                    id = nextId++,
                    text = "SHIELD SAVED!",
                    subText = "KEEP DASHING",
                    x = playerX,
                    y = playerY + 2.4f,
                    z = 1.2f,
                    life = 1.05f,
                    maxLife = 1.05f,
                    color = Color(0xFF00D4FF),
                    isTrick = true
                )
            )
            return
        }

        // Crash! Game Over
        phase = GamePhase.GAME_OVER
        cameraShake = 1.0f
        crashFlash = 1.0f
        soundEngine.playCrash()
        spawnStarBurst(playerX, playerY + 1.0f, 0.2f, Color(0xFFFF6B2B), 30)
        spawnStarBurst(playerX, playerY + 1.2f, 0.2f, Color(0xFFFFD13B), 18)
        onGameOver(scoreFloat.toInt(), distance.toInt(), coinsRun)
    }

    private fun updatePlayerVerticalPhysics(dt: Float) {
        if (!isGrounded || playerY > groundY + 0.01f) {
            airTime += dt
            playerVelY -= GRAVITY * dt
            playerY += playerVelY * dt
            if (playerY <= groundY) {
                if (startedJumpOnRamp && airTime > 0.35f) {
                    startedJumpOnRamp = false
                    registerTrick("ROOFTOP LAND!", 150, Color(0xFFFFD13B))
                }
                playerY = groundY
                playerVelY = 0f
                isGrounded = true
                airTime = 0f
                spawnJumpBurst(count = 6)
            } else {
                isGrounded = false
            }
        } else {
            playerY = groundY
            playerVelY = 0f
            isGrounded = true
        }
    }

    private fun updateCoins(dt: Float, dz: Float) {
        val magnetActive = magnetTimer > 0f
        val iter = coins.iterator()
        while (iter.hasNext()) {
            val c = iter.next()
            c.z -= dz
            if (c.z < DESPAWN_Z || c.collected) {
                iter.remove()
                continue
            }

            if (magnetActive && c.z in -1f..22f) {
                c.magnetLocked = true
            }

            if (c.magnetLocked) {
                val targetY = playerY + (if (isSliding) 0.55f else 1.05f)
                val pull = min(1f, dt * 13.5f)
                c.x += (playerX - c.x) * pull
                c.y += (targetY - c.y) * pull
                c.z += (0f - c.z) * pull
            }

            val dx = abs(c.x - playerX)
            val dy = abs(c.y - (playerY + (if (isSliding) 0.55f else 1.05f)))
            val distZ = abs(c.z)
            if (dx < 1.15f && dy < 1.35f && distZ < 1.35f) {
                c.collected = true
                coinsRun++
                val mult = currentTotalMultiplier()
                scoreFloat += 10 * mult
                coinStreak = min(5, coinStreak + 1)
                coinStreakTimer = 0.85f
                soundEngine.playCoin(coinStreak)
                spawnStarBurst(c.x, c.y, 0.3f, Color(0xFFFFD13B), 6)
                iter.remove()
            }
        }
    }

    private fun updatePowerUps(dt: Float, dz: Float) {
        val iter = powerUps.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.z -= dz
            if (p.z < DESPAWN_Z || p.collected) {
                iter.remove()
                continue
            }
            val px = p.lane * LANE_WIDTH
            if (abs(px - playerX) < 1.25f && abs(p.z) < 1.6f && abs(p.y - (playerY + 1.1f)) < 1.85f) {
                p.collected = true
                activatePowerUp(p.type)
                iter.remove()
            }
        }
    }

    private fun activatePowerUp(type: PowerUpType) {
        when (type) {
            PowerUpType.MAGNET -> magnetTimer = type.durationSec
            PowerUpType.SHIELD -> shieldTimer = type.durationSec
            PowerUpType.MULTIPLIER -> multiplierTimer = type.durationSec
        }
        soundEngine.playPowerUp()
        spawnStarBurst(playerX, playerY + 1.2f, 0.4f, type.color, 20)
        callouts.add(
            FloatingCallout(
                id = nextId++,
                text = type.displayName + "!",
                subText = "ACTIVE",
                x = playerX,
                y = playerY + 2.5f,
                z = 1.0f,
                life = 1.0f,
                maxLife = 1.0f,
                color = type.color,
                isTrick = true
            )
        )
    }

    // ─── Combo & Trick Scoring ──────────────────────────────────────────────────

    fun currentComboMultiplier(): Int {
        return when {
            comboCount >= 10 -> 5
            comboCount >= 7 -> 4
            comboCount >= 4 -> 3
            comboCount >= 2 -> 2
            else -> 1
        }
    }

    fun currentTotalMultiplier(): Int {
        val powerUpMult = if (multiplierTimer > 0f) 2 else 1
        return currentComboMultiplier() * powerUpMult
    }

    private fun registerTrick(label: String, basePoints: Int, color: Color) {
        comboCount++
        comboTimer = COMBO_WINDOW_SEC
        tricksLanded++
        if (comboCount > maxCombo) maxCombo = comboCount

        val chainBonus = if (lastTrickType.isNotEmpty() && lastTrickType != label) 1.25f else 1.0f
        lastTrickType = label

        val totalMult = currentTotalMultiplier()
        val awarded = (basePoints * chainBonus * totalMult).toInt()
        scoreFloat += awarded

        val displayTitle = if (comboCount >= 2) "$label  x$comboCount" else label
        activeTrickBanner = displayTitle
        activeTrickPoints = awarded
        trickBannerTimer = 1.35f
        trickPulseId++

        callouts.add(
            FloatingCallout(
                id = nextId++,
                text = label,
                subText = "+$awarded PTS" + if (comboCount >= 2) " (${totalMult}X)" else "",
                x = playerX,
                y = playerY + 2.65f,
                z = 1.4f,
                life = 1.1f,
                maxLife = 1.1f,
                color = color,
                isTrick = true
            )
        )
        spawnStarBurst(playerX, playerY + 1.5f, 0.3f, color, 8)
    }

    // ─── Procedural Track Spawner (Guaranteed Solvable) ─────────────────────────

    private fun spawnNextChunk(difficulty: Float) {
        val z = nextSpawnZ
        val roll = rng.nextFloat()
        val gap = (34f - difficulty * 9f).coerceAtLeast(22f)

        when {
            roll < 0.20f -> {
                // Single lane low barrier with juicy coin jump arc + clear side lanes
                val lane = rng.nextInt(-1, 2)
                spawnLowBarrierWithCoinArc(lane, z)
                val otherLane = pickOtherLane(lane)
                spawnCoinLine(otherLane, z - 4f, 4, 3.0f, 0.7f)
                nextSpawnZ = z + gap * 0.85f
            }
            roll < 0.38f -> {
                // High overhead barrier (slide under) paired with a side low barrier or coin trail
                val lane = rng.nextInt(-1, 2)
                obstacles.add(
                    Obstacle(nextId++, ObstacleType.HIGH_BARRIER, lane, z, 0.9f, 2.75f, 0f, rng.nextInt(3))
                )
                spawnCoinLine(lane, z - 4f, 4, 2.8f, 0.55f)
                val other = pickOtherLane(lane)
                if (rng.nextFloat() < 0.55f + difficulty * 0.25f) {
                    spawnLowBarrierWithCoinArc(other, z + 3f)
                }
                nextSpawnZ = z + gap * 0.9f
            }
            roll < 0.56f -> {
                // Ramp up onto a stationary train rooftop with high reward coins!
                val lane = rng.nextInt(-1, 2)
                val rampLen = 7.5f
                obstacles.add(Obstacle(nextId++, ObstacleType.RAMP, lane, z, rampLen, RAMP_HEIGHT, 0f, 0))
                obstacles.add(
                    Obstacle(nextId++, ObstacleType.TRAIN_STATIONARY, lane, z + rampLen, 22f, TRAIN_HEIGHT, 0f, rng.nextInt(4))
                )
                spawnCoinLine(lane, z + rampLen + 2f, 6, 3.2f, TRAIN_HEIGHT + 0.85f)
                // Optional hazard on one other lane, leaving 1 lane always free
                val side = pickOtherLane(lane)
                obstacles.add(
                    Obstacle(nextId++, ObstacleType.TRAIN_STATIONARY, side, z + 6f, 18f, TRAIN_HEIGHT, 0f, rng.nextInt(4))
                )
                nextSpawnZ = z + rampLen + 22f + gap * 0.75f
            }
            roll < 0.76f -> {
                // Twin-lane trains with 1 guaranteed open slalom lane (great for near-miss combos!)
                val openLane = rng.nextInt(-1, 2)
                val trainColor = rng.nextInt(4)
                for (lane in -1..1) {
                    if (lane == openLane) {
                        spawnCoinLine(lane, z + 2f, 6, 3.2f, 0.7f)
                        if (rng.nextFloat() < 0.6f) {
                            val type = if (rng.nextBoolean()) ObstacleType.LOW_BARRIER else ObstacleType.HIGH_BARRIER
                            obstacles.add(Obstacle(nextId++, type, lane, z + 11f, 0.85f, if (type == ObstacleType.LOW_BARRIER) LOW_BARRIER_HEIGHT else 2.75f, 0f, 1))
                        }
                    } else {
                        val isMoving = rng.nextFloat() < (0.28f + difficulty * 0.42f)
                        obstacles.add(
                            Obstacle(
                                id = nextId++,
                                type = if (isMoving) ObstacleType.TRAIN_MOVING else ObstacleType.TRAIN_STATIONARY,
                                lane = lane,
                                z = z + (if (isMoving) 16f else 0f),
                                length = 21f,
                                height = TRAIN_HEIGHT,
                                speed = if (isMoving) 14f + difficulty * 12f else 0f,
                                colorIndex = (trainColor + lane + 2) % 4
                            )
                        )
                    }
                }
                nextSpawnZ = z + 26f + gap * 0.82f
            }
            else -> {
                // Rapid trick combo corridor: low barrier -> gap -> high barrier -> coin sprint
                val lane1 = rng.nextInt(-1, 2)
                val lane2 = pickOtherLane(lane1)
                spawnLowBarrierWithCoinArc(lane1, z)
                obstacles.add(Obstacle(nextId++, ObstacleType.HIGH_BARRIER, lane1, z + 14f, 0.9f, 2.75f, 0f, 2))
                spawnCoinLine(lane1, z + 12f, 3, 2.6f, 0.55f)
                obstacles.add(
                    Obstacle(
                        nextId++,
                        ObstacleType.TRAIN_MOVING,
                        lane2,
                        z + 20f,
                        19f,
                        TRAIN_HEIGHT,
                        15f + difficulty * 10f,
                        rng.nextInt(4)
                    )
                )
                nextSpawnZ = z + 34f + gap * 0.72f
            }
        }
    }

    private fun spawnLowBarrierWithCoinArc(lane: Int, z: Float) {
        obstacles.add(
            Obstacle(nextId++, ObstacleType.LOW_BARRIER, lane, z, 0.85f, LOW_BARRIER_HEIGHT, 0f, rng.nextInt(3))
        )
        val x = lane * LANE_WIDTH
        for (i in -2..2) {
            val t = i / 2f
            val arcY = 0.75f + (1f - t * t) * 2.1f
            coins.add(
                Coin(nextId++, x, arcY, z + i * 2.6f, spinOffset = i * 0.4f)
            )
        }
    }

    private fun spawnCoinLine(lane: Int, startZ: Float, count: Int, spacing: Float, baseY: Float) {
        val x = lane * LANE_WIDTH
        for (i in 0 until count) {
            coins.add(
                Coin(nextId++, x, baseY, startZ + i * spacing, spinOffset = i * 0.35f)
            )
        }
    }

    private fun spawnPowerUp(z: Float) {
        val lane = rng.nextInt(-1, 2)
        val types = PowerUpType.entries
        val type = types[rng.nextInt(types.size)]
        powerUps.add(
            PowerUp(
                id = nextId++,
                type = type,
                lane = lane,
                y = 1.25f,
                z = z
            )
        )
    }

    private fun pickOtherLane(excluded: Int): Int {
        val options = intArrayOf(-1, 0, 1).filter { it != excluded }
        return options[rng.nextInt(options.size)]
    }

    // ─── Particles & Floating Text ──────────────────────────────────────────────

    private fun spawnStarBurst(x: Float, y: Float, z: Float, color: Color, count: Int) {
        for (i in 0 until count) {
            val angle = rng.nextFloat() * 2f * PI.toFloat()
            val spd = 2.5f + rng.nextFloat() * 6f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    z = z,
                    vx = kotlin.math.cos(angle) * spd,
                    vy = 1.5f + rng.nextFloat() * 5.2f,
                    vz = (rng.nextFloat() - 0.5f) * 3f,
                    life = 0.45f + rng.nextFloat() * 0.3f,
                    maxLife = 0.75f,
                    size = 0.14f + rng.nextFloat() * 0.16f,
                    color = color
                )
            )
        }
    }

    private fun spawnJumpBurst(count: Int = 10) {
        for (i in 0 until count) {
            particles.add(
                Particle(
                    x = playerX + (rng.nextFloat() - 0.5f) * 0.9f,
                    y = playerY + 0.1f,
                    z = (rng.nextFloat() - 0.5f) * 0.6f,
                    vx = (rng.nextFloat() - 0.5f) * 4.5f,
                    vy = 1.0f + rng.nextFloat() * 3.0f,
                    vz = -2f - rng.nextFloat() * 2f,
                    life = 0.35f,
                    maxLife = 0.35f,
                    size = 0.16f,
                    color = currentBoard.glow
                )
            )
        }
    }

    private fun spawnSlideSparks(count: Int = 6) {
        for (i in 0 until count) {
            particles.add(
                Particle(
                    x = playerX + (rng.nextFloat() - 0.5f) * 0.7f,
                    y = playerY + 0.08f,
                    z = -0.3f,
                    vx = (rng.nextFloat() - 0.5f) * 3.5f,
                    vy = 0.8f + rng.nextFloat() * 2.5f,
                    vz = -4f - rng.nextFloat() * 3f,
                    life = 0.25f,
                    maxLife = 0.25f,
                    size = 0.13f,
                    color = if (rng.nextBoolean()) Color(0xFFFFD13B) else currentBoard.glow
                )
            )
        }
    }

    private fun spawnLaneDust(dir: Int) {
        for (i in 0 until 6) {
            particles.add(
                Particle(
                    x = playerX,
                    y = playerY + 0.2f,
                    z = 0f,
                    vx = -dir * (2.5f + rng.nextFloat() * 3f),
                    vy = 0.5f + rng.nextFloat() * 1.8f,
                    vz = -2f,
                    life = 0.28f,
                    maxLife = 0.28f,
                    size = 0.14f,
                    color = Color(0xFFFFFBF2)
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= 14f * dt
        }
    }

    private fun updateCallouts(dt: Float) {
        val iter = callouts.iterator()
        while (iter.hasNext()) {
            val c = iter.next()
            c.life -= dt
            if (c.life <= 0f) {
                iter.remove()
                continue
            }
            c.y += dt * 1.65f
        }
    }

    fun snapshot(): HudSnapshot {
        val scoreInt = scoreFloat.toInt()
        return HudSnapshot(
            phase = phase,
            score = scoreInt,
            distanceMeters = distance.toInt(),
            coinsRun = coinsRun,
            speedKmh = (speed * 2.2f).toInt(),
            magnetRemaining = magnetTimer,
            magnetFraction = (magnetTimer / PowerUpType.MAGNET.durationSec).coerceIn(0f, 1f),
            shieldRemaining = shieldTimer,
            shieldFraction = (shieldTimer / PowerUpType.SHIELD.durationSec).coerceIn(0f, 1f),
            multiplierRemaining = multiplierTimer,
            multiplierFraction = (multiplierTimer / PowerUpType.MULTIPLIER.durationSec).coerceIn(0f, 1f),
            comboCount = comboCount,
            comboMultiplier = currentComboMultiplier(),
            comboTimerFraction = (comboTimer / COMBO_WINDOW_SEC).coerceIn(0f, 1f),
            activeTrickBanner = if (trickBannerTimer > 0f) activeTrickBanner else "",
            activeTrickPoints = if (trickBannerTimer > 0f) activeTrickPoints else 0,
            maxCombo = maxCombo,
            tricksLanded = tricksLanded,
            nearMissCount = nearMissCount,
            totalMultiplier = currentTotalMultiplier(),
            isNewBest = scoreInt > bestScoreBeforeRun && scoreInt > 0,
            trickPulseId = trickPulseId
        )
    }
}
