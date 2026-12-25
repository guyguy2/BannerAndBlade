package com.happypuppy.bannerandblade.sim

import kotlin.math.hypot

/**
 * Pure-Kotlin squad management (14-soldier cap, 20-squad map cap, Split/Join),
 * Fog of War line of sight (including 2x Spy vision & Forest concealment),
 * and lone Spy capture rules.
 */
object SquadAndVisibilitySystem {

    const val BASE_SIGHT_RADIUS = 3.0f
    const val SPY_CAPTURE_RADIUS = 0.65f

    data class SplitTransfer(
        val knights: Int = 0,
        val barbarians: Int = 0,
        val archers: Int = 0,
        val spies: Int = 0,
    ) {
        val total: Int get() = knights + barbarians + archers + spies
    }

    fun splitSquad(
        map: WarMap,
        squads: MutableList<SquadState>,
        sourceSquadId: Int,
        transfer: SplitTransfer,
        nextSquadId: () -> Int,
    ): SquadState? {
        val activeSquads = squads.count { it.totalSoldiers > 0 }
        if (activeSquads >= SquadState.MAX_TOTAL_SQUADS) return null

        val source = squads.firstOrNull { it.id == sourceSquadId } ?: return null
        if (transfer.total <= 0) return null
        if (transfer.knights > source.knights ||
            transfer.barbarians > source.barbarians ||
            transfer.archers > source.archers ||
            transfer.spies > source.spies
        ) {
            return null
        }
        if (source.totalSoldiers - transfer.total <= 0) return null

        source.knights -= transfer.knights
        source.barbarians -= transfer.barbarians
        source.archers -= transfer.archers
        source.spies -= transfer.spies

        val spawnPos = findAdjacentSpawnTile(map, source.tilePos)
        val newId = nextSquadId()
        val child = SquadState(
            id = newId,
            name = "${source.side.name.first()}$newId",
            side = source.side,
            knights = transfer.knights,
            barbarians = transfer.barbarians,
            archers = transfer.archers,
            spies = transfer.spies,
            worldX = spawnPos.x + 0.5f,
            worldY = spawnPos.y + 0.5f,
            food = source.food,
            condition = source.condition,
            formation = source.formation,
        )
        child.clampToCap()
        squads.add(child)
        return child
    }

    fun joinSquads(
        squads: MutableList<SquadState>,
        sourceSquadId: Int,
        targetSquadId: Int,
        maxDistanceTiles: Float = 1.65f,
    ): Boolean {
        if (sourceSquadId == targetSquadId) return false
        val src = squads.firstOrNull { it.id == sourceSquadId && it.totalSoldiers > 0 } ?: return false
        val dst = squads.firstOrNull { it.id == targetSquadId && it.totalSoldiers > 0 } ?: return false
        if (src.side != dst.side) return false
        val dist = hypot(src.worldX - dst.worldX, src.worldY - dst.worldY)
        if (dist > maxDistanceTiles) return false

        val freeSlots = SquadState.MAX_SOLDIERS_PER_SQUAD - dst.totalSoldiers
        if (freeSlots <= 0) return false

        var remaining = freeSlots
        val moveK = minOf(src.knights, remaining)
        dst.knights += moveK; src.knights -= moveK; remaining -= moveK

        val moveB = minOf(src.barbarians, remaining)
        dst.barbarians += moveB; src.barbarians -= moveB; remaining -= moveB

        val moveA = minOf(src.archers, remaining)
        dst.archers += moveA; src.archers -= moveA; remaining -= moveA

        val moveS = minOf(src.spies, remaining)
        dst.spies += moveS; src.spies -= moveS

        // Blend food & condition proportionally
        dst.food = ((dst.food + src.food) * 0.5f).coerceIn(0f, 100f)
        dst.condition = ((dst.condition + src.condition) * 0.5f).coerceIn(0f, 100f)

        if (src.totalSoldiers <= 0) {
            squads.removeAll { it.id == src.id }
        }
        return true
    }

    fun sightRadiusTiles(map: WarMap, squad: SquadState): Float {
        val tile = map.tileAt(squad.worldX.toInt(), squad.worldY.toInt())
        val base = BASE_SIGHT_RADIUS + tile.terrain.sightBonus
        return if (squad.hasSpy) base * 2.0f else base
    }

