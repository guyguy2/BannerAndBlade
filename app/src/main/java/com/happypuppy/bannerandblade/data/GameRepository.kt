package com.happypuppy.bannerandblade.data

import com.badlogic.gdx.Gdx
import com.happypuppy.bannerandblade.sim.BannerSaveCodec
import com.happypuppy.bannerandblade.sim.SaveData

class GameRepository {
    private val prefs by lazy { Gdx.app.getPreferences(PREFS_NAME) }

    fun load(): SaveData {
        val raw = prefs.getString(KEY_SAVE_BLOB, "")
        return BannerSaveCodec.decode(raw)
    }

    fun save(data: SaveData) {
        prefs.putString(KEY_SAVE_BLOB, BannerSaveCodec.encode(data))
        prefs.flush()
    }

    fun resetAll(): SaveData {
        val fresh = SaveData()
        save(fresh)
        return fresh
    }

    companion object {
        private const val PREFS_NAME = "banner_and_blade_save_v1"
        private const val KEY_SAVE_BLOB = "save_blob"
    }
}
