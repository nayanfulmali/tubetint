package com.example.tubetint

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/** Draws the tubes with Canvas (original procedural art, no image assets) and handles taps. */
class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onSelect()
        fun onPour()
        fun onInvalid()
        fun onWon()
        fun onStuck()
        fun onWildUsed() {}
    }

    var listener: Listener? = null

    /** When true, a pour that breaks the colour rule is allowed (Wild move). */
    var wildMode = false

    private var state: GameState? = null
    private var selected = -1
    private var locked = false

    // layout
    private val rects = ArrayList<RectF>()
    private var tubeW = 0f
    private var layerH = 0f
    private var lift = 0f
    private var pad = 0f

    // animations
    private var liftIdx = -1
    private var liftP = 0f
    private var liftAnim: ValueAnimator? = null
    private var lastMove: GameState.Move? = null
    private var pourP = 1f
    private var pourAnim: ValueAnimator? = null

    // paints / scratch objects (allocated once)
    private val dp = resources.displayMetrics.density
    private val glassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = Color.argb(38, 255, 255, 255)
    }
    private val glassStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f * dp; color = Color.argb(160, 255, 255, 255)
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f * dp; color = Color.rgb(255, 213, 79)
    }
    private val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f * dp; color = Color.argb(70, 0, 0, 0)
    }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = Color.argb(70, 255, 255, 255)
    }
    private val streamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val tubePath = Path()
    private val innerPath = Path()
    private val streamPath = Path()
    private val outerRadii = FloatArray(8)
    private val innerRadii = FloatArray(8)
    private val tmp = RectF()

    fun setState(s: GameState) {
        state = s
        selected = -1
        locked = false
        liftAnim?.cancel(); pourAnim?.cancel()
        liftIdx = -1; liftP = 0f
        lastMove = null; pourP = 1f
        layoutTubes()
        invalidate()
    }

    fun undo(): Boolean {
        val s = state ?: return false
        s.undo() ?: return false
        liftAnim?.cancel(); pourAnim?.cancel()
        selected = -1; liftIdx = -1; liftP = 0f
        lastMove = null; pourP = 1f
        locked = false
        invalidate()
        return true
    }

    fun addTube(): Boolean {
        val s = state ?: return false
        if (!s.addTube()) return false
        layoutTubes()
        invalidate()
        return true
    }

    // ---- layout -----------------------------------------------------------
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutTubes()
    }

    private fun layoutTubes() {
        val s = state ?: return
        if (width == 0 || height == 0) return
        rects.clear()
        val n = s.tubes.size
        val rows = when {
            n <= 5 -> 1
            n <= 10 -> 2
            else -> 3
        }
        val perRow = (n + rows - 1) / rows
        val margin = width * 0.05f
        val gapRatio = 0.4f

        val wByWidth = (width - 2 * margin) / (perRow + (perRow - 1) * gapRatio)
        var w = minOf(wByWidth, width * 0.2f)
        val k = rows + 0.2f * (rows - 1) + 0.22f
        val h = minOf((height - 2 * margin) / k, w * 4.2f)
        w = minOf(w, h / 3f)

        tubeW = w
        pad = w * 0.1f
        layerH = (h - 2.5f * pad) / s.capacity
        lift = layerH * 0.9f
        val rowGap = h * 0.2f
        val gap = w * gapRatio
        val totalH = rows * h + (rows - 1) * rowGap
        val top0 = (height - totalH) / 2f + lift / 2f

        var idx = 0
        for (r in 0 until rows) {
            val cnt = minOf(perRow, n - idx)
            val rowW = cnt * w + (cnt - 1) * gap
            var x = (width - rowW) / 2f
            val y = top0 + r * (h + rowGap)
            repeat(cnt) {
                rects.add(RectF(x, y, x + w, y + h))
                x += w + gap
                idx++
            }
        }
    }

    // ---- drawing ----------------------------------------------------------
    override fun onDraw(canvas: Canvas) {
        val s = state ?: return
        if (rects.size != s.tubes.size) return
        for (i in s.tubes.indices) {
            if (i == liftIdx && liftP > 0f) continue
            drawTube(canvas, s, i, 0f)
        }
        if (liftIdx in s.tubes.indices && liftP > 0f) drawTube(canvas, s, liftIdx, -lift * liftP)
        drawStream(canvas)
    }

    private fun setRadii(arr: FloatArray, top: Float, bottom: Float) {
        arr[0] = top; arr[1] = top; arr[2] = top; arr[3] = top
        arr[4] = bottom; arr[5] = bottom; arr[6] = bottom; arr[7] = bottom
    }

    private fun drawTube(canvas: Canvas, s: GameState, i: Int, dy: Float) {
        val r = rects[i]
        val l = r.left
        val rt = r.right
        val t = r.top + dy
        val b = r.bottom + dy
        val w = rt - l

        setRadii(outerRadii, w * 0.12f, w * 0.45f)
        tubePath.reset()
        tubePath.addRoundRect(l, t, rt, b, outerRadii, Path.Direction.CW)
        canvas.drawPath(tubePath, glassFill)

        val iL = l + pad
        val iR = rt - pad
        val iT = t + pad * 1.5f
        val iB = b - pad
        val iw = iR - iL
        setRadii(innerRadii, w * 0.06f, iw * 0.45f)
        innerPath.reset()
        innerPath.addRoundRect(iL, iT, iR, iB, innerRadii, Path.Direction.CW)

        val tube = s.tubes[i]
        val lm = lastMove
        val grow = lm != null && i == lm.to && pourP < 1f
        val newFrom = if (grow) tube.size - lm!!.count else Int.MAX_VALUE
        val blockBottom = iB - newFrom * layerH
        val visibleTop = if (grow) blockBottom - (tube.size - newFrom) * layerH * pourP else 0f

        canvas.save()
        canvas.clipPath(innerPath)
        for (j in tube.indices) {
            val yb = iB - j * layerH
            var yt = yb - layerH
            if (j >= newFrom) {
                if (visibleTop > yt) yt = visibleTop
                if (yt >= yb) continue
            }
            layerPaint.color = PALETTE[tube[j] % PALETTE.size]
            canvas.drawRect(iL, yt, iR, yb, layerPaint)
            canvas.drawLine(iL, yt, iR, yt, sepPaint)
        }
        canvas.restore()

        tmp.set(iL + iw * 0.15f, iT + iw * 0.15f, iL + iw * 0.28f, iB - iw * 0.55f)
        canvas.drawRoundRect(tmp, iw * 0.07f, iw * 0.07f, shine)

        canvas.drawPath(tubePath, glassStroke)
        if (i == selected) canvas.drawPath(tubePath, glow)
    }

    private fun drawStream(canvas: Canvas) {
        val m = lastMove ?: return
        if (pourP >= 1f || m.from >= rects.size || m.to >= rects.size) return
        val a = rects[m.from]
        val b = rects[m.to]
        val srcLift = if (liftIdx == m.from) lift * liftP else 0f
        val x1 = a.centerX()
        val y1 = a.top - srcLift
        val x2 = b.centerX()
        val y2 = b.top + pad * 2f
        streamPath.reset()
        streamPath.moveTo(x1, y1)
        streamPath.quadTo(x2, minOf(y1, y2) - lift, x2, y2)
        streamPaint.color = PALETTE[m.color % PALETTE.size]
        streamPaint.strokeWidth = tubeW * 0.16f
        streamPaint.alpha = ((1f - pourP) * 255).toInt().coerceIn(0, 255)
        canvas.drawPath(streamPath, streamPaint)
    }

    // ---- input ------------------------------------------------------------
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val i = hit(e.x, e.y)
            if (i >= 0) handleTap(i)
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun hit(x: Float, y: Float): Int {
        val slop = tubeW * 0.12f
        for (i in rects.indices) {
            val r = rects[i]
            val dy = if (i == liftIdx) -lift * liftP else 0f
            if (x >= r.left - slop && x <= r.right + slop &&
                y >= r.top + dy - slop && y <= r.bottom + dy + slop
            ) return i
        }
        return -1
    }

    private fun handleTap(i: Int) {
        val s = state ?: return
        if (locked || i >= s.tubes.size) return
        val from = selected

        if (from == -1) {
            if (s.tubes[i].isEmpty()) { listener?.onInvalid(); return }
            select(i)
            return
        }
        if (from == i) { deselect(); listener?.onSelect(); return }

        val wild = wildMode && !s.canPour(from, i)
        val move = if (wild) s.pourWild(from, i) else s.pour(from, i)
        if (move != null) {
            selected = -1
            animateLift(from, false)
            startPourAnim(move)
            listener?.onPour()
            if (wild) listener?.onWildUsed()
            if (s.isWon()) {
                locked = true
                postDelayed({ listener?.onWon() }, 600)
            } else if (!s.hasMoves()) {
                listener?.onStuck()
            }
        } else {
            listener?.onInvalid()
            if (s.tubes[i].isNotEmpty()) select(i) else deselect()
        }
    }

    private fun select(i: Int) {
        selected = i
        animateLift(i, true)
        listener?.onSelect()
    }

    private fun deselect() {
        val old = selected
        selected = -1
        if (old >= 0) animateLift(old, false)
    }

    private fun animateLift(idx: Int, up: Boolean) {
        liftAnim?.cancel()
        if (liftIdx != idx) { liftIdx = idx; liftP = 0f }
        liftAnim = ValueAnimator.ofFloat(liftP, if (up) 1f else 0f).apply {
            duration = 130
            addUpdateListener { liftP = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun startPourAnim(m: GameState.Move) {
        lastMove = m
        pourAnim?.cancel()
        pourAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 300
            addUpdateListener { pourP = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        liftAnim?.cancel(); pourAnim?.cancel()
        super.onDetachedFromWindow()
    }

    companion object {
        /** 12 distinct, original-palette colors (level 50 uses 11). */
        val PALETTE = intArrayOf(
            Color.rgb(229, 57, 53),   // red
            Color.rgb(251, 140, 0),   // orange
            Color.rgb(253, 216, 53),  // yellow
            Color.rgb(124, 179, 66),  // lime green
            Color.rgb(0, 137, 123),   // teal
            Color.rgb(41, 182, 246),  // sky blue
            Color.rgb(57, 73, 171),   // indigo
            Color.rgb(142, 36, 170),  // purple
            Color.rgb(236, 64, 122),  // pink
            Color.rgb(109, 76, 65),   // brown
            Color.rgb(144, 164, 174), // slate grey
            Color.rgb(27, 94, 32)     // forest green
        )
    }
}
