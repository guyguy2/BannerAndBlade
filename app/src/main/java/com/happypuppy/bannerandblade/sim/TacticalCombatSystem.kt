package com.happypuppy.bannerandblade.sim

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Unified Side-View Tactical Combat & Auto-Resolve engine.
 * - Arena coordinates: X in [40..920], Y in [115..430] (inside Y-up 960x540 world).
 * - RPS Triangle: Knights > Barbarians (1.65x), Barbarians > Archers (1.80x), Archers > Knights (1.60x).
 * - Active Archer friendly fire when allies overlap landing band during VOLLEY.
 * - Auto-resolve executes the exact same stepBattle() headless loop so outcomes agree.
 */
object TacticalCombatSystem {

    const val ARENA_MIN_X = 60f
    const val ARENA_MAX_X = 900f
    const val ARENA_MIN_Y = 112f
    const val ARENA_MAX_Y = 388f

    const val KNIGHT_VS_BARBARIAN_MULT = 1.65f
    const val BARBARIAN_VS_ARCHER_MULT = 1.80f
    const val ARCHER_VS_KNIGHT_MULT = 1.60f
    const val ARCHER_MELEE_PENALTY = 0.35f
    const val FRIENDLY_FIRE_BAND = 14f

    fun rpsMultiplier(attacker: UnitType, defender: UnitType, isRangedAttack: Boolean): Float {
        return when {
            attacker == UnitType.KNIGHT && defender == UnitType.BARBARIAN -> KNIGHT_VS_BARBARIAN_MULT
            attacker == UnitType.BARBARIAN && defender == UnitType.ARCHER -> BARBARIAN_VS_ARCHER_MULT
            attacker == UnitType.ARCHER && defender == UnitType.KNIGHT ->
                if (isRangedAttack) ARCHER_VS_KNIGHT_MULT else ARCHER_MELEE_PENALTY
            attacker == UnitType.ARCHER && !isRangedAttack -> ARCHER_MELEE_PENALTY
            attacker == UnitType.KNIGHT && defender == UnitType.ARCHER && !isRangedAttack -> 1.25f
            else -> 1.0f
        }
    }

    fun baseStats(type: UnitType): Triple<Float, Float, Float> {
        // (maxHp, baseMoveSpeed, baseDamage)
        return when (type) {
            UnitType.KNIGHT -> Triple(135f, 44f, 16f)
            UnitType.BARBARIAN -> Triple(100f, 72f, 17f)
            UnitType.ARCHER -> Triple(74f, 52f, 14f)
            UnitType.SPY -> Triple(35f, 88f, 0f)
        }
    }

    fun createBattleState(
        playerSquad: SquadState,
        enemySquad: SquadState,
        tile: GridPos,
        terrain: TerrainType,
        ruleset: Ruleset,
        customFormations: Map<FormationId, CustomFormationLayout> = emptyMap(),
        fortOwner: Side = Side.NEUTRAL,
    ): TacticalBattleState {
        val isFortSiege = terrain == TerrainType.FORT
        val effectiveFortOwner = if (isFortSiege) fortOwner else Side.NEUTRAL
        val soldiers = ArrayList<TacticalSoldier>(28)
        var nextId = 1

        nextId = spawnSideSoldiers(
            soldiers = soldiers,
            startId = nextId,
            squad = playerSquad,
            side = Side.PLAYER,
            terrain = terrain,
            enemyHasArchers = enemySquad.archers > 0,
            isDefenderOnFort = isFortSiege && effectiveFortOwner == Side.PLAYER,
            customFormations = customFormations,
        )
        spawnSideSoldiers(
            soldiers = soldiers,
            startId = nextId,
            squad = enemySquad,
            side = Side.ENEMY,
            terrain = terrain,
            enemyHasArchers = playerSquad.archers > 0,
            isDefenderOnFort = isFortSiege && effectiveFortOwner == Side.ENEMY,
            customFormations = customFormations,
        )

        return TacticalBattleState(
            playerSquadId = playerSquad.id,
            enemySquadId = enemySquad.id,
            tile = tile,
            terrain = terrain,
            isFortSiege = isFortSiege,
            fortOwner = effectiveFortOwner,
            ruleset = ruleset,
            soldiers = soldiers,
            arrows = ArrayList(32),
            playerOrders = playerSquad.orders.copy(),
            enemyOrders = enemySquad.orders.copy(),
            playerFormation = playerSquad.formation,
            enemyFormation = enemySquad.formation,
            playerInitialCount = playerSquad.armedSoldiers,
            enemyInitialCount = enemySquad.armedSoldiers,
        )
    }

