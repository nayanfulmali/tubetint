package com.example.tubetint

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import java.util.Random

/** Simple falling-confetti effect for the level-complete screen. */
class ConfettiView(context: Context) : View(context) {

    private class Piece(
        var x: Float, var y: Float,
        val vx: Float, val vy: Float,
        val w: Float, val h: Float,
        val color: Int,
        var rot: Float, val vrot: Float
    )

    private val pieces = ArrayList<Piece>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animator: ValueAnimator? = null
    private var lastNs = 0L
    private val colors = intArrayOf(
        Color.parseColor("#FFD54F"), Color.parseColor("#FF7043"), Color.parseColor("#66BB6A"),
        Color.parseColor("#42A5F5"), Color.parseColor("#AB47BC"), Color.parseColor("#EC407A")
    )

    fun burst() {
        if (width == 0 || height == 0) {
            post { burst() }
            return
        }
        val d = resources.displayMetrics.density
        val rnd = Random()
        pieces.clear()
        for (i in 0 until 110) {
            val pw = (6 + rnd.nextInt(7)) * d
            pieces.add(
                Piece(
                    x = rnd.nextFloat() * width,
                    y = -rnd.nextFloat() * height * 0.35f,
                    vx = (rnd.nextFloat() - 0.5f) * 220f * d,
                    vy = (220f + rnd.nextFloat() * 380f) * d,
                    w = pw,
                    h = pw * 0.55f,
                    color = colors[rnd.nextInt(colors.size)],
                    rot = rnd.nextFloat() * 360f,
                    vrot = (rnd.nextFloat() - 0.5f) * 720f
                )
            )
        }
        animator?.cancel()
        lastNs = System.nanoTime()
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 3500L
        a.addUpdateListener {
            val now = System.nanoTime()
            val dt = (now - lastNs) / 1e9f
            lastNs = now
            for (p in pieces) {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.rot += p.vrot * dt
            }
            invalidate()
        }
        animator = a
        a.start()
    }

    fun stop() {
        animator?.cancel()
        pieces.clear()
    }

    override fun onDraw(canvas: Canvas) {
        for (p in pieces) {
            if (p.y > height + 40f) continue
            paint.color = p.color
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rot)
            canvas.drawRect(-p.w / 2f, -p.h / 2f, p.w / 2f, p.h / 2f, paint)
            canvas.restore()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
