package com.example.tubetint

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.gms.ads.AdView

/** Level map + coins + sound toggle. */
class MainActivity : Activity() {
    private lateinit var coinsText: TextView
    private lateinit var soundBtn: Button
    private lateinit var playBtn: Button
    private lateinit var grid: GridLayout
    private lateinit var privacyBtn: Button
    private var banner: AdView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        edgeToEdge(findViewById<View>(R.id.root))

        coinsText = findViewById(R.id.coinsText)
        soundBtn = findViewById(R.id.soundBtn)
        playBtn = findViewById(R.id.playBtn)
        grid = findViewById(R.id.levelGrid)
        privacyBtn = findViewById(R.id.privacyBtn)
        privacyBtn.setOnClickListener { AdManager.showPrivacyOptions(this) }

        soundBtn.setOnClickListener {
            Prefs.soundOn = !Prefs.soundOn
            Sfx.play(Sfx.Kind.SELECT)
            refreshSound()
        }
        playBtn.setOnClickListener { openLevel(nextLevel()) }

        AdManager.gatherConsentAndStart(this) {
            banner = AdManager.attachBanner(this, findViewById(R.id.bannerContainer))
            refreshPrivacy()
        }
    }

    private fun refreshPrivacy() {
        privacyBtn.visibility = if (AdManager.privacyOptionsRequired(this)) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        banner?.resume()
        refresh()
        refreshPrivacy()
    }

    override fun onPause() {
        banner?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        banner?.destroy()
        super.onDestroy()
    }

    private fun nextLevel(): Int = (Prefs.highestCompleted + 1).coerceAtMost(LevelGenerator.MAX_LEVEL)

    private fun refresh() {
        coinsText.text = Prefs.coins.toString()
        playBtn.text = "Play level ${nextLevel()}"
        refreshSound()
        buildGrid()
    }

    private fun refreshSound() {
        soundBtn.text = if (Prefs.soundOn) "Sound: On" else "Sound: Off"
    }

    private fun openLevel(level: Int) {
        startActivity(Intent(this, GameActivity::class.java).putExtra(GameActivity.EXTRA_LEVEL, level))
    }

    private fun buildGrid() {
        grid.removeAllViews()
        val done = Prefs.highestCompleted
        for (lv in 1..LevelGenerator.MAX_LEVEL) {
            val bg: Int
            val fg: Int
            when {
                lv <= done -> { bg = Color.rgb(46, 158, 107); fg = Color.WHITE }
                lv == done + 1 -> { bg = Color.rgb(255, 179, 0); fg = Color.rgb(43, 27, 0) }
                else -> { bg = Color.argb(50, 255, 255, 255); fg = Color.argb(120, 255, 255, 255) }
            }
            val tv = TextView(this)
            tv.text = if (lv <= done) "$lv ✓" else lv.toString()
            tv.gravity = Gravity.CENTER
            tv.textSize = 16f
            tv.setTypeface(null, Typeface.BOLD)
            tv.setTextColor(fg)
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(bg)
                if (lv == done + 1) setStroke(dp(3), Color.WHITE)
            }
            val lp = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f)
            )
            lp.width = 0
            lp.height = dp(56)
            lp.setMargins(dp(4), dp(4), dp(4), dp(4))
            tv.layoutParams = lp
            tv.setOnClickListener {
                if (lv <= done + 1) openLevel(lv)
                else Toast.makeText(this, "Finish level ${done + 1} first", Toast.LENGTH_SHORT).show()
            }
            grid.addView(tv)
        }
    }
}