    private fun spawnSideSoldiers(
        soldiers: MutableList<TacticalSoldier>,
        startId: Int,
        squad: SquadState,
        side: Side,
        terrain: TerrainType,
        enemyHasArchers: Boolean,
        isDefenderOnFort: Boolean,
        customFormations: Map<FormationId, CustomFormationLayout>,
    ): Int {
        var id = startId
        val condMult = TerrainAndSupplySystem.conditionPowerMultiplier(squad.condition)
        val terrainBonus = if (terrain == TerrainType.FORT) {
            if (isDefenderOnFort) TerrainAndSupplySystem.terrainDefenseBonus(terrain, squad.archers > 0)
            else 0f
        } else {
            terrain.combatModifier
        }
        val hpScale = (condMult * (1f + terrainBonus)).coerceIn(0.45f, 1.80f)

        val types = listOf(
            UnitType.KNIGHT to squad.knights,
            UnitType.BARBARIAN to squad.barbarians,
            UnitType.ARCHER to squad.archers,
            UnitType.SPY to squad.spies,
        )

        for ((type, count) in types) {
            val (baseHp, _, _) = baseStats(type)
            val effectiveHp = baseHp * hpScale
            for (idx in 0 until count) {
                val (ax, ay) = computeFormationPoint(
                    side = side,
                    formation = squad.formation,
                    unitType = type,
                    indexInType = idx,
                    countInType = count,
                    customFormations = customFormations,
                )
                soldiers.add(
                    TacticalSoldier(
                        id = id++,
                        side = side,
                        type = type,
                        x = ax,
                        y = ay,
                        hp = effectiveHp,
                        maxHp = effectiveHp,
                        attackCooldown = (idx % 3) * 0.14f,
                        anchorX = ax,
                        anchorY = ay,
                    )
                )
            }
        }
        return id
    }

    fun applyFormation(
        battle: TacticalBattleState,
        side: Side,
        formation: FormationId,
        customFormations: Map<FormationId, CustomFormationLayout> = emptyMap(),
    ) {
        if (side == Side.PLAYER) battle.playerFormation = formation else battle.enemyFormation = formation
        val grouped = battle.soldiers.filter { it.side == side && it.alive }.groupBy { it.type }
        for ((type, list) in grouped) {
            list.forEachIndexed { idx, soldier ->
                val (ax, ay) = computeFormationPoint(
                    side = side,
                    formation = formation,
                    unitType = type,
                    indexInType = idx,
                    countInType = list.size,
                    customFormations = customFormations,
                )
                soldier.anchorX = ax
                soldier.anchorY = ay
            }
        }
    }

