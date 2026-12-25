package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerrainAndSupplyTest {

    private fun openMap(
        terrain: TerrainType = TerrainType.PLAINS,
        supplyLength: SupplyLength = SupplyLength.MEDIUM,
        waterDanger: HazardLevel = HazardLevel.LOW,
        mountainDanger: HazardLevel = HazardLevel.LOW,
        fortTrainingRate: FortTrainingRate = FortTrainingRate.VERY_OFTEN,
    ): WarMap {
        val tiles = Array(18 * 11) { idx ->
            MapTile(idx % 18, idx / 18, terrain)
        }
        return WarMap(18, 11, tiles, waterDanger, mountainDanger, supplyLength, fortTrainingRate, false)
    }

    @Test
    fun terrainSpeedModifiersMatchDesignSpec() {
        val sq = SquadState(1, "Alpha", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 2.5f, worldY = 5.5f)
        assertEquals(1.00f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.PLAINS, sq, null), 0.01f)
        assertEquals(1.15f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.ROAD, sq, null), 0.01f)
        assertEquals(1.00f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.BRIDGE, sq, null), 0.01f)
        assertEquals(0.50f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.FOREST, sq, null), 0.01f)
        assertEquals(0.25f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.HILLS, sq, null), 0.01f)
        assertEquals(1.00f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.DESERT, sq, null), 0.01f)
        assertEquals(0.10f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.RIVER, sq, null), 0.01f)
        assertEquals(0.10f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.MOUNTAIN, sq, null), 0.01f)
    }

    @Test
    fun geronimoBypassesForestAndMountainSpeedPenalties() {
        val sq = SquadState(1, "Braves", Side.ENEMY, knights = 0, barbarians = 5, archers = 2, spies = 0, worldX = 5.5f, worldY = 5.5f)
        assertEquals(1.00f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.FOREST, sq, CommanderId.GERONIMO), 0.01f)
        assertEquals(1.00f, TerrainAndSupplySystem.effectiveSpeedMultiplier(TerrainType.MOUNTAIN, sq, CommanderId.GERONIMO), 0.01f)
    }

    @Test
    fun aStarRoutesAcrossBridgeInsteadOfHazardousRiver() {
        val map = openMap(waterDanger = HazardLevel.HIGH)
        for (y in 0 until map.height) {
            map.tiles[y * map.width + 8] = MapTile(8, y, TerrainType.RIVER)
        }
        map.tiles[5 * map.width + 8] = MapTile(8, 5, TerrainType.BRIDGE)

        val path = TerrainAndSupplySystem.findPathAStar(map, GridPos(3, 5), GridPos(13, 5), avoidHazards = true)
        assertTrue(path.reachable)
        assertEquals(0, path.waterHazardTiles)
        assertTrue(path.waypoints.contains(GridPos(8, 5)))
    }

    @Test
    fun bridgeCarriesZeroWaterDrowningAttrition() {
        val map = openMap(TerrainType.BRIDGE, waterDanger = HazardLevel.HIGH)
        val sq = SquadState(1, "Guard", Side.PLAYER, knights = 6, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val squads = mutableListOf(sq)
        val prng = SplitMix64(123L)
        val events = mutableListOf<SimEvent>()

        repeat(300) {
            TerrainAndSupplySystem.stepStrategicMovementAndLogistics(1f / 30f, map, squads, prng = prng, events = events)
        }
        assertEquals(6, sq.totalSoldiers)
    }

    @Test
    fun riverWaterDangerCausesAttritionOverTime() {
        val map = openMap(TerrainType.RIVER, waterDanger = HazardLevel.HIGH)
        val sq = SquadState(1, "Waders", Side.PLAYER, knights = 10, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val squads = mutableListOf(sq)
        val prng = SplitMix64(42L)
        val events = mutableListOf<SimEvent>()

        repeat(400) {
            TerrainAndSupplySystem.stepStrategicMovementAndLogistics(0.1f, map, squads, prng = prng, events = events)
        }
        assertTrue("Expected water attrition losses", sq.totalSoldiers < 10)
    }

    @Test
    fun villageRefillsFoodToHundredAndCapturesOwnership() {
        val map = openMap()
        map.tiles[5 * map.width + 6] = MapTile(6, 5, TerrainType.VILLAGE, Side.ENEMY)
        val sq = SquadState(1, "Raiders", Side.PLAYER, knights = 4, barbarians = 4, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f, food = 15f)
        sq.waypoints.add(GridPos(6, 5))
        val squads = mutableListOf(sq)
        val prng = SplitMix64(7L)
        val events = mutableListOf<SimEvent>()

        repeat(90) {
            TerrainAndSupplySystem.stepStrategicMovementAndLogistics(1f / 30f, map, squads, prng = prng, events = events)
        }
        assertEquals(Side.PLAYER, map.tileAt(6, 5).owner)
        assertEquals(100f, sq.food, 0.5f)
    }

    @Test
    fun supplyTetherRespectsShortMediumLongRange() {
        val map = openMap(supplyLength = SupplyLength.SHORT)
        map.tiles[5 * map.width + 2] = MapTile(2, 5, TerrainType.VILLAGE, Side.PLAYER)
        val sq = SquadState(1, "Scout", Side.PLAYER, knights = 3, barbarians = 0, archers = 0, spies = 0, worldX = 8.5f, worldY = 5.5f)
        TerrainAndSupplySystem.updateSupplyLinks(map, listOf(sq))
        assertFalse(sq.inSupply)
        assertNull(sq.tetherTile)

        map.supplyLength = SupplyLength.MEDIUM
        TerrainAndSupplySystem.updateSupplyLinks(map, listOf(sq))
        assertTrue(sq.inSupply)
        assertNotNull(sq.tetherTile)
    }

    @Test
    fun belowTwentyPercentFoodTriggersRationingCliff() {
        val map = openMap()
        val starving = SquadState(1, "Starving", Side.PLAYER, knights = 5, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f, food = 10f, condition = 90f)
        val fed = SquadState(2, "Fed", Side.PLAYER, knights = 5, barbarians = 0, archers = 0, spies = 0, worldX = 7.5f, worldY = 5.5f, food = 80f, condition = 90f)
        assertTrue(starving.isRationing)
        assertFalse(fed.isRationing)

        val squads = mutableListOf(starving, fed)
        val prng = SplitMix64(9L)
        val events = mutableListOf<SimEvent>()
        repeat(60) {
            TerrainAndSupplySystem.stepStrategicMovementAndLogistics(0.1f, map, squads, prng = prng, events = events)
        }
        assertTrue(starving.condition < 75f)
        assertTrue(fed.condition >= 90f)
    }

    @Test
    fun desertBlocksIdleConditionRecovery() {
        val map = openMap(TerrainType.DESERT)
        val sq = SquadState(1, "Nomads", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f, food = 85f, condition = 50f)
        val squads = mutableListOf(sq)
        val prng = SplitMix64(11L)
        val events = mutableListOf<SimEvent>()

        repeat(80) {
            TerrainAndSupplySystem.stepStrategicMovementAndLogistics(0.1f, map, squads, prng = prng, events = events)
        }
        assertEquals(50f, sq.condition, 0.01f)
    }

    @Test
    fun fortRecruitsSoldiersUpToFourteenCap() {
        val map = openMap(fortTrainingRate = FortTrainingRate.VERY_OFTEN)
        map.tiles[5 * map.width + 4] = MapTile(4, 5, TerrainType.FORT, Side.PLAYER)
        val sq = SquadState(1, "Garrison", Side.PLAYER, knights = 2, barbarians = 2, archers = 1, spies = 0, worldX = 4.5f, worldY = 5.5f)
        val squads = mutableListOf(sq)
        val prng = SplitMix64(15L)
        val events = mutableListOf<SimEvent>()

        repeat(200) {
            TerrainAndSupplySystem.stepStrategicMovementAndLogistics(0.1f, map, squads, prng = prng, events = events)
        }
        assertTrue(sq.totalSoldiers > 5)
        assertTrue(sq.totalSoldiers <= SquadState.MAX_SOLDIERS_PER_SQUAD)
        assertTrue(events.contains(SimEvent.FortRecruit))
    }

    @Test
    fun conditionPowerMultiplierDropsSteeplyAtZeroCondition() {
        assertEquals(1.0f, TerrainAndSupplySystem.conditionPowerMultiplier(100f), 0.01f)
        assertEquals(0.55f, TerrainAndSupplySystem.conditionPowerMultiplier(0f), 0.01f)
    }

    @Test
    fun inSupplySquadAtFullFoodDecaysGentlyInsteadOfSnappingTo85() {
        val map = openMap(supplyLength = SupplyLength.MEDIUM)
        map.tiles[5 * map.width + 4] = MapTile(4, 5, TerrainType.FORT, Side.PLAYER)
        val sq = SquadState(1, "Garrison", Side.PLAYER, knights = 4, barbarians = 2, archers = 2, spies = 0, worldX = 4.5f, worldY = 5.5f, food = 100f)
        val squads = mutableListOf(sq)
        val prng = SplitMix64(21L)
        val events = mutableListOf<SimEvent>()

        TerrainAndSupplySystem.stepStrategicMovementAndLogistics(1f / 60f, map, squads, prng = prng, events = events)
        assertTrue("Expected gentle decay above 85% instead of snapping, got ${sq.food}", sq.food > 99f && sq.food < 100f)

        // Below 85%, supply line should steadily top rations up toward 85%
        sq.food = 60f
        TerrainAndSupplySystem.stepStrategicMovementAndLogistics(1f, map, squads, prng = prng, events = events)
        assertTrue("Expected in-supply recovery below 85%, got ${sq.food}", sq.food > 61f && sq.food <= 85f)
    }
}
