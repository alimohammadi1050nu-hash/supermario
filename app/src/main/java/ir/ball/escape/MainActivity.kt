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
        window.statusBarColor = Color.rgb(10, 15, 35)
        window.navigationBarColor = Color.rgb(10, 15, 35)
        setContentView(BallEscapeView(this))
    }
}

private class BallEscapeView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ball_escape", Context.MODE_PRIVATE)

    private var best = prefs.getInt("best", 0)
    private var score = 0
    private var started = false
    private var gameOver = false
    private var playerX = 0f
    private var playerY = 0f
    private val playerRadius = 27f
    private var lastFrame = 0L
    private var spawnTimer = 0f
    private var elapsed = 0f
    private val obstacles = mutableListOf<Obstacle>()
    private val stars = List(55) {
        Star(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 2f + 1f)
    }

    private data class Obstacle(var x: Float, var y: Float, var size: Float, var speed: Float, var color: Int)
    private data class Star(val x: Float, val y: Float, val radius: Float)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawColor(Color.rgb(10, 15, 35))
        stars.forEach {
            paint.color = Color.argb(110, 150, 190, 255)
            canvas.drawCircle(it.x * w, it.y * h, it.radius, paint)
        }

        if (playerX == 0f) {
            playerX = w / 2f
            playerY = h * .78f
        }

        if (started && !gameOver) updateGame(canvas, w, h)

        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        paint.color = Color.WHITE
        paint.textSize = 36f
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("امتیاز: $score", w - 24f, 55f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.rgb(170, 190, 225)
        paint.textSize = 25f
        canvas.drawText("رکورد: $best", 24f, 52f, paint)

        paint.color = Color.rgb(65, 220, 255)
        paint.setShadowLayer(18f, 0f, 0f, Color.rgb(20, 190, 255))
        canvas.drawCircle(playerX, playerY, playerRadius, paint)
        paint.clearShadowLayer()
        paint.color = Color.WHITE
        canvas.drawCircle(playerX - 8f, playerY - 9f, 6f, paint)

        if (!started || gameOver) drawOverlay(canvas, w, h)
        if (started && !gameOver) postInvalidateOnAnimation()
    }

    private fun updateGame(canvas: Canvas, w: Float, h: Float) {
        val now = System.nanoTime()
        if (lastFrame == 0L) lastFrame = now
        val dt = min((now - lastFrame) / 1_000_000_000f, .04f)
        lastFrame = now
        elapsed += dt
        spawnTimer += dt

        val spawnEvery = max(.36f, .95f - elapsed * .012f)
        if (spawnTimer >= spawnEvery) {
            spawnTimer = 0f
            val size = Random.nextFloat() * 18f + 24f
            val colors = intArrayOf(Color.rgb(255, 75, 110), Color.rgb(255, 180, 65), Color.rgb(170, 105, 255))
            obstacles.add(Obstacle(
                Random.nextFloat() * (w - size * 2f) + size,
                -size, size, 245f + elapsed * 7f, colors.random()
            ))
        }

        val iterator = obstacles.iterator()
        while (iterator.hasNext()) {
            val obstacle = iterator.next()
            obstacle.y += obstacle.speed * dt
            paint.color = obstacle.color
            canvas.drawRoundRect(
                RectF(obstacle.x - obstacle.size, obstacle.y - obstacle.size,
                    obstacle.x + obstacle.size, obstacle.y + obstacle.size),
                12f, 12f, paint
            )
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
    }

    private fun drawOverlay(canvas: Canvas, w: Float, h: Float) {
        paint.color = Color.argb(195, 4, 8, 24)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        paint.color = Color.WHITE
        paint.textSize = 52f
        canvas.drawText(if (gameOver) "بازی تمام شد!" else "فرار توپ", w / 2f, h * .39f, paint)
        paint.textSize = 26f
        paint.color = Color.rgb(170, 210, 255)
        if (gameOver) {
            canvas.drawText("امتیاز تو: $score", w / 2f, h * .47f, paint)
            canvas.drawText("بهترین رکورد: $best", w / 2f, h * .53f, paint)
        } else {
            canvas.drawText("از موانع فرار کن و رکورد بزن", w / 2f, h * .47f, paint)
            canvas.drawText("با انگشت توپ آبی را حرکت بده", w / 2f, h * .53f, paint)
        }
        paint.color = Color.rgb(35, 125, 245)
        canvas.drawRoundRect(RectF(w * .2f, h * .61f, w * .8f, h * .70f), 24f, 24f, paint)
        paint.color = Color.WHITE
        paint.textSize = 28f
        canvas.drawText(if (gameOver) "شروع دوباره" else "شروع بازی", w / 2f, h * .668f, paint)
        paint.textSize = 20f
        paint.color = Color.rgb(145, 165, 205)
        canvas.drawText("برای شروع لمس کن", w / 2f, h * .76f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.toFloat()
        val h = height.toFloat()
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (started && !gameOver) {
                    playerX = event.x.coerceIn(playerRadius, w - playerRadius)
                    playerY = event.y.coerceIn(h * .22f, h - playerRadius)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!started) {
                    score = 0
                    elapsed = 0f
                    spawnTimer = 0f
                    obstacles.clear()
                    lastFrame = 0L
                    playerX = w / 2f
                    playerY = h * .78f
                    gameOver = false
                    started = true
                }
                performClick()
                invalidate()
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
