package com.happypuppy.bannerandblade.sim

import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin terrain movement, A* touch pathing, supply lines, food rationing cliff,
 * Desert stamina rules, water/mountain hazard attrition, and fort training timers.
 */
object TerrainAndSupplySystem {

    const val BASE_MOVE_TILES_PER_SECOND = 1.40f
    const val BASE_FOOD_DRAIN_PER_SOLDIER_SEC = 0.085f
    const val BASE_CONDITION_MARCH_DRAIN = 1.35f
    const val IDLE_CONDITION_RECOVERY_PER_SEC = 2.60f
    const val RATIONING_CONDITION_DRAIN_MULT = 3.0f
    const val SOLO_SPY_SPEED_MULT = 1.35f

    fun effectiveSpeedMultiplier(
        terrain: TerrainType,
        squad: SquadState,
        commanderId: CommanderId?,
    ): Float {
        var factor = terrain.speedFactor
        if (commanderId == CommanderId.GERONIMO &&
            (terrain == TerrainType.FOREST || terrain == TerrainType.MOUNTAIN)
        ) {
            factor = 1.0f
        }
        val soloSpyBoost = if (squad.isSoloSpy) SOLO_SPY_SPEED_MULT else 1.0f
        val conditionFactor = 0.65f + 0.35f * (squad.condition / 100f).coerceIn(0f, 1f)
        return factor * soloSpyBoost * conditionFactor
    }

    fun conditionPowerMultiplier(condition: Float): Float {
        val norm = (condition / 100f).coerceIn(0f, 1f)
        return 0.55f + 0.45f * norm
    }

    fun terrainDefenseBonus(terrain: TerrainType, defenderHasArcher: Boolean): Float {
        return when (terrain) {
            TerrainType.FORT -> if (defenderHasArcher) 0.45f else 0.20f
            else -> terrain.combatModifier
        }
    }

    private data class PathNode(val pos: GridPos, val g: Float, val f: Float) : Comparable<PathNode> {
        override fun compareTo(other: PathNode): Int = f.compareTo(other.f)
    }

    fun findPathAStar(
        map: WarMap,
        start: GridPos,
        goal: GridPos,
        commanderId: CommanderId? = null,
        avoidHazards: Boolean = true,
    ): PathPreview {
        if (!map.inBounds(start.x, start.y) || !map.inBounds(goal.x, goal.y)) {
            return PathPreview(emptyList(), 0f, 0f, 0, 0, reachable = false)
        }
        if (start == goal) {
            return PathPreview(listOf(goal), 0f, 0f, 0, 0, reachable = true)
        }

        val gScore = HashMap<GridPos, Float>(map.width * map.height)
        val cameFrom = HashMap<GridPos, GridPos>(map.width * map.height)
        val closed = HashSet<GridPos>(map.width * map.height)
        val open = PriorityQueue<PathNode>()

        gScore[start] = 0f
        open.add(PathNode(start, 0f, start.distanceTo(goal)))

        val dirs = arrayOf(
            GridPos(1, 0), GridPos(-1, 0), GridPos(0, 1), GridPos(0, -1),
            GridPos(1, 1), GridPos(1, -1), GridPos(-1, 1), GridPos(-1, -1),
        )

        var found = false
        while (open.isNotEmpty()) {
            val cur = open.poll() ?: break
            if (cur.pos == goal) {
                found = true
                break
            }
            if (!closed.add(cur.pos)) continue

            for (d in dirs) {
                val nx = cur.pos.x + d.x
                val ny = cur.pos.y + d.y
                if (!map.inBounds(nx, ny)) continue
                val next = GridPos(nx, ny)
                if (next in closed) continue

                val tile = map.tileAt(nx, ny)
                val stepDist = if (d.x != 0 && d.y != 0) 1.414f else 1.0f
                val stepCost = tileTraversalCost(tile.terrain, map, commanderId, avoidHazards) * stepDist
                val tentativeG = cur.g + stepCost
                val existingG = gScore[next] ?: Float.POSITIVE_INFINITY
                if (tentativeG < existingG) {
                    cameFrom[next] = cur.pos
                    gScore[next] = tentativeG
                    open.add(PathNode(next, tentativeG, tentativeG + next.distanceTo(goal)))
                }
            }
        }

        if (!found) {
            return PathPreview(emptyList(), 0f, 0f, 0, 0, reachable = false)
        }

        val path = ArrayList<GridPos>()
        var cursor: GridPos? = goal
        while (cursor != null && cursor != start) {
            path.add(cursor)
            cursor = cameFrom[cursor]
        }
        path.reverse()

        var eta = 0f
        var fatigue = 0f
        var waterHazards = 0
        var mountainHazards = 0
        var prev = start
        for (wp in path) {
            val dist = prev.distanceTo(wp)
            val t = map.tileAt(wp).terrain
            var spd = t.speedFactor
            if (commanderId == CommanderId.GERONIMO &&
                (t == TerrainType.FOREST || t == TerrainType.MOUNTAIN)
            ) {
                spd = 1.0f
            }
            val tileSec = dist / (BASE_MOVE_TILES_PER_SECOND * spd.coerceAtLeast(0.08f))
            eta += tileSec
            fatigue += tileSec * BASE_CONDITION_MARCH_DRAIN * t.fatigueRate
            if ((t == TerrainType.RIVER || t == TerrainType.SWAMP) && map.waterDanger != HazardLevel.NONE) {
                waterHazards++
            }
            if (t == TerrainType.MOUNTAIN && map.mountainDanger != HazardLevel.NONE) {
                mountainHazards++
            }
            prev = wp
        }

        return PathPreview(
            waypoints = path,
            etaSeconds = eta,
            estimatedFatigue = fatigue,
            waterHazardTiles = waterHazards,
            mountainHazardTiles = mountainHazards,
            reachable = true,
        )
    }

