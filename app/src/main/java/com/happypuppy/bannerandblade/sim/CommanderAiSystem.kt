package com.happypuppy.bannerandblade.sim

import kotlin.math.hypot

data class CommanderProfile(
    val id: CommanderId,
    val aggression: Float,
    val flagDefense: Float,
    val supplyDiscipline: Float,
    val terrainAwareness: Float,
    val roughTerrainSpeedScale: Float,
    val surrenderThreshold: Float,
    val exhaustedPush: Boolean,
)

/**
 * Pure-Kotlin strategic and tactical AI for all 8 historical/mythological commanders.
 */
object CommanderAiSystem {

    private val profiles: Map<CommanderId, CommanderProfile> = mapOf(
        CommanderId.CRAZY_IVAN to CommanderProfile(
            id = CommanderId.CRAZY_IVAN,
            aggression = 0.65f,
            flagDefense = 0.25f,
            supplyDiscipline = 0.15f,
            terrainAwareness = 0.15f,
            roughTerrainSpeedScale = 1.0f,
            surrenderThreshold = 0.10f,
            exhaustedPush = false,
        ),
        CommanderId.ATHENA to CommanderProfile(
            id = CommanderId.ATHENA,
            aggression = 1.00f,
            flagDefense = 0.15f,
            supplyDiscipline = 0.10f,
            terrainAwareness = 0.35f,
            roughTerrainSpeedScale = 1.0f,
            surrenderThreshold = 0.0f, // Never surrenders
            exhaustedPush = true,
        ),
        CommanderId.ALEXANDER to CommanderProfile(
            id = CommanderId.ALEXANDER,
            aggression = 0.72f,
            flagDefense = 0.75f,
            supplyDiscipline = 0.80f,
            terrainAwareness = 0.55f,
            roughTerrainSpeedScale = 0.65f,
            surrenderThreshold = 0.15f, // Surrenders honorably when hopeless
            exhaustedPush = false,
        ),
        CommanderId.CAESAR to CommanderProfile(
            id = CommanderId.CAESAR,
            aggression = 0.76f,
            flagDefense = 0.72f,
            supplyDiscipline = 0.82f,
            terrainAwareness = 0.70f,
            roughTerrainSpeedScale = 0.80f,
            surrenderThreshold = 0.10f,
            exhaustedPush = false,
        ),
        CommanderId.GENGHIS_KHAN to CommanderProfile(
            id = CommanderId.GENGHIS_KHAN,
            aggression = 0.86f,
            flagDefense = 0.50f,
            supplyDiscipline = 0.70f,
            terrainAwareness = 0.74f,
            roughTerrainSpeedScale = 0.90f,
            surrenderThreshold = 0.08f,
            exhaustedPush = false,
        ),
        CommanderId.NAPOLEON to CommanderProfile(
            id = CommanderId.NAPOLEON,
            aggression = 0.82f,
            flagDefense = 0.78f,
            supplyDiscipline = 0.84f,
            terrainAwareness = 0.92f,
            roughTerrainSpeedScale = 0.78f,
            surrenderThreshold = 0.12f,
            exhaustedPush = false,
        ),
        CommanderId.GERONIMO to CommanderProfile(
            id = CommanderId.GERONIMO,
            aggression = 0.74f,
            flagDefense = 0.55f,
            supplyDiscipline = 0.75f,
            terrainAwareness = 0.95f,
            roughTerrainSpeedScale = 1.0f, // Ignores forest/mountain penalty
            surrenderThreshold = 0.05f,
            exhaustedPush = false,
        ),
        CommanderId.SUN_TZU to CommanderProfile(
            id = CommanderId.SUN_TZU,
            aggression = 0.85f,
            flagDefense = 0.95f,
            supplyDiscipline = 0.98f,
            terrainAwareness = 0.98f,
            roughTerrainSpeedScale = 0.90f,
            surrenderThreshold = 0.12f,
            exhaustedPush = false,
        ),
    )

    fun profileOf(id: CommanderId): CommanderProfile =
        profiles[id] ?: error("Missing profile for $id")

    fun shouldSurrender(
        commander: CommanderId,
        map: WarMap,
        squads: List<SquadState>,
    ): Boolean {
        val profile = profileOf(commander)
        if (profile.surrenderThreshold <= 0f) return false

        val enemySoldiers = squads.filter { it.side == Side.ENEMY }.sumOf { it.armedSoldiers }
        val playerSoldiers = squads.filter { it.side == Side.PLAYER }.sumOf { it.armedSoldiers }
        if (enemySoldiers <= 0) return true
        if (playerSoldiers <= 0) return false

        val enemyFlags = map.countFlags(Side.ENEMY)
        val totalFlags = map.tiles.count { it.hasFlag }.coerceAtLeast(1)
        val ratio = enemySoldiers.toFloat() / (playerSoldiers + enemySoldiers).toFloat()
        return ratio <= profile.surrenderThreshold && enemyFlags <= totalFlags / 3
    }

