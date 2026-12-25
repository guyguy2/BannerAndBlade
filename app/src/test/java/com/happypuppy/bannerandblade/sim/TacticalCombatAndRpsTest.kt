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

    @Test
    fun enemyOwnedFortGrantsWallBonusToEnemyGarrisonNotAttackingPlayer() {
        val engine = BannerEngine(seed = 99L)
        engine.startCampaign(1) // Tile (15, 5) is ENEMY FORT
        val p = engine.squads.first { it.side == Side.PLAYER }
        val e = engine.squads.first { it.side == Side.ENEMY }
        p.knights = 4; p.barbarians = 0; p.archers = 4; p.spies = 0
        e.knights = 4; e.barbarians = 0; e.archers = 4; e.spies = 0
        // Player approaches enemy garrisoned on ENEMY Fort (15, 5) from adjacent Plains/Road tile (14, 5)
        p.worldX = 14.9f; p.worldY = 5.5f
        e.worldX = 15.5f; e.worldY = 5.5f

        val events = mutableListOf<SimEvent>()
        engine.step(0.02f, events)
        val enc = engine.activeEncounter
        assertTrue("Expected encounter to be detected as a fort siege", enc != null && enc.isFortSiege)

        engine.commandEncounterBattle(events)
        val battle = engine.activeBattle!!
        val playerKnightHp = battle.soldiers.first { it.side == Side.PLAYER && it.type == UnitType.KNIGHT }.maxHp
        val enemyKnightHp = battle.soldiers.first { it.side == Side.ENEMY && it.type == UnitType.KNIGHT }.maxHp
        assertTrue(
            "Enemy garrison on enemy fort must have higher HP ($enemyKnightHp) than attacking player ($playerKnightHp)",
            enemyKnightHp > playerKnightHp * 1.25f,
        )
    }

    @Test
    fun nonFortTerrainCombatModifierAffectsSoldierHp() {
        val p = SquadState(1, "P", Side.PLAYER, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val e = SquadState(2, "E", Side.ENEMY, knights = 4, barbarians = 0, archers = 0, spies = 0, worldX = 5.5f, worldY = 5.5f)
        val plainsBattle = TacticalCombatSystem.createBattleState(p, e, GridPos(5, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT)
        val mountainBattle = TacticalCombatSystem.createBattleState(p, e, GridPos(5, 5), TerrainType.MOUNTAIN, Ruleset.TACTICAL_16BIT)

        val plainsHp = plainsBattle.soldiers.first { it.side == Side.PLAYER }.maxHp
        val mountainHp = mountainBattle.soldiers.first { it.side == Side.PLAYER }.maxHp
        assertTrue(
            "Mountain combatModifier (+0.35) should raise HP ($mountainHp) above Plains ($plainsHp)",
            mountainHp > plainsHp * 1.2f,
        )
    }

    @Test
    fun encounterGuardsSplitJoinAndRetreatMovesAwayFromWesternEnemy() {
        val engine = BannerEngine(seed = 55L)
        engine.startCampaign(1)
        val p = engine.squads.first { it.side == Side.PLAYER }
        val p2 = engine.squads.filter { it.side == Side.PLAYER }[1]
        val e = engine.squads.first { it.side == Side.ENEMY }
        // Enemy attacks from the WEST of the player
        e.worldX = 7.5f; e.worldY = 5.5f
        p.worldX = 8.0f; p.worldY = 5.5f
        p2.worldX = 8.5f; p2.worldY = 5.5f
        engine.selectedSquadId = p.id

        val events = mutableListOf<SimEvent>()
        engine.step(0.02f, events)
        assertTrue("Expected active encounter", engine.activeEncounter != null)

        // Split and Join must be blocked while encounter is active
        val splitRes = engine.splitSelectedSquad(SquadAndVisibilitySystem.SplitTransfer(knights = 1), events)
        assertEquals(null, splitRes)
        val joinRes = engine.joinSelectedWithNearest(events)
        assertEquals(false, joinRes)

        // Retreating from a Western enemy must move AWAY (East, not West into the enemy)
        val startX = p.worldX
        engine.retreatEncounter(events)
        assertTrue(
            "Expected retreat from Western enemy to move East (> $startX), got ${p.worldX}",
            p.worldX > startX,
        )
        val distAfter = kotlin.math.hypot(p.worldX - e.worldX, p.worldY - e.worldY)
        assertTrue("Expected post-retreat distance ($distAfter) > ENCOUNTER_DISTANCE", distAfter > BannerEngine.ENCOUNTER_DISTANCE)
    }

    @Test
    fun tacticalArenaTopSoldiersAndHpBarsStayClearOfTopTroopBanner() {
        val layout = BannerLayout()
        layout.recompute(960f, 540f)
        val topBannerBottom = layout.playfieldRect.y + layout.playfieldRect.h - 28f
        val maxSoldierHpBarTop = TacticalCombatSystem.ARENA_MAX_Y + 56f
        assertTrue(
            "Top soldier HP bar ($maxSoldierHpBarTop) overlaps top troop-count banner ($topBannerBottom)",
            maxSoldierHpBarTop <= topBannerBottom,
        )
    }

    @Test
    fun enemyFortArcherDamageBonusAppliesOnlyToFortOwner() {
        val p = SquadState(1, "Attacker", Side.PLAYER, knights = 2, barbarians = 0, archers = 4, spies = 0, worldX = 14.9f, worldY = 5.5f)
        val e = SquadState(2, "Garrison", Side.ENEMY, knights = 2, barbarians = 0, archers = 4, spies = 0, worldX = 15.5f, worldY = 5.5f)
        val battle = TacticalCombatSystem.createBattleState(
            playerSquad = p,
            enemySquad = e,
            tile = GridPos(15, 5),
            terrain = TerrainType.FORT,
            ruleset = Ruleset.TACTICAL_16BIT,
            fortOwner = Side.ENEMY,
        )
        val events = mutableListOf<SimEvent>()
        val prng = SplitMix64(13L)
        var playerArrowDmg = 0f
        var enemyArrowDmg = 0f
        repeat(120) {
            TacticalCombatSystem.stepBattle(battle, 1f / 60f, prng, events)
            for (a in battle.arrows) {
                if (a.shooterSide == Side.PLAYER && playerArrowDmg == 0f) playerArrowDmg = a.damage
                if (a.shooterSide == Side.ENEMY && enemyArrowDmg == 0f) enemyArrowDmg = a.damage
            }
            if (playerArrowDmg > 0f && enemyArrowDmg > 0f) return@repeat
        }
        assertTrue("Expected enemy fort arrows ($enemyArrowDmg) to out-damage attacking player arrows ($playerArrowDmg)", enemyArrowDmg > playerArrowDmg * 1.25f)
    }

    @Test
    fun postBattleRetreatPushesRetreatingSquadBeyondEncounterDistance() {
        val engine = BannerEngine(seed = 33L)
        engine.startCampaign(1)
        val p = engine.squads.first { it.side == Side.PLAYER }
        val e = engine.squads.first { it.side == Side.ENEMY }
        p.worldX = 8.0f; p.worldY = 5.5f
        e.worldX = 8.3f; e.worldY = 5.5f
        val battle = TacticalCombatSystem.createBattleState(p, e, GridPos(8, 5), TerrainType.PLAINS, Ruleset.TACTICAL_16BIT)
        battle.resolvedWinner = Side.ENEMY
        battle.retreatSide = Side.PLAYER

        TacticalCombatSystem.applyBattleOutcomeToSquads(battle, p, e, engine.squads, engine.map)
        val dist = kotlin.math.hypot(p.worldX - e.worldX, p.worldY - e.worldY)
        assertTrue("Retreated squad must be pushed beyond ENCOUNTER_DISTANCE, got $dist", dist > BannerEngine.ENCOUNTER_DISTANCE)
    }
}
