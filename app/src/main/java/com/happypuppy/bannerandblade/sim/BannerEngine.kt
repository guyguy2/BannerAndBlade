package com.happypuppy.bannerandblade.sim

import kotlin.math.hypot

/**
 * Pure-Kotlin fixed-timestep engine driving strategic maneuver warfare,
 * tactical combat zoom, dual rulesets (TACTICAL_16BIT / CLASSIC_1984), and campaign progression.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
class BannerEngine(seed: Long = 198401L) {

    val layout = BannerLayout()
    val prng = SplitMix64(seed)

    var phase: GamePhase = GamePhase.INTRO
        private set
    var phaseBeforePause: GamePhase = GamePhase.STRATEGIC_MAP
        private set
    var activeModal: ActiveModal = ActiveModal.NONE

    var saveData: SaveData = SaveData()
        private set
    val settings: GameSettings
        get() = saveData.settings

    // Non-persisted live OS Reduced Motion override (never mutates saved settings.reducedMotion)
    var systemReducedMotion: Boolean = false
    val effectiveReducedMotion: Boolean
        get() = settings.reducedMotion || systemReducedMotion

    var currentCampaign: CampaignSpec = CampaignCatalog.campaigns.first()
        private set
    var map: WarMap = currentCampaign.mapFactory()
        private set
    val squads: MutableList<SquadState> = currentCampaign.initialSquadsFactory().toMutableList()

    var selectedSquadId: Int? = null
    var selectedCampaignId: Int = 1
    var customConfig: CustomBattleConfig = CustomBattleConfig()
    var overviewOpen: Boolean = false
    var timeScale: Float = 1.0f
    var activeEncounter: EncounterState? = null
    var activeBattle: TacticalBattleState? = null
    var pathPreview: PathPreview? = null
    var previewDestination: GridPos? = null

    // Camera pan/zoom state on Strategic Map
    var mapZoom: Float = 1.0f
    var mapPanX: Float = 0f
    var mapPanY: Float = 0f

    var victoryReason: String = ""
        private set
    var lastEarnedStars: Int = 0
        private set
    var elapsedCampaignSeconds: Float = 0f
        private set

    private var accumulator: Float = 0f
    private var aiTickAccum: Float = 0f
    private var marchAudioAccum: Float = 0f
    private var nextSquadIdCounter: Int = 10

    // Dirty-flag HUD tracking
    var hudDirty: Boolean = true

    fun loadSaveData(data: SaveData) {
        saveData = data
        selectedCampaignId = data.unlockedCampaignId.coerceIn(1, CampaignCatalog.campaigns.size)
        hudDirty = true
    }

    fun exportSaveData(): SaveData = saveData

    fun finishIntro() {
        if (phase == GamePhase.INTRO) {
            phase = GamePhase.READY
            hudDirty = true
        }
    }

    fun openCampaignSelect() {
        activeModal = ActiveModal.NONE
        phase = GamePhase.CAMPAIGN_SELECT
        hudDirty = true
    }

    fun openCustomBattleSetup() {
        activeModal = ActiveModal.NONE
        phase = GamePhase.CUSTOM_BATTLE
        hudDirty = true
    }

    fun returnToTitle() {
        activeModal = ActiveModal.NONE
        activeEncounter = null
        activeBattle = null
        overviewOpen = false
        phase = GamePhase.READY
        hudDirty = true
    }

    fun startCampaign(campaignId: Int) {
        val spec = CampaignCatalog.campaignById(campaignId)
        startSpec(spec)
    }

    fun startCustomBattle(config: CustomBattleConfig = customConfig) {
        customConfig = config.copy()
        val spec = CampaignCatalog.generateCustomCampaign(customConfig)
        startSpec(spec)
    }

    private fun startSpec(spec: CampaignSpec) {
        currentCampaign = spec
        map = spec.mapFactory()
        // In CLASSIC 1984 mode, Fog of War is strictly enabled as in the 1984 ruleset
        if (settings.ruleset == Ruleset.CLASSIC_1984) {
            map.fogOfWar = true
        }
        squads.clear()
        squads.addAll(spec.initialSquadsFactory())
        nextSquadIdCounter = (squads.maxOfOrNull { it.id } ?: 10) + 1
        selectedSquadId = squads.firstOrNull { it.side == Side.PLAYER }?.id
        activeEncounter = null
        activeBattle = null
        pathPreview = null
        previewDestination = null
        overviewOpen = false
        activeModal = ActiveModal.NONE
        timeScale = 1.0f
        elapsedCampaignSeconds = 0f
        victoryReason = ""
        lastEarnedStars = 0
        mapZoom = 1.0f
        mapPanX = 0f
        mapPanY = 0f
        TerrainAndSupplySystem.updateSupplyLinks(map, squads)
        phase = GamePhase.STRATEGIC_MAP
        hudDirty = true
    }

    fun step(rawDt: Float, outEvents: MutableList<SimEvent>) {
        val dt = rawDt.coerceIn(0f, MAX_FRAME_DT)
        if (activeModal != ActiveModal.NONE) return
        if (phase != GamePhase.STRATEGIC_MAP && phase != GamePhase.TACTICAL_BATTLE) return
        if (overviewOpen || timeScale <= 0f) return

        // If encounter banner is visible in strategic map and auto-pause is on, wait for player choice
        if (phase == GamePhase.STRATEGIC_MAP && activeEncounter != null) {
            if (!settings.autoPauseOnEncounter) {
                val enc = activeEncounter!!
                val updated = enc.copy(autoCountdown = enc.autoCountdown - dt)
                if (updated.autoCountdown <= 0f) {
                    autoResolveEncounter(outEvents)
                } else {
                    activeEncounter = updated
                }
            }
            return
        }

        val scaledDt = dt * timeScale
        accumulator += scaledDt
        var substeps = 0
        while (accumulator >= STEP && substeps < MAX_SUBSTEPS) {
            fixedStep(STEP, outEvents)
            accumulator -= STEP
            substeps++
        }
    }

    private fun fixedStep(dt: Float, outEvents: MutableList<SimEvent>) {
        when (phase) {
            GamePhase.STRATEGIC_MAP -> stepStrategic(dt, outEvents)
            GamePhase.TACTICAL_BATTLE -> stepTactical(dt, outEvents)
            else -> Unit
        }
    }

    private fun stepStrategic(dt: Float, outEvents: MutableList<SimEvent>) {
        elapsedCampaignSeconds += dt

        TerrainAndSupplySystem.stepStrategicMovementAndLogistics(
            dt = dt,
            map = map,
            squads = squads,
            playerCommander = null,
            enemyCommander = currentCampaign.commander,
            prng = prng,
            events = outEvents,
        )

        // Check if any moving squad triggered a marching cadence tick
        if (squads.any { it.side == Side.PLAYER && it.waypoints.isNotEmpty() }) {
            marchAudioAccum += dt
            if (marchAudioAccum >= 0.75f) {
                marchAudioAccum = 0f
                outEvents.add(SimEvent.MarchTick)
            }
        }

        // Handle pending friendly Join targets when squads walk into merge distance
        for (sq in squads.toList()) {
            val mergeId = sq.mergeTargetSquadId ?: continue
            if (SquadAndVisibilitySystem.joinSquads(squads, sq.id, mergeId)) {
                sq.mergeTargetSquadId = null
                outEvents.add(SimEvent.SplitJoinClink)
                if (selectedSquadId == sq.id && squads.none { it.id == sq.id }) {
                    selectedSquadId = mergeId
                }
            }
        }

        // Solo Spies caught in the open are captured immediately without battle
        SquadAndVisibilitySystem.captureExposedSoloSpies(squads, outEvents)

        // Commander AI decisions on ~0.5s cadence
        aiTickAccum += dt
        if (aiTickAccum >= 0.50f) {
            aiTickAccum = 0f
            CommanderAiSystem.stepStrategicAi(currentCampaign.commander, map, squads, prng)
            if (CommanderAiSystem.shouldSurrender(currentCampaign.commander, map, squads)) {
                triggerVictory(
                    "${currentCampaign.commander.displayName} surrendered honorably!",
                    outEvents,
                    surrendered = true,
                )
                return
            }
        }

        // Detect strategic collisions -> Encounter banner
        detectEncounter(outEvents)

        // Check victory / defeat conditions
        evaluateStrategicEndState(outEvents)
        hudDirty = true
    }

    private fun detectEncounter(outEvents: MutableList<SimEvent>) {
        if (activeEncounter != null) return
        val playerSquads = squads.filter { it.side == Side.PLAYER && it.armedSoldiers > 0 && it.retreatCooldown <= 0f }
        val enemySquads = squads.filter { it.side == Side.ENEMY && it.armedSoldiers > 0 && it.retreatCooldown <= 0f }

        for (p in playerSquads) {
            for (e in enemySquads) {
                if (hypot(p.worldX - e.worldX, p.worldY - e.worldY) <= ENCOUNTER_DISTANCE) {
                    val pTile = map.tileAt(p.tilePos)
                    val eTile = map.tileAt(e.tilePos)
                    val battleTile = when {
                        eTile.terrain == TerrainType.FORT && eTile.owner == Side.ENEMY -> eTile
                        pTile.terrain == TerrainType.FORT && pTile.owner == Side.PLAYER -> pTile
                        eTile.terrain == TerrainType.FORT -> eTile
                        else -> pTile
                    }
                    val tile = GridPos(battleTile.x, battleTile.y)
                    val terrain = battleTile.terrain
                    val isFort = terrain == TerrainType.FORT
                    val fortOwner = if (isFort) battleTile.owner else Side.NEUTRAL
                    activeEncounter = EncounterState(
                        playerSquadId = p.id,
                        enemySquadId = e.id,
                        tile = tile,
                        terrain = terrain,
                        isFortSiege = isFort,
                        fortOwner = fortOwner,
                    )
                    outEvents.add(SimEvent.EncounterTriggered)
                    return
                }
            }
        }
    }

    fun commandEncounterBattle(outEvents: MutableList<SimEvent>) {
        val enc = activeEncounter ?: return
        val p = squads.firstOrNull { it.id == enc.playerSquadId } ?: run { activeEncounter = null; return }
        val e = squads.firstOrNull { it.id == enc.enemySquadId } ?: run { activeEncounter = null; return }
        activeEncounter = null
        activeBattle = TacticalCombatSystem.createBattleState(
            playerSquad = p,
            enemySquad = e,
            tile = enc.tile,
            terrain = enc.terrain,
            ruleset = settings.ruleset,
            customFormations = saveData.customFormations,
            fortOwner = enc.fortOwner,
        )
        phase = GamePhase.TACTICAL_BATTLE
        outEvents.add(SimEvent.BattleZoomStart)
        hudDirty = true
    }

    fun autoResolveEncounter(outEvents: MutableList<SimEvent>) {
        val enc = activeEncounter ?: return
        val p = squads.firstOrNull { it.id == enc.playerSquadId } ?: run { activeEncounter = null; return }
        val e = squads.firstOrNull { it.id == enc.enemySquadId } ?: run { activeEncounter = null; return }
        activeEncounter = null
        val resolved = TacticalCombatSystem.resolveAutoBattle(
            playerSquad = p,
            enemySquad = e,
            tile = enc.tile,
            terrain = enc.terrain,
            ruleset = settings.ruleset,
            prng = prng,
            customFormations = saveData.customFormations,
            fortOwner = enc.fortOwner,
        )
        TacticalCombatSystem.applyBattleOutcomeToSquads(resolved, p, e, squads, map)
        outEvents.add(SimEvent.SwordClash)
        evaluateStrategicEndState(outEvents)
        hudDirty = true
    }

    fun retreatEncounter(outEvents: MutableList<SimEvent>) {
        val enc = activeEncounter ?: return
        val p = squads.firstOrNull { it.id == enc.playerSquadId }
        val e = squads.firstOrNull { it.id == enc.enemySquadId }
        if (p != null) {
            p.retreatCooldown = 2.4f
            p.waypoints.clear()
            val threatX = e?.worldX ?: (p.worldX + 1f)
            val threatY = e?.worldY ?: p.worldY
            TerrainAndSupplySystem.pushSquadAwayFrom(map, p, threatX, threatY)
        }
        activeEncounter = null
        outEvents.add(SimEvent.RetreatHorn)
        hudDirty = true
    }

    private fun stepTactical(dt: Float, outEvents: MutableList<SimEvent>) {
        val battle = activeBattle ?: run {
            phase = GamePhase.STRATEGIC_MAP
            return
        }
        CommanderAiSystem.stepTacticalAi(currentCampaign.commander, battle)
        TacticalCombatSystem.stepBattle(battle, dt, prng, outEvents)

        val winner = battle.resolvedWinner
        if (winner != null) {
            val p = squads.firstOrNull { it.id == battle.playerSquadId }
            val e = squads.firstOrNull { it.id == battle.enemySquadId }
            if (p != null && e != null) {
                TacticalCombatSystem.applyBattleOutcomeToSquads(battle, p, e, squads, map)
            }
            activeBattle = null
            phase = GamePhase.STRATEGIC_MAP
            evaluateStrategicEndState(outEvents)
            hudDirty = true
        }
    }

    fun setPlayerFormation(formation: FormationId, outEvents: MutableList<SimEvent>) {
        val battle = activeBattle
        if (battle != null) {
            TacticalCombatSystem.applyFormation(battle, Side.PLAYER, formation, saveData.customFormations)
            squads.firstOrNull { it.id == battle.playerSquadId }?.formation = formation
            outEvents.add(SimEvent.FormationSnap)
        } else {
            selectedSquad()?.let {
                it.formation = formation
                outEvents.add(SimEvent.FormationSnap)
            }
        }
        hudDirty = true
    }

    fun setClassStance(unitType: UnitType, stance: ClassStance, outEvents: MutableList<SimEvent>) {
        val battle = activeBattle ?: return
        when (unitType) {
            UnitType.KNIGHT -> battle.playerOrders.knightsStance = stance
            UnitType.BARBARIAN -> battle.playerOrders.barbariansStance = stance
            UnitType.ARCHER -> battle.playerOrders.archersStance = stance
            UnitType.SPY -> UnitType.SPY
        }
        outEvents.add(SimEvent.UiClick)
        hudDirty = true
    }

    fun retreatAllTactical(outEvents: MutableList<SimEvent>) {
        val battle = activeBattle ?: return
        battle.playerOrders.knightsStance = ClassStance.RETREAT
        battle.playerOrders.barbariansStance = ClassStance.RETREAT
        battle.playerOrders.archersStance = ClassStance.RETREAT
        outEvents.add(SimEvent.RetreatHorn)
        hudDirty = true
    }

    fun selectedSquad(): SquadState? =
        squads.firstOrNull { it.id == selectedSquadId && it.totalSoldiers > 0 }

    fun orderSelectedSquadTo(goal: GridPos, outEvents: MutableList<SimEvent>): Boolean {
        if (activeEncounter != null) return false
        val sq = selectedSquad() ?: return false
        if (sq.side != Side.PLAYER) return false

        // Check if dragging onto an adjacent/same-tile friendly squad to trigger Join
        val mergeFriend = squads.firstOrNull {
            it.side == Side.PLAYER &&
                it.id != sq.id &&
                it.tilePos == goal &&
                it.totalSoldiers + sq.totalSoldiers <= SquadState.MAX_SOLDIERS_PER_SQUAD
        }
        if (mergeFriend != null && hypot(sq.worldX - mergeFriend.worldX, sq.worldY - mergeFriend.worldY) <= 1.65f) {
            if (SquadAndVisibilitySystem.joinSquads(squads, sq.id, mergeFriend.id)) {
                selectedSquadId = mergeFriend.id
                pathPreview = null
                previewDestination = null
                outEvents.add(SimEvent.SplitJoinClink)
                return true
            }
        }

        val preview = TerrainAndSupplySystem.findPathAStar(
            map = map,
            start = sq.tilePos,
            goal = goal,
            commanderId = null,
            avoidHazards = true,
        )
        if (!preview.reachable) return false
        sq.waypoints.clear()
        sq.waypoints.addAll(preview.waypoints)
        sq.mergeTargetSquadId = mergeFriend?.id
        pathPreview = preview
        previewDestination = goal
        outEvents.add(SimEvent.UiClick)
        hudDirty = true
        return true
    }

    fun previewRouteForSelected(goal: GridPos): PathPreview? {
        val sq = selectedSquad() ?: return null
        val preview = TerrainAndSupplySystem.findPathAStar(map, sq.tilePos, goal, null, avoidHazards = true)
        pathPreview = preview
        previewDestination = goal
        return preview
    }

    fun splitSelectedSquad(transfer: SquadAndVisibilitySystem.SplitTransfer, outEvents: MutableList<SimEvent>): SquadState? {
        if (activeEncounter != null) return null
        val sq = selectedSquad() ?: return null
        val child = SquadAndVisibilitySystem.splitSquad(
            map = map,
            squads = squads,
            sourceSquadId = sq.id,
            transfer = transfer,
            nextSquadId = { nextSquadIdCounter++ },
        ) ?: return null
        selectedSquadId = child.id
        outEvents.add(SimEvent.SplitJoinClink)
        hudDirty = true
        return child
    }

    fun joinSelectedWithNearest(outEvents: MutableList<SimEvent>): Boolean {
        if (activeEncounter != null) return false
        val sq = selectedSquad() ?: return false
        val partner = squads.filter { it.side == Side.PLAYER && it.id != sq.id && it.totalSoldiers > 0 }
            .minByOrNull { hypot(it.worldX - sq.worldX, it.worldY - sq.worldY) } ?: return false
        val merged = SquadAndVisibilitySystem.joinSquads(squads, sq.id, partner.id)
        if (merged) {
            if (squads.none { it.id == sq.id }) {
                selectedSquadId = partner.id
            }
            outEvents.add(SimEvent.SplitJoinClink)
            hudDirty = true
        }
        return merged
    }

    fun haltSelectedSquad(outEvents: MutableList<SimEvent>) {
        if (activeEncounter != null) return
        selectedSquad()?.let {
            it.waypoints.clear()
            it.mergeTargetSquadId = null
            pathPreview = null
            previewDestination = null
            outEvents.add(SimEvent.UiClick)
            hudDirty = true
        }
    }

    fun toggleOverview(outEvents: MutableList<SimEvent>) {
        if (phase != GamePhase.STRATEGIC_MAP) return
        overviewOpen = !overviewOpen
        outEvents.add(SimEvent.PauseToggle)
        hudDirty = true
    }

    fun setSpeedScale(scale: Float, outEvents: MutableList<SimEvent>) {
        timeScale = scale.coerceIn(0f, 2f)
        outEvents.add(SimEvent.PauseToggle)
        hudDirty = true
    }

    fun pauseGame(outEvents: MutableList<SimEvent>) {
        if (phase == GamePhase.STRATEGIC_MAP || phase == GamePhase.TACTICAL_BATTLE) {
            phaseBeforePause = phase
            phase = GamePhase.PAUSED
            activeModal = ActiveModal.NONE
            outEvents.add(SimEvent.PauseToggle)
            hudDirty = true
        }
    }

    fun resumeGame(outEvents: MutableList<SimEvent>) {
        if (phase == GamePhase.PAUSED) {
            phase = phaseBeforePause
            activeModal = ActiveModal.NONE
            outEvents.add(SimEvent.PauseToggle)
            hudDirty = true
        }
    }

    fun pauseForLifecycle() {
        if (phase == GamePhase.STRATEGIC_MAP || phase == GamePhase.TACTICAL_BATTLE) {
            phaseBeforePause = phase
            phase = GamePhase.PAUSED
            activeModal = ActiveModal.NONE
            hudDirty = true
        }
    }

    private fun evaluateStrategicEndState(outEvents: MutableList<SimEvent>) {
        val playerArmed = squads.sumOf { if (it.side == Side.PLAYER) it.armedSoldiers else 0 }
        val enemyArmed = squads.sumOf { if (it.side == Side.ENEMY) it.armedSoldiers else 0 }
        val playerFlags = map.countFlags(Side.PLAYER)
        val enemyFlags = map.countFlags(Side.ENEMY)

        if (enemyFlags == 0) {
            triggerVictory("All enemy banners captured!", outEvents, surrendered = false)
            return
        }
        if (enemyArmed == 0) {
            triggerVictory("All enemy forces defeated!", outEvents, surrendered = false)
            return
        }
        if (playerFlags == 0) {
            triggerDefeat("All friendly banners lost.", outEvents)
            return
        }
        if (playerArmed == 0) {
            triggerDefeat("Your last fighting squad was lost.", outEvents)
        }
    }

    private fun triggerVictory(reason: String, outEvents: MutableList<SimEvent>, surrendered: Boolean) {
        victoryReason = reason
        val remaining = squads.filter { it.side == Side.PLAYER }.sumOf { it.totalSoldiers }
        lastEarnedStars = when {
            remaining >= 14 -> 3
            remaining >= 7 -> 2
            else -> 1
        }
        if (currentCampaign.id in 1..CampaignCatalog.campaigns.size) {
            val prevStars = saveData.campaignStars[currentCampaign.id] ?: 0
            if (lastEarnedStars > prevStars) {
                saveData.campaignStars[currentCampaign.id] = lastEarnedStars
            }
            val nextUnlock = (currentCampaign.id + 1).coerceAtMost(CampaignCatalog.campaigns.size)
            if (nextUnlock > saveData.unlockedCampaignId) {
                saveData = saveData.copy(unlockedCampaignId = nextUnlock)
            }
        }
        phase = GamePhase.VICTORY
        activeBattle = null
        activeEncounter = null
        if (surrendered) outEvents.add(SimEvent.SurrenderBell)
        outEvents.add(SimEvent.VictoryFanfare)
        hudDirty = true
    }

    private fun triggerDefeat(reason: String, outEvents: MutableList<SimEvent>) {
        victoryReason = reason
        lastEarnedStars = 0
        phase = GamePhase.DEFEAT
        activeBattle = null
        activeEncounter = null
        outEvents.add(SimEvent.DefeatDirge)
        hudDirty = true
    }

    companion object {
        const val STEP = 1f / 60f
        const val MAX_FRAME_DT = 0.05f
        const val MAX_SUBSTEPS = 4
        const val ENCOUNTER_DISTANCE = 0.72f
    }
}
