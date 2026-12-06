package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TacticalCombatAndRpsTest {

    @Test
    fun rpsTriangleMultipliersFavorExpectedCounters() {
        assertTrue(TacticalCombatSystem.rpsMultiplier(UnitType.KNIGHT, UnitType.BARBARIAN, false) > 1.5f)
        assertTrue(TacticalCombatSystem.rpsMultiplier(UnitType.BARBARIAN, UnitType.ARCHER, false) > 1.5f)
        assertTrue(TacticalCombatSystem.rpsMultiplier(UnitType.ARCHER, UnitType.KNIGHT, true) > 1.5f)
        assertTrue(TacticalCombatSystem.rpsMultiplier(UnitType.ARCHER, UnitType.KNIGHT, false) < 0.5f)
    }

    @Test
    fun knightsDefeatEqualBarbarians() {
        val p = SquadState(1, "Knights", Side.PLAYER, knights = 8, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "Barbarians", Side.ENEMY, knights = 0, barbarians = 8, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val result = TacticalCombatSystem.resolveAutoBattle(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT, SplitMix64(1L))
        assertEquals(Side.PLAYER, result.resolvedWinner)
    }

    @Test
    fun barbariansDefeatEqualArchers() {
        val p = SquadState(1, "Rushers", Side.PLAYER, knights = 0, barbarians = 8, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "Bowmen", Side.ENEMY, knights = 0, barbarians = 0, archers = 8, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val result = TacticalCombatSystem.resolveAutoBattle(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT, SplitMix64(2L))
        assertEquals(Side.PLAYER, result.resolvedWinner)
    }

    @Test
    fun archersDefeatEqualKnights() {
        val p = SquadState(1, "Bowmen", Side.PLAYER, knights = 0, barbarians = 0, archers = 8, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "Knights", Side.ENEMY, knights = 8, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val result = TacticalCombatSystem.resolveAutoBattle(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT, SplitMix64(3L))
        assertEquals(Side.PLAYER, result.resolvedWinner)
    }

    @Test
    fun fortWallGrantsStrongDefenseBonusWhenArchersGarrisoned() {
        val withArchers = TerrainAndSupplySystem.terrainDefenseBonus(TerrainType.FORT, defenderHasArcher = true)
        val withoutArchers = TerrainAndSupplySystem.terrainDefenseBonus(TerrainType.FORT, defenderHasArcher = false)
        assertEquals(0.45f, withArchers, 0.01f)
        assertTrue(withArchers > withoutArchers)
    }

    @Test
    fun archerVolleyIntoMeleeTriggersFriendlyFireInClassicMode() {
        val p = SquadState(1, "Mix", Side.PLAYER, knights = 5, barbarians = 0, archers = 5, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "Foe", Side.ENEMY, knights = 6, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val battle = TacticalCombatSystem.createBattleState(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.CLASSIC_1984)
        battle.playerOrders.archersStance = ClassStance.VOLLEY
        val events = mutableListOf<SimEvent>()
        val prng = SplitMix64(77L)

        repeat(450) {
            if (battle.resolvedWinner != null) return@repeat
            TacticalCombatSystem.stepBattle(battle, 1f / 60f, prng, events)
        }
        assertTrue("Expected friendly fire hits during unassisted volley", battle.friendlyFireHits > 0)
    }

    @Test
    fun holdFirePreventsAllArcherFriendlyFire() {
        val p = SquadState(1, "Mix", Side.PLAYER, knights = 5, barbarians = 0, archers = 5, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "Foe", Side.ENEMY, knights = 6, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val battle = TacticalCombatSystem.createBattleState(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.CLASSIC_1984)
        battle.playerOrders.archersStance = ClassStance.HOLD_FIRE
        val events = mutableListOf<SimEvent>()
        val prng = SplitMix64(77L)

        repeat(450) {
            if (battle.resolvedWinner != null) return@repeat
            TacticalCombatSystem.stepBattle(battle, 1f / 60f, prng, events)
        }
        assertEquals(0, battle.friendlyFireHits)
    }

    @Test
    fun unifiedAutoResolveMatchesManualBattleSimulation() {
        val p1 = SquadState(1, "Fort", Side.PLAYER, knights = 3, barbarians = 2, archers = 5, spies = 0, worldX = 4.5f, worldY = 5.5f)
        val e1 = SquadState(2, "Siege", Side.ENEMY, knights = 6, barbarians = 2, archers = 2, spies = 0, worldX = 4.5f, worldY = 5.5f)
        val auto = TacticalCombatSystem.resolveAutoBattle(p1, e1, GridPos(4, 5), TerrainType.FORT, Ruleset.TACTICAL_16BIT, SplitMix64(19L))

        val manual = TacticalCombatSystem.createBattleState(p1, e1, GridPos(4, 5), TerrainType.FORT, Ruleset.TACTICAL_16BIT)
        val events = mutableListOf<SimEvent>()
        val prng = SplitMix64(19L)
        repeat(3600) {
            if (manual.resolvedWinner != null) return@repeat
            manual.playerOrders.archersStance =
                if (manual.friendlyFireRiskActive) ClassStance.HOLD_FIRE else ClassStance.VOLLEY
            TacticalCombatSystem.stepBattle(manual, 1f / 60f, prng, events)
        }
        assertEquals(manual.resolvedWinner, auto.resolvedWinner)
    }

    @Test
    fun retreatOrdersExitSoldiersOffArenaEdge() {
        val p = SquadState(1, "Retreaters", Side.PLAYER, knights = 4, barbarians = 2, archers = 2, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "Chasers", Side.ENEMY, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val battle = TacticalCombatSystem.createBattleState(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT)
        battle.playerOrders.knightsStance = ClassStance.RETREAT
        battle.playerOrders.barbariansStance = ClassStance.RETREAT
        battle.playerOrders.archersStance = ClassStance.RETREAT

        val events = mutableListOf<SimEvent>()
        val prng = SplitMix64(5L)
        repeat(600) {
            if (battle.resolvedWinner != null) return@repeat
            TacticalCombatSystem.stepBattle(battle, 1f / 60f, prng, events)
        }
        assertEquals(Side.PLAYER, battle.retreatSide)
        assertTrue(events.contains(SimEvent.RetreatHorn))
    }

    @Test
    fun allNineFormationSlotsPositionSoldiersInsideArena() {
        for (slot in FormationId.entries) {
            val (px, py) = TacticalCombatSystem.computeFormationPoint(
                side = Side.PLAYER,
                formation = slot,
                unitType = UnitType.KNIGHT,
                indexInType = 0,
                countInType = 4,
                customFormations = SaveData.defaultCustomFormations(),
            )
            assertTrue(px in TacticalCombatSystem.ARENA_MIN_X..TacticalCombatSystem.ARENA_MAX_X)
            assertTrue(py in TacticalCombatSystem.ARENA_MIN_Y..TacticalCombatSystem.ARENA_MAX_Y)
        }
    }
}