    fun computeFormationPoint(
        side: Side,
        formation: FormationId,
        unitType: UnitType,
        indexInType: Int,
        countInType: Int,
        customFormations: Map<FormationId, CustomFormationLayout>,
    ): Pair<Float, Float> {
        val norm = formationNormalizedAnchor(formation, unitType, customFormations)
        val spreadNorm = if (countInType <= 1) 0f else (indexInType / (countInType - 1f)) - 0.5f
        val ySpan = when (formation) {
            FormationId.SKIRMISH_RUMBLE -> 230f
            FormationId.PHALANX -> 140f
            else -> 185f
        }
        val xJitter = if (formation == FormationId.SKIRMISH_RUMBLE) ((indexInType % 2) * 32f - 16f) else ((indexInType / 5) * -22f)

        val baseCenterY = ARENA_MIN_Y + (ARENA_MAX_Y - ARENA_MIN_Y) * norm.second
        val y = (baseCenterY + spreadNorm * ySpan).coerceIn(ARENA_MIN_Y + 12f, ARENA_MAX_Y - 12f)

        val halfSpan = 320f
        val x = if (side == Side.PLAYER) {
            (95f + norm.first * halfSpan + xJitter).coerceIn(ARENA_MIN_X + 10f, 455f)
        } else {
            (865f - norm.first * halfSpan - xJitter).coerceIn(505f, ARENA_MAX_X - 10f)
        }
        return x to y
    }

    private fun formationNormalizedAnchor(
        formation: FormationId,
        unitType: UnitType,
        customFormations: Map<FormationId, CustomFormationLayout>,
    ): Pair<Float, Float> {
        if (formation.isCustom) {
            val layout = customFormations[formation]
            if (layout != null) {
                return when (unitType) {
                    UnitType.KNIGHT -> layout.knightX to layout.knightY
                    UnitType.BARBARIAN -> layout.barbarianX to layout.barbarianY
                    UnitType.ARCHER -> layout.archerX to layout.archerY
                    UnitType.SPY -> 0.08f to 0.85f
                }
            }
        }
        return when (formation) {
            FormationId.ARCHER_GUARD -> when (unitType) {
                UnitType.KNIGHT -> 0.78f to 0.50f
                UnitType.BARBARIAN -> 0.62f to 0.30f
                UnitType.ARCHER -> 0.24f to 0.50f
                UnitType.SPY -> 0.08f to 0.85f
            }
            FormationId.LEGION -> when (unitType) {
                UnitType.KNIGHT -> 0.74f to 0.50f
                UnitType.BARBARIAN -> 0.58f to 0.68f
                UnitType.ARCHER -> 0.32f to 0.45f
                UnitType.SPY -> 0.10f to 0.85f
            }
            FormationId.PHALANX -> when (unitType) {
                UnitType.KNIGHT -> 0.88f to 0.50f
                UnitType.BARBARIAN -> 0.72f to 0.42f
                UnitType.ARCHER -> 0.40f to 0.50f
                UnitType.SPY -> 0.08f to 0.85f
            }
            FormationId.ANTI_ARCHER_RUSH -> when (unitType) {
                UnitType.BARBARIAN -> 0.92f to 0.50f
                UnitType.KNIGHT -> 0.65f to 0.55f
                UnitType.ARCHER -> 0.28f to 0.42f
                UnitType.SPY -> 0.08f to 0.85f
            }
            FormationId.SKIRMISH_RUMBLE,
            FormationId.CUSTOM_6,
            FormationId.CUSTOM_7,
            FormationId.CUSTOM_8,
            FormationId.CUSTOM_9 -> when (unitType) {
                UnitType.KNIGHT -> 0.65f to 0.52f
                UnitType.BARBARIAN -> 0.80f to 0.48f
                UnitType.ARCHER -> 0.26f to 0.50f
                UnitType.SPY -> 0.08f to 0.85f
            }
        }
    }

