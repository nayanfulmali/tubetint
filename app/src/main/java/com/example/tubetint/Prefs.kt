package com.example.tubetint

import android.content.Context
import android.content.SharedPreferences

/** All tunable economy numbers live here. */
object Economy {
    const val START_COINS = 100
    const val UNDO_COST = 10
    const val TUBE_COST = 50
    const val AD_REWARD = 50
    const val WILD_COST = 30 // "Wild move": one pour onto ANY colour
    const val INTERSTITIAL_EVERY = 3 // show an interstitial after every N completed levels

    fun levelReward(level: Int, firstTime: Boolean): Int = if (firstTime) 15 + level else 5
}

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.applicationContext.getSharedPreferences("tube_tint", Context.MODE_PRIVATE)
    }

    var coins: Int
        get() = sp.getInt("coins", Economy.START_COINS)
        set(v) { sp.edit().putInt("coins", v.coerceAtLeast(0)).apply() }

    /** Highest level the player has finished (0 = none). Next playable = this + 1. */
    var highestCompleted: Int
        get() = sp.getInt("done", 0)
        set(v) { sp.edit().putInt("done", v).apply() }

    var soundOn: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) { sp.edit().putBoolean("sound", v).apply() }

    var winsSinceAd: Int
        get() = sp.getInt("wins_since_ad", 0)
        set(v) { sp.edit().putInt("wins_since_ad", v).apply() }
}