    fun computeVisibleTiles(map: WarMap, squads: List<SquadState>, viewerSide: Side): BooleanArray {
        val vis = BooleanArray(map.width * map.height)
        computeVisibleTiles(map, squads, viewerSide, vis)
        return vis
    }

    /**
     * Zero-allocation visibility computation writing directly into [out].
     */
    fun computeVisibleTiles(
        map: WarMap,
        squads: List<SquadState>,
        viewerSide: Side,
        out: BooleanArray,
    ) {
        if (!map.fogOfWar) {
            out.fill(true)
            return
        }
        out.fill(false)

        // Friendly villages and forts provide local 2-tile vision
        val tiles = map.tiles
        for (i in tiles.indices) {
            val tile = tiles[i]
            if ((tile.terrain == TerrainType.VILLAGE || tile.terrain == TerrainType.FORT) &&
                tile.owner == viewerSide
            ) {
                revealCircle(map, out, tile.x + 0.5f, tile.y + 0.5f, 2.2f)
            }
        }

        for (i in squads.indices) {
            val squad = squads[i]
            if (squad.side != viewerSide || squad.totalSoldiers <= 0) continue
            val radius = sightRadiusTiles(map, squad)
            revealCircle(map, out, squad.worldX, squad.worldY, radius)
        }
    }

    private fun revealCircle(map: WarMap, vis: BooleanArray, cx: Float, cy: Float, radius: Float) {
        val r2 = radius * radius
        for (y in 0 until map.height) {
            for (x in 0 until map.width) {
                val dx = (x + 0.5f) - cx
                val dy = (y + 0.5f) - cy
                if (dx * dx + dy * dy <= r2) {
                    vis[y * map.width + x] = true
                }
            }
        }
    }

    fun isSquadVisibleToSide(map: WarMap, squads: List<SquadState>, target: SquadState, viewerSide: Side): Boolean {
        if (target.side == viewerSide || !map.fogOfWar) return true
        val targetTile = map.tileAt(target.worldX.toInt(), target.worldY.toInt())
        val concealment = targetTile.terrain.concealmentFactor
        for (i in squads.indices) {
            val watcher = squads[i]
            if (watcher.side != viewerSide || watcher.totalSoldiers <= 0) continue
            val maxRange = sightRadiusTiles(map, watcher) * concealment
            val dist = hypot(watcher.worldX - target.worldX, watcher.worldY - target.worldY)
            if (dist <= maxRange.coerceAtLeast(1.1f)) {
                return true
            }
        }
        return false
    }

    /**
     * Lone Spies are non-combatants: if an armed enemy squad catches a solo Spy,
     * the Spy is captured immediately without initiating a tactical battle.
     */
    fun captureExposedSoloSpies(squads: MutableList<SquadState>, events: MutableList<SimEvent>): Int {
        var captured = 0
        val toRemove = ArrayList<Int>()
        for (spySquad in squads) {
            if (spySquad.totalSoldiers <= 0 || !spySquad.isSoloSpy) continue
            val capturer = squads.firstOrNull { enemy ->
                enemy.side != spySquad.side &&
                    enemy.armedSoldiers > 0 &&
                    hypot(enemy.worldX - spySquad.worldX, enemy.worldY - spySquad.worldY) <= SPY_CAPTURE_RADIUS
            }
            if (capturer != null) {
                toRemove.add(spySquad.id)
                captured++
                events.add(SimEvent.SpyCaptured)
            }
        }
        if (toRemove.isNotEmpty()) {
            squads.removeAll { it.id in toRemove }
        }
        return captured
    }

    private fun findAdjacentSpawnTile(map: WarMap, origin: GridPos): GridPos {
        val offsets = arrayOf(
            GridPos(1, 0), GridPos(-1, 0), GridPos(0, 1), GridPos(0, -1),
            GridPos(1, 1), GridPos(-1, 1), GridPos(1, -1), GridPos(-1, -1),
        )
        var best = origin
        var bestScore = Float.NEGATIVE_INFINITY
        for (off in offsets) {
            val nx = origin.x + off.x
            val ny = origin.y + off.y
            if (!map.inBounds(nx, ny)) continue
            val terrain = map.tileAt(nx, ny).terrain
            val score = terrain.speedFactor - (if (terrain == TerrainType.RIVER || terrain == TerrainType.SWAMP) 2f else 0f)
            if (score > bestScore) {
                bestScore = score
                best = GridPos(nx, ny)
            }
        }
        return best
    }
}