    private fun tileTraversalCost(
        terrain: TerrainType,
        map: WarMap,
        commanderId: CommanderId?,
        avoidHazards: Boolean,
    ): Float {
        var spd = terrain.speedFactor
        if (commanderId == CommanderId.GERONIMO &&
            (terrain == TerrainType.FOREST || terrain == TerrainType.MOUNTAIN)
        ) {
            spd = 1.0f
        }
        var cost = 1f / spd.coerceAtLeast(0.08f)
        if (avoidHazards) {
            if ((terrain == TerrainType.RIVER || terrain == TerrainType.SWAMP) &&
                map.waterDanger != HazardLevel.NONE
            ) {
                cost += 3.5f * map.waterDanger.ordinal
            }
            if (terrain == TerrainType.MOUNTAIN &&
                commanderId != CommanderId.GERONIMO &&
                map.mountainDanger != HazardLevel.NONE
            ) {
                cost += 2.5f * map.mountainDanger.ordinal
            }
        }
        return cost
    }

    fun updateSupplyLinks(map: WarMap, squads: List<SquadState>) {
        val radius = map.supplyLength.tileRadius.toFloat()
        for (squad in squads) {
            if (squad.totalSoldiers <= 0) continue
            var bestDist = Float.POSITIVE_INFINITY
            var bestTile: GridPos? = null
            for (tile in map.tiles) {
                val isDepot = tile.terrain == TerrainType.VILLAGE || tile.terrain == TerrainType.FORT
                if (!isDepot || tile.owner != squad.side) continue
                val d = hypot((tile.x + 0.5f) - squad.worldX, (tile.y + 0.5f) - squad.worldY)
                if (d <= radius && d < bestDist) {
                    bestDist = d
                    bestTile = GridPos(tile.x, tile.y)
                }
            }
            squad.inSupply = bestTile != null
            squad.tetherTile = bestTile
        }
    }

