package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * High-performance perspective 3D Canvas renderer for Track Dash.
 * Projects true 3D coordinates (x, y, z) onto screen space with painter's-algorithm depth sorting,
 * atmospheric golden-hour fog, animated trains, obstacles, coins, power-ups, hoverboard runner,
 * particles, and crisp floating trick callouts.
 */
object TrackDashRenderer {

    private data class TrainTheme(
        val body: Color,
        val side: Color,
        val roof: Color,
        val stripe: Color,
        val nose: Color
    )

    private val trainThemes = listOf(
        TrainTheme(
            body = Color(0xFF00B4D8),
            side = Color(0xFF0077B6),
            roof = Color(0xFF90E0EF),
            stripe = Color(0xFFFF6B2B),
            nose = Color(0xFFFFF8EB)
        ),
        TrainTheme(
            body = Color(0xFFFF595E),
            side = Color(0xFFC93038),
            roof = Color(0xFFFFB4A2),
            stripe = Color(0xFFFFD13B),
            nose = Color(0xFFFFF8EB)
        ),
        TrainTheme(
            body = Color(0xFF2EC4B6),
            side = Color(0xFF1A8C81),
            roof = Color(0xFFCBF3F0),
            stripe = Color(0xFFFF9F1C),
            nose = Color(0xFFFFFBF2)
        ),
        TrainTheme(
            body = Color(0xFF7B4DFF),
            side = Color(0xFF4F28BA),
            roof = Color(0xFFC8B6FF),
            stripe = Color(0xFF00F5D4),
            nose = Color(0xFFFFFBF2)
        )
    )

