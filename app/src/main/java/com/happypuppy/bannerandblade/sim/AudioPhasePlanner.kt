package com.happypuppy.bannerandblade.sim

/**
 * Pure-Kotlin state machine governing phase music selection, one-shot stinger playback,
 * unconditional music stops, and SFX cleanup on phase transitions.
 * Zero android.* or com.badlogic.gdx.* imports so it runs deterministically on the JVM.
 */
data class AudioPhaseDecision(
    val stopAllMusic: Boolean = false,
    val pauseActiveMusic: Boolean = false,
    val stopAllSfx: Boolean = false,
    val playTrackKey: String? = null,
    val volume: Float = 0.45f,
    val isOneShot: Boolean = false,
)

class AudioPhasePlanner {

    private var lastPhase: GamePhase? = null
    private var activeTrackKey: String? = null
    private var oneShotPlayedForPhase: Boolean = false

    fun activeKey(): String? = activeTrackKey

    fun update(phase: GamePhase, settings: GameSettings): AudioPhaseDecision {
        val phaseChanged = phase != lastPhase
        val stopSfxOnTransition = phaseChanged && lastPhase != null && (
            phase == GamePhase.PAUSED ||
                phase == GamePhase.VICTORY ||
                phase == GamePhase.DEFEAT ||
                phase == GamePhase.READY
            )
        if (phaseChanged) {
            oneShotPlayedForPhase = false
            lastPhase = phase
        }

        if (!settings.musicEnabled || settings.audioStyle == AudioStyle.OFF) {
            val hadTrack = activeTrackKey != null
            activeTrackKey = null
            oneShotPlayedForPhase = false
            return AudioPhaseDecision(
                stopAllMusic = hadTrack || phaseChanged,
                stopAllSfx = stopSfxOnTransition,
            )
        }

        val target = trackKeyForPhase(phase)
        if (target == null) {
            return if (phase == GamePhase.PAUSED) {
                AudioPhaseDecision(
                    pauseActiveMusic = activeTrackKey != null,
                    stopAllSfx = stopSfxOnTransition,
                )
            } else {
                activeTrackKey = null
                AudioPhaseDecision(
                    stopAllMusic = true,
                    stopAllSfx = stopSfxOnTransition,
                )
            }
        }

        val vol = if (settings.audioStyle == AudioStyle.PC_SPEAKER_1984) 0.28f else 0.45f
        val needStopOld = activeTrackKey != null && activeTrackKey != target
        if (needStopOld || activeTrackKey != target) {
            activeTrackKey = target
        }

        val looping = isLoopingTrack(target)
        if (!looping) {
            return if (!oneShotPlayedForPhase) {
                oneShotPlayedForPhase = true
                AudioPhaseDecision(
                    stopAllMusic = needStopOld,
                    stopAllSfx = stopSfxOnTransition,
                    playTrackKey = target,
                    volume = vol,
                    isOneShot = true,
                )
            } else {
                // One-shot stinger already played for this phase entry; never restart it.
                AudioPhaseDecision(
                    stopAllMusic = false,
                    stopAllSfx = stopSfxOnTransition,
                    playTrackKey = null,
                    volume = vol,
                    isOneShot = true,
                )
            }
        }

        return AudioPhaseDecision(
            stopAllMusic = needStopOld,
            stopAllSfx = stopSfxOnTransition,
            playTrackKey = target,
            volume = vol,
            isOneShot = false,
        )
    }

    fun onStopAllMusic() {
        activeTrackKey = null
        oneShotPlayedForPhase = false
    }

    companion object {
        fun trackKeyForPhase(phase: GamePhase): String? = when (phase) {
            GamePhase.INTRO -> null
            GamePhase.READY, GamePhase.CAMPAIGN_SELECT, GamePhase.CUSTOM_BATTLE -> "title_war_march"
            GamePhase.STRATEGIC_MAP -> "strategic_campaign"
            GamePhase.TACTICAL_BATTLE -> "tactical_clash"
            GamePhase.VICTORY -> "victory_fanfare"
            GamePhase.DEFEAT -> "defeat_dirge"
            GamePhase.PAUSED -> null
        }

        fun isLoopingTrack(key: String): Boolean =
            key == "title_war_march" || key == "strategic_campaign" || key == "tactical_clash"
    }
}
