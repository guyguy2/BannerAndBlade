package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignFairnessTest {

    @Test
    fun allTenCampaignsExistWithUniqueIdsAndTitles() {
        assertEquals(10, CampaignCatalog.campaigns.size)
        assertEquals((1..10).toList(), CampaignCatalog.campaigns.map { it.id })
        assertEquals(10, CampaignCatalog.campaigns.map { it.title }.toSet().size)
    }

    @Test
    fun everyCampaignHasTraversablePathsToEnemyFlagsAndValidSquads() {
        for (spec in CampaignCatalog.campaigns) {
            val map = spec.mapFactory()
            val squads = spec.initialSquadsFactory()
            assertEquals(18, map.width)
            assertEquals(11, map.height)

            val playerSquads = squads.filter { it.side == Side.PLAYER }
            val enemySquads = squads.filter { it.side == Side.ENEMY }
            assertTrue("Campaign ${spec.id} needs player squads", playerSquads.isNotEmpty())
            assertTrue("Campaign ${spec.id} needs enemy squads", enemySquads.isNotEmpty())

            val enemyFlags = map.tiles.filter { it.hasFlag && it.flagOwner == Side.ENEMY }
            val playerFlags = map.tiles.filter { it.hasFlag && it.flagOwner == Side.PLAYER }
            assertTrue("Campaign ${spec.id} needs player flag", playerFlags.isNotEmpty())
            assertTrue("Campaign ${spec.id} needs enemy flag", enemyFlags.isNotEmpty())

            val start = playerSquads.first().tilePos
            val target = GridPos(enemyFlags.first().x, enemyFlags.first().y)
            val path = TerrainAndSupplySystem.findPathAStar(map, start, target)
            assertTrue("Campaign ${spec.id} should connect spawn to enemy flag", path.reachable)

            for (sq in squads) {
                assertTrue(sq.totalSoldiers in 1..SquadState.MAX_SOLDIERS_PER_SQUAD)
            }
        }
    }

    @Test
    fun customBattleGeneratorIsDeterministicForGivenSeed() {
        val cfg = CustomBattleConfig(seed = 888L, biome = CustomBiome.BRIDGES, commander = CommanderId.NAPOLEON)
        val mapA = CampaignCatalog.generateCustomCampaign(cfg).mapFactory()
        val mapB = CampaignCatalog.generateCustomCampaign(cfg).mapFactory()

        for (i in mapA.tiles.indices) {
            assertEquals(mapA.tiles[i].terrain, mapB.tiles[i].terrain)
        }
    }

    @Test
    fun customBattleGeneratorProducesDistinctLayoutsForDifferentSeeds() {
        val mapA = CampaignCatalog.generateCustomCampaign(CustomBattleConfig(seed = 101L, biome = CustomBiome.PLAINS)).mapFactory()
        val mapB = CampaignCatalog.generateCustomCampaign(CustomBattleConfig(seed = 202L, biome = CustomBiome.PLAINS)).mapFactory()
        val diffs = mapA.tiles.indices.count { mapA.tiles[it].terrain != mapB.tiles[it].terrain }
        assertTrue(diffs > 0)
    }

    @Test
    fun customBattleGeneratorSupportsAllFiveBiomesAndEightCommanders() {
        for (biome in CustomBiome.entries) {
            for (cmd in CommanderId.entries) {
                val spec = CampaignCatalog.generateCustomCampaign(
                    CustomBattleConfig(seed = 1234L, biome = biome, commander = cmd)
                )
                val m = spec.mapFactory()
                assertTrue(m.countFlags(Side.PLAYER) > 0)
                assertTrue(m.countFlags(Side.ENEMY) > 0)
                assertTrue(TerrainAndSupplySystem.findPathAStar(m, GridPos(2, 5), GridPos(15, 5)).reachable)
            }
        }
    }

    @Test
    fun classic1984RulesetForcesFogOfWarOn() {
        val engine = BannerEngine()
        engine.settings.ruleset = Ruleset.CLASSIC_1984
        engine.startCampaign(1) // Campaign 1 normally has fogOfWar = false
        assertTrue(engine.map.fogOfWar)
    }

    @Test
    fun encounterTriggersAutoPauseAndAllowsCommandToTacticalBattle() {
        val engine = BannerEngine()
        engine.settings.autoPauseOnEncounter = true
        engine.startCampaign(1)

        val p = engine.squads.first { it.side == Side.PLAYER }
        val e = engine.squads.first { it.side == Side.ENEMY }
        p.worldX = 8.0f
        p.worldY = 5.5f
        e.worldX = 8.4f
        e.worldY = 5.5f

        val events = mutableListOf<SimEvent>()
        engine.step(0.02f, events)
        assertNotNull(engine.activeEncounter)
        assertTrue(events.contains(SimEvent.EncounterTriggered))

        engine.commandEncounterBattle(events)
        assertEquals(GamePhase.TACTICAL_BATTLE, engine.phase)
        assertNotNull(engine.activeBattle)
        assertTrue(events.contains(SimEvent.BattleZoomStart))
    }

    @Test
    fun autoResolveEncounterClearsBannerAndUpdatesSquads() {
        val engine = BannerEngine()
        engine.startCampaign(1)
        val p = engine.squads.first { it.side == Side.PLAYER }
        val e = engine.squads.first { it.side == Side.ENEMY }
        p.worldX = 8.0f; p.worldY = 5.5f
        e.worldX = 8.3f; e.worldY = 5.5f

        val events = mutableListOf<SimEvent>()
        engine.step(0.02f, events)
        assertNotNull(engine.activeEncounter)

        engine.autoResolveEncounter(events)
        assertEquals(null, engine.activeEncounter)
        assertEquals(GamePhase.STRATEGIC_MAP, engine.phase)
    }

    @Test
    fun lifecyclePauseStopsActiveGameplayCleanly() {
        val engine = BannerEngine()
        engine.startCampaign(1)
        assertEquals(GamePhase.STRATEGIC_MAP, engine.phase)
        engine.pauseForLifecycle()
        assertEquals(GamePhase.PAUSED, engine.phase)
        engine.resumeGame(mutableListOf())
        assertEquals(GamePhase.STRATEGIC_MAP, engine.phase)
    }

    @Test
    fun capturingAllEnemyFlagsWinsCampaignAndUnlocksNext() {
        val engine = BannerEngine()
        engine.startCampaign(1)
        for (i in engine.map.tiles.indices) {
            val t = engine.map.tiles[i]
            if (t.hasFlag && t.flagOwner == Side.ENEMY) {
                t.flagOwner = Side.PLAYER
            }
        }
        val events = mutableListOf<SimEvent>()
        engine.step(0.02f, events)
        assertEquals(GamePhase.VICTORY, engine.phase)
        assertTrue(engine.saveData.unlockedCampaignId >= 2)
        assertTrue(events.contains(SimEvent.VictoryFanfare))
    }

    @Test
    fun speedScalesAndOverviewToggleWorkAsExpected() {
        val engine = BannerEngine()
        engine.startCampaign(1)
        val events = mutableListOf<SimEvent>()

        engine.setSpeedScale(2.0f, events)
        assertEquals(2.0f, engine.timeScale, 0.01f)

        engine.toggleOverview(events)
        assertTrue(engine.overviewOpen)
        val before = engine.elapsedCampaignSeconds
        engine.step(0.05f, events)
        assertEquals(before, engine.elapsedCampaignSeconds, 0.0001f)
    }

    @Test
    fun introTransitionsToReadyState() {
        val engine = BannerEngine()
        assertEquals(GamePhase.INTRO, engine.phase)
        engine.finishIntro()
        assertEquals(GamePhase.READY, engine.phase)
        assertNotEquals(GamePhase.INTRO, engine.phase)
    }
}