    fun stepBattle(
        battle: TacticalBattleState,
        dt: Float,
        prng: SplitMix64,
        events: MutableList<SimEvent>,
    ) {
        if (battle.resolvedWinner != null) return
        battle.elapsed += dt
        battle.friendlyFireRiskActive = false

        // Non-combatant Spies flee the arena immediately so they never engage
        for (s in battle.soldiers) {
            if (s.alive && s.type == UnitType.SPY) {
                s.retreated = true
            }
        }

        val playerArmed = battle.soldiers.filter { it.side == Side.PLAYER && it.alive }
        val enemyArmed = battle.soldiers.filter { it.side == Side.ENEMY && it.alive }
        if (playerArmed.isEmpty() || enemyArmed.isEmpty()) {
            finishBattle(battle, playerArmed.isNotEmpty(), enemyArmed.isNotEmpty(), events)
            return
        }

        // Update arrows
        val iterator = battle.arrows.iterator()
        while (iterator.hasNext()) {
            val arrow = iterator.next()
            arrow.elapsed += dt
            if (arrow.elapsed >= arrow.flightDuration) {
                resolveArrowImpact(battle, arrow, prng, events)
                iterator.remove()
            }
        }

        var friendlyFireThreat = false
        for (s in battle.soldiers) {
            if (!s.alive) continue
            if (s.attackCooldown > 0f) s.attackCooldown = (s.attackCooldown - dt).coerceAtLeast(0f)
            if (s.slashTimer > 0f) s.slashTimer = (s.slashTimer - dt).coerceAtLeast(0f)

            val orders = if (s.side == Side.PLAYER) battle.playerOrders else battle.enemyOrders
            val stance = when (s.type) {
                UnitType.KNIGHT -> orders.knightsStance
                UnitType.BARBARIAN -> orders.barbariansStance
                UnitType.ARCHER -> orders.archersStance
                UnitType.SPY -> ClassStance.RETREAT
            }

            if (stance == ClassStance.RETREAT) {
                val exitX = if (s.side == Side.PLAYER) ARENA_MIN_X - 24f else ARENA_MAX_X + 24f
                val (_, speed, _) = baseStats(s.type)
                val step = speed * 1.15f * dt
                if (abs(s.x - exitX) <= step) {
                    s.retreated = true
                } else {
                    s.x += if (exitX < s.x) -step else step
                }
                continue
            }

            val foes = if (s.side == Side.PLAYER) enemyArmed else playerArmed
            val nearestFoe = foes.filter { it.alive }.minByOrNull { hypot(it.x - s.x, it.y - s.y) } ?: continue
            val distToFoe = hypot(nearestFoe.x - s.x, nearestFoe.y - s.y)

            val (_, baseSpeed, baseDmg) = baseStats(s.type)
            val moveSpeed = if (s.type == UnitType.BARBARIAN && nearestFoe.type == UnitType.ARCHER) {
                baseSpeed * 1.45f
            } else {
                baseSpeed
            }

            if (s.type == UnitType.ARCHER) {
                if (stance == ClassStance.HOLD_FIRE) {
                    // Move gently toward anchor without shooting
                    stepToward(s, s.anchorX, s.anchorY, moveSpeed * 0.6f * dt)
                } else if (distToFoe <= 44f) {
                    // Forced into weak melee
                    if (s.attackCooldown <= 0f) {
                        val mult = rpsMultiplier(UnitType.ARCHER, nearestFoe.type, isRangedAttack = false)
                        applyMeleeDamage(battle, s, nearestFoe, baseDmg * mult, events)
                        s.attackCooldown = 1.05f
                    }
                } else if (distToFoe <= 760f) {
                    // Check if friendly melee troops stand in landing band
                    val allies = if (s.side == Side.PLAYER) playerArmed else enemyArmed
                    val allyInDanger = allies.any { ally ->
                        ally.id != s.id &&
                            ally.alive &&
                            ally.type != UnitType.ARCHER &&
                            abs(nearestFoe.x - ally.x) <= FRIENDLY_FIRE_BAND &&
                            abs(nearestFoe.y - ally.y) <= 28f
                    }
                    if (allyInDanger && s.side == Side.PLAYER) {
                        friendlyFireThreat = true
                    }
                    if (s.attackCooldown <= 0f) {
                        val mult = rpsMultiplier(UnitType.ARCHER, nearestFoe.type, isRangedAttack = true)
                        val fortBonus = if (battle.isFortSiege && s.side == battle.fortOwner) 1.35f else 1.0f
                        val arrowDmg = baseDmg * mult * fortBonus
                        val flightDur = (distToFoe / 380f).coerceIn(0.32f, 1.05f)
                        battle.arrows.add(
                            ArrowProjectile(
                                id = battle.arrows.size + 1,
                                shooterSide = s.side,
                                startX = s.x,
                                startY = s.y + 14f,
                                targetX = nearestFoe.x,
                                targetY = nearestFoe.y + 8f,
                                elapsed = 0f,
                                flightDuration = flightDur,
                                damage = arrowDmg,
                                targetSoldierId = nearestFoe.id,
                            )
                        )
                        s.attackCooldown = 1.25f
                        s.slashTimer = 0.25f
                        events.add(SimEvent.BowRelease)
                    }
                } else {
                    stepToward(s, nearestFoe.x, nearestFoe.y, moveSpeed * 0.7f * dt)
                }
            } else {
                // Melee Knight or Barbarian
                val meleeReach = 13f
                if (distToFoe <= meleeReach) {
                    if (s.attackCooldown <= 0f) {
                        val mult = rpsMultiplier(s.type, nearestFoe.type, isRangedAttack = false)
                        val terrainMod = terrainAttackScale(battle, s.side)
                        applyMeleeDamage(battle, s, nearestFoe, baseDmg * mult * terrainMod, events)
                        s.attackCooldown = if (s.type == UnitType.BARBARIAN) 0.72f else 0.92f
                    }
                } else if (stance == ClassStance.ADVANCE) {
                    stepToward(s, nearestFoe.x, nearestFoe.y, moveSpeed * dt)
                } else if (stance == ClassStance.HOLD) {
                    stepToward(s, s.anchorX, s.anchorY, moveSpeed * 0.7f * dt)
                }
            }
        }

        battle.friendlyFireRiskActive = friendlyFireThreat

        val pAlive = battle.aliveCount(Side.PLAYER)
        val eAlive = battle.aliveCount(Side.ENEMY)
        if (pAlive == 0 || eAlive == 0) {
            finishBattle(battle, pAlive > 0, eAlive > 0, events)
        }
    }

