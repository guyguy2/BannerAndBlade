package com.happypuppy.bannerandblade.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.bannerandblade.render.StrategicMapRenderer
import com.happypuppy.bannerandblade.sim.ActiveModal
import com.happypuppy.bannerandblade.sim.AudioStyle
import com.happypuppy.bannerandblade.sim.BannerEngine
import com.happypuppy.bannerandblade.sim.CampaignCatalog
import com.happypuppy.bannerandblade.sim.ClassStance
import com.happypuppy.bannerandblade.sim.CommanderId
import com.happypuppy.bannerandblade.sim.CustomBiome
import com.happypuppy.bannerandblade.sim.CustomFormationLayout
import com.happypuppy.bannerandblade.sim.FormationId
import com.happypuppy.bannerandblade.sim.FortTrainingRate
import com.happypuppy.bannerandblade.sim.GamePhase
import com.happypuppy.bannerandblade.sim.HazardLevel
import com.happypuppy.bannerandblade.sim.Ruleset
import com.happypuppy.bannerandblade.sim.Side
import com.happypuppy.bannerandblade.sim.SimEvent
import com.happypuppy.bannerandblade.sim.SquadAndVisibilitySystem
import com.happypuppy.bannerandblade.sim.SupplyLength
import com.happypuppy.bannerandblade.sim.UnitType
import com.happypuppy.bannerandblade.ui.BannerHudAndModals
import com.happypuppy.bannerandblade.ui.StartupSplashController
import kotlin.math.hypot

/**
 * Pointer-isolated touch + hardware keyboard controller for Banner & Blade.
 * Handles tap-select, drag A* routing, drag-to-join, map pan/pinch, tactical class stance deck,
 * custom formation drag grid, and modal input isolation.
 */
