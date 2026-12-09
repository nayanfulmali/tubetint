package com.example.tubetint

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.google.android.gms.ads.AdView

class GameActivity : Activity() {
    companion object { const val EXTRA_LEVEL = "level" }

    private lateinit var gameView: GameView
    private lateinit var levelText: TextView
    private lateinit var coinsText: TextView
    private lateinit var statusText: TextView
    private lateinit var soundBtn: Button
    private lateinit var state: GameState
    private var level = 1
    private var banner: AdView? = null
    private var winDialog: WinDialog? = null
    private lateinit var wildBtn: Button
    private var wildArmed = false
    private var wildFree = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)
        edgeToEdge(findViewById<View>(R.id.root))

        gameView = findViewById(R.id.gameView)
        levelText = findViewById(R.id.levelText)
        coinsText = findViewById(R.id.coinsText)
        statusText = findViewById(R.id.statusText)
        soundBtn = findViewById(R.id.soundBtn)
        val undoBtn = findViewById<Button>(R.id.undoBtn)
        val tubeBtn = findViewById<Button>(R.id.tubeBtn)
        val restartBtn = findViewById<Button>(R.id.restartBtn)
        val adBtn = findViewById<Button>(R.id.adBtn)
        val backBtn = findViewById<Button>(R.id.backBtn)
        wildBtn = findViewById(R.id.wildBtn)

        undoBtn.text = "Undo · ${Economy.UNDO_COST}"
        tubeBtn.text = "+Tube · ${Economy.TUBE_COST}"
        adBtn.text = "Watch ad +${Economy.AD_REWARD}"
        refreshSound()
        refreshWildBtn()

        gameView.listener = object : GameView.Listener {
            override fun onSelect() = Sfx.play(Sfx.Kind.SELECT)
            override fun onPour() { Sfx.play(Sfx.Kind.POUR); say("") }
            override fun onInvalid() = Sfx.play(Sfx.Kind.INVALID)
            override fun onWon() = handleWin()
            override fun onStuck() = say("No useful moves left. Try Undo, Wild move or add a tube.")
            override fun onWildUsed() {
                if (!wildFree) {
                    Prefs.coins -= Economy.WILD_COST
                    updateCoins()
                }
                setWild(false, false)
                say("")
                Sfx.play(Sfx.Kind.COIN)
            }
        }

        backBtn.setOnClickListener { finish() }
        restartBtn.setOnClickListener { startLevel(level) }

        undoBtn.setOnClickListener {
            if (!state.canUndo) { say("Nothing to undo"); return@setOnClickListener }
            if (trySpend(Economy.UNDO_COST)) {
                gameView.undo()
                Sfx.play(Sfx.Kind.UNDO)
                say("")
            }
        }

        tubeBtn.setOnClickListener {
            if (state.extraTubeUsed) { say("Only one extra tube per level"); return@setOnClickListener }
            if (trySpend(Economy.TUBE_COST)) {
                gameView.addTube()
                Sfx.play(Sfx.Kind.COIN)
                say("")
            }
        }

        wildBtn.setOnClickListener {
            if (wildArmed) {
                setWild(false, false)
                say("")
            } else if (Prefs.coins >= Economy.WILD_COST) {
                setWild(true, false)
                say("Wild move: pick a tube, then ANY tube with space")
            } else {
                AlertDialog.Builder(this)
                    .setTitle("Not enough coins")
                    .setMessage("Watch a short ad to get one free Wild move?")
                    .setPositiveButton("Watch ad") { _, _ ->
                        AdManager.showRewarded(
                            this,
                            onReward = {
                                setWild(true, true)
                                say("Free Wild move: pick a tube, then ANY tube with space")
                            },
                            onUnavailable = { say("Ad not ready yet. Try again in a moment.") }
                        )
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

        soundBtn.setOnClickListener {
            Prefs.soundOn = !Prefs.soundOn
            Sfx.play(Sfx.Kind.SELECT)
            refreshSound()
        }

        adBtn.setOnClickListener {
            AdManager.showRewarded(
                this,
                onReward = {
                    Prefs.coins += Economy.AD_REWARD
                    updateCoins()
                    Sfx.play(Sfx.Kind.COIN)
                    Toast.makeText(this, "+${Economy.AD_REWARD} coins!", Toast.LENGTH_SHORT).show()
                },
                onUnavailable = {
                    Toast.makeText(this, "Ad not ready yet. Try again in a moment.", Toast.LENGTH_SHORT).show()
                }
            )
        }

        banner = AdManager.attachBanner(this, findViewById(R.id.bannerContainer))
        startLevel(intent.getIntExtra(EXTRA_LEVEL, 1).coerceIn(1, LevelGenerator.MAX_LEVEL))
    }

    private fun startLevel(lv: Int) {
        level = lv
        setWild(false, false)
        state = GameState(LevelGenerator.generate(lv))
        gameView.setState(state)
        levelText.text = "Level $lv"
        say("")
        updateCoins()
    }

    private fun setWild(on: Boolean, free: Boolean) {
        wildArmed = on
        wildFree = on && free
        gameView.wildMode = on
        refreshWildBtn()
    }

    private fun refreshWildBtn() {
        if (wildArmed) {
            wildBtn.text = "Wild move ON · tap to cancel"
            wildBtn.setBackgroundResource(R.drawable.btn_primary)
            wildBtn.setTextColor(Color.parseColor("#2B1B00"))
        } else {
            wildBtn.text = "Wild move · ${Economy.WILD_COST}"
            wildBtn.setBackgroundResource(R.drawable.btn_secondary)
            wildBtn.setTextColor(Color.WHITE)
        }
    }

    private fun say(msg: String) { statusText.text = msg }

    private fun updateCoins() { coinsText.text = Prefs.coins.toString() }

    private fun refreshSound() {
        soundBtn.text = if (Prefs.soundOn) "Sound: On" else "Sound: Off"
    }

    private fun trySpend(cost: Int): Boolean {
        if (Prefs.coins < cost) {
            say("Not enough coins. Tap Watch ad for free coins.")
            Sfx.play(Sfx.Kind.INVALID)
            return false
        }
        Prefs.coins -= cost
        updateCoins()
        return true
    }

    private fun handleWin() {
        if (isFinishing) return
        setWild(false, false)
        val first = level > Prefs.highestCompleted
        if (first) Prefs.highestCompleted = level
        val reward = Economy.levelReward(level, first)
        Prefs.coins += reward
        Prefs.winsSinceAd += 1
        updateCoins()
        Sfx.play(Sfx.Kind.WIN)
        gameView.postDelayed({ Sfx.playWow() }, 450L)

        val last = level >= LevelGenerator.MAX_LEVEL
        winDialog = WinDialog(
            activity = this,
            level = level,
            reward = reward,
            isLast = last,
            onNext = { withInterstitial { startLevel(level + 1) } },
            onMap = { withInterstitial { finish() } },
            onDoubled = { extra ->
                Prefs.coins += extra
                updateCoins()
            }
        )
        winDialog?.show()
    }

    /** Shows an interstitial every Economy.INTERSTITIAL_EVERY completed levels, then runs [then]. */
    private fun withInterstitial(then: () -> Unit) {
        if (Prefs.winsSinceAd >= Economy.INTERSTITIAL_EVERY) {
            Prefs.winsSinceAd = 0
            AdManager.showInterstitial(this, then)
        } else {
            then()
        }
    }

    override fun onResume() { super.onResume(); banner?.resume() }
    override fun onPause() { banner?.pause(); super.onPause() }
    override fun onDestroy() {
        winDialog?.dismiss()
        banner?.destroy()
        super.onDestroy()
    }
}
