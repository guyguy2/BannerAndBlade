package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SquadVisibilityAndSpyTest {

    private fun testMap(terrain: TerrainType = TerrainType.PLAINS, fog: Boolean = true): WarMap {
        val tiles = Array(18 * 11) { idx -> MapTile(idx % 18, idx / 18, terrain) }
        return WarMap(18, 11, tiles, fogOfWar = fog)
    }

    @Test
    fun squadEnforcesFourteenSoldierCap() {
        val sq = SquadState(1, "Full", Side.PLAYER, knights = 6, barbarians = 6, archers = 4, spies = 2, worldX = 2.5f, worldY = 5.5f)
        sq.clampToCap()
        assertEquals(SquadState.MAX_SOLDIERS_PER_SQUAD, sq.totalSoldiers)
    }

    @Test
    fun splitSquadCreatesAdjacentChildSquad() {
        val map = testMap()
        val parent = SquadState(1, "Parent", Side.PLAYER, knights = 6, barbarians = 4, archers = 2, spies = 1, worldX = 5.5f, worldY = 5.5f)
        val squads = mutableListOf(parent)
        var nextId = 2

        val child = SquadAndVisibilitySystem.splitSquad(
            map = map,
            squads = squads,
            sourceSquadId = 1,
            transfer = SquadAndVisibilitySystem.SplitTransfer(knights = 2, archers = 1, spies = 1),
            nextSquadId = { nextId++ },
        )
        assertNotNull(child)
        assertEquals(2, squads.size)
        assertEquals(9, parent.totalSoldiers)
        assertEquals(4, child!!.totalSoldiers)
    }

    @Test
    fun splitSquadRefusesWhenMapReachesTwentySquadCap() {
        val map = testMap()
        val squads = MutableList(20) { idx ->
            SquadState(idx + 1, "S$idx", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 2.5f + idx * 0.5f, worldY = 5.5f)
        }
        val child = SquadAndVisibilitySystem.splitSquad(
            map = map,
            squads = squads,
            sourceSquadId = 1,
            transfer = SquadAndVisibilitySystem.SplitTransfer(knights = 2),
            nextSquadId = { 99 },
        )
        assertNull(child)
        assertEquals(20, squads.size)
    }

    @Test
    fun joinSquadsMergesUpToFourteenAndRemovesEmptySource() {
        val a = SquadState(1, "A", Side.PLAYER, knights = 4, barbarians = 2, archers = 0, spies = 0, worldX = 4.5f, worldY = 5.5f)
        val b = SquadState(2, "B", Side.PLAYER, knights = 3, barbarians = 1, archers = 2, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val squads = mutableListOf(a, b)

        val ok = SquadAndVisibilitySystem.joinSquads(squads, 1, 2)
        assertTrue(ok)
        assertEquals(1, squads.size)
        assertEquals(12, b.totalSoldiers)
    }

    @Test
    fun joinSquadsHandlesOverflowPartialTransfer() {
        val a = SquadState(1, "A", Side.PLAYER, knights = 6, barbarians = 0, archers = 0, spies = 0, worldX = 4.5f, worldY = 5.5f)
        val b = SquadState(2, "B", Side.PLAYER, knights = 10, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val squads = mutableListOf(a, b)

        val ok = SquadAndVisibilitySystem.joinSquads(squads, 1, 2)
        assertTrue(ok)
        assertEquals(2, squads.size)
        assertEquals(14, b.totalSoldiers)
        assertEquals(2, a.totalSoldiers)
    }

    @Test
    fun spyDoublesSightRadiusAcrossTerrain() {
        val map = testMap()
        val normal = SquadState(1, "Line", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val withSpy = SquadState(2, "Recon", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 1, worldX = 5.5f, worldY = 5.5f)

        val baseR = SquadAndVisibilitySystem.sightRadiusTiles(map, normal)
        val spyR = SquadAndVisibilitySystem.sightRadiusTiles(map, withSpy)
        assertEquals(baseR * 2f, spyR, 0.01f)
    }

    @Test
    fun hillsAndMountainsIncreaseSightRadius() {
        val map = testMap()
        map.tiles[5 * map.width + 5] = MapTile(5, 5, TerrainType.HILLS)
        map.tiles[5 * map.width + 8] = MapTile(8, 5, TerrainType.MOUNTAIN)

        val hillSq = SquadState(1, "Hill", Side.PLAYER, knights = 3, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val peakSq = SquadState(2, "Peak", Side.PLAYER, knights = 3, barbarians = 0, archers = 0, spies = 0, worldX = 8.5f, worldY = 5.5f)

        assertEquals(4.0f, SquadAndVisibilitySystem.sightRadiusTiles(map, hillSq), 0.01f)
        assertEquals(5.0f, SquadAndVisibilitySystem.sightRadiusTiles(map, peakSq), 0.01f)
    }

    @Test
    fun forestConcealmentHidesEnemyUntilClose() {
        val map = testMap(TerrainType.FOREST, fog = true)
        val player = SquadState(1, "P", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 3.5f, worldY = 5.5f)
        val farEnemy = SquadState(2, "E", Side.ENEMY, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 6.0f, worldY = 5.5f)
        val squads = listOf(player, farEnemy)

        assertFalse(SquadAndVisibilitySystem.isSquadVisibleToSide(map, squads, farEnemy, Side.PLAYER))
        farEnemy.worldX = 4.4f
        assertTrue(SquadAndVisibilitySystem.isSquadVisibleToSide(map, squads, farEnemy, Side.PLAYER))
    }

    @Test
    fun soloSpyMovesAtFasterPaceThanArmedSquad() {
        val map = testMap(TerrainType.PLAINS)
        val soloSpy = SquadState(1, "Spy", Side.PLAYER, knights = 0, barbarians = 0, archers = 0, spies = 1, worldX = 2.5f, worldY = 5.5f)
        val armed = SquadState(2, "Armed", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 2.5f, worldY = 5.5f)

        assertTrue(soloSpy.isSoloSpy)
        assertTrue(
            TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.PLAINS, soloSpy, null) >
                TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.PLAINS, armed, null)
        )
    }

    @Test
    fun loneSpyIsCapturedImmediatelyWhenCaughtByArmedEnemy() {
        val spy = SquadState(1, "Phantom", Side.PLAYER, knights = 0, barbarians = 0, archers = 0, spies = 1, worldX = 5.5f, worldY = 5.5f)
        val hunter = SquadState(2, "Patrol", Side.ENEMY, knights = 3, barbarians = 0, archers = 0, spies = 0, worldX = 5.7f, worldY = 5.5f)
        val squads = mutableListOf(spy, hunter)
        val events = mutableListOf<SimEvent>()

        val captured = SquadAndVisibilitySystem.captureExposedSoloSpies(squads, events)
        assertEquals(1, captured)
        assertEquals(1, squads.size)
        assertEquals(hunter.id, squads.first().id)
        assertTrue(events.contains(SimEvent.SpyCaptured))
    }

    @Test
    fun zeroAllocComputeVisibleTilesMatchesAllocatingOverloadAndClearsStaleBits() {
        val map = testMap(TerrainType.PLAINS, fog = true)
        val sq = SquadState(1, "Scout", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 3.5f, worldY = 5.5f)
        val squads = listOf(sq)

        val scratch = BooleanArray(map.width * map.height) { true } // pre-dirty with stale true bits
        SquadAndVisibilitySystem.computeVisibleTiles(map, squads, Side.PLAYER, scratch)
        val fresh = SquadAndVisibilitySystem.computeVisibleTiles(map, squads, Side.PLAYER)

        assertTrue("Zero-alloc computeVisibleTiles must match allocating overload exactly", fresh.contentEquals(scratch))
        assertFalse("Stale bits far from squad must be cleared", scratch[5 * map.width + 16])
    }
}