    fun stepStrategicMovementAndLogistics(
        dt: Float,
        map: WarMap,
        squads: MutableList<SquadState>,
        playerCommander: CommanderId? = null,
        enemyCommander: CommanderId? = null,
        prng: SplitMix64,
        events: MutableList<SimEvent>,
    ) {
        updateSupplyLinks(map, squads)

        for (squad in squads) {
            if (squad.totalSoldiers <= 0) continue
            if (squad.retreatCooldown > 0f) {
                squad.retreatCooldown = (squad.retreatCooldown - dt).coerceAtLeast(0f)
            }

            val commander = if (squad.side == Side.ENEMY) enemyCommander else playerCommander
            val tilePos = squad.tilePos
            val currentTile = map.tileAt(tilePos)
            val moving = squad.waypoints.isNotEmpty()

            if (moving) {
                val wp = squad.waypoints.first()
                val targetX = wp.x + 0.5f
                val targetY = wp.y + 0.5f
                val dx = targetX - squad.worldX
                val dy = targetY - squad.worldY
                val dist = hypot(dx, dy)
                val speed = BASE_MOVE_TILES_PER_SECOND * effectiveSpeedMultiplier(currentTile.terrain, squad, commander)
                val step = speed * dt
                if (dist <= max(step, 0.05f)) {
                    squad.worldX = targetX
                    squad.worldY = targetY
                    squad.waypoints.removeAt(0)
                    onEnterTile(map, squad, map.tileAt(wp), events)
                } else {
                    squad.worldX += (dx / dist) * step
                    squad.worldY += (dy / dist) * step
                }
            } else {
                // Ensure standing on friendly village/fort refills immediately too
                onStandTile(map, squad, currentTile)
            }

            // Food drain & supply trickle
            val moveFactor = if (moving) 1.35f else 0.70f
            val soldierWeight = (0.35f + 0.065f * squad.totalSoldiers)
            val foodDrain = BASE_FOOD_DRAIN_PER_SOLDIER_SEC * soldierWeight * moveFactor * dt
            if (currentTile.terrain == TerrainType.VILLAGE && currentTile.owner == squad.side) {
                squad.food = 100f
            } else if (squad.inSupply) {
                // Supply line cushions food usage above 85% and steadily tops rations back up to 85%.
                squad.food = if (squad.food < 85f) {
                    min(85f, squad.food + 1.8f * dt)
                } else {
                    max(85f, squad.food - foodDrain * 0.25f)
                }
            } else {
                squad.food = (squad.food - foodDrain).coerceAtLeast(0f)
            }

            // Condition recovery vs fatigue & 20% rationing cliff
            val isRationing = squad.isRationing
            if (isRationing) {
                val penaltyDrain = BASE_CONDITION_MARCH_DRAIN * RATIONING_CONDITION_DRAIN_MULT * dt
                squad.condition = (squad.condition - penaltyDrain).coerceAtLeast(0f)
            } else if (moving) {
                val fatigue = BASE_CONDITION_MARCH_DRAIN * currentTile.terrain.fatigueRate * dt
                squad.condition = (squad.condition - fatigue).coerceAtLeast(0f)
            } else if (currentTile.terrain.allowsIdleRecovery) {
                val recoveryMult = if (currentTile.owner == squad.side || currentTile.owner == Side.NEUTRAL) 1.0f else 0.6f
                squad.condition = (squad.condition + IDLE_CONDITION_RECOVERY_PER_SEC * recoveryMult * dt).coerceAtMost(100f)
            }

            // Terrain hazards (River/Swamp water danger & Mountain danger; Bridges are safe)
            applyTerrainHazards(dt, map, squad, currentTile.terrain, commander, prng, events)
        }

        // Fort troop reinforcement timer
        val interval = map.fortTrainingRate.intervalSeconds
        for (tile in map.tiles) {
            if (tile.terrain != TerrainType.FORT || tile.owner == Side.NEUTRAL) continue
            val garrison = squads.firstOrNull {
                it.side == tile.owner && it.tilePos.x == tile.x && it.tilePos.y == tile.y && it.totalSoldiers > 0
            }
            if (garrison != null && garrison.totalSoldiers < SquadState.MAX_SOLDIERS_PER_SQUAD) {
                tile.fortRecruitTimer += dt
                if (tile.fortRecruitTimer >= interval) {
                    tile.fortRecruitTimer -= interval
                    // Train balanced troops matching squad needs
                    when {
                        garrison.archers < 4 -> garrison.archers++
                        garrison.knights <= garrison.barbarians -> garrison.knights++
                        else -> garrison.barbarians++
                    }
                    garrison.clampToCap()
                    events.add(SimEvent.FortRecruit)
                }
            } else {
                tile.fortRecruitTimer = 0f
            }
        }
    }

    private fun onEnterTile(
        map: WarMap,
        squad: SquadState,
        tile: MapTile,
        events: MutableList<SimEvent>,
    ) {
        if (tile.hasFlag && tile.flagOwner != squad.side) {
            tile.flagOwner = squad.side
            events.add(SimEvent.BannerCaptured)
        }
        if (tile.terrain == TerrainType.VILLAGE) {
            if (tile.owner != squad.side) {
                tile.owner = squad.side
                events.add(SimEvent.VillageSupply)
            }
            squad.food = 100f
        } else if (tile.terrain == TerrainType.FORT && !squad.isSoloSpy) {
            if (tile.owner != squad.side) {
                tile.owner = squad.side
                events.add(SimEvent.BannerCaptured)
            }
        }
        if (tile.terrain == TerrainType.RIVER || tile.terrain == TerrainType.SWAMP) {
            events.add(SimEvent.RiverSplash)
        }
    }