    private fun terrainAttackScale(battle: TacticalBattleState, attackerSide: Side): Float {
        if (battle.terrain == TerrainType.BRIDGE) return 0.88f
        if (battle.terrain == TerrainType.RIVER || battle.terrain == TerrainType.SWAMP) {
            return if (attackerSide == Side.PLAYER) 0.80f else 0.95f
        }
        return 1.0f
    }

    private fun stepToward(s: TacticalSoldier, tx: Float, ty: Float, maxStep: Float) {
        val dx = tx - s.x
        val dy = ty - s.y
        val d = hypot(dx, dy)
        if (d <= maxStep || d < 0.001f) {
            s.x = tx.coerceIn(ARENA_MIN_X, ARENA_MAX_X)
            s.y = ty.coerceIn(ARENA_MIN_Y, ARENA_MAX_Y)
        } else {
            s.x = (s.x + (dx / d) * maxStep).coerceIn(ARENA_MIN_X, ARENA_MAX_X)
            s.y = (s.y + (dy / d) * maxStep).coerceIn(ARENA_MIN_Y, ARENA_MAX_Y)
        }
    }

    private fun applyMeleeDamage(
        battle: TacticalBattleState,
        attacker: TacticalSoldier,
        defender: TacticalSoldier,
        dmg: Float,
        events: MutableList<SimEvent>,
    ) {
        attacker.slashTimer = 0.22f
        val defMitigation = if (defender.type == UnitType.KNIGHT && attacker.type == UnitType.BARBARIAN) 0.72f else 1.0f
        defender.hp = (defender.hp - dmg * defMitigation).coerceAtLeast(0f)
        if (attacker.type == UnitType.KNIGHT) {
            events.add(SimEvent.HeavyArmorHit)
        } else {
            events.add(SimEvent.SwordClash)
        }
    }

