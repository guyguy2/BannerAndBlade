package com.happypuppy.bannerandblade.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.happypuppy.bannerandblade.sim.AudioStyle
import com.happypuppy.bannerandblade.sim.GamePhase
import com.happypuppy.bannerandblade.sim.GameSettings
import com.happypuppy.bannerandblade.sim.SimEvent

/**
 * Audio & haptics controller for Banner & Blade.
 * - Cooldown-throttled (>= 45 ms) SFX playback across 24 WAV assets.
 * - Supports 16-Bit Orchestral vs PC Speaker 1984 (monophonic retro-pitched) vs Off.
 * - Silences active music/SFX cleanly on PAUSED, VICTORY, DEFEAT, READY, and Android onPause().
 */
class BannerAudioController {

    private val musicTracks = HashMap<String, Music>(8)
    private val sfxMap = HashMap<String, Sound>(32)
    private val lastPlayMs = HashMap<String, Long>(32)

    private var activeMusicKey: String? = null
    private var lastSfxSound: Sound? = null

    init {
        val musicFiles = listOf(
            "title_war_march",
            "strategic_campaign",
            "tactical_clash",
            "victory_fanfare",
            "defeat_dirge",
        )
        for (key in musicFiles) {
            val m = Gdx.audio.newMusic(Gdx.files.internal("music/$key.wav"))
            m.isLooping = key == "title_war_march" || key == "strategic_campaign" || key == "tactical_clash"
            musicTracks[key] = m
        }

        val sfxFiles = listOf(
            "war_horn_zoom", "sword_clash_1", "heavy_armor_hit", "barbarian_cry",
            "bow_twang_release", "arrow_volley_hit", "shield_block", "friendly_fire_ping",
            "march_cadence", "river_splash", "village_supply_chime", "fort_recruit_trumpet",
            "spy_stealth_shimmer", "spy_captured_sting", "banner_captured", "retreat_horn",
            "encounter_drum", "formation_snap", "split_join_clink", "pause_toggle",
            "ui_parchment_tap", "surrender_bell", "victory_cheer", "defeat_gong",
        )
        for (key in sfxFiles) {
            sfxMap[key] = Gdx.audio.newSound(Gdx.files.internal("sfx/$key.wav"))
        }
    }

    fun updateMusicForPhase(phase: GamePhase, settings: GameSettings) {
        if (!settings.musicEnabled || settings.audioStyle == AudioStyle.OFF) {
            stopAllMusic()
            return
        }
        val target = when (phase) {
            GamePhase.INTRO -> null
            GamePhase.READY, GamePhase.CAMPAIGN_SELECT, GamePhase.CUSTOM_BATTLE -> "title_war_march"
            GamePhase.STRATEGIC_MAP -> "strategic_campaign"
            GamePhase.TACTICAL_BATTLE -> "tactical_clash"
            GamePhase.VICTORY -> "victory_fanfare"
            GamePhase.DEFEAT -> "defeat_dirge"
            GamePhase.PAUSED -> null
        }

        if (target == null) {
            if (phase == GamePhase.PAUSED) {
                musicTracks[activeMusicKey]?.pause()
            } else {
                stopAllMusic()
            }
            return
        }

        if (activeMusicKey != target) {
            stopAllMusic()
            activeMusicKey = target
        }

        val track = musicTracks[target] ?: return
        val vol = if (settings.audioStyle == AudioStyle.PC_SPEAKER_1984) 0.28f else 0.45f
        track.volume = vol
        if (!track.isPlaying) {
            track.play()
        }
    }

    fun handleEvents(events: List<SimEvent>, settings: GameSettings) {
        if (events.isEmpty()) return
        val allowSfx = settings.sfxEnabled && settings.audioStyle != AudioStyle.OFF
        val isPcSpeaker = settings.audioStyle == AudioStyle.PC_SPEAKER_1984

        for (event in events) {
            val sfxKey = when (event) {
                SimEvent.UiClick -> "ui_parchment_tap"
                SimEvent.EncounterTriggered -> "encounter_drum"
                SimEvent.BattleZoomStart -> "war_horn_zoom"
                SimEvent.SwordClash -> "sword_clash_1"
                SimEvent.HeavyArmorHit -> "heavy_armor_hit"
                SimEvent.BarbarianCry -> "barbarian_cry"
                SimEvent.BowRelease -> "bow_twang_release"
                SimEvent.ArrowHit -> "arrow_volley_hit"
                SimEvent.ShieldBlock -> "shield_block"
                SimEvent.FriendlyFireHit -> "friendly_fire_ping"
                SimEvent.MarchTick -> "march_cadence"
                SimEvent.RiverSplash -> "river_splash"
                SimEvent.VillageSupply -> "village_supply_chime"
                SimEvent.FortRecruit -> "fort_recruit_trumpet"
                SimEvent.SpyShimmer -> "spy_stealth_shimmer"
                SimEvent.SpyCaptured -> "spy_captured_sting"
                SimEvent.BannerCaptured -> "banner_captured"
                SimEvent.RetreatHorn -> "retreat_horn"
                SimEvent.FormationSnap -> "formation_snap"
                SimEvent.SplitJoinClink -> "split_join_clink"
                SimEvent.PauseToggle -> "pause_toggle"
                SimEvent.SurrenderBell -> "surrender_bell"
                SimEvent.VictoryFanfare -> "victory_cheer"
                SimEvent.DefeatDirge -> "defeat_gong"
            }

            if (allowSfx) {
                playThrottled(sfxKey, isPcSpeaker)
            }

            if (settings.hapticsEnabled) {
                when (event) {
                    SimEvent.EncounterTriggered,
                    SimEvent.BattleZoomStart,
                    SimEvent.FriendlyFireHit,
                    SimEvent.BannerCaptured -> Gdx.input.vibrate(24)
                    SimEvent.VictoryFanfare,
                    SimEvent.DefeatDirge -> Gdx.input.vibrate(42)
                    else -> Unit
                }
            }
        }
    }

    private fun playThrottled(key: String, pcSpeakerMode: Boolean) {
        val now = System.currentTimeMillis()
        val prev = lastPlayMs[key] ?: 0L
        if (now - prev < SFX_COOLDOWN_MS) return
        lastPlayMs[key] = now

        val sound = sfxMap[key] ?: return
        if (pcSpeakerMode) {
            lastSfxSound?.stop()
            lastSfxSound = sound
            sound.play(0.55f, 1.35f, 0f)
        } else {
            sound.play(0.75f)
        }
    }

    fun pauseAll() {
        for (m in musicTracks.values) {
            if (m.isPlaying) m.pause()
        }
        for (s in sfxMap.values) {
            s.stop()
        }
    }

    private fun stopAllMusic() {
        for (m in musicTracks.values) {
            if (m.isPlaying) m.stop()
        }
    }

    fun dispose() {
        stopAllMusic()
        for (m in musicTracks.values) m.dispose()
        for (s in sfxMap.values) s.dispose()
        musicTracks.clear()
        sfxMap.clear()
    }

    companion object {
        private const val SFX_COOLDOWN_MS = 48L
    }
}
