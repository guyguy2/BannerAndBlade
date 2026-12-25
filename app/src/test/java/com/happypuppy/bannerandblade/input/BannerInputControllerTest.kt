package com.happypuppy.bannerandblade.input

import com.happypuppy.bannerandblade.sim.ActiveModal
import com.happypuppy.bannerandblade.sim.BannerEngine
import com.happypuppy.bannerandblade.sim.FormationId
import com.happypuppy.bannerandblade.sim.GamePhase
import com.happypuppy.bannerandblade.sim.GridPos
import com.happypuppy.bannerandblade.sim.Side
import com.happypuppy.bannerandblade.sim.SimEvent
import com.happypuppy.bannerandblade.sim.SquadAndVisibilitySystem
import com.happypuppy.bannerandblade.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BannerInputControllerTest {

    private fun createHarness(engine: BannerEngine): Pair<BannerInputController, MutableList<String>> {
        val splash = StartupSplashController().apply { skip() }
        var splitTransfer = SquadAndVisibilitySystem.SplitTransfer()
        val toasts = mutableListOf<String>()
        val controller = BannerInputController(
            engine = engine,
            unprojectToWorld = { sx, sy, out -> out.set(sx, sy) },
            worldToGrid = { wx, wy, _ -> GridPos((wx / 40f).toInt().coerceIn(0, 17), (wy / 40f).toInt().coerceIn(0, 10)) },
            splash = splash,
            getSplitTransfer = { splitTransfer },
            setSplitTransfer = { splitTransfer = it },
            onSaveRequested = {},
            onResetProgressRequested = {},
            onOpenPrivacy = {},
            onRateApp = {},
            onEvents = {},
            onToast = { msg, _ -> toasts.add(msg) },
            onExitApp = {},
        )
        return controller to toasts
    }

    @Test
    fun encounterRibbonIsolatesStrategicControlsAndConsumesCardTaps() {
        val engine = BannerEngine(seed = 12L)
        engine.layout.recompute(960f, 540f)
        engine.startCampaign(1)
        val p = engine.squads.first { it.side == Side.PLAYER }
        val p2 = engine.squads.filter { it.side == Side.PLAYER }[1]
        val e = engine.squads.first { it.side == Side.ENEMY }
        p.worldX = 8.0f; p.worldY = 5.5f
        p2.worldX = 8.5f; p2.worldY = 5.5f
        e.worldX = 8.3f; e.worldY = 5.5f
        engine.selectedSquadId = p.id

        engine.step(0.02f, mutableListOf())
        assertNotNull(engine.activeEncounter)

        val (controller, _) = createHarness(engine)
        val lay = engine.layout

        // Tapping Split, Join, Roster chip 1, or upper encounterCard must NOT leak through
        controller.touchDown(lay.stratSplitBtn.centerX.toInt(), lay.stratSplitBtn.centerY.toInt(), 0, 0)
        assertEquals(ActiveModal.NONE, engine.activeModal)

        controller.touchDown(lay.stratJoinBtn.centerX.toInt(), lay.stratJoinBtn.centerY.toInt(), 0, 0)
        assertTrue(engine.squads.any { it.id == p.id })

        controller.touchDown(lay.rosterChips[1].centerX.toInt(), lay.rosterChips[1].centerY.toInt(), 0, 0)
        assertEquals(p.id, engine.selectedSquadId)

        // Upper half of encounterCard outside the 3 buttons must be consumed safely
        controller.touchDown(lay.encounterCard.centerX.toInt(), (lay.encounterCard.y + lay.encounterCard.h - 10f).toInt(), 0, 0)
        assertNotNull(engine.activeEncounter)
        assertEquals(GamePhase.STRATEGIC_MAP, engine.phase)
    }

    @Test
    fun formationDragRequiresGrabRadiusAndDoesNotGrowEventBufferUnboundedly() {
        val engine = BannerEngine(seed = 7L)
        engine.layout.recompute(960f, 540f)
        engine.startCampaign(1)
        engine.setPlayerFormation(FormationId.CUSTOM_6, mutableListOf())
        engine.activeModal = ActiveModal.FORMATION_EDITOR

        val (controller, _) = createHarness(engine)
        val grid = engine.layout.formationGridRect
        val before = engine.saveData.customFormations[FormationId.CUSTOM_6]!!.copy()

        // Tapping far away from all K/B/A markers (top-left corner of grid) must NOT teleport a marker
        val farX = (grid.x + 10f).toInt()
        val farY = (grid.y + grid.h - 10f).toInt()
        controller.touchDown(farX, farY, 0, 0)
        val afterFarTap = engine.saveData.customFormations[FormationId.CUSTOM_6]!!
        assertEquals(before.knightX, afterFarTap.knightX, 0.001f)
        assertEquals(before.barbarianX, afterFarTap.barbarianX, 0.001f)
        assertEquals(before.archerX, afterFarTap.archerX, 0.001f)

        // Grabbing near Knight marker and dragging 50 times must keep event buffer bounded (<= 1)
        val kx = (grid.x + grid.w * before.knightX).toInt()
        val ky = (grid.y + grid.h * before.knightY).toInt()
        controller.touchDown(kx, ky, 0, 0)
        repeat(50) { step ->
            controller.touchDragged(kx - step, ky, 0)
        }
        assertTrue(
            "Formation drag event buffer must stay bounded, got ${controller.pendingEventBufferSize()}",
            controller.pendingEventBufferSize() <= 1,
        )
    }

    @Test
    fun touchCancelledAndResetTouchStatePreventStuckPinchZoom() {
        val engine = BannerEngine(seed = 3L)
        engine.layout.recompute(960f, 540f)
        engine.startCampaign(1)
        val (controller, _) = createHarness(engine)

        // Pointer 0 down then cancelled by OS gesture; subsequent pointer 1 drag must NOT trigger pinch zoom
        val zoomBefore = engine.mapZoom
        controller.touchDown(400, 300, 0, 0)
        controller.touchCancelled(400, 300, 0, 0)
        controller.touchDown(600, 300, 1, 0)
        controller.touchDragged(750, 300, 1)
        assertEquals("Cancelled pointer 0 must not leave pinch state stuck", zoomBefore, engine.mapZoom, 0.0001f)

        // Lifecycle pause resetTouchState() clears both pointers
        controller.touchDown(400, 300, 0, 0)
        controller.resetTouchState()
        controller.touchDown(600, 300, 1, 0)
        controller.touchDragged(750, 300, 1)
        assertEquals("resetTouchState() must clear stuck pointer state", zoomBefore, engine.mapZoom, 0.0001f)
    }

    @Test
    fun systemReducedMotionKeepsUserPreferenceUntouchedWhenTappedInSettings() {
        val engine = BannerEngine(seed = 5L)
        engine.layout.recompute(960f, 540f)
        engine.settings.reducedMotion = false
        engine.systemReducedMotion = true
        engine.activeModal = ActiveModal.SETTINGS

        val (controller, toasts) = createHarness(engine)
        val btn = engine.layout.setReducedMotionBtn
        controller.touchDown(btn.centerX.toInt(), btn.centerY.toInt(), 0, 0)

        assertFalse("Saved user reducedMotion preference must not be overwritten", engine.exportSaveData().settings.reducedMotion)
        assertTrue("Effective reducedMotion must reflect system toggle", engine.effectiveReducedMotion)
        assertTrue("Expected informational toast when OS controls reduced motion", toasts.isNotEmpty())
    }
}