    private fun resolveArrowImpact(
        battle: TacticalBattleState,
        arrow: ArrowProjectile,
        prng: SplitMix64,
        events: MutableList<SimEvent>,
    ) {
        // Check friendly fire risk inside landing band (100% in Classic 1984, 35% in Tactical 16-Bit)
        val ffThreshold = if (battle.ruleset == Ruleset.CLASSIC_1984) 1.00f else 0.35f
        val nearbyAlly = battle.soldiers.firstOrNull { ally ->
            ally.side == arrow.shooterSide &&
                ally.alive &&
                ally.type != UnitType.ARCHER &&
                abs(ally.x - arrow.targetX) <= FRIENDLY_FIRE_BAND &&
                abs(ally.y - arrow.targetY) <= 26f
        }
        if (nearbyAlly != null && prng.nextFloat() < ffThreshold) {
            nearbyAlly.hp = (nearbyAlly.hp - arrow.damage * 0.75f).coerceAtLeast(0f)
            battle.friendlyFireHits++
            events.add(SimEvent.FriendlyFireHit)
            return
        }

        val target = battle.soldiers.firstOrNull { it.id == arrow.targetSoldierId && it.alive }
            ?: battle.soldiers.firstOrNull {
                it.side != arrow.shooterSide && it.alive && hypot(it.x - arrow.targetX, it.y - arrow.targetY) <= 32f
            }
        if (target != null) {
            target.hp = (target.hp - arrow.damage).coerceAtLeast(0f)
            events.add(SimEvent.ArrowHit)
        }
    }

    private fun finishBattle(
        battle: TacticalBattleState,
        playerHasAlive: Boolean,
        enemyHasAlive: Boolean,
        events: MutableList<SimEvent>,
    ) {
        val playerRetreatedOnly = !playerHasAlive && battle.soldiers.any { it.side == Side.PLAYER && it.retreated }
        val enemyRetreatedOnly = !enemyHasAlive && battle.soldiers.any { it.side == Side.ENEMY && it.retreated }
        battle.resolvedWinner = when {
            playerHasAlive && !enemyHasAlive -> Side.PLAYER
            enemyHasAlive && !playerHasAlive -> Side.ENEMY
            playerRetreatedOnly -> Side.ENEMY
            enemyRetreatedOnly -> Side.PLAYER
            else -> Side.ENEMY
        }
        if (playerRetreatedOnly) battle.retreatSide = Side.PLAYER
        else if (enemyRetreatedOnly) battle.retreatSide = Side.ENEMY

        if (battle.retreatSide != null) {
            events.add(SimEvent.RetreatHorn)
        }
    }

    fun applyBattleOutcomeToSquads(
        battle: TacticalBattleState,
        playerSquad: SquadState,
        enemySquad: SquadState,
        squads: MutableList<SquadState>,
        map: WarMap? = null,
    ) {
        syncSurvivors(battle, Side.PLAYER, playerSquad)
        syncSurvivors(battle, Side.ENEMY, enemySquad)

        playerSquad.condition = (playerSquad.condition - 12f).coerceAtLeast(8f)
        enemySquad.condition = (enemySquad.condition - 12f).coerceAtLeast(8f)

        // If a squad retreated, push it 1 tile away and set brief cooldown so collision doesn't immediately re-trigger
        if (battle.retreatSide == Side.PLAYER || battle.resolvedWinner == Side.ENEMY) {
            playerSquad.retreatCooldown = 2.0f
            playerSquad.waypoints.clear()
            if (playerSquad.armedSoldiers > 0) {
                pushBackRetreatingSquad(map, playerSquad, enemySquad.worldX, enemySquad.worldY)
            }
        }
        if (battle.retreatSide == Side.ENEMY || battle.resolvedWinner == Side.PLAYER) {
            enemySquad.retreatCooldown = 2.0f
            enemySquad.waypoints.clear()
            if (enemySquad.armedSoldiers > 0) {
                pushBackRetreatingSquad(map, enemySquad, playerSquad.worldX, playerSquad.worldY)
            }
        }

        // Remove wiped squads (Spies attached to a wiped armed squad are captured/lost too)
        if (playerSquad.armedSoldiers <= 0) {
            squads.removeAll { it.id == playerSquad.id }
        }
        if (enemySquad.armedSoldiers <= 0) {
            squads.removeAll { it.id == enemySquad.id }
        }
    }

