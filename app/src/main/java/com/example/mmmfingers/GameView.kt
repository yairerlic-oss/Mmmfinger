package com.example.mmmfingers

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Canvas implementation of the original MMM Fingers preview.
 * The Android view owns only gameplay rendering/input; score persistence and
 * the online leaderboard remain in MainActivity/ApiClient.
 */
class GameView(
    context: Context,
    private val done: (Int, Int) -> Unit
) : View(context) {

    private enum class State { READY, PLAYING, FINISHED }

    private data class Alien(
        var x: Float,
        var y: Float,
        val radius: Float,
        var angle: Float,
        val spin: Float,
        var speed: Float
    )

    private val density = resources.displayMetrics.density
    private fun dp(value: Float) = value * density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val aliens = mutableListOf<Alien>()
    private val random = Random(System.nanoTime())
    private var state = State.READY
    private var playerX = 0f
    private var playerY = 0f
    private var startedAt = 0L
    private var lastFrameAt = 0L
    private var lastSpawnAt = 0L
    private var score = 0
    private var elapsedSeconds = 0
    private var bestScore = 0
    private var callbackSent = false
    private var touchActive = false
    private var backgroundShader: Shader? = null
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x183D6A91
        strokeWidth = dp(0.7f)
    }

    init {
        isFocusable = true
        bestScore = context.getSharedPreferences("mmm_fingers", Context.MODE_PRIVATE)
            .getInt("best_score", 0)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        playerX = w / 2f
        playerY = h / 2f
        val radius = max(w, h) * 0.78f
        backgroundShader = RadialGradient(
            w * 0.5f, h * 0.46f, radius,
            intArrayOf(0xFF202E49.toInt(), 0xFF111B30.toInt(), 0xFF090E19.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawArena(canvas)

        when (state) {
            State.READY -> {
                drawHud(canvas)
                drawPlayer(canvas, playerX, playerY, System.currentTimeMillis() / 1000f)
                drawOverlay(
                    canvas,
                    "MMM FINGERS",
                    "Hold your finger down",
                    "Move around to dodge the aliens",
                    "TOUCH TO START"
                )
            }
            State.PLAYING -> {
                val now = System.currentTimeMillis()
                val dt = if (lastFrameAt == 0L) 0f
                    else ((now - lastFrameAt).coerceAtMost(50L) / 1000f)
                lastFrameAt = now
                elapsedSeconds = ((now - startedAt) / 1000L).toInt()
                score = elapsedSeconds * 10
                updateAliens(dt, now)
                drawAliens(canvas)
                drawPlayer(canvas, playerX, playerY, now / 1000f)
                drawHud(canvas)
                if (state == State.PLAYING) postInvalidateDelayed(16)
            }
            State.FINISHED -> {
                drawAliens(canvas)
                drawPlayer(canvas, playerX, playerY, System.currentTimeMillis() / 1000f)
                drawHud(canvas)
                drawOverlay(
                    canvas,
                    "GAME OVER",
                    "Score  $score",
                    "Best  $bestScore",
                    " "
                )
            }
        }
    }

    private fun drawArena(canvas: Canvas) {
        canvas.drawColor(0xFF090E19.toInt())
        paint.shader = backgroundShader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        val spacing = dp(34f)
        var x = 0f
        while (x <= width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += spacing
        }
        var y = 0f
        while (y <= height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += spacing
        }

        // Soft vignette around the playfield.
        paint.shader = RadialGradient(
            width / 2f, height / 2f, max(width, height) * 0.76f,
            intArrayOf(0x00000000, 0x55000000.toInt()),
            floatArrayOf(0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }

    private fun updateAliens(dt: Float, now: Long) {
        val interval = max(380f, 1150f - score * 3.33f)
        if (now - lastSpawnAt >= interval.toLong()) {
            spawnAlien()
            lastSpawnAt = now
        }

        val iterator = aliens.iterator()
        while (iterator.hasNext()) {
            val alien = iterator.next()
            val dx = playerX - alien.x
            val dy = playerY - alien.y
            val distance = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            // Aliens continuously home toward the player, like the first preview.
            val targetAngle = atan2(dy, dx)
            val steer = 1f - kotlin.math.exp(-2.8f * dt)
            var delta = normalizeAngle(targetAngle - alien.angle)
            alien.angle += delta * steer
            alien.x += cos(alien.angle) * alien.speed * dt
            alien.y += sin(alien.angle) * alien.speed * dt
            alien.angle += alien.spin * dt
            alien.speed = dp(65f + score * 0.35f).coerceAtMost(dp(230f))

            val hitRadius = alien.radius + dp(9f)
            val hitX = alien.x - playerX
            val hitY = alien.y - playerY
            if (hitX * hitX + hitY * hitY < hitRadius * hitRadius) {
                finish()
                return
            }

            if (alien.x < -alien.radius * 2 || alien.x > width + alien.radius * 2 ||
                alien.y < -alien.radius * 2 || alien.y > height + alien.radius * 2
            ) iterator.remove()
        }
    }

    private fun spawnAlien() {
        val edge = random.nextInt(4)
        val r = dp(random.nextInt(13, 19).toFloat())
        val margin = r * 1.8f
        val x: Float
        val y: Float
        when (edge) {
            0 -> { x = random.nextFloat() * width; y = -margin }
            1 -> { x = width + margin; y = random.nextFloat() * height }
            2 -> { x = random.nextFloat() * width; y = height + margin }
            else -> { x = -margin; y = random.nextFloat() * height }
        }
        val angle = atan2(playerY - y, playerX - x)
        aliens.add(
            Alien(
                x, y, r, angle,
                (random.nextFloat() - 0.5f) * 1.1f,
                dp(65f + score * 0.35f).coerceAtMost(dp(230f))
            )
        )
    }

    private fun normalizeAngle(value: Float): Float {
        var a = value
        while (a > PI.toFloat()) a -= (2f * PI).toFloat()
        while (a < -PI.toFloat()) a += (2f * PI).toFloat()
        return a
    }

    private fun drawAliens(canvas: Canvas) {
        aliens.forEach { alien ->
            canvas.save()
            canvas.rotate(alien.angle * 180f / PI.toFloat(), alien.x, alien.y)
            val r = alien.radius

            // Red outer glow.
            paint.color = 0x44FF3158
            paint.setShadowLayer(dp(12f), 0f, 0f, 0xFFFF3158.toInt())
            canvas.drawCircle(alien.x, alien.y, r * 1.28f, paint)
            paint.clearShadowLayer()

            // Eight-point spiked body.
            val path = Path()
            for (i in 0 until 16) {
                val a = (i * PI / 8.0).toFloat() - PI.toFloat() / 2f
                val radius = if (i % 2 == 0) r * 1.18f else r * 0.82f
                val px = alien.x + cos(a) * radius
                val py = alien.y + sin(a) * radius
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            paint.color = 0xFFFF3858.toInt()
            paint.style = Paint.Style.FILL
            canvas.drawPath(path, paint)

            paint.color = 0xFFFF7180.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1.2f)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL

            // Face and bright eyes.
            paint.color = 0xFF8D1838.toInt()
            canvas.drawCircle(alien.x, alien.y, r * 0.68f, paint)
            paint.color = 0xFFFFE8E8.toInt()
            canvas.drawCircle(alien.x - r * 0.25f, alien.y - r * 0.12f, r * 0.13f, paint)
            canvas.drawCircle(alien.x + r * 0.25f, alien.y - r * 0.12f, r * 0.13f, paint)
            paint.color = 0xFF210D1A.toInt()
            canvas.drawCircle(alien.x - r * 0.22f, alien.y - r * 0.1f, r * 0.055f, paint)
            canvas.drawCircle(alien.x + r * 0.28f, alien.y - r * 0.1f, r * 0.055f, paint)
            canvas.restore()
        }
    }

    private fun drawPlayer(canvas: Canvas, x: Float, y: Float, time: Float) {
        val pulse = 1f + 0.08f * sin(time * 4.2f)
        val radius = dp(9f) * pulse

        paint.color = 0x2237F5E5
        canvas.drawCircle(x, y, radius * 3.3f, paint)
        paint.color = 0x5537F5E5
        canvas.drawCircle(x, y, radius * 2.2f, paint)
        paint.color = 0xFF20E6D2.toInt()
        paint.setShadowLayer(dp(16f), 0f, 0f, 0xFF20E6D2.toInt())
        canvas.drawCircle(x, y, radius, paint)
        paint.clearShadowLayer()
        paint.color = 0xFFE6FFFC.toInt()
        canvas.drawCircle(x - radius * 0.22f, y - radius * 0.25f, radius * 0.27f, paint)

        paint.color = 0x7737F5E5
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1f)
        canvas.drawCircle(x, y, radius * 1.75f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawHud(canvas: Canvas) {
        paint.color = 0xFFEAF4FF.toInt()
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = dp(22f)
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        canvas.drawText("MMM FINGERS", dp(20f), dp(38f), paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = dp(26f)
        paint.color = 0xFF35E9D7.toInt()
        canvas.drawText(score.toString(), width - dp(20f), dp(39f), paint)
        paint.textSize = dp(10f)
        paint.color = 0xFF91A8C5.toInt()
        canvas.drawText("SCORE", width - dp(21f), dp(54f), paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawOverlay(
        canvas: Canvas,
        title: String,
        line1: String,
        line2: String,
        action: String
    ) {
        paint.color = 0x99070D18.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        val centerX = width / 2f
        val centerY = height * 0.48f
        paint.color = 0xEE101D32.toInt()
        canvas.drawRoundRect(
            RectF(dp(24f), centerY - dp(112f), width - dp(24f), centerY + dp(112f)),
            dp(22f), dp(22f), paint
        )
        paint.color = 0xFF2B4964.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1f)
        canvas.drawRoundRect(
            RectF(dp(24f), centerY - dp(112f), width - dp(24f), centerY + dp(112f)),
            dp(22f), dp(22f), paint
        )
        paint.style = Paint.Style.FILL

        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)
        paint.textSize = dp(27f)
        paint.color = 0xFF35E9D7.toInt()
        canvas.drawText(title, centerX, centerY - dp(48f), paint)

        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        paint.textSize = dp(15f)
        paint.color = 0xFFEAF4FF.toInt()
        canvas.drawText(line1, centerX, centerY - dp(9f), paint)
        paint.textSize = dp(13f)
        paint.color = 0xFF9DB1CA.toInt()
        canvas.drawText(line2, centerX, centerY + dp(19f), paint)

        if (action.isNotBlank()) {
            paint.color = 0xFF173F4B.toInt()
            canvas.drawRoundRect(
                RectF(dp(48f), centerY + dp(45f), width - dp(48f), centerY + dp(87f)),
                dp(12f), dp(12f), paint
            )
            paint.textSize = dp(13f)
            paint.typeface = android.graphics.Typeface.create("sans-serif-bold", android.graphics.Typeface.NORMAL)
            paint.color = 0xFF5CFFF0.toInt()
            canvas.drawText(action, centerX, centerY + dp(71f), paint)
        }
        paint.textAlign = Paint.Align.LEFT
    }

    private fun startGame(x: Float, y: Float) {
        playerX = x.coerceIn(dp(14f), width - dp(14f))
        playerY = y.coerceIn(dp(70f), height - dp(14f))
        aliens.clear()
        score = 0
        elapsedSeconds = 0
        startedAt = System.currentTimeMillis()
        lastFrameAt = startedAt
        lastSpawnAt = startedAt
        state = State.PLAYING
        touchActive = true
        invalidate()
    }

    private fun finish() {
        if (state != State.PLAYING) return
        state = State.FINISHED
        touchActive = false
        val duration = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
        score = duration * 10
        if (score > bestScore) {
            bestScore = score
            context.getSharedPreferences("mmm_fingers", Context.MODE_PRIVATE)
                .edit().putInt("best_score", bestScore).apply()
        }
        invalidate()
        if (!callbackSent) {
            callbackSent = true
            post { done(score, duration) }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (state == State.READY) {
                    callbackSent = false
                    startGame(event.x, event.y)
                } else if (state == State.PLAYING) {
                    touchActive = true
                    playerX = event.x
                    playerY = event.y
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (state == State.PLAYING && touchActive) {
                    playerX = event.x.coerceIn(dp(10f), width - dp(10f))
                    playerY = event.y.coerceIn(dp(64f), height - dp(10f))
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (state == State.PLAYING) finish()
                return true
            }
        }
        return true
    }
}
