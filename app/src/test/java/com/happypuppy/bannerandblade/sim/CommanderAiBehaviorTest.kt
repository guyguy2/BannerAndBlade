package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommanderAiBehaviorTest {

    private fun simpleMap(): WarMap {
        val tiles = Array(18 * 11) { idx -> MapTile(idx % 18, idx / 18, TerrainType.PLAINS) }
        val m = WarMap(18, 11, tiles)
        m.tiles[5 * 18 + 2] = MapTile(2, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
        m.tiles[5 * 18 + 15] = MapTile(15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
        return m
    }

    @Test
    fun allEightCommandersHaveDistinctProfilesAndMetadata() {
        assertEquals(8, CommanderId.entries.size)
        val names = CommanderId.entries.map { it.displayName }.toSet()
        assertEquals(8, names.size)
        for (id in CommanderId.entries) {
            val p = CommanderAiSystem.profileOf(id)
            assertEquals(id, p.id)
            assertTrue(id.quote.isNotBlank())
        }
    }

    @Test
    fun athenaNeverSurrendersEvenWhenHopelesslyOutnumbered() {
        val map = simpleMap()
        map.tiles[5 * 18 + 15] = MapTile(15, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
        val squads = listOf(
            SquadState(1, "Player", Side.PLAYER, knights = 14, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f),
            SquadState(2, "Last", Side.ENEMY, knights = 1, barbarians = 0, archers = 0, spies = 0, worldX = 14.5f, worldY = 5.5f),
        )
        assertFalse(CommanderAiSystem.shouldSurrender(CommanderId.ATHENA, map, squads))
        assertTrue(CommanderAiSystem.profileOf(CommanderId.ATHENA).exhaustedPush)
    }

    @Test
    fun alexanderSurrendersHonorablyWhenOutnumberedAndFlagless() {
        val map = simpleMap()
        map.tiles[5 * 18 + 15] = MapTile(15, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
        val squads = listOf(
            SquadState(1, "Player", Side.PLAYER, knights = 14, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f),
            SquadState(2, "Last", Side.ENEMY, knights = 1, barbarians = 0, archers = 0, spies = 0, worldX = 14.5f, worldY = 5.5f),
        )
        assertTrue(CommanderAiSystem.shouldSurrender(CommanderId.ALEXANDER, map, squads))
    }

    @Test
    fun sunTzuHasHighestFlagAndSupplyDiscipline() {
        val sun = CommanderAiSystem.profileOf(CommanderId.SUN_TZU)
        val ivan = CommanderAiSystem.profileOf(CommanderId.CRAZY_IVAN)
        assertTrue(sun.flagDefense > 0.9f)
        assertTrue(sun.supplyDiscipline > 0.9f)
        assertTrue(sun.terrainAwareness > ivan.terrainAwareness)
    }

    @Test
    fun alexanderPrefersOpenGroundOverRoughTerrain() {
        val alex = CommanderAiSystem.profileOf(CommanderId.ALEXANDER)
        val gero = CommanderAiSystem.profileOf(CommanderId.GERONIMO)
        assertTrue(alex.roughTerrainSpeedScale < gero.roughTerrainSpeedScale)
        assertEquals(1.0f, gero.roughTerrainSpeedScale, 0.01f)
    }

    @Test
    fun aiAssignsStrategicWaypointsTowardObjectives() {
        val map = simpleMap()
        val p = SquadState(1, "P", Side.PLAYER, knights = 4, barbarians = 3, archers = 3, spies = 0, worldX = 2.5f, worldY = 5.5f)
        val e = SquadState(2, "E", Side.ENEMY, knights = 4, barbarians = 3, archers = 3, spies = 0, worldX = 14.5f, worldY = 5.5f)
        val squads = mutableListOf(p, e)

        CommanderAiSystem.stepStrategicAi(CommanderId.CAESAR, map, squads, SplitMix64(12L))
        assertTrue("Expected AI squad to chart strategic waypoints", e.waypoints.isNotEmpty())
    }

    @Test
    fun disciplinedTacticalAiHaltsArchersWhenMeleeClashesOverlap() {
        val p = SquadState(1, "P", Side.PLAYER, knights = 5, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "E", Side.ENEMY, knights = 4, barbarians = 0, archers = 4, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val battle = TacticalCombatSystem.createBattleState(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT)
        // Place opposing melee soldiers inside overlap range
        battle.soldiers.first { it.side == Side.PLAYER }.x = 560f
        battle.soldiers.first { it.side == Side.ENEMY && it.type == UnitType.KNIGHT }.x = 565f

        CommanderAiSystem.stepTacticalAi(CommanderId.SUN_TZU, battle)
        assertEquals(ClassStance.HOLD_FIRE, battle.enemyOrders.archersStance)
    }

    @Test
    fun crazyIvanGeneratesRoutesWithoutCrashing() {
        val map = simpleMap()
        val p = SquadState(1, "P", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 2.5f, worldY = 5.5f)
        val e = SquadState(2, "Ivan", Side.ENEMY, knights = 3, barbarians = 4, archers = 0, spies = 0, worldX = 14.5f, worldY = 5.5f)
        val squads = mutableListOf(p, e)

        CommanderAiSystem.stepStrategicAi(CommanderId.CRAZY_IVAN, map, squads, SplitMix64(55L))
        assertTrue(e.waypoints.isNotEmpty())
    }

    @Test
    fun tacticalAiTriggersRetreatWhenOutnumberedFourToOne() {
        val p = SquadState(1, "Army", Side.PLAYER, knights = 10, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "Remnant", Side.ENEMY, knights = 2, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val battle = TacticalCombatSystem.createBattleState(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT)

        CommanderAiSystem.stepTacticalAi(CommanderId.ALEXANDER, battle)
        assertEquals(ClassStance.RETREAT, battle.enemyOrders.knightsStance)
    }
}