    private fun pushBackRetreatingSquad(map: WarMap?, squad: SquadState, threatX: Float, threatY: Float) {
        if (map != null) {
            TerrainAndSupplySystem.pushSquadAwayFrom(map, squad, threatX, threatY)
            return
        }
        val dx = squad.worldX - threatX
        val dy = squad.worldY - threatY
        val dist = hypot(dx, dy)
        if (dist > 0.01f) {
            squad.worldX = (squad.worldX + (dx / dist) * 1.1f).coerceIn(0.5f, CampaignCatalog.MAP_W - 0.5f)
            squad.worldY = (squad.worldY + (dy / dist) * 1.1f).coerceIn(0.5f, CampaignCatalog.MAP_H - 0.5f)
        } else {
            val dirX = if (squad.side == Side.PLAYER) -1.1f else 1.1f
            squad.worldX = (squad.worldX + dirX).coerceIn(0.5f, CampaignCatalog.MAP_W - 0.5f)
        }
    }

    private fun syncSurvivors(battle: TacticalBattleState, side: Side, squad: SquadState) {
        // Count alive OR cleanly retreated armed survivors
        val surviving = battle.soldiers.filter {
            it.side == side && it.hp > 0f && it.type != UnitType.SPY
        }
        squad.knights = surviving.count { it.type == UnitType.KNIGHT }
        squad.barbarians = surviving.count { it.type == UnitType.BARBARIAN }
        squad.archers = surviving.count { it.type == UnitType.ARCHER }
        if (squad.armedSoldiers <= 0) {
            squad.spies = 0
        }
        squad.clampToCap()
    }

    /**
     * Unified headless auto-resolve: steps the exact same TacticalCombatSystem.stepBattle() loop
     * so manual tactical combat and auto-resolve always agree on outcomes (including fort Archers).
     */
    fun resolveAutoBattle(
        playerSquad: SquadState,
        enemySquad: SquadState,
        tile: GridPos,
        terrain: TerrainType,
        ruleset: Ruleset,
        prng: SplitMix64,
        customFormations: Map<FormationId, CustomFormationLayout> = emptyMap(),
        fortOwner: Side = Side.NEUTRAL,
    ): TacticalBattleState {
        val state = createBattleState(
            playerSquad = playerSquad,
            enemySquad = enemySquad,
            tile = tile,
            terrain = terrain,
            ruleset = ruleset,
            customFormations = customFormations,
            fortOwner = fortOwner,
        )
        // Auto-resolve gives Archers smart hold-fire discipline in Tactical 16-Bit when melee clashes close in
        val events = ArrayList<SimEvent>(8)
        var ticks = 0
        val maxTicks = 60 * 60 // 60 simulated seconds cap
        while (state.resolvedWinner == null && ticks < maxTicks) {
            if (ruleset == Ruleset.TACTICAL_16BIT) {
                state.playerOrders.archersStance =
                    if (state.friendlyFireRiskActive) ClassStance.HOLD_FIRE else ClassStance.VOLLEY
            }
            stepBattle(state, 1f / 60f, prng, events)
            ticks++
        }
        if (state.resolvedWinner == null) {
            val pHp = state.soldiers.filter { it.side == Side.PLAYER && it.alive }.sumOf { it.hp.toDouble() }
            val eHp = state.soldiers.filter { it.side == Side.ENEMY && it.alive }.sumOf { it.hp.toDouble() }
            state.resolvedWinner = if (pHp >= eHp) Side.PLAYER else Side.ENEMY
        }
        return state
    }
}