    fun stepStrategicAi(
        commander: CommanderId,
        map: WarMap,
        squads: MutableList<SquadState>,
        prng: SplitMix64,
    ) {
        val profile = profileOf(commander)
        val enemySquads = squads.filter { it.side == Side.ENEMY && it.armedSoldiers > 0 }
        val playerSquads = squads.filter { it.side == Side.PLAYER && it.totalSoldiers > 0 }
        if (enemySquads.isEmpty() || playerSquads.isEmpty()) return

        for (squad in enemySquads) {
            // Skip replanning if currently moving along a valid route
            if (squad.waypoints.isNotEmpty() && squad.retreatCooldown <= 0f) continue

            // Low food or exhausted troops seek friendly village unless commander pushes regardless
            if (!profile.exhaustedPush &&
                profile.supplyDiscipline > 0.45f &&
                (squad.food < 28f || squad.condition < 30f)
            ) {
                val supplyTile = findNearestTile(map, squad.tilePos) {
                    (it.terrain == TerrainType.VILLAGE || it.terrain == TerrainType.FORT) && it.owner != Side.PLAYER
                }
                if (supplyTile != null && supplyTile != squad.tilePos) {
                    assignRoute(map, squad, supplyTile, commander, profile.terrainAwareness > 0.4f)
                    continue
                }
            }

            // Solo non-combatant spy flees toward safety
            if (squad.isSoloSpy) continue

            val target = chooseBestTarget(commander, profile, map, squad, playerSquads, prng)
            if (target != null && target != squad.tilePos) {
                assignRoute(map, squad, target, commander, profile.terrainAwareness > 0.35f)
            }

            // Pick smart tactical formation matching composition & terrain
            squad.formation = chooseStrategicFormation(commander, squad, map.tileAt(squad.tilePos).terrain)
        }
    }

    private fun chooseBestTarget(
        commander: CommanderId,
        profile: CommanderProfile,
        map: WarMap,
        squad: SquadState,
        playerSquads: List<SquadState>,
        prng: SplitMix64,
    ): GridPos? {
        if (commander == CommanderId.CRAZY_IVAN) {
            // Erratic choice among player squads and flags
            val candidates = ArrayList<GridPos>()
            playerSquads.forEach { candidates.add(it.tilePos) }
            map.tiles.filter { it.hasFlag && it.flagOwner == Side.PLAYER }.forEach {
                candidates.add(GridPos(it.x, it.y))
            }
            if (candidates.isEmpty()) return null
            return candidates[prng.nextInt(candidates.size)]
        }

        var bestPos: GridPos? = null
        var bestScore = Float.NEGATIVE_INFINITY

        // Score flags and villages
        for (tile in map.tiles) {
            val pos = GridPos(tile.x, tile.y)
            val dist = hypot((pos.x - squad.worldX), (pos.y - squad.worldY)).coerceAtLeast(0.5f)
            var score = 0f

            if (tile.hasFlag && tile.flagOwner != Side.ENEMY) {
                score += (55f * profile.aggression) / dist
            }
            if (tile.hasFlag && tile.flagOwner == Side.ENEMY) {
                // Guard own flag if a player squad is approaching
                val closestThreat = playerSquads.minOfOrNull {
                    hypot(it.worldX - (tile.x + 0.5f), it.worldY - (tile.y + 0.5f))
                } ?: 99f
                if (closestThreat < 5.5f) {
                    score += (70f * profile.flagDefense) / (closestThreat + 0.5f)
                }
            }
            if (tile.terrain == TerrainType.VILLAGE && tile.owner != Side.ENEMY) {
                val raidWeight = if (commander == CommanderId.GENGHIS_KHAN || commander == CommanderId.GERONIMO) 56f else 32f
                score += (raidWeight * profile.supplyDiscipline) / dist
            }
            if (tile.terrain == TerrainType.FORT && tile.owner != Side.ENEMY && squad.archers > 0) {
                score += (48f * profile.terrainAwareness) / dist
            }
            if ((tile.terrain == TerrainType.MOUNTAIN || tile.terrain == TerrainType.FOREST) &&
                commander == CommanderId.GERONIMO
            ) {
                score += 22f / dist
            }
            if ((tile.terrain == TerrainType.HILLS || tile.terrain == TerrainType.MOUNTAIN) &&
                commander == CommanderId.NAPOLEON
            ) {
                score += 26f / dist
            }

            if (score > bestScore) {
                bestScore = score
                bestPos = pos
            }
        }

        // Score engaging enemy squads using RPS counter awareness
        for (target in playerSquads) {
            val dist = hypot(target.worldX - squad.worldX, target.worldY - squad.worldY).coerceAtLeast(0.5f)
            val rpsAdvantage = estimateMatchupScore(squad, target)
            val counterScale = if (commander == CommanderId.SUN_TZU) 1.5f else 1.0f
            val score = ((38f * profile.aggression) + rpsAdvantage * 24f * counterScale) / dist
            if (score > bestScore) {
                bestScore = score
                bestPos = target.tilePos
            }
        }

        return bestPos
    }

