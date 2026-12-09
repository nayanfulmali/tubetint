package com.example.tubetint

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Animated "level complete" screen: dimmed background, confetti, card pop-in,
 * three stars, coin count-up and an optional "watch ad to double coins" button.
 */
class WinDialog(
    private val activity: Activity,
    private val level: Int,
    private val reward: Int,
    private val isLast: Boolean,
    private val onNext: () -> Unit,
    private val onMap: () -> Unit,
    private val onDoubled: (Int) -> Unit
) {
    private var dialog: Dialog? = null
    private var confetti: ConfettiView? = null
    private var counter: ValueAnimator? = null
    private var coinText: TextView? = null

    private fun dp(v: Int): Int = activity.dp(v)

    fun show() {
        val d = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar)
        dialog = d
        d.setCancelable(false)

        val root = FrameLayout(activity)
        val conf = ConfettiView(activity)
        confetti = conf
        root.addView(conf, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val card = LinearLayout(activity)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.setPadding(dp(22), dp(24), dp(22), dp(20))
        val bg = GradientDrawable()
        bg.cornerRadius = dp(28).toFloat()
        bg.setColor(Color.parseColor("#2B3568"))
        bg.setStroke(dp(2), Color.parseColor("#6C7BC4"))
        card.background = bg

        // Stars
        val starRow = LinearLayout(activity)
        starRow.orientation = LinearLayout.HORIZONTAL
        starRow.gravity = Gravity.CENTER
        val stars = ArrayList<TextView>()
        for (i in 0 until 3) {
            val s = TextView(activity)
            s.text = "★"
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (i == 1) 56f else 44f)
            s.setTextColor(Color.parseColor("#FFD54F"))
            s.setPadding(dp(4), 0, dp(4), 0)
            s.scaleX = 0f
            s.scaleY = 0f
            starRow.addView(s)
            stars.add(s)
        }
        card.addView(starRow)

        // Title
        val title = TextView(activity)
        title.text = if (isLast) "You finished all levels!" else "Level $level complete!"
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
        title.setTextColor(Color.WHITE)
        title.setTypeface(Typeface.DEFAULT_BOLD)
        title.gravity = Gravity.CENTER
        val tlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        tlp.topMargin = dp(8)
        card.addView(title, tlp)

        // Coins (count-up)
        val coins = TextView(activity)
        coins.text = "+0"
        coins.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
        coins.setTextColor(Color.parseColor("#FFD54F"))
        coins.setTypeface(Typeface.DEFAULT_BOLD)
        val coinIcon = activity.resources.getDrawable(R.drawable.ic_coin, activity.theme)
        coinIcon.setBounds(0, 0, dp(28), dp(28))
        coins.setCompoundDrawables(coinIcon, null, null, null)
        coins.compoundDrawablePadding = dp(8)
        coinText = coins
        val clp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        clp.topMargin = dp(10)
        card.addView(coins, clp)

        // Watch ad -> double coins
        val doubleBtn = Button(activity, null, 0, R.style.Btn)
        doubleBtn.text = "Watch ad · 2x coins (+$reward)"
        val dlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
        dlp.topMargin = dp(16)
        card.addView(doubleBtn, dlp)
        doubleBtn.setOnClickListener {
            AdManager.showRewarded(
                activity,
                onReward = {
                    onDoubled(reward)
                    doubleBtn.visibility = android.view.View.GONE
                    countTo(reward, reward * 2, 0L, 600L)
                    Sfx.play(Sfx.Kind.COIN)
                },
                onUnavailable = {
                    Toast.makeText(activity, "Ad not ready yet, try again in a moment", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Bottom buttons
        val row = LinearLayout(activity)
        row.orientation = LinearLayout.HORIZONTAL
        val rlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
        rlp.topMargin = dp(10)
        card.addView(row, rlp)

        val mapBtn = Button(activity, null, 0, R.style.Btn)
        mapBtn.text = "Level map"
        val mlp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        row.addView(mapBtn, mlp)
        mapBtn.setOnClickListener { dismiss(); onMap() }

        if (!isLast) {
            val nextBtn = Button(activity, null, 0, R.style.Btn_Primary)
            nextBtn.text = "Next level"
            val nlp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            nlp.leftMargin = dp(10)
            row.addView(nextBtn, nlp)
            nextBtn.setOnClickListener { dismiss(); onNext() }
        }

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.CENTER
        lp.leftMargin = dp(28)
        lp.rightMargin = dp(28)
        root.addView(card, lp)

        d.setContentView(root, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        d.window?.setBackgroundDrawable(ColorDrawable(0xB0000000.toInt()))
        d.show()
        d.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

        // Animations
        card.scaleX = 0.7f
        card.scaleY = 0.7f
        card.alpha = 0f
        card.animate().scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(380L).setInterpolator(OvershootInterpolator(1.4f)).start()
        for (i in stars.indices) {
            stars[i].animate().scaleX(1f).scaleY(1f)
                .setStartDelay(250L + i * 150L).setDuration(380L)
                .setInterpolator(OvershootInterpolator(2.5f)).start()
        }
        countTo(0, reward, 500L, 700L)
        root.postDelayed({
            if (dialog?.isShowing == true) Sfx.play(Sfx.Kind.COIN)
        }, 550L)
        conf.burst()
    }

    private fun countTo(from: Int, to: Int, delayMs: Long, durationMs: Long) {
        counter?.cancel()
        val a = ValueAnimator.ofInt(from, to)
        a.startDelay = delayMs
        a.duration = durationMs
        a.addUpdateListener { coinText?.text = "+" + (it.animatedValue as Int) }
        counter = a
        a.start()
    }

    fun dismiss() {
        counter?.cancel()
        confetti?.stop()
        try { dialog?.dismiss() } catch (e: Exception) { }
        dialog = null
    }
}
