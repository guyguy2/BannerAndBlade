package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AudioPhasePlannerTest {

    @Test
    fun victoryAndDefeatOneShotStingersPlayOnlyOncePerPhaseEntry() {
        val planner = AudioPhasePlanner()
        val settings = GameSettings(musicEnabled = true, audioStyle = AudioStyle.ORCHESTRAL_16BIT)

        // Start in strategic map (looping)
        val strat = planner.update(GamePhase.STRATEGIC_MAP, settings)
        assertEquals("strategic_campaign", strat.playTrackKey)
        assertFalse(strat.isOneShot)

        // Enter VICTORY: stops old track & stale SFX, triggers victory_fanfare once
        val vic1 = planner.update(GamePhase.VICTORY, settings)
        assertTrue(vic1.stopAllMusic)
        assertTrue(vic1.stopAllSfx)
        assertEquals("victory_fanfare", vic1.playTrackKey)
        assertTrue(vic1.isOneShot)

        // Subsequent frames in VICTORY must NEVER restart victory_fanfare
        val vic2 = planner.update(GamePhase.VICTORY, settings)
        assertFalse(vic2.stopAllMusic)
        assertFalse(vic2.stopAllSfx)
        assertNull(vic2.playTrackKey)

        // Transition to DEFEAT plays defeat_dirge once and not again on subsequent frames
        val def1 = planner.update(GamePhase.DEFEAT, settings)
        assertTrue(def1.stopAllMusic)
        assertTrue(def1.stopAllSfx)
        assertEquals("defeat_dirge", def1.playTrackKey)
        assertTrue(def1.isOneShot)

        val def2 = planner.update(GamePhase.DEFEAT, settings)
        assertNull(def2.playTrackKey)
    }

    @Test
    fun pauseStopsSfxAndReturningToReadyStopsPausedTrack() {
        val planner = AudioPhasePlanner()
        val settings = GameSettings(musicEnabled = true)

        planner.update(GamePhase.TACTICAL_BATTLE, settings)

        val paused = planner.update(GamePhase.PAUSED, settings)
        assertTrue(paused.pauseActiveMusic)
        assertTrue(paused.stopAllSfx)
        assertNull(paused.playTrackKey)

        // Returning from PAUSED to READY must stop the paused tactical track and clear old SFX
        val ready = planner.update(GamePhase.READY, settings)
        assertTrue(ready.stopAllMusic)
        assertTrue(ready.stopAllSfx)
        assertEquals("title_war_march", ready.playTrackKey)
    }

    @Test
    fun disablingMusicStopsAllMusicAndClearsActiveKey() {
        val planner = AudioPhasePlanner()
        val on = GameSettings(musicEnabled = true)
        val off = GameSettings(musicEnabled = false)

        planner.update(GamePhase.STRATEGIC_MAP, on)
        assertEquals("strategic_campaign", planner.activeKey())

        val muted = planner.update(GamePhase.STRATEGIC_MAP, off)
        assertTrue(muted.stopAllMusic)
        assertNull(muted.playTrackKey)
        assertNull(planner.activeKey())
    }

    @Test
    fun audioPhasePlannerHasZeroAndroidOrGdxImports() {
        val f = listOf(
            File("src/main/java/com/happypuppy/bannerandblade/sim/AudioPhasePlanner.kt"),
            File("app/src/main/java/com/happypuppy/bannerandblade/sim/AudioPhasePlanner.kt"),
        ).first { it.exists() }
        val src = f.readText()
        assertFalse(src.contains("import android."))
        assertFalse(src.contains("import com.badlogic.gdx."))
    }
}