class BannerInputController internal constructor(
    private val engine: BannerEngine,
    private val unprojectToWorld: (Float, Float, Vector2) -> Unit,
    private val worldToGrid: (Float, Float, BannerEngine) -> com.happypuppy.bannerandblade.sim.GridPos?,
    private val splash: StartupSplashController,
    private val getSplitTransfer: () -> SquadAndVisibilitySystem.SplitTransfer,
    private val setSplitTransfer: (SquadAndVisibilitySystem.SplitTransfer) -> Unit,
    private val onSaveRequested: () -> Unit,
    private val onResetProgressRequested: () -> Unit,
    private val onOpenPrivacy: () -> Unit,
    private val onRateApp: () -> Unit,
    private val onEvents: (List<SimEvent>) -> Unit,
    private val onToast: (String, Boolean) -> Unit,
    private val onExitApp: () -> Unit,
) : InputAdapter() {

    constructor(
        engine: BannerEngine,
        uiViewport: ExtendViewport,
        mapRenderer: StrategicMapRenderer,
        splash: StartupSplashController,
        hud: BannerHudAndModals,
        onSaveRequested: () -> Unit,
        onResetProgressRequested: () -> Unit,
        onOpenPrivacy: () -> Unit,
        onRateApp: () -> Unit,
        onEvents: (List<SimEvent>) -> Unit,
        onToast: (String, Boolean) -> Unit,
        onExitApp: () -> Unit,
    ) : this(
        engine = engine,
        unprojectToWorld = { sx, sy, out -> uiViewport.unproject(out.set(sx, sy)) },
        worldToGrid = { wx, wy, eng -> mapRenderer.worldToGrid(wx, wy, eng) },
        splash = splash,
        getSplitTransfer = { hud.splitTransfer },
        setSplitTransfer = { hud.splitTransfer = it },
        onSaveRequested = onSaveRequested,
        onResetProgressRequested = onResetProgressRequested,
        onOpenPrivacy = onOpenPrivacy,
        onRateApp = onRateApp,
        onEvents = onEvents,
        onToast = onToast,
        onExitApp = onExitApp,
    )

    private val scratchVec = Vector2()
    private val events = ArrayList<SimEvent>(8)

    private var activeDragPointer = -1
    private var draggingRoute = false
    private var panningMap = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    // Two-finger pinch zoom state
    private var pointer0Down = false
    private var pointer1Down = false
    private var p0X = 0f
    private var p0Y = 0f
    private var p1X = 0f
    private var p1Y = 0f
    private var lastPinchDist = 0f

    // Custom formation grid drag target ("K", "B", or "A")
    private var draggingFormationUnit: UnitType? = null

    fun resetTouchState() {
        pointer0Down = false
        pointer1Down = false
        lastPinchDist = 0f
        activeDragPointer = -1
        draggingRoute = false
        panningMap = false
        draggingFormationUnit = null
    }

    internal fun pendingEventBufferSize(): Int = events.size

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == 0) {
            pointer0Down = true; p0X = screenX.toFloat(); p0Y = screenY.toFloat()
        } else if (pointer == 1) {
            pointer1Down = true; p1X = screenX.toFloat(); p1Y = screenY.toFloat()
            if (pointer0Down) {
                lastPinchDist = hypot(p1X - p0X, p1Y - p0Y)
                draggingRoute = false
                panningMap = false
            }
            return true
        }

        if (splash.isActive) {
            if (splash.skip()) {
                engine.finishIntro()
                emit(SimEvent.UiClick)
            }
            return true
        }

        unprojectToWorld(screenX.toFloat(), screenY.toFloat(), scratchVec)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (engine.activeModal != ActiveModal.NONE) {
            return handleModalTouchDown(wx, wy, pointer)
        }

        return when (engine.phase) {
            GamePhase.INTRO -> { engine.finishIntro(); true }
            GamePhase.READY -> handleTitleTouch(wx, wy)
            GamePhase.CAMPAIGN_SELECT -> handleCampaignSelectTouch(wx, wy)
            GamePhase.CUSTOM_BATTLE -> handleCustomBattleTouch(wx, wy)
            GamePhase.STRATEGIC_MAP -> handleStrategicTouchDown(wx, wy, pointer)
            GamePhase.TACTICAL_BATTLE -> handleTacticalTouchDown(wx, wy)
            GamePhase.PAUSED -> handlePauseModalTouch(wx, wy)
            GamePhase.VICTORY, GamePhase.DEFEAT -> handleEndModalTouch(wx, wy)
        }
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (pointer == 0) { p0X = screenX.toFloat(); p0Y = screenY.toFloat() }
        else if (pointer == 1) { p1X = screenX.toFloat(); p1Y = screenY.toFloat() }

        if (pointer0Down && pointer1Down && engine.phase == GamePhase.STRATEGIC_MAP && !engine.overviewOpen) {
            val d = hypot(p1X - p0X, p1Y - p0Y)
            if (lastPinchDist > 1f) {
                val delta = (d - lastPinchDist) * 0.004f
                engine.mapZoom = (engine.mapZoom + delta).coerceIn(0.85f, 1.85f)
            }
            lastPinchDist = d
            return true
        }

        if (pointer != activeDragPointer) return false
        unprojectToWorld(screenX.toFloat(), screenY.toFloat(), scratchVec)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (engine.activeModal == ActiveModal.FORMATION_EDITOR && draggingFormationUnit != null) {
            updateCustomFormationDrag(wx, wy)
            return true
        }

        if (engine.phase == GamePhase.STRATEGIC_MAP && engine.activeModal == ActiveModal.NONE) {
            if (draggingRoute) {
                val grid = worldToGrid(wx, wy, engine)
                if (grid != null) {
                    engine.previewRouteForSelected(grid)
                }
                return true
            }
            if (panningMap && !engine.overviewOpen) {
                engine.mapPanX = (engine.mapPanX + (wx - lastTouchX)).coerceIn(-220f, 220f)
                engine.mapPanY = (engine.mapPanY + (wy - lastTouchY)).coerceIn(-140f, 140f)
                lastTouchX = wx
                lastTouchY = wy
                return true
            }
        }
        return false
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == 0) pointer0Down = false
        if (pointer == 1) pointer1Down = false
        if (pointer != activeDragPointer) return false

        unprojectToWorld(screenX.toFloat(), screenY.toFloat(), scratchVec)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (draggingRoute && engine.phase == GamePhase.STRATEGIC_MAP) {
            val grid = worldToGrid(wx, wy, engine)
            if (grid != null) {
                events.clear()
                if (engine.orderSelectedSquadTo(grid, events)) {
                    onEvents(events)
                }
            }
        }

        draggingFormationUnit = null
        draggingRoute = false
        panningMap = false
        activeDragPointer = -1
        return true
    }

    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == 0) pointer0Down = false
        if (pointer == 1) pointer1Down = false
        lastPinchDist = 0f
        if (pointer == activeDragPointer) {
            draggingFormationUnit = null
            draggingRoute = false
            panningMap = false
            activeDragPointer = -1
            engine.pathPreview = null
            engine.previewDestination = null
        }
        return true
    }

    override fun keyDown(keycode: Int): Boolean {
        if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
            if (engine.activeModal != ActiveModal.NONE) {
                engine.activeModal = ActiveModal.NONE
                emit(SimEvent.UiClick)
                return true
            }
            when (engine.phase) {
                GamePhase.STRATEGIC_MAP, GamePhase.TACTICAL_BATTLE -> {
                    events.clear()
                    engine.pauseGame(events)
                    onEvents(events)
                }
                GamePhase.PAUSED -> {
                    events.clear()
                    engine.resumeGame(events)
                    onEvents(events)
                }
                GamePhase.CAMPAIGN_SELECT, GamePhase.CUSTOM_BATTLE -> {
                    engine.returnToTitle()
                    emit(SimEvent.UiClick)
                }
                GamePhase.READY -> onExitApp()
                else -> Unit
            }
            return true
        }

        events.clear()
        when (keycode) {
            Input.Keys.SPACE, Input.Keys.P -> {
                if (engine.phase == GamePhase.STRATEGIC_MAP || engine.phase == GamePhase.TACTICAL_BATTLE) {
                    engine.pauseGame(events)
                } else if (engine.phase == GamePhase.PAUSED) {
                    engine.resumeGame(events)
                }
            }
            Input.Keys.V -> if (engine.phase == GamePhase.STRATEGIC_MAP && engine.activeEncounter == null) engine.toggleOverview(events)
            Input.Keys.Z -> if (engine.activeEncounter != null) engine.commandEncounterBattle(events)
            Input.Keys.J -> if (engine.phase == GamePhase.STRATEGIC_MAP && engine.activeEncounter == null) engine.joinSelectedWithNearest(events)
            Input.Keys.F -> if ((engine.phase == GamePhase.STRATEGIC_MAP && engine.activeEncounter == null) || engine.phase == GamePhase.TACTICAL_BATTLE) {
                val cur = engine.activeBattle?.playerFormation ?: engine.selectedSquad()?.formation ?: FormationId.ARCHER_GUARD
                val nextIdx = (cur.ordinal + 1) % 5
                engine.setPlayerFormation(FormationId.entries[nextIdx], events)
            }
            Input.Keys.NUM_1 -> if (engine.phase == GamePhase.STRATEGIC_MAP && engine.activeEncounter == null) engine.setSpeedScale(0f, events)
            Input.Keys.NUM_2 -> if (engine.phase == GamePhase.STRATEGIC_MAP && engine.activeEncounter == null) engine.setSpeedScale(0.5f, events)
            Input.Keys.NUM_3 -> if (engine.phase == GamePhase.STRATEGIC_MAP && engine.activeEncounter == null) engine.setSpeedScale(1.0f, events)
            Input.Keys.NUM_4 -> if (engine.phase == GamePhase.STRATEGIC_MAP && engine.activeEncounter == null) engine.setSpeedScale(2.0f, events)
            else -> return false
        }
        if (events.isNotEmpty()) onEvents(events)
        return true
    }

    private fun handleTitleTouch(wx: Float, wy: Float): Boolean {
        val lay = engine.layout
        when {
            lay.titleCampaignBtn.containsHit(wx, wy) -> { engine.openCampaignSelect(); emit(SimEvent.UiClick) }
            lay.titleCustomBtn.containsHit(wx, wy) -> { engine.openCustomBattleSetup(); emit(SimEvent.UiClick) }
            lay.titleSettingsBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.SETTINGS; emit(SimEvent.UiClick) }
            lay.titleAboutBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.ABOUT; emit(SimEvent.UiClick) }
        }
        return true
    }

    private fun handleCampaignSelectTouch(wx: Float, wy: Float): Boolean {
        val lay = engine.layout
        for (i in lay.campaignCardRects.indices) {
            if (lay.campaignCardRects[i].containsHit(wx, wy)) {
                val id = CampaignCatalog.campaigns[i].id
                if (id <= engine.saveData.unlockedCampaignId) {
                    engine.selectedCampaignId = id
                    emit(SimEvent.UiClick)
                } else {
                    onToast("Clear Campaign #${id - 1} to unlock!", true)
                    emit(SimEvent.UiClick)
                }
                return true
            }
        }
        if (lay.campaignBackBtn.containsHit(wx, wy)) {
            engine.returnToTitle()
            emit(SimEvent.UiClick)
        } else if (lay.campaignLaunchBtn.containsHit(wx, wy)) {
            engine.startCampaign(engine.selectedCampaignId)
            emit(SimEvent.BattleZoomStart)
        }
        return true
    }

    private fun handleCustomBattleTouch(wx: Float, wy: Float): Boolean {
        val lay = engine.layout
        val cfg = engine.customConfig
        when {
            lay.customSeedPrevBtn.containsHit(wx, wy) -> { cfg.seed = (cfg.seed - 1L).coerceAtLeast(1L); emit(SimEvent.UiClick) }
            lay.customSeedNextBtn.containsHit(wx, wy) -> { cfg.seed += 1L; emit(SimEvent.UiClick) }
            lay.customBiomeBtn.containsHit(wx, wy) -> {
                cfg.biome = CustomBiome.entries[(cfg.biome.ordinal + 1) % CustomBiome.entries.size]
                emit(SimEvent.UiClick)
            }
            lay.customCommanderBtn.containsHit(wx, wy) -> {
                cfg.commander = CommanderId.entries[(cfg.commander.ordinal + 1) % CommanderId.entries.size]
                emit(SimEvent.UiClick)
            }
            lay.customSupplyBtn.containsHit(wx, wy) -> {
                cfg.supplyLength = SupplyLength.entries[(cfg.supplyLength.ordinal + 1) % SupplyLength.entries.size]
                emit(SimEvent.UiClick)
            }
            lay.customFortBtn.containsHit(wx, wy) -> {
                cfg.fortTrainingRate = FortTrainingRate.entries[(cfg.fortTrainingRate.ordinal + 1) % FortTrainingRate.entries.size]
                emit(SimEvent.UiClick)
            }
            lay.customWaterBtn.containsHit(wx, wy) -> {
                cfg.waterDanger = HazardLevel.entries[(cfg.waterDanger.ordinal + 1) % HazardLevel.entries.size]
                emit(SimEvent.UiClick)
            }
            lay.customMountainBtn.containsHit(wx, wy) -> {
                cfg.mountainDanger = HazardLevel.entries[(cfg.mountainDanger.ordinal + 1) % HazardLevel.entries.size]
                emit(SimEvent.UiClick)
            }
            lay.customFogBtn.containsHit(wx, wy) -> {
                cfg.fogOfWar = !cfg.fogOfWar
                emit(SimEvent.UiClick)
            }
            lay.customBackBtn.containsHit(wx, wy) -> { engine.returnToTitle(); emit(SimEvent.UiClick) }
            lay.customLaunchBtn.containsHit(wx, wy) -> { engine.startCustomBattle(cfg); emit(SimEvent.BattleZoomStart) }
        }
        return true
    }

    private fun handleStrategicTouchDown(wx: Float, wy: Float, pointer: Int): Boolean {
        val lay = engine.layout
        events.clear()

        // 1. Encounter ribbon isolates strategic actions (allow only encounter CTAs, Pause, and Settings)
        if (engine.activeEncounter != null) {
            when {
                lay.encounterCommandBtn.containsHit(wx, wy) -> {
                    engine.commandEncounterBattle(events); onEvents(events)
                }
                lay.encounterAutoBtn.containsHit(wx, wy) -> {
                    engine.autoResolveEncounter(events); onSaveRequested(); onEvents(events)
                }
                lay.encounterRetreatBtn.containsHit(wx, wy) -> {
                    engine.retreatEncounter(events); onEvents(events)
                }
                lay.pauseBtn.containsHit(wx, wy) -> {
                    engine.pauseGame(events); onEvents(events)
                }
                lay.settingsBtn.containsHit(wx, wy) -> {
                    engine.activeModal = ActiveModal.SETTINGS; emit(SimEvent.UiClick)
                }
            }
            return true
        }

        // 2. Top HUD & speed controls
        when {
            lay.overviewBtn.containsHit(wx, wy) -> { engine.toggleOverview(events); onEvents(events); return true }
            lay.pauseBtn.containsHit(wx, wy) -> { engine.pauseGame(events); onEvents(events); return true }
            lay.settingsBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.SETTINGS; emit(SimEvent.UiClick); return true }
        }
        for (i in 0 until 4) {
            if (lay.speedButtons[i].containsHit(wx, wy)) {
                engine.setSpeedScale(SPEEDS[i], events)
                onEvents(events)
                return true
            }
        }

        // 3. Squad Roster strip chips
        val playerSquads = engine.squads.filter { it.side == Side.PLAYER && it.totalSoldiers > 0 }
        for (i in 0 until minOf(playerSquads.size, lay.rosterChips.size)) {
            if (lay.rosterChips[i].containsHit(wx, wy)) {
                engine.selectedSquadId = playerSquads[i].id
                engine.pathPreview = null
                emit(SimEvent.UiClick)
                return true
            }
        }

        // 4. Bottom contextual command rail
        when {
            lay.stratSplitBtn.containsHit(wx, wy) -> {
                val sq = engine.selectedSquad()
                if (sq != null && sq.totalSoldiers > 1) {
                    setSplitTransfer(
                        SquadAndVisibilitySystem.SplitTransfer(
                            knights = if (sq.knights > 1) 1 else 0,
                            barbarians = if (sq.knights <= 1 && sq.barbarians > 1) 1 else 0,
                            archers = if (sq.knights <= 1 && sq.barbarians <= 1 && sq.archers > 1) 1 else 0,
                            spies = if (sq.spies > 0 && sq.armedSoldiers > 0) 1 else 0,
                        )
                    )
                    engine.activeModal = ActiveModal.SPLIT_SQUAD
                } else {
                    onToast("Need 2+ soldiers to split squad", true)
                }
                emit(SimEvent.UiClick)
                return true
            }
            lay.stratJoinBtn.containsHit(wx, wy) -> {
                if (!engine.joinSelectedWithNearest(events)) {
                    onToast("Move an ally adjacent (<=14 cap) to join", true)
                }
                onEvents(events)
                return true
            }
            lay.stratFormationBtn.containsHit(wx, wy) -> {
                engine.activeModal = ActiveModal.FORMATION_EDITOR
                emit(SimEvent.UiClick)
                return true
            }
            lay.stratHaltBtn.containsHit(wx, wy) -> {
                engine.haltSelectedSquad(events)
                onEvents(events)
                return true
            }
            lay.stratOverviewBtn.containsHit(wx, wy) -> {
                engine.toggleOverview(events)
                onEvents(events)
                return true
            }
        }

        // 5. Playfield tap/drag
        if (lay.playfieldRect.contains(wx, wy)) {
            activeDragPointer = pointer
            lastTouchX = wx
            lastTouchY = wy

            val grid = worldToGrid(wx, wy, engine)
            if (grid != null) {
                val tappedFriend = playerSquads.firstOrNull {
                    hypot((it.worldX - (grid.x + 0.5f)), (it.worldY - (grid.y + 0.5f))) <= 0.85f
                }
                if (tappedFriend != null) {
                    engine.selectedSquadId = tappedFriend.id
                    draggingRoute = true
                    engine.previewRouteForSelected(grid)
                    emit(SimEvent.UiClick)
                    return true
                }
                if (engine.selectedSquad() != null) {
                    draggingRoute = true
                    engine.previewRouteForSelected(grid)
                    return true
                }
            }
            panningMap = true
            return true
        }
        return false
    }

    private fun handleTacticalTouchDown(wx: Float, wy: Float): Boolean {
        val lay = engine.layout
        events.clear()
        when {
            lay.pauseBtn.containsHit(wx, wy) -> engine.pauseGame(events)
            lay.settingsBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.SETTINGS; events.add(SimEvent.UiClick) }
            lay.knightAdvanceBtn.containsHit(wx, wy) -> engine.setClassStance(UnitType.KNIGHT, ClassStance.ADVANCE, events)
            lay.knightHoldBtn.containsHit(wx, wy) -> engine.setClassStance(UnitType.KNIGHT, ClassStance.HOLD, events)
            lay.barbAdvanceBtn.containsHit(wx, wy) -> engine.setClassStance(UnitType.BARBARIAN, ClassStance.ADVANCE, events)
            lay.barbHoldBtn.containsHit(wx, wy) -> engine.setClassStance(UnitType.BARBARIAN, ClassStance.HOLD, events)
            lay.archerVolleyBtn.containsHit(wx, wy) -> engine.setClassStance(UnitType.ARCHER, ClassStance.VOLLEY, events)
            lay.archerHoldFireBtn.containsHit(wx, wy) -> engine.setClassStance(UnitType.ARCHER, ClassStance.HOLD_FIRE, events)
            lay.tacticalFormationBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.FORMATION_EDITOR; events.add(SimEvent.UiClick) }
            lay.tacticalRetreatAllBtn.containsHit(wx, wy) -> engine.retreatAllTactical(events)
        }
        if (events.isNotEmpty()) onEvents(events)
        return true
    }

    private fun handlePauseModalTouch(wx: Float, wy: Float): Boolean {
        val lay = engine.layout
        events.clear()
        when {
            lay.pausePrimaryBtn.containsHit(wx, wy) -> { engine.resumeGame(events); onEvents(events) }
            lay.pauseSecondaryBtn.containsHit(wx, wy) -> {
                if (engine.currentCampaign.id == 100) engine.startCustomBattle(engine.customConfig)
                else engine.startCampaign(engine.currentCampaign.id)
                emit(SimEvent.BattleZoomStart)
            }
            lay.pauseTertiaryBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.SETTINGS; emit(SimEvent.UiClick) }
            lay.pauseQuaternaryBtn.containsHit(wx, wy) -> { engine.returnToTitle(); emit(SimEvent.UiClick) }
        }
        return true
    }

    private fun handleEndModalTouch(wx: Float, wy: Float): Boolean {
        val lay = engine.layout
        onSaveRequested()
        when {
            lay.endPrimaryBtn.containsHit(wx, wy) -> {
                if (engine.phase == GamePhase.VICTORY && engine.currentCampaign.id in 1..9) {
                    engine.startCampaign(engine.currentCampaign.id + 1)
                } else if (engine.currentCampaign.id == 100) {
                    engine.startCustomBattle(engine.customConfig)
                } else {
                    engine.startCampaign(engine.currentCampaign.id)
                }
                emit(SimEvent.BattleZoomStart)
            }
            lay.endSecondaryBtn.containsHit(wx, wy) -> {
                engine.openCampaignSelect()
                emit(SimEvent.UiClick)
            }
        }
        return true
    }

    private fun handleModalTouchDown(wx: Float, wy: Float, pointer: Int): Boolean {
        when (engine.activeModal) {
            ActiveModal.SETTINGS -> handleSettingsTouch(wx, wy)
            ActiveModal.ABOUT -> handleAboutTouch(wx, wy)
            ActiveModal.RESET_CONFIRM -> handleResetConfirmTouch(wx, wy)
            ActiveModal.FORMATION_EDITOR -> handleFormationTouch(wx, wy, pointer)
            ActiveModal.SPLIT_SQUAD -> handleSplitTouch(wx, wy)
            ActiveModal.NONE -> Unit
        }
        return true
    }

    private fun handleSettingsTouch(wx: Float, wy: Float) {
        val lay = engine.layout
        val s = engine.settings
        when {
            lay.setAudioStyleBtn.containsHit(wx, wy) -> {
                s.audioStyle = AudioStyle.entries[(s.audioStyle.ordinal + 1) % AudioStyle.entries.size]
                onSaveRequested(); emit(SimEvent.UiClick)
            }
            lay.setMusicBtn.containsHit(wx, wy) -> { s.musicEnabled = !s.musicEnabled; onSaveRequested(); emit(SimEvent.UiClick) }
            lay.setSfxBtn.containsHit(wx, wy) -> { s.sfxEnabled = !s.sfxEnabled; onSaveRequested(); emit(SimEvent.UiClick) }
            lay.setHapticsBtn.containsHit(wx, wy) -> { s.hapticsEnabled = !s.hapticsEnabled; onSaveRequested(); emit(SimEvent.UiClick) }
            lay.setRulesetBtn.containsHit(wx, wy) -> {
                s.ruleset = if (s.ruleset == Ruleset.TACTICAL_16BIT) Ruleset.CLASSIC_1984 else Ruleset.TACTICAL_16BIT
                onSaveRequested(); emit(SimEvent.UiClick)
            }
            lay.setAutoPauseBtn.containsHit(wx, wy) -> { s.autoPauseOnEncounter = !s.autoPauseOnEncounter; onSaveRequested(); emit(SimEvent.UiClick) }
            lay.setReducedMotionBtn.containsHit(wx, wy) -> {
                if (engine.systemReducedMotion) {
                    onToast("Enabled by Android system settings", false)
                    emit(SimEvent.UiClick)
                } else {
                    s.reducedMotion = !s.reducedMotion
                    onSaveRequested()
                    emit(SimEvent.UiClick)
                }
            }
            lay.setAboutBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.ABOUT; emit(SimEvent.UiClick) }
            lay.setResetBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.RESET_CONFIRM; emit(SimEvent.UiClick) }
            lay.setCloseBtn.containsHit(wx, wy) || lay.setModalCloseXBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.NONE; onSaveRequested(); emit(SimEvent.UiClick) }
        }
    }

    private fun handleAboutTouch(wx: Float, wy: Float) {
        val lay = engine.layout
        when {
            lay.aboutPrivacyBtn.containsHit(wx, wy) -> { onOpenPrivacy(); emit(SimEvent.UiClick) }
            lay.aboutRateBtn.containsHit(wx, wy) -> { onRateApp(); emit(SimEvent.UiClick) }
            lay.aboutCloseBtn.containsHit(wx, wy) || lay.aboutModalCloseXBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.NONE; emit(SimEvent.UiClick) }
        }
    }

    private fun handleResetConfirmTouch(wx: Float, wy: Float) {
        val lay = engine.layout
        when {
            lay.resetCancelBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.SETTINGS; emit(SimEvent.UiClick) }
            lay.resetConfirmBtn.containsHit(wx, wy) -> {
                onResetProgressRequested()
                engine.activeModal = ActiveModal.NONE
                onToast("Progress reset", false)
                emit(SimEvent.UiClick)
            }
        }
    }

    private fun handleFormationTouch(wx: Float, wy: Float, pointer: Int) {
        val lay = engine.layout
        for (i in 0 until 9) {
            if (lay.formationSlotRects[i].containsHit(wx, wy)) {
                events.clear()
                engine.setPlayerFormation(FormationId.entries[i], events)
                onSaveRequested()
                onEvents(events)
                return
            }
        }
        if (lay.formationGridRect.contains(wx, wy)) {
            val current = engine.activeBattle?.playerFormation ?: engine.selectedSquad()?.formation ?: FormationId.ARCHER_GUARD
            if (current.isCustom) {
                val custom = engine.saveData.customFormations[current] ?: CustomFormationLayout(current)
                val grid = lay.formationGridRect
                val dK = hypot(grid.x + grid.w * custom.knightX - wx, grid.y + grid.h * custom.knightY - wy)
                val dB = hypot(grid.x + grid.w * custom.barbarianX - wx, grid.y + grid.h * custom.barbarianY - wy)
                val dA = hypot(grid.x + grid.w * custom.archerX - wx, grid.y + grid.h * custom.archerY - wy)
                var bestUnit = UnitType.KNIGHT
                var bestDist = dK
                if (dB < bestDist) { bestDist = dB; bestUnit = UnitType.BARBARIAN }
                if (dA < bestDist) { bestDist = dA; bestUnit = UnitType.ARCHER }
                if (bestDist <= FORMATION_MARKER_GRAB_RADIUS) {
                    activeDragPointer = pointer
                    draggingFormationUnit = bestUnit
                    updateCustomFormationDrag(wx, wy)
                }
            } else {
                onToast("Select slots 6-9 to customize positions", true)
            }
            return
        }
        if (lay.formationCloseBtn.containsHit(wx, wy)) {
            engine.activeModal = ActiveModal.NONE
            onSaveRequested()
            emit(SimEvent.UiClick)
        }
    }

    private fun updateCustomFormationDrag(wx: Float, wy: Float) {
        val current = engine.activeBattle?.playerFormation ?: engine.selectedSquad()?.formation ?: return
        if (!current.isCustom) return
        val grid = engine.layout.formationGridRect
        val nx = ((wx - grid.x) / grid.w).coerceIn(0.08f, 0.92f)
        val ny = ((wy - grid.y) / grid.h).coerceIn(0.12f, 0.88f)
        val prev = engine.saveData.customFormations[current] ?: CustomFormationLayout(current)
        val updated = when (draggingFormationUnit) {
            UnitType.KNIGHT -> prev.copy(knightX = nx, knightY = ny)
            UnitType.BARBARIAN -> prev.copy(barbarianX = nx, barbarianY = ny)
            UnitType.ARCHER -> prev.copy(archerX = nx, archerY = ny)
            else -> prev
        }
        engine.saveData.customFormations[current] = updated
        events.clear()
        engine.setPlayerFormation(current, events)
    }

    private fun handleSplitTouch(wx: Float, wy: Float) {
        val sq = engine.selectedSquad() ?: run { engine.activeModal = ActiveModal.NONE; return }
        val lay = engine.layout
        val tr = getSplitTransfer()
        fun canAdd(delta: Int): Boolean = tr.total + delta < sq.totalSoldiers

        val next = when {
            lay.splitKnightsMinus.containsHit(wx, wy) && tr.knights > 0 -> tr.copy(knights = tr.knights - 1)
            lay.splitKnightsPlus.containsHit(wx, wy) && tr.knights < sq.knights && canAdd(1) -> tr.copy(knights = tr.knights + 1)
            lay.splitBarbMinus.containsHit(wx, wy) && tr.barbarians > 0 -> tr.copy(barbarians = tr.barbarians - 1)
            lay.splitBarbPlus.containsHit(wx, wy) && tr.barbarians < sq.barbarians && canAdd(1) -> tr.copy(barbarians = tr.barbarians + 1)
            lay.splitArchMinus.containsHit(wx, wy) && tr.archers > 0 -> tr.copy(archers = tr.archers - 1)
            lay.splitArchPlus.containsHit(wx, wy) && tr.archers < sq.archers && canAdd(1) -> tr.copy(archers = tr.archers + 1)
            lay.splitSpyMinus.containsHit(wx, wy) && tr.spies > 0 -> tr.copy(spies = tr.spies - 1)
            lay.splitSpyPlus.containsHit(wx, wy) && tr.spies < sq.spies && canAdd(1) -> tr.copy(spies = tr.spies + 1)
            lay.splitCancelBtn.containsHit(wx, wy) -> { engine.activeModal = ActiveModal.NONE; emit(SimEvent.UiClick); return }
            lay.splitConfirmBtn.containsHit(wx, wy) -> {
                events.clear()
                val child = engine.splitSelectedSquad(tr, events)
                if (child == null) onToast("Cannot split squad (20-squad cap or invalid count)", true)
                engine.activeModal = ActiveModal.NONE
                onEvents(events)
                return
            }
            else -> return
        }
        setSplitTransfer(next)
        emit(SimEvent.UiClick)
    }

    private fun emit(event: SimEvent) {
        events.clear()
        events.add(event)
        onEvents(events)
    }

    companion object {
        const val FORMATION_MARKER_GRAB_RADIUS = 48f
        private val SPEEDS = floatArrayOf(0f, 0.5f, 1.0f, 2.0f)
    }
}