    private fun onStandTile(map: WarMap, squad: SquadState, tile: MapTile) {
        if (tile.hasFlag && tile.flagOwner != squad.side) {
            tile.flagOwner = squad.side
        }
        if (tile.terrain == TerrainType.VILLAGE && tile.owner == squad.side) {
            squad.food = 100f
        }
    }

    private fun applyTerrainHazards(
        dt: Float,
        map: WarMap,
        squad: SquadState,
        terrain: TerrainType,
        commanderId: CommanderId?,
        prng: SplitMix64,
        events: MutableList<SimEvent>,
    ) {
        val hazardRate = when (terrain) {
            TerrainType.BRIDGE -> 0f
            TerrainType.RIVER, TerrainType.SWAMP -> map.waterDanger.attritionPerSecond
            TerrainType.MOUNTAIN -> if (commanderId == CommanderId.GERONIMO) 0f else map.mountainDanger.attritionPerSecond
            else -> 0f
        }
        if (hazardRate <= 0f || squad.totalSoldiers <= 0) {
            squad.hazardAccum = 0f
            return
        }

        squad.hazardAccum += hazardRate * dt
        if (squad.hazardAccum >= 1.0f) {
            squad.hazardAccum -= 1.0f
            if (prng.nextFloat() < 0.72f) {
                removeOneSoldierForHazard(squad)
                if (terrain == TerrainType.RIVER || terrain == TerrainType.SWAMP) {
                    events.add(SimEvent.RiverSplash)
                }
            }
        }
    }

    private fun removeOneSoldierForHazard(squad: SquadState) {
        when {
            squad.knights > 0 -> squad.knights--
            squad.barbarians > 0 -> squad.barbarians--
            squad.archers > 0 -> squad.archers--
            squad.spies > 0 -> squad.spies--
        }
    }

    /**
     * Pushes a retreating squad 1 tile away from (threatX, threatY), choosing the safest
     * in-bounds adjacent tile that maximizes distance from the threat while avoiding hazards.
     */
    fun pushSquadAwayFrom(map: WarMap, squad: SquadState, threatX: Float, threatY: Float) {
        val originX = squad.worldX.toInt().coerceIn(0, map.width - 1)
        val originY = squad.worldY.toInt().coerceIn(0, map.height - 1)
        val originDist = hypot(squad.worldX - threatX, squad.worldY - threatY)
        var bestX = originX
        var bestY = originY
        var bestScore = Float.NEGATIVE_INFINITY

        for (dy in -1..1) {
            for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = originX + dx
                val ny = originY + dy
                if (!map.inBounds(nx, ny)) continue
                val cx = nx + 0.5f
                val cy = ny + 0.5f
                val dist = hypot(cx - threatX, cy - threatY)
                val tile = map.tileAt(nx, ny)
                val terrain = tile.terrain
                var hazardPenalty = 0f
                if ((terrain == TerrainType.RIVER || terrain == TerrainType.SWAMP) &&
                    map.waterDanger != HazardLevel.NONE
                ) {
                    hazardPenalty += 2.5f + map.waterDanger.ordinal * 1.0f
                }
                if (terrain == TerrainType.MOUNTAIN && map.mountainDanger != HazardLevel.NONE) {
                    hazardPenalty += 2.0f + map.mountainDanger.ordinal * 0.8f
                }
                val friendlyBonus = if (tile.owner == squad.side &&
                    (terrain == TerrainType.VILLAGE || terrain == TerrainType.FORT)
                ) 0.45f else 0f
                val distGainBonus = if (dist > originDist + 0.05f) 4.0f else 0f
                val score = dist * 2.0f + distGainBonus + terrain.speedFactor * 0.6f + friendlyBonus - hazardPenalty
                if (score > bestScore) {
                    bestScore = score
                    bestX = nx
                    bestY = ny
                }
            }
        }
        squad.worldX = bestX + 0.5f
        squad.worldY = bestY + 0.5f
    }
}
