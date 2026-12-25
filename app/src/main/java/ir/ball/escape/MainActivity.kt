package ir.ball.escape

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 13, 31)
        window.navigationBarColor = Color.rgb(8, 13, 31)
        setContentView(BallEscapeView(this))
    }
}

private class BallEscapeView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ball_escape", Context.MODE_PRIVATE)

    private var best = prefs.getInt("best", 0)
    private var score = 0
    private var started = false
    private var paused = false
    private var pauseTouchStarted = false
    private var gameOver = false
    private var playerX = 0f
    private var playerY = 0f
    private val playerRadius = 16f
    private var lastFrame = 0L
    private var spawnTimer = 0f
    private var elapsed = 0f
    private val obstacles = mutableListOf<Obstacle>()
    private val stars = List(65) {
        Star(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 1.4f + .5f)
    }

    private data class Obstacle(var x: Float, var y: Float, var size: Float, var speed: Float, var color: Int)
    private data class Star(val x: Float, val y: Float, val radius: Float)

    private fun dp(value: Float) = value * density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val save = canvas.save()
        canvas.scale(density, density)
        val w = width / density
        val h = height / density
        if (w <= 0f || h <= 0f) {
            canvas.restoreToCount(save)
            return
        }

        canvas.drawColor(Color.rgb(8, 13, 31))
        stars.forEachIndexed { index, star ->
            paint.color = Color.argb(if (index % 3 == 0) 190 else 95, 135, 180, 255)
            canvas.drawCircle(star.x * w, star.y * h, star.radius, paint)
        }

        if (playerX == 0f) {
            playerX = w / 2f
            playerY = h * .78f
        }

        if (started && !paused && !gameOver) updateGame(canvas, w, h)

        drawHud(canvas, w)
        drawPlayer(canvas)

        if (!started || paused || gameOver) drawOverlay(canvas, w, h)
        if (started && !paused && !gameOver) postInvalidateOnAnimation()
        canvas.restoreToCount(save)
    }

    private fun drawHud(canvas: Canvas, w: Float) {
        paint.color = Color.argb(150, 22, 32, 61)
        canvas.drawRoundRect(RectF(12f, 14f, w - 12f, 66f), 16f, 16f, paint)
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        paint.textSize = 15f
        paint.textAlign = Paint.Align.RIGHT
        paint.color = Color.WHITE
        canvas.drawText("امتیاز: $score", w - 25f, 45f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.rgb(170, 205, 255)
        canvas.drawText("رکورد: $best", 25f, 45f, paint)

        if (started && !gameOver) {
            paint.color = Color.argb(210, 45, 65, 105)
            canvas.drawRoundRect(RectF(w - 54f, 78f, w - 14f, 116f), 12f, 12f, paint)
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 17f
            canvas.drawText(if (paused) "▶" else "Ⅱ", w - 34f, 103f, paint)
        }
    }

    private fun drawPlayer(canvas: Canvas) {
        paint.color = Color.argb(75, 20, 190, 255)
        canvas.drawCircle(playerX, playerY, playerRadius + 7f, paint)
        paint.color = Color.rgb(45, 205, 255)
        paint.setShadowLayer(12f, 0f, 0f, Color.rgb(20, 160, 255))
        canvas.drawCircle(playerX, playerY, playerRadius, paint)
        paint.clearShadowLayer()
        paint.color = Color.WHITE
        canvas.drawCircle(playerX - 5f, playerY - 5f, 3.5f, paint)
    }

    private fun updateGame(canvas: Canvas, w: Float, h: Float) {
        val now = System.nanoTime()
        if (lastFrame == 0L) lastFrame = now
        val dt = min((now - lastFrame) / 1_000_000_000f, .04f)
        lastFrame = now
        elapsed += dt
        spawnTimer += dt

        val spawnEvery = max(.42f, .92f - elapsed * .009f)
        if (spawnTimer >= spawnEvery) {
            spawnTimer = 0f
            val size = Random.nextFloat() * 10f + 19f
            val colors = intArrayOf(Color.rgb(255, 75, 112), Color.rgb(255, 177, 64), Color.rgb(165, 105, 255))
            obstacles.add(Obstacle(
                Random.nextFloat() * (w - size * 2f - 24f) + size + 12f,
                -size, size, 190f + elapsed * 5.5f, colors.random()
            ))
        }

        val iterator = obstacles.iterator()
        while (iterator.hasNext()) {
            val obstacle = iterator.next()
            obstacle.y += obstacle.speed * dt
            paint.color = obstacle.color
            paint.setShadowLayer(8f, 0f, 0f, obstacle.color)
            canvas.drawRoundRect(
                RectF(obstacle.x - obstacle.size, obstacle.y - obstacle.size,
                    obstacle.x + obstacle.size, obstacle.y + obstacle.size),
                8f, 8f, paint
            )
            paint.clearShadowLayer()
            val dx = playerX - obstacle.x
            val dy = playerY - obstacle.y
            val hit = playerRadius + obstacle.size * .72f
            if (dx * dx + dy * dy < hit * hit) {
                finishGame()
                return
            }
            if (obstacle.y - obstacle.size > h) {
                iterator.remove()
                score++
                if (score > best) {
                    best = score
                    prefs.edit().putInt("best", best).apply()
                }
            }
        }
    }

    private fun finishGame() {
        gameOver = true
        started = false
        paused = false
    }

    private fun drawOverlay(canvas: Canvas, w: Float, h: Float) {
        paint.color = Color.argb(205, 4, 8, 24)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        paint.color = Color.WHITE
        paint.textSize = 31f
        val heading = when {
            paused -> "بازی متوقف شد"
            gameOver -> "بازی تمام شد!"
            else -> "فرار توپ"
        }
        canvas.drawText(heading, w / 2f, h * .38f, paint)

        paint.textSize = 17f
        paint.color = Color.rgb(175, 205, 245)
        when {
            gameOver -> {
                canvas.drawText("امتیاز این دور: $score", w / 2f, h * .46f, paint)
                canvas.drawText("بهترین رکورد: $best", w / 2f, h * .51f, paint)
            }
            paused -> canvas.drawText("برای ادامه، دکمه زیر را لمس کن", w / 2f, h * .48f, paint)
            else -> {
                canvas.drawText("از موانع رنگی فرار کن و رکورد بزن", w / 2f, h * .46f, paint)
                canvas.drawText("با لمس صفحه، توپ آبی را حرکت بده", w / 2f, h * .51f, paint)
            }
        }

        val button = RectF(w * .19f, h * .60f, w * .81f, h * .69f)
        paint.color = Color.rgb(35, 115, 235)
        canvas.drawRoundRect(button, 18f, 18f, paint)
        paint.color = Color.WHITE
        paint.textSize = 18f
        val buttonText = when {
            paused -> "ادامه بازی"
            gameOver -> "بازی دوباره"
            else -> "شروع بازی"
        }
        canvas.drawText(buttonText, w / 2f, h * .657f, paint)
        paint.textSize = 13f
        paint.color = Color.rgb(140, 165, 210)
        if (!gameOver && !paused) canvas.drawText("هرچه بیشتر دوام بیاوری، سخت‌تر می‌شود!", w / 2f, h * .75f, paint)
    }

    private fun startNewGame() {
        score = 0
        elapsed = 0f
        spawnTimer = 0f
        obstacles.clear()
        lastFrame = 0L
        playerX = (width / density) / 2f
        playerY = (height / density) * .78f
        gameOver = false
        paused = false
        started = true
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width / density
        val h = height / density
        val x = event.x / density
        val y = event.y / density
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (started && !paused && !gameOver) {
                    if (event.action == MotionEvent.ACTION_DOWN && x > w - 60f && y in 70f..125f) {
                        paused = true
                        pauseTouchStarted = true
                        lastFrame = 0L
                        invalidate()
                    } else {
                        playerX = x.coerceIn(playerRadius, w - playerRadius)
                        playerY = y.coerceIn(h * .20f, h - playerRadius)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!started && !paused) {
                    startNewGame()
                } else if (paused && pauseTouchStarted) {
                    pauseTouchStarted = false
                } else if (paused) {
                    paused = false
                    lastFrame = 0L
                    invalidate()
                }
                performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