    private val calloutTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val calloutStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = android.graphics.Color.argb(235, 14, 23, 46)
    }

    private data class Proj(val x: Float, val y: Float, val scale: Float)

    private class Camera(
        val width: Float,
        val height: Float,
        val camX: Float,
        val camY: Float,
        val camZ: Float,
        val fov: Float,
        val horizonY: Float
    ) {
        fun project(wx: Float, wy: Float, wz: Float): Proj? {
            val rz = wz - camZ
            if (rz <= 0.4f) return null
            val scale = fov / rz
            val sx = width * 0.5f + (wx - camX) * scale
            val sy = horizonY - (wy - camY) * scale
            return Proj(sx, sy, scale)
        }
    }

    private val horizonFogColor = Color(0xFFFFD8A8)

    private fun fogMix(color: Color, z: Float): Color {
        val t = ((z - 42f) / 105f).coerceIn(0f, 0.72f)
        return Color(
            red = color.red + (horizonFogColor.red - color.red) * t,
            green = color.green + (horizonFogColor.green - color.green) * t,
            blue = color.blue + (horizonFogColor.blue - color.blue) * t,
            alpha = color.alpha
        )
    }

    fun DrawScope.render(engine: TrackDashEngine) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return

        val shakeX = if (engine.cameraShake > 0f) sin(engine.worldTime * 68f) * 14f * engine.cameraShake else 0f
        val shakeY = if (engine.cameraShake > 0f) cos(engine.worldTime * 82f) * 10f * engine.cameraShake else 0f

        val horizonY = h * 0.36f + shakeY
        val fov = min(w, h) * 0.92f
        val cam = Camera(
            width = w,
            height = h,
            camX = engine.playerX * 0.62f + shakeX * 0.015f,
            camY = 4.75f + engine.playerY * 0.58f,
            camZ = -8.6f,
            fov = fov,
            horizonY = horizonY
        )

        // 1. Golden-hour sky & distant skyline parallax
        drawSkyAndSun(w, h, horizonY, engine.worldTime)
        drawDistantSkyline(w, horizonY, engine.trackScrollZ)

        // 2. Ground plane, gravel ballast, raised sidewalks & 3 railway tracks
        drawGroundAndTracks(cam, engine.trackScrollZ, w, h, horizonY)

        // 3. Buildings & Props sorted far-to-near
        drawScenery(cam, engine)

        // 4. Gameplay entities sorted far-to-near (obstacles, coins, powerups)
        drawGameplayEntities(cam, engine)

        // 5. Stylized articulated hoverboard runner
        drawPlayer(cam, engine)

        // 6. Particles & speed lines
        drawParticles(cam, engine)
        if (engine.phase == GamePhase.PLAYING && engine.speed > 32f) {
            drawSpeedLines(w, h, engine.worldTime, ((engine.speed - 32f) / 24f).coerceIn(0f, 1f))
        }

        // 7. Floating trick / power-up text callouts
        drawCallouts(cam, engine)

        // 8. Screen flash feedback (shield break / crash)
        if (engine.shieldFlash > 0f) {
            drawRect(
                color = Color(0xFF00D4FF).copy(alpha = engine.shieldFlash * 0.32f),
                size = Size(w, h)
            )
        }
        if (engine.crashFlash > 0f) {
            drawRect(
                color = Color(0xFFFF4040).copy(alpha = engine.crashFlash * 0.42f),
                size = Size(w, h)
            )
        }
    }

    private fun DrawScope.drawSkyAndSun(w: Float, h: Float, horizonY: Float, time: Float) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF1565C0),
                    Color(0xFF38BDF8),
                    Color(0xFFFFC896),
                    Color(0xFFFFE5B8)
                ),
                startY = 0f,
                endY = horizonY + 12f
            ),
            size = Size(w, horizonY + 16f)
        )

        // Radiant sun disc & atmospheric halo
        val sunCenter = Offset(w * 0.5f, horizonY - h * 0.055f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF5CC).copy(alpha = 0.85f),
                    Color(0xFFFFB703).copy(alpha = 0.25f),
                    Color.Transparent
                ),
                center = sunCenter,
                radius = min(w, h) * 0.32f
            ),
            radius = min(w, h) * 0.32f,
            center = sunCenter
        )
        drawCircle(
            color = Color(0xFFFFF7D6),
            radius = min(w, h) * 0.072f,
            center = sunCenter
        )

        // Stylized drifting clouds
        for (i in 0..4) {
            val speed = 6f + i * 2.1f
            val cx = ((i * w * 0.28f + time * speed) % (w + 180f)) - 90f
            val cy = h * (0.09f + (i % 3) * 0.065f)
            val cw = 72f + (i % 3) * 26f
            drawRoundRect(
                color = Color(0xFFFFFAF0).copy(alpha = 0.65f),
                topLeft = Offset(cx, cy),
                size = Size(cw, cw * 0.30f),
                cornerRadius = CornerRadius(cw * 0.2f, cw * 0.2f)
            )
            drawCircle(
                color = Color(0xFFFFFAF0).copy(alpha = 0.72f),
                radius = cw * 0.2f,
                center = Offset(cx + cw * 0.35f, cy + cw * 0.04f)
            )
        }

        // Fill ground backdrop below horizon before drawing track slabs
        drawRect(
            color = Color(0xFF3E4C5E),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY)
        )
    }

    private fun DrawScope.drawDistantSkyline(w: Float, horizonY: Float, scrollZ: Float) {
        val drift = (scrollZ * 0.08f) % 160f
        val skylineColor = Color(0xFF4A6FA5).copy(alpha = 0.55f)
        val count = (w / 42f).toInt() + 4
        for (i in -2..count) {
            val bx = i * 42f - drift * 0.25f
            val bh = 28f + abs(sin(i * 1.9f)) * 78f + abs(cos(i * 0.7f)) * 34f
            drawRect(
                color = skylineColor,
                topLeft = Offset(bx, horizonY - bh),
                size = Size(38f, bh + 4f)
            )
        }
    }

    private fun DrawScope.drawQuad(
        p1: Proj, p2: Proj, p3: Proj, p4: Proj, color: Color
    ) {
        val path = Path().apply {
            moveTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            lineTo(p3.x, p3.y)
            lineTo(p4.x, p4.y)
            close()
        }
        drawPath(path, color)
    }

    private fun DrawScope.drawGroundAndTracks(
        cam: Camera, scrollZ: Float, w: Float, h: Float, horizonY: Float
    ) {
        val nearZ = -4f
        val farZ = 148f
        val roadHalf = 4.9f

        // Base warm gravel bed
        val bl = cam.project(-roadHalf, 0f, nearZ) ?: return
        val br = cam.project(roadHalf, 0f, nearZ) ?: return
        val tr = cam.project(roadHalf, 0f, farZ) ?: return
        val tl = cam.project(-roadHalf, 0f, farZ) ?: return
        drawQuad(bl, br, tr, tl, Color(0xFF4E5B6B))

        // Alternating distance bands for clear motion perception
        val bandSpacing = 6f
        val bandOffset = scrollZ % (bandSpacing * 2f)
        var z = -bandOffset
        while (z < farZ) {
            val z0 = max(nearZ, z)
            val z1 = min(farZ, z + bandSpacing)
            if (z1 > z0 + 0.1f) {
                val a = cam.project(-roadHalf, 0f, z0)
                val b = cam.project(roadHalf, 0f, z0)
                val c = cam.project(roadHalf, 0f, z1)
                val d = cam.project(-roadHalf, 0f, z1)
                if (a != null && b != null && c != null && d != null) {
                    drawQuad(a, b, c, d, fogMix(Color(0xFF5A687A), z0))
                }
            }
            z += bandSpacing * 2f
        }

        // Raised concrete sidewalks flanking the 3 lanes
        val walkWidth = 2.6f
        for (side in intArrayOf(-1, 1)) {
            val innerX = side * roadHalf
            val outerX = side * (roadHalf + walkWidth)
            val s0 = cam.project(innerX, 0.35f, nearZ)
            val s1 = cam.project(outerX, 0.35f, nearZ)
            val s2 = cam.project(outerX, 0.35f, farZ)
            val s3 = cam.project(innerX, 0.35f, farZ)
            if (s0 != null && s1 != null && s2 != null && s3 != null) {
                drawQuad(s0, s1, s2, s3, Color(0xFF9FB0C4))
            }
            // Bright yellow safety edge stripe
            val y0 = cam.project(innerX, 0.36f, nearZ)
            val y1 = cam.project(innerX + side * 0.25f, 0.36f, nearZ)
            val y2 = cam.project(innerX + side * 0.25f, 0.36f, farZ)
            val y3 = cam.project(innerX, 0.36f, farZ)
            if (y0 != null && y1 != null && y2 != null && y3 != null) {
                drawQuad(y0, y1, y2, y3, Color(0xFFFFD13B))
            }
            // Curb vertical face
            val c0 = cam.project(innerX, 0f, nearZ)
            val c1 = cam.project(innerX, 0.35f, nearZ)
            val c2 = cam.project(innerX, 0.35f, farZ)
            val c3 = cam.project(innerX, 0f, farZ)
            if (c0 != null && c1 != null && c2 != null && c3 != null) {
                drawQuad(c0, c1, c2, c3, Color(0xFF6B7B8F))
            }
        }

        // Wooden railway sleepers (ties) for all 3 lanes
        val tieSpacing = 2.6f
        val tieOffset = scrollZ % tieSpacing
        var tz = -tieOffset
        while (tz < 120f) {
            if (tz > -3f) {
                val tieColor = fogMix(Color(0xFF6F4E37), tz)
                for (lane in -1..1) {
                    val cx = lane * TrackDashEngine.LANE_WIDTH
                    val p1 = cam.project(cx - 0.92f, 0.02f, tz)
                    val p2 = cam.project(cx + 0.92f, 0.02f, tz)
                    val p3 = cam.project(cx + 0.92f, 0.02f, tz + 0.42f)
                    val p4 = cam.project(cx - 0.92f, 0.02f, tz + 0.42f)
                    if (p1 != null && p2 != null && p3 != null && p4 != null) {
                        drawQuad(p1, p2, p3, p4, tieColor)
                    }
                }
            }
            tz += tieSpacing
        }

        // Gleaming dual steel rails per lane
        for (lane in -1..1) {
            val cx = lane * TrackDashEngine.LANE_WIDTH
            for (railOff in floatArrayOf(-0.68f, 0.68f)) {
                val rx = cx + railOff
                val r0 = cam.project(rx - 0.07f, 0.06f, nearZ)
                val r1 = cam.project(rx + 0.07f, 0.06f, nearZ)
                val r2 = cam.project(rx + 0.07f, 0.06f, farZ)
                val r3 = cam.project(rx - 0.07f, 0.06f, farZ)
                if (r0 != null && r1 != null && r2 != null && r3 != null) {
                    drawQuad(r0, r1, r2, r3, Color(0xFFDDE7F2))
                }
            }
        }

        // Horizon atmospheric mist blend strip
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(horizonFogColor.copy(alpha = 0.72f), Color.Transparent),
                startY = horizonY - 4f,
                endY = horizonY + h * 0.14f
            ),
            topLeft = Offset(0f, horizonY - 4f),
            size = Size(w, h * 0.15f)
        )
    }

    private fun DrawScope.drawScenery(cam: Camera, engine: TrackDashEngine) {
        val sortedBuildings = engine.buildings.sortedByDescending { it.z }
        for (b in sortedBuildings) {
            if (b.z > 142f || b.z + b.depth < -5f) continue
            drawBuilding(cam, b)
        }
        val sortedProps = engine.props.sortedByDescending { it.z }
        for (p in sortedProps) {
            if (p.z > 130f || p.z < -4f) continue
            when (p.kind) {
                0 -> drawLampPost(cam, p.side, p.z)
                1 -> drawTree(cam, p.side, p.z)
                2 -> drawGantryArch(cam, p.z)
            }
        }
    }

    private fun DrawScope.drawBuilding(cam: Camera, b: SceneryBuilding) {
        val innerX = b.side * 7.6f
        val outerX = innerX + b.side * b.width
        val minX = min(innerX, outerX)
        val maxX = max(innerX, outerX)
        val z0 = max(-4f, b.z)
        val z1 = b.z + b.depth
        if (z1 <= z0) return

        val frontColor = fogMix(b.color, z0)
        val sideColor = fogMix(b.shadeColor, z0)
        val accentColor = fogMix(b.accentColor, z0)

        // Track-facing side wall
        val sb0 = cam.project(innerX, 0.3f, z0)
        val sb1 = cam.project(innerX, 0.3f, z1)
        val st1 = cam.project(innerX, b.height, z1)
        val st0 = cam.project(innerX, b.height, z0)
        if (sb0 != null && sb1 != null && st1 != null && st0 != null) {
            drawQuad(sb0, sb1, st1, st0, sideColor)
        }

        // Front facade wall
        val fb0 = cam.project(minX, 0.3f, z0)
        val fb1 = cam.project(maxX, 0.3f, z0)
        val ft1 = cam.project(maxX, b.height, z0)
        val ft0 = cam.project(minX, b.height, z0)
        if (fb0 != null && fb1 != null && ft1 != null && ft0 != null) {
            drawQuad(fb0, fb1, ft1, ft0, frontColor)

            // Roof trim band
            val rt0 = cam.project(minX, b.height, z0)
            val rt1 = cam.project(maxX, b.height, z0)
            val rt2 = cam.project(maxX, b.height - 0.55f, z0)
            val rt3 = cam.project(minX, b.height - 0.55f, z0)
            if (rt0 != null && rt1 != null && rt2 != null && rt3 != null) {
                drawQuad(rt0, rt1, rt2, rt3, accentColor)
            }

            // Lit windows on closer buildings for performance & crispness
            if (z0 < 95f) {
                val winColor = fogMix(Color(0xFFFFEBA8).copy(alpha = 0.85f), z0)
                val rows = min(b.windowRows, 5)
                val cols = min(b.windowCols, 3)
                for (r in 0 until rows) {
                    val wy = 2.6f + r * ((b.height - 3.6f) / max(1, rows))
                    for (c in 0 until cols) {
                        val t0 = (c + 0.2f) / cols
                        val t1 = (c + 0.78f) / cols
                        val wx0 = minX + (maxX - minX) * t0
                        val wx1 = minX + (maxX - minX) * t1
                        val w0 = cam.project(wx0, wy, z0)
                        val w1 = cam.project(wx1, wy, z0)
                        val w2 = cam.project(wx1, wy + 1.25f, z0)
                        val w3 = cam.project(wx0, wy + 1.25f, z0)
                        if (w0 != null && w1 != null && w2 != null && w3 != null) {
                            drawQuad(w0, w1, w2, w3, winColor)
                        }
                    }
                }
            }

            // Street-level awning
            if (b.hasAwning && z0 < 85f) {
                val ay0 = cam.project(innerX, 3.2f, z0)
                val ay1 = cam.project(innerX - b.side * 1.1f, 2.7f, z0)
                val ay2 = cam.project(innerX - b.side * 1.1f, 2.7f, z1)
                val ay3 = cam.project(innerX, 3.2f, z1)
                if (ay0 != null && ay1 != null && ay2 != null && ay3 != null) {
                    drawQuad(ay0, ay1, ay2, ay3, accentColor)
                }
            }
        }
    }

    private fun DrawScope.drawLampPost(cam: Camera, side: Int, z: Float) {
        val x = side * 5.85f
        val base = cam.project(x, 0.35f, z) ?: return
        val top = cam.project(x, 5.4f, z) ?: return
        val arm = cam.project(x - side * 1.1f, 5.5f, z) ?: return
        val col = fogMix(Color(0xFF283A52), z)
        drawLine(col, Offset(base.x, base.y), Offset(top.x, top.y), strokeWidth = (0.18f * top.scale).coerceAtLeast(1.5f))
        drawLine(col, Offset(top.x, top.y), Offset(arm.x, arm.y), strokeWidth = (0.14f * top.scale).coerceAtLeast(1.2f))
        drawCircle(
            color = fogMix(Color(0xFFFFF3B0), z),
            radius = (0.28f * arm.scale).coerceAtLeast(2f),
            center = Offset(arm.x, arm.y)
        )
    }

    private fun DrawScope.drawTree(cam: Camera, side: Int, z: Float) {
        val x = side * 6.45f
        val base = cam.project(x, 0.35f, z) ?: return
        val mid = cam.project(x, 2.2f, z) ?: return
        val crown = cam.project(x, 3.4f, z) ?: return
        drawLine(
            fogMix(Color(0xFF6B4423), z),
            Offset(base.x, base.y),
            Offset(mid.x, mid.y),
            strokeWidth = (0.34f * mid.scale).coerceAtLeast(2f)
        )
        drawCircle(
            color = fogMix(Color(0xFF2D9C6A), z),
            radius = (1.35f * crown.scale).coerceAtLeast(3f),
            center = Offset(crown.x, crown.y)
        )
        drawCircle(
            color = fogMix(Color(0xFF52C78E), z),
            radius = (0.95f * crown.scale).coerceAtLeast(2f),
            center = Offset(crown.x - 0.3f * crown.scale, crown.y - 0.35f * crown.scale)
        )
    }

    private fun DrawScope.drawGantryArch(cam: Camera, z: Float) {
        val lBase = cam.project(-5.3f, 0.35f, z) ?: return
        val lTop = cam.project(-5.3f, 6.2f, z) ?: return
        val rBase = cam.project(5.3f, 0.35f, z) ?: return
        val rTop = cam.project(5.3f, 6.2f, z) ?: return
        val col = fogMix(Color(0xFF243B55), z)
        val sw = (0.24f * lTop.scale).coerceAtLeast(1.8f)
        drawLine(col, Offset(lBase.x, lBase.y), Offset(lTop.x, lTop.y), strokeWidth = sw)
        drawLine(col, Offset(rBase.x, rBase.y), Offset(rTop.x, rTop.y), strokeWidth = sw)
        drawLine(col, Offset(lTop.x, lTop.y), Offset(rTop.x, rTop.y), strokeWidth = sw * 1.15f)
        // Small glowing signal lights for each lane
        for (lane in -1..1) {
            val sp = cam.project(lane * TrackDashEngine.LANE_WIDTH, 6.0f, z) ?: continue
            drawCircle(
                color = fogMix(Color(0xFF26D07C), z),
                radius = (0.18f * sp.scale).coerceAtLeast(1.5f),
                center = Offset(sp.x, sp.y)
            )
        }
    }

    private sealed class DrawableItem(val sortZ: Float) {
        class ObsItem(val o: Obstacle) : DrawableItem(o.z + o.length * 0.1f)
        class CoinItem(val c: Coin) : DrawableItem(c.z)
        class PowerItem(val p: PowerUp) : DrawableItem(p.z)
    }

    private fun DrawScope.drawGameplayEntities(cam: Camera, engine: TrackDashEngine) {
        val list = ArrayList<DrawableItem>(engine.obstacles.size + engine.coins.size + engine.powerUps.size)
        for (o in engine.obstacles) if (o.z <= 145f && o.z + o.length >= -5f) list.add(DrawableItem.ObsItem(o))
        for (c in engine.coins) if (!c.collected && c.z <= 135f && c.z >= -4f) list.add(DrawableItem.CoinItem(c))
        for (p in engine.powerUps) if (!p.collected && p.z <= 135f && p.z >= -4f) list.add(DrawableItem.PowerItem(p))

        list.sortByDescending { it.sortZ }

        for (item in list) {
            when (item) {
                is DrawableItem.ObsItem -> {
                    when (item.o.type) {
                        ObstacleType.TRAIN_STATIONARY, ObstacleType.TRAIN_MOVING -> drawTrain(cam, item.o, engine.worldTime)
                        ObstacleType.LOW_BARRIER -> drawLowBarrier(cam, item.o)
                        ObstacleType.HIGH_BARRIER -> drawHighBarrier(cam, item.o)
                        ObstacleType.RAMP -> drawRamp(cam, item.o)
                    }
                }
                is DrawableItem.CoinItem -> drawCoin(cam, item.c, engine.worldTime)
                is DrawableItem.PowerItem -> drawPowerUp(cam, item.p, engine.worldTime)
            }
        }
    }

    private fun DrawScope.drawTrain(cam: Camera, o: Obstacle, time: Float) {
        val cx = o.lane * TrackDashEngine.LANE_WIDTH
        val halfW = 1.02f
        val z0 = max(-5.5f, o.z)
        val z1 = o.z + o.length
        if (z1 <= z0) return

        val theme = trainThemes[o.colorIndex % trainThemes.size]
        val bodyCol = fogMix(theme.body, z0)
        val sideCol = fogMix(theme.side, z0)
        val roofCol = fogMix(theme.roof, z0)
        val stripeCol = fogMix(theme.stripe, z0)
        val noseCol = fogMix(theme.nose, z0)

        // Ground shadow
        val sh0 = cam.project(cx - halfW - 0.15f, 0.03f, z0)
        val sh1 = cam.project(cx + halfW + 0.15f, 0.03f, z0)
        val sh2 = cam.project(cx + halfW + 0.15f, 0.03f, z1)
        val sh3 = cam.project(cx - halfW - 0.15f, 0.03f, z1)
        if (sh0 != null && sh1 != null && sh2 != null && sh3 != null) {
            drawQuad(sh0, sh1, sh2, sh3, Color.Black.copy(alpha = 0.28f))
        }

        // Visible inner side wall
        if (cx > cam.camX + 0.15f) {
            val x = cx - halfW
            val p0 = cam.project(x, 0.22f, z0)
            val p1 = cam.project(x, 0.22f, z1)
            val p2 = cam.project(x, o.height, z1)
            val p3 = cam.project(x, o.height, z0)
            if (p0 != null && p1 != null && p2 != null && p3 != null) {
                drawQuad(p0, p1, p2, p3, sideCol)
                // Side stripe
                val st0 = cam.project(x, 1.05f, z0)
                val st1 = cam.project(x, 1.05f, z1)
                val st2 = cam.project(x, 1.38f, z1)
                val st3 = cam.project(x, 1.38f, z0)
                if (st0 != null && st1 != null && st2 != null && st3 != null) {
                    drawQuad(st0, st1, st2, st3, stripeCol)
                }
            }
        } else if (cx < cam.camX - 0.15f) {
            val x = cx + halfW
            val p0 = cam.project(x, 0.22f, z0)
            val p1 = cam.project(x, 0.22f, z1)
            val p2 = cam.project(x, o.height, z1)
            val p3 = cam.project(x, o.height, z0)
            if (p0 != null && p1 != null && p2 != null && p3 != null) {
                drawQuad(p0, p1, p2, p3, sideCol)
                val st0 = cam.project(x, 1.05f, z0)
                val st1 = cam.project(x, 1.05f, z1)
                val st2 = cam.project(x, 1.38f, z1)
                val st3 = cam.project(x, 1.38f, z0)
                if (st0 != null && st1 != null && st2 != null && st3 != null) {
                    drawQuad(st0, st1, st2, st3, stripeCol)
                }
            }
        }

        // Roof top surface (player can run/land on it!)
        val r0 = cam.project(cx - halfW, o.height, z0)
        val r1 = cam.project(cx + halfW, o.height, z0)
        val r2 = cam.project(cx + halfW, o.height, z1)
        val r3 = cam.project(cx - halfW, o.height, z1)
        if (r0 != null && r1 != null && r2 != null && r3 != null) {
            drawQuad(r0, r1, r2, r3, roofCol)
            // Center roof rail detail
            val m0 = cam.project(cx - 0.28f, o.height + 0.02f, z0)
            val m1 = cam.project(cx + 0.28f, o.height + 0.02f, z0)
            val m2 = cam.project(cx + 0.28f, o.height + 0.02f, z1)
            val m3 = cam.project(cx - 0.28f, o.height + 0.02f, z1)
            if (m0 != null && m1 != null && m2 != null && m3 != null) {
                drawQuad(m0, m1, m2, m3, bodyCol)
            }
        }

        // Front nose face (only if visible ahead of camera)
        if (o.z > -4.8f) {
            val f0 = cam.project(cx - halfW, 0.2f, z0)
            val f1 = cam.project(cx + halfW, 0.2f, z0)
            val f2 = cam.project(cx + halfW, o.height, z0)
            val f3 = cam.project(cx - halfW, o.height, z0)
            if (f0 != null && f1 != null && f2 != null && f3 != null) {
                drawQuad(f0, f1, f2, f3, bodyCol)

                // Lower cream bumper panel
                val b0 = cam.project(cx - halfW, 0.2f, z0)
                val b1 = cam.project(cx + halfW, 0.2f, z0)
                val b2 = cam.project(cx + halfW, 1.05f, z0)
                val b3 = cam.project(cx - halfW, 1.05f, z0)
                if (b0 != null && b1 != null && b2 != null && b3 != null) {
                    drawQuad(b0, b1, b2, b3, noseCol)
                }

                // Accent hazard stripe across front
                val fs0 = cam.project(cx - halfW, 1.05f, z0)
                val fs1 = cam.project(cx + halfW, 1.05f, z0)
                val fs2 = cam.project(cx + halfW, 1.38f, z0)
                val fs3 = cam.project(cx - halfW, 1.38f, z0)
                if (fs0 != null && fs1 != null && fs2 != null && fs3 != null) {
                    drawQuad(fs0, fs1, fs2, fs3, stripeCol)
                }

                // Panoramic dark glass windshield
                val w0 = cam.project(cx - halfW * 0.8f, 1.56f, z0)
                val w1 = cam.project(cx + halfW * 0.8f, 1.56f, z0)
                val w2 = cam.project(cx + halfW * 0.72f, 2.52f, z0)
                val w3 = cam.project(cx - halfW * 0.72f, 2.52f, z0)
                if (w0 != null && w1 != null && w2 != null && w3 != null) {
                    drawQuad(w0, w1, w2, w3, fogMix(Color(0xFF152A47), z0))
                }

                // Dual headlights (bright pulsing gold-white for incoming moving trains!)
                val isMoving = o.type == ObstacleType.TRAIN_MOVING
                val pulse = if (isMoving) 0.78f + 0.22f * sin(time * 16f) else 1f
                val lightColor = if (isMoving) Color(0xFFFFF3B0) else Color(0xFFFFE6A7)
                for (lx in floatArrayOf(-0.6f, 0.6f)) {
                    val lp = cam.project(cx + lx, 0.68f, z0) ?: continue
                    val rad = (0.22f * lp.scale).coerceAtLeast(2.2f)
                    if (isMoving) {
                        drawCircle(
                            color = Color(0xFFFF9F1C).copy(alpha = 0.42f * pulse),
                            radius = rad * 2.7f,
                            center = Offset(lp.x, lp.y)
                        )
                    }
                    drawCircle(color = lightColor, radius = rad, center = Offset(lp.x, lp.y))
                }

                // Moving express badge on top forehead
                if (isMoving) {
                    val led = cam.project(cx, 2.72f, z0)
                    if (led != null) {
                        val lw = 0.9f * led.scale
                        val lh = 0.2f * led.scale
                        drawRect(
                            color = if (sin(time * 12f) > 0f) Color(0xFFFF4040) else Color(0xFFFFD13B),
                            topLeft = Offset(led.x - lw * 0.5f, led.y - lh * 0.5f),
                            size = Size(lw, lh)
                        )
                    }
                }
            }
        }
    }

    private fun DrawScope.drawLowBarrier(cam: Camera, o: Obstacle) {
        val cx = o.lane * TrackDashEngine.LANE_WIDTH
        val z = o.z
        if (z < -3.5f) return

        val pBL = cam.project(cx - 0.95f, 0f, z) ?: return
        val pBR = cam.project(cx + 0.95f, 0f, z) ?: return
        val pTL = cam.project(cx - 0.95f, o.height, z) ?: return
        val pTR = cam.project(cx + 0.95f, o.height, z) ?: return

        val legCol = fogMix(Color(0xFF23324D), z)
        val sw = (0.16f * pTL.scale).coerceAtLeast(2f)
        drawLine(legCol, Offset(pBL.x, pBL.y), Offset(pTL.x, pTL.y), strokeWidth = sw)
        drawLine(legCol, Offset(pBR.x, pBR.y), Offset(pTR.x, pTR.y), strokeWidth = sw)

        // Bright orange-and-white striped jump hurdle board
        val b0 = cam.project(cx - 1.02f, 0.52f, z) ?: return
        val b1 = cam.project(cx + 1.02f, 0.52f, z) ?: return
        val b2 = cam.project(cx + 1.02f, o.height, z) ?: return
        val b3 = cam.project(cx - 1.02f, o.height, z) ?: return
        drawQuad(b0, b1, b2, b3, fogMix(Color(0xFFFF5938), z))

        // Crisp white chevron stripes indicating JUMP OVER
        for (i in -1..1) {
            val sx = cx + i * 0.62f
            val s0 = cam.project(sx - 0.16f, 0.52f, z)
            val s1 = cam.project(sx + 0.04f, 0.52f, z)
            val s2 = cam.project(sx + 0.24f, o.height, z)
            val s3 = cam.project(sx + 0.04f, o.height, z)
            if (s0 != null && s1 != null && s2 != null && s3 != null) {
                drawQuad(s0, s1, s2, s3, fogMix(Color(0xFFFFFBF2), z))
            }
        }
    }

    private fun DrawScope.drawHighBarrier(cam: Camera, o: Obstacle) {
        val cx = o.lane * TrackDashEngine.LANE_WIDTH
        val z = o.z
        if (z < -3.5f) return

        val clearY = TrackDashEngine.HIGH_BARRIER_CLEAR_HEIGHT
        val topY = clearY + 1.45f
        val legCol = fogMix(Color(0xFF1E2F4D), z)

        // Vertical side support posts reaching down to track
        for (sx in floatArrayOf(-1.05f, 1.05f)) {
            val pb = cam.project(cx + sx, 0f, z) ?: continue
            val pt = cam.project(cx + sx, topY, z) ?: continue
            drawLine(legCol, Offset(pb.x, pb.y), Offset(pt.x, pt.y), strokeWidth = (0.18f * pt.scale).coerceAtLeast(2f))
        }

        // Overhead cyan/navy billboard barrier clearly open underneath for sliding!
        val b0 = cam.project(cx - 1.12f, clearY, z) ?: return
        val b1 = cam.project(cx + 1.12f, clearY, z) ?: return
        val b2 = cam.project(cx + 1.12f, topY, z) ?: return
        val b3 = cam.project(cx - 1.12f, topY, z) ?: return
        drawQuad(b0, b1, b2, b3, fogMix(Color(0xFF00B4D8), z))

        // Inner hazard stripe at bottom edge
        val h0 = cam.project(cx - 1.12f, clearY, z)
        val h1 = cam.project(cx + 1.12f, clearY, z)
        val h2 = cam.project(cx + 1.12f, clearY + 0.34f, z)
        val h3 = cam.project(cx - 1.12f, clearY + 0.34f, z)
        if (h0 != null && h1 != null && h2 != null && h3 != null) {
            drawQuad(h0, h1, h2, h3, fogMix(Color(0xFFFFD13B), z))
        }

        // Downward chevron arrow on the board indicating SLIDE UNDER
        val al = cam.project(cx - 0.35f, clearY + 1.08f, z)
        val ar = cam.project(cx + 0.35f, clearY + 1.08f, z)
        val ab = cam.project(cx, clearY + 0.56f, z)
        if (al != null && ar != null && ab != null) {
            val path = Path().apply {
                moveTo(al.x, al.y)
                lineTo(ab.x, ab.y)
                lineTo(ar.x, ar.y)
            }
            drawPath(
                path,
                color = fogMix(Color(0xFFFFFBF2), z),
                style = Stroke(width = (0.14f * ab.scale).coerceAtLeast(2f), cap = StrokeCap.Round)
            )
        }
    }

    private fun DrawScope.drawRamp(cam: Camera, o: Obstacle) {
        val cx = o.lane * TrackDashEngine.LANE_WIDTH
        val halfW = 0.98f
        val z0 = max(-4.5f, o.z)
        val z1 = o.z + o.length
        if (z1 <= z0) return

        val y0 = ((-min(0f, o.z)) / o.length).coerceIn(0f, 1f) * o.height
        val s0 = cam.project(cx - halfW, y0, z0) ?: return
        val s1 = cam.project(cx + halfW, y0, z0) ?: return
        val s2 = cam.project(cx + halfW, o.height, z1) ?: return
        val s3 = cam.project(cx - halfW, o.height, z1) ?: return
        drawQuad(s0, s1, s2, s3, fogMix(Color(0xFFFFB703), z0))

        // Side skirt
        val sideX = if (cx > cam.camX) cx - halfW else cx + halfW
        val k0 = cam.project(sideX, 0f, z0)
        val k1 = cam.project(sideX, y0, z0)
        val k2 = cam.project(sideX, o.height, z1)
        val k3 = cam.project(sideX, 0f, z1)
        if (k0 != null && k1 != null && k2 != null && k3 != null) {
            drawQuad(k0, k1, k2, k3, fogMix(Color(0xFFCF7606), z0))
        }

        // Animated glowing boost chevrons on ramp deck
        for (i in 1..3) {
            val f = i * 0.25f
            val cz = o.z + o.length * f
            if (cz < -3.5f) continue
            val cy = o.height * f + 0.04f
            val cl = cam.project(cx - 0.55f, cy, cz)
            val cr = cam.project(cx + 0.55f, cy, cz)
            val ct = cam.project(cx, cy + 0.28f, cz + 0.9f)
            if (cl != null && cr != null && ct != null) {
                val chev = Path().apply {
                    moveTo(cl.x, cl.y)
                    lineTo(ct.x, ct.y)
                    lineTo(cr.x, cr.y)
                }
                drawPath(
                    chev,
                    color = fogMix(Color(0xFFFFFBF2), cz),
                    style = Stroke(width = (0.12f * ct.scale).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                )
            }
        }
    }

    private fun DrawScope.drawCoin(cam: Camera, c: Coin, time: Float) {
        val bob = sin(time * 5.2f + c.spinOffset) * 0.14f
        val p = cam.project(c.x, c.y + bob, c.z) ?: return
        val r = (0.42f * p.scale).coerceAtLeast(2.2f)
        val spinW = (abs(cos(time * 4.5f + c.spinOffset)) * 0.72f + 0.28f) * r

        // Subtle ground shadow when close
        if (c.z < 55f) {
            val g = cam.project(c.x, 0.04f, c.z)
            if (g != null && c.y < 2.2f) {
                drawOval(
                    color = Color.Black.copy(alpha = 0.22f),
                    topLeft = Offset(g.x - r * 0.7f, g.y - r * 0.2f),
                    size = Size(r * 1.4f, r * 0.4f)
                )
            }
        }

        // Glow halo
        drawCircle(
            color = Color(0xFFFFD13B).copy(alpha = 0.28f),
            radius = r * 1.45f,
            center = Offset(p.x, p.y)
        )
        // Outer coin rim
        drawOval(
            color = Color(0xFFE88D14),
            topLeft = Offset(p.x - spinW, p.y - r),
            size = Size(spinW * 2f, r * 2f)
        )
        // Inner bright gold face
        drawOval(
            color = Color(0xFFFFE04D),
            topLeft = Offset(p.x - spinW * 0.78f, p.y - r * 0.78f),
            size = Size(spinW * 1.56f, r * 1.56f)
        )
        // Shine glint
        drawCircle(
            color = Color.White.copy(alpha = 0.75f),
            radius = r * 0.22f,
            center = Offset(p.x - spinW * 0.24f, p.y - r * 0.34f)
        )
    }

    private fun DrawScope.drawPowerUp(cam: Camera, p: PowerUp, time: Float) {
        val bob = sin(time * 4.5f + p.id) * 0.22f
        val pos = cam.project(p.lane * TrackDashEngine.LANE_WIDTH, p.y + bob, p.z) ?: return
        val r = (0.62f * pos.scale).coerceAtLeast(4f)
        val col = p.type.color

        // Orbiting halo ring
        drawCircle(
            color = col.copy(alpha = 0.26f),
            radius = r * 1.9f,
            center = Offset(pos.x, pos.y)
        )
        drawCircle(
            color = p.type.glowColor,
            radius = r * 1.35f,
            center = Offset(pos.x, pos.y),
            style = Stroke(width = (r * 0.18f).coerceAtLeast(1.5f))
        )
        // Solid floating badge core
        drawCircle(
            color = col,
            radius = r,
            center = Offset(pos.x, pos.y)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = r * 0.42f,
            center = Offset(pos.x, pos.y)
        )
    }

    private fun DrawScope.drawPlayer(cam: Camera, engine: TrackDashEngine) {
        if (engine.invulnTimer > 0f && ((engine.worldTime * 16f).toInt() % 2 == 0)) {
            // Brief invulnerability blink after shield break
            return
        }

        val outfit = engine.currentOutfit
        val board = engine.currentBoard
        val px = engine.playerX
        val py = engine.playerY
        val isSliding = engine.isSliding

        val shadowY = engine.groundY + 0.04f
        val sh = cam.project(px, shadowY, 0f)
        if (sh != null) {
            val shrink = (1f - (py - engine.groundY) * 0.14f).coerceIn(0.35f, 1f)
            val sw = 0.95f * sh.scale * shrink
            drawOval(
                color = Color.Black.copy(alpha = 0.36f * shrink),
                topLeft = Offset(sh.x - sw, sh.y - sw * 0.28f),
                size = Size(sw * 2f, sw * 0.56f)
            )
        }

        val base = cam.project(px, py + 0.18f, 0f) ?: return
        val s = base.scale

        withTransform({
            rotate(degrees = engine.leanAngle * 28f, pivot = Offset(base.x, base.y))
        }) {
            // ── Hoverboard under feet ──
            val hoverBob = sin(engine.worldTime * 10f) * 0.04f * s
            val boardW = 0.92f * s
            val boardH = 0.20f * s
            val boardY = base.y + hoverBob

            // Board underglow thruster
            drawOval(
                color = board.glow.copy(alpha = 0.55f),
                topLeft = Offset(base.x - boardW * 0.62f, boardY + boardH * 0.2f),
                size = Size(boardW * 1.24f, boardH * 1.2f)
            )
            // Deck edge
            drawRoundRect(
                color = board.deckEdge,
                topLeft = Offset(base.x - boardW * 0.5f, boardY - boardH * 0.2f),
                size = Size(boardW, boardH),
                cornerRadius = CornerRadius(boardH * 0.6f, boardH * 0.6f)
            )
            // Deck top + accent stripe
            drawRoundRect(
                color = board.deckTop,
                topLeft = Offset(base.x - boardW * 0.46f, boardY - boardH * 0.42f),
                size = Size(boardW * 0.92f, boardH * 0.72f),
                cornerRadius = CornerRadius(boardH * 0.5f, boardH * 0.5f)
            )
            drawRect(
                color = board.railStripe,
                topLeft = Offset(base.x - boardW * 0.1f, boardY - boardH * 0.42f),
                size = Size(boardW * 0.2f, boardH * 0.7f)
            )

            // ── Runner Body ──
            val stanceScaleY = if (isSliding) 0.54f else 1.0f
            val runSwing = sin(engine.runPhase * 1.5f) * (if (engine.isGrounded && !isSliding) 0.12f * s else 0.04f * s)
            val bodyBottom = boardY - boardH * 0.35f
            val legH = 0.56f * s * stanceScaleY
            val torsoH = 0.68f * s * stanceScaleY
            val torsoW = 0.58f * s

            // Shoes & Legs
            drawRoundRect(
                color = outfit.shoe,
                topLeft = Offset(base.x - torsoW * 0.48f, bodyBottom - 0.14f * s + runSwing * 0.3f),
                size = Size(torsoW * 0.4f, 0.18f * s),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = outfit.shoe,
                topLeft = Offset(base.x + torsoW * 0.08f, bodyBottom - 0.14f * s - runSwing * 0.3f),
                size = Size(torsoW * 0.4f, 0.18f * s),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = outfit.pants,
                topLeft = Offset(base.x - torsoW * 0.44f, bodyBottom - legH + runSwing * 0.15f),
                size = Size(torsoW * 0.36f, legH),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawRoundRect(
                color = outfit.pants,
                topLeft = Offset(base.x + torsoW * 0.08f, bodyBottom - legH - runSwing * 0.15f),
                size = Size(torsoW * 0.36f, legH),
                cornerRadius = CornerRadius(8f, 8f)
            )

            // Arms swinging outward dynamically
            val torsoTop = bodyBottom - legH - torsoH + 0.06f * s
            drawRoundRect(
                color = outfit.jacketShade,
                topLeft = Offset(base.x - torsoW * 0.72f, torsoTop + 0.08f * s - runSwing * 0.4f),
                size = Size(torsoW * 0.28f, torsoH * 0.78f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = outfit.jacketShade,
                topLeft = Offset(base.x + torsoW * 0.44f, torsoTop + 0.08f * s + runSwing * 0.4f),
                size = Size(torsoW * 0.28f, torsoH * 0.78f),
                cornerRadius = CornerRadius(10f, 10f)
            )

            // Jacket Torso (seen from rear 3/4 view) + Backpack + Accent Stripe
            drawRoundRect(
                color = outfit.jacket,
                topLeft = Offset(base.x - torsoW * 0.5f, torsoTop),
                size = Size(torsoW, torsoH),
                cornerRadius = CornerRadius(12f, 12f)
            )
            // Stylish backpack
            drawRoundRect(
                color = outfit.jacketShade,
                topLeft = Offset(base.x - torsoW * 0.34f, torsoTop + torsoH * 0.12f),
                size = Size(torsoW * 0.68f, torsoH * 0.66f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = outfit.accent,
                topLeft = Offset(base.x - torsoW * 0.26f, torsoTop + torsoH * 0.34f),
                size = Size(torsoW * 0.52f, torsoH * 0.16f),
                cornerRadius = CornerRadius(4f, 4f)
            )

            // Head & Backward Cap
            val headR = 0.28f * s * (if (isSliding) 0.92f else 1f)
            val headCenterY = torsoTop - headR * 0.78f
            drawCircle(
                color = outfit.skin,
                radius = headR,
                center = Offset(base.x, headCenterY)
            )
            // Cap dome
            drawArc(
                color = outfit.cap,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(base.x - headR * 1.04f, headCenterY - headR * 1.04f),
                size = Size(headR * 2.08f, headR * 1.9f)
            )
            // Cap brim pointing backwards
            drawRoundRect(
                color = outfit.cap,
                topLeft = Offset(base.x - headR * 0.7f, headCenterY - headR * 0.12f),
                size = Size(headR * 1.4f, headR * 0.34f),
                cornerRadius = CornerRadius(6f, 6f)
            )

            // Active Power-Up Auras!
            if (engine.shieldTimer > 0f) {
                val auraR = 1.12f * s
                val pulse = 0.85f + 0.15f * sin(engine.worldTime * 8f)
                drawCircle(
                    color = Color(0xFF00D4FF).copy(alpha = 0.22f * pulse),
                    radius = auraR,
                    center = Offset(base.x, (torsoTop + bodyBottom) * 0.5f)
                )
                drawCircle(
                    color = Color(0xFF7BF1FF).copy(alpha = 0.85f),
                    radius = auraR,
                    center = Offset(base.x, (torsoTop + bodyBottom) * 0.5f),
                    style = Stroke(width = (0.07f * s).coerceAtLeast(2.5f))
                )
            }
            if (engine.magnetTimer > 0f) {
                val mPulse = (engine.worldTime * 2.2f) % 1f
                drawCircle(
                    color = Color(0xFFFF4D8D).copy(alpha = (1f - mPulse) * 0.55f),
                    radius = (0.65f + mPulse * 1.1f) * s,
                    center = Offset(base.x, (torsoTop + bodyBottom) * 0.5f),
                    style = Stroke(width = 3f)
                )
            }
            if (engine.multiplierTimer > 0f) {
                drawCircle(
                    color = Color(0xFFFFD13B).copy(alpha = 0.24f),
                    radius = 0.96f * s,
                    center = Offset(base.x, (torsoTop + bodyBottom) * 0.5f)
                )
            }
        }
    }

    private fun DrawScope.drawParticles(cam: Camera, engine: TrackDashEngine) {
        for (p in engine.particles) {
            val proj = cam.project(p.x, p.y, p.z) ?: continue
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val rad = (p.size * proj.scale * (0.4f + 0.6f * alpha)).coerceAtLeast(2f)
            drawCircle(
                color = p.color.copy(alpha = alpha),
                radius = rad,
                center = Offset(proj.x, proj.y)
            )
        }
    }

    private fun DrawScope.drawSpeedLines(w: Float, h: Float, time: Float, intensity: Float) {
        val count = 10
        val lineColor = Color.White.copy(alpha = 0.22f * intensity)
        for (i in 0 until count) {
            val angle = (i * (2f * PI.toFloat() / count)) + sin(time * 3f + i) * 0.1f
            val r0 = min(w, h) * (0.36f + ((time * 3.5f + i * 0.37f) % 0.25f))
            val r1 = r0 + 80f * intensity + 30f
            val cx = w * 0.5f
            val cy = h * 0.42f
            drawLine(
                color = lineColor,
                start = Offset(cx + cos(angle) * r0, cy + sin(angle) * r0),
                end = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    }

    private fun DrawScope.drawCallouts(cam: Camera, engine: TrackDashEngine) {
        val canvas = drawContext.canvas.nativeCanvas
        for (c in engine.callouts) {
            val p = cam.project(c.x, c.y, c.z) ?: continue
            val progress = 1f - (c.life / c.maxLife).coerceIn(0f, 1f)
            val alpha = ((1f - progress * progress) * 255f).toInt().coerceIn(0, 255)
            val popScale = if (progress < 0.18f) 0.72f + (progress / 0.18f) * 0.48f else 1.15f - progress * 0.12f

            val titleSize = (if (c.isTrick) 54f else 42f) * popScale
            calloutTitlePaint.textSize = titleSize
            calloutStrokePaint.textSize = titleSize
            calloutStrokePaint.strokeWidth = titleSize * 0.22f
            calloutStrokePaint.alpha = alpha
            calloutTitlePaint.color = c.color.toArgb()
            calloutTitlePaint.alpha = alpha

            canvas.drawText(c.text, p.x, p.y, calloutStrokePaint)
            canvas.drawText(c.text, p.x, p.y, calloutTitlePaint)

            if (c.subText.isNotEmpty()) {
                val subSize = 30f * popScale
                calloutTitlePaint.textSize = subSize
                calloutStrokePaint.textSize = subSize
                calloutStrokePaint.strokeWidth = subSize * 0.22f
                calloutStrokePaint.alpha = alpha
                calloutTitlePaint.color = Color(0xFFFFFBF2).toArgb()
                calloutTitlePaint.alpha = alpha

                canvas.drawText(c.subText, p.x, p.y + subSize * 1.12f, calloutStrokePaint)
                canvas.drawText(c.subText, p.x, p.y + subSize * 1.12f, calloutTitlePaint)
            }
        }
    }
}