    private fun estimateMatchupScore(ours: SquadState, theirs: SquadState): Float {
        if (theirs.isSoloSpy) return 1.8f
        var score = (ours.armedSoldiers - theirs.armedSoldiers) * 0.15f
        if (ours.knights > theirs.knights && theirs.barbarians > 0) score += 0.6f
        if (ours.barbarians > theirs.barbarians && theirs.archers > 0) score += 0.7f
        if (ours.archers > theirs.archers && theirs.knights > 0) score += 0.6f
        return score
    }

    private fun assignRoute(
        map: WarMap,
        squad: SquadState,
        goal: GridPos,
        commander: CommanderId,
        avoidHazards: Boolean,
    ) {
        val preview = TerrainAndSupplySystem.findPathAStar(
            map = map,
            start = squad.tilePos,
            goal = goal,
            commanderId = commander,
            avoidHazards = avoidHazards,
        )
        if (preview.reachable && preview.waypoints.isNotEmpty()) {
            squad.waypoints.clear()
            squad.waypoints.addAll(preview.waypoints)
        }
    }

    private fun findNearestTile(map: WarMap, from: GridPos, predicate: (MapTile) -> Boolean): GridPos? {
        var best: GridPos? = null
        var bestDist = Float.POSITIVE_INFINITY
        for (tile in map.tiles) {
            if (!predicate(tile)) continue
            val pos = GridPos(tile.x, tile.y)
            val d = from.distanceTo(pos)
            if (d < bestDist) {
                bestDist = d
                best = pos
            }
        }
        return best
    }

    private fun chooseStrategicFormation(
        commander: CommanderId,
        squad: SquadState,
        terrain: TerrainType,
    ): FormationId {
        return when {
            terrain == TerrainType.FORT && squad.archers > 0 -> FormationId.ARCHER_GUARD
            commander == CommanderId.ALEXANDER -> FormationId.PHALANX
            commander == CommanderId.GENGHIS_KHAN -> FormationId.SKIRMISH_RUMBLE
            squad.barbarians >= squad.knights + 2 -> FormationId.ANTI_ARCHER_RUSH
            squad.archers >= 3 -> FormationId.ARCHER_GUARD
            else -> FormationId.LEGION
        }
    }

    fun stepTacticalAi(
        commander: CommanderId,
        battle: TacticalBattleState,
    ) {
        val profile = profileOf(commander)
        val playerMeleeClose = battle.soldiers.any {
            it.side == Side.PLAYER && it.alive && it.type != UnitType.ARCHER && it.x > 520f
        }
        val enemyMeleeAlive = battle.soldiers.any {
            it.side == Side.ENEMY && it.alive && it.type != UnitType.ARCHER
        }

        battle.enemyOrders.knightsStance = ClassStance.ADVANCE
        battle.enemyOrders.barbariansStance = ClassStance.ADVANCE

        // Disciplined commanders halt archer volleys when melee clashes risk friendly fire
        val holdFireForSafety = profile.terrainAwareness >= 0.7f && enemyMeleeAlive && playerMeleeClose &&
            battle.soldiers.any { e ->
                e.side == Side.ENEMY && e.alive && e.type != UnitType.ARCHER &&
                    battle.soldiers.any { p ->
                        p.side == Side.PLAYER && p.alive && kotlin.math.abs(p.x - e.x) <= 22f
                    }
            }

        battle.enemyOrders.archersStance = if (holdFireForSafety) ClassStance.HOLD_FIRE else ClassStance.VOLLEY

        // Retreat only if hopelessly outnumbered and commander allows retreat
        val enemyAlive = battle.aliveCount(Side.ENEMY)
        val playerAlive = battle.aliveCount(Side.PLAYER)
        if (profile.surrenderThreshold > 0f &&
            enemyAlive <= 2 &&
            playerAlive >= enemyAlive * 4 &&
            !battle.isFortSiege
        ) {
            battle.enemyOrders.knightsStance = ClassStance.RETREAT
            battle.enemyOrders.barbariansStance = ClassStance.RETREAT
            battle.enemyOrders.archersStance = ClassStance.RETREAT
        }
    }
}
