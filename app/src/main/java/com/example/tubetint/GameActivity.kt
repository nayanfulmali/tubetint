package com.example.tubetint

import android.app.Activity
import android.app.AlertDialog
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
    private var dialog: AlertDialog? = null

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

        undoBtn.text = "Undo · ${Economy.UNDO_COST}"
        tubeBtn.text = "+Tube · ${Economy.TUBE_COST}"
        adBtn.text = "Watch ad +${Economy.AD_REWARD}"
        refreshSound()

        gameView.listener = object : GameView.Listener {
            override fun onSelect() = Sfx.play(Sfx.Kind.SELECT)
            override fun onPour() { Sfx.play(Sfx.Kind.POUR); say("") }
            override fun onInvalid() = Sfx.play(Sfx.Kind.INVALID)
            override fun onWon() = handleWin()
            override fun onStuck() = say("No useful moves left. Try Undo or add a tube.")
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
        state = GameState(LevelGenerator.generate(lv))
        gameView.setState(state)
        levelText.text = "Level $lv"
        say("")
        updateCoins()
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
        val first = level > Prefs.highestCompleted
        if (first) Prefs.highestCompleted = level
        val reward = Economy.levelReward(level, first)
        Prefs.coins += reward
        Prefs.winsSinceAd += 1
        updateCoins()
        Sfx.play(Sfx.Kind.WIN)

        val last = level >= LevelGenerator.MAX_LEVEL
        val b = AlertDialog.Builder(this)
            .setTitle(if (last) "You finished all ${LevelGenerator.MAX_LEVEL} levels!" else "Level $level complete!")
            .setMessage("+$reward coins")
            .setCancelable(false)
            .setNegativeButton("Level map") { _, _ -> withInterstitial { finish() } }
        if (!last) b.setPositiveButton("Next level") { _, _ -> withInterstitial { startLevel(level + 1) } }
        dialog = b.show()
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
        dialog?.dismiss()
        banner?.destroy()
        super.onDestroy()
    }
}
