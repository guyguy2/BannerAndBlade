package com.happypuppy.bannerandblade.sim

/**
 * 10 handcrafted historical/fantasy maneuver campaigns plus deterministic seeded Custom Battle Generator.
 * All maps use an 18x11 strategic tile grid with verified traversable connectivity.
 */
object CampaignCatalog {

    const val MAP_W = 18
    const val MAP_H = 11

    val campaigns: List<CampaignSpec> = listOf(
        buildCampaign1Training(),
        buildCampaign2RaceForBanners(),
        buildCampaign3Pharsalus(),
        buildCampaign4Sherwood(),
        buildCampaign5PhantomSpy(),
        buildCampaign6FortressLastStand(),
        buildCampaign7ThreeBridges(),
        buildCampaign8WuVsChu(),
        buildCampaign9MountainPass(),
        buildCampaign10CitadelOfDoom(),
    )

    fun campaignById(id: Int): CampaignSpec =
        campaigns.firstOrNull { it.id == id } ?: campaigns.first()

    fun generateCustomCampaign(config: CustomBattleConfig): CampaignSpec {
        return CampaignSpec(
            id = 100,
            title = "Custom: ${config.biome.label}",
            commander = config.commander,
            lesson = "Seed ${config.seed} | ${config.supplyLength.label} supply | Fort ${config.fortTrainingRate.label}",
            biomeLabel = config.biome.label,
            waterDanger = config.waterDanger,
            mountainDanger = config.mountainDanger,
            supplyLength = config.supplyLength,
            fortTrainingRate = config.fortTrainingRate,
            fogOfWar = config.fogOfWar,
            mapWidth = MAP_W,
            mapHeight = MAP_H,
            mapFactory = { buildSeededCustomMap(config) },
            initialSquadsFactory = { buildCustomSquads(config) },
        )
    }

    private fun buildBlankMap(
        baseTerrain: TerrainType,
        waterDanger: HazardLevel,
        mountainDanger: HazardLevel,
        supplyLength: SupplyLength,
        fortTrainingRate: FortTrainingRate,
        fogOfWar: Boolean,
    ): WarMap {
        val tiles = Array(MAP_W * MAP_H) { idx ->
            MapTile(idx % MAP_W, idx / MAP_W, baseTerrain)
        }
        return WarMap(
            width = MAP_W,
            height = MAP_H,
            tiles = tiles,
            waterDanger = waterDanger,
            mountainDanger = mountainDanger,
            supplyLength = supplyLength,
            fortTrainingRate = fortTrainingRate,
            fogOfWar = fogOfWar,
        )
    }

    private fun setTile(
        map: WarMap,
        x: Int,
        y: Int,
        terrain: TerrainType,
        owner: Side = Side.NEUTRAL,
        hasFlag: Boolean = false,
        flagOwner: Side = Side.NEUTRAL,
    ) {
        if (!map.inBounds(x, y)) return
        val idx = y * map.width + x
        map.tiles[idx] = MapTile(x, y, terrain, owner, hasFlag, flagOwner)
    }

    private fun fillRect(map: WarMap, x0: Int, y0: Int, x1: Int, y1: Int, terrain: TerrainType) {
        for (y in y0..y1) {
            for (x in x0..x1) {
                setTile(map, x, y, terrain)
            }
        }
    }

    private fun drawHorizontalRoad(map: WarMap, y: Int, x0: Int = 1, x1: Int = MAP_W - 2) {
        for (x in x0..x1) {
            val existing = map.tileAt(x, y)
            val t = if (existing.terrain == TerrainType.RIVER || existing.terrain == TerrainType.SWAMP) {
                TerrainType.BRIDGE
            } else {
                TerrainType.ROAD
            }
            setTile(map, x, y, t, existing.owner, existing.hasFlag, existing.flagOwner)
        }
    }

    private fun buildCampaign1Training(): CampaignSpec = CampaignSpec(
        id = 1,
        title = "Training Grounds",
        commander = CommanderId.CRAZY_IVAN,
        lesson = "Basic squad movement, Split/Join, first flag capture",
        biomeLabel = "Plains & Road",
        waterDanger = HazardLevel.LOW,
        mountainDanger = HazardLevel.NONE,
        supplyLength = SupplyLength.LONG,
        fortTrainingRate = FortTrainingRate.OFTEN,
        fogOfWar = false,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.PLAINS, HazardLevel.LOW, HazardLevel.NONE, SupplyLength.LONG, FortTrainingRate.OFTEN, false)
            drawHorizontalRoad(m, 5, 1, 16)
            fillRect(m, 6, 7, 9, 8, TerrainType.FOREST)
            fillRect(m, 7, 2, 10, 3, TerrainType.HILLS)
            setTile(m, 2, 5, TerrainType.VILLAGE, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 8, 5, TerrainType.VILLAGE, Side.NEUTRAL)
            setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Vanguard", Side.PLAYER, knights = 5, barbarians = 4, archers = 3, spies = 1, worldX = 2.5f, worldY = 5.5f),
                SquadState(2, "Reserve", Side.PLAYER, knights = 3, barbarians = 3, archers = 2, spies = 0, worldX = 3.5f, worldY = 4.5f),
                SquadState(3, "Ivan's Mob", Side.ENEMY, knights = 3, barbarians = 4, archers = 2, spies = 0, worldX = 14.5f, worldY = 5.5f),
                SquadState(4, "Raiders", Side.ENEMY, knights = 1, barbarians = 4, archers = 1, spies = 0, worldX = 13.5f, worldY = 7.5f),
            )
        },
    )

    private fun buildCampaign2RaceForBanners(): CampaignSpec = CampaignSpec(
        id = 2,
        title = "Race for the Banners",
        commander = CommanderId.ATHENA,
        lesson = "Counter reckless rushes with Knight/Archer lines",
        biomeLabel = "Open Plains",
        waterDanger = HazardLevel.LOW,
        mountainDanger = HazardLevel.NONE,
        supplyLength = SupplyLength.MEDIUM,
        fortTrainingRate = FortTrainingRate.OFTEN,
        fogOfWar = false,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.PLAINS, HazardLevel.LOW, HazardLevel.NONE, SupplyLength.MEDIUM, FortTrainingRate.OFTEN, false)
            drawHorizontalRoad(m, 5, 2, 15)
            fillRect(m, 8, 7, 9, 9, TerrainType.HILLS)
            fillRect(m, 8, 1, 9, 3, TerrainType.FOREST)
            setTile(m, 2, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 2, 8, TerrainType.VILLAGE, Side.PLAYER)
            setTile(m, 9, 5, TerrainType.PLAINS, Side.NEUTRAL, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 2, TerrainType.VILLAGE, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 8, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Royal Guard", Side.PLAYER, knights = 5, barbarians = 3, archers = 4, spies = 0, worldX = 2.5f, worldY = 5.5f),
                SquadState(2, "Outriders", Side.PLAYER, knights = 2, barbarians = 5, archers = 2, spies = 1, worldX = 3.5f, worldY = 7.5f),
                SquadState(3, "Athena Spear", Side.ENEMY, knights = 4, barbarians = 5, archers = 2, spies = 0, worldX = 14.5f, worldY = 6.5f),
                SquadState(4, "Gale Cohort", Side.ENEMY, knights = 2, barbarians = 6, archers = 2, spies = 0, worldX = 13.5f, worldY = 3.5f),
            )
        },
    )

    private fun buildCampaign3Pharsalus(): CampaignSpec = CampaignSpec(
        id = 3,
        title = "Pharsalus Plains",
        commander = CommanderId.CAESAR,
        lesson = "Hold high ground and coordinate combined-arms lines",
        biomeLabel = "Hills & River",
        waterDanger = HazardLevel.MODERATE,
        mountainDanger = HazardLevel.LOW,
        supplyLength = SupplyLength.MEDIUM,
        fortTrainingRate = FortTrainingRate.OFTEN,
        fogOfWar = false,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.PLAINS, HazardLevel.MODERATE, HazardLevel.LOW, SupplyLength.MEDIUM, FortTrainingRate.OFTEN, false)
            for (y in 0 until MAP_H) setTile(m, 9, y, TerrainType.RIVER)
            setTile(m, 9, 3, TerrainType.BRIDGE)
            setTile(m, 9, 7, TerrainType.BRIDGE)
            fillRect(m, 5, 6, 7, 8, TerrainType.HILLS)
            fillRect(m, 11, 2, 13, 4, TerrainType.HILLS)
            setTile(m, 2, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 4, 2, TerrainType.VILLAGE, Side.PLAYER)
            setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 13, 8, TerrainType.VILLAGE, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "First Legion", Side.PLAYER, knights = 5, barbarians = 3, archers = 4, spies = 0, worldX = 3.5f, worldY = 6.5f),
                SquadState(2, "Flank Corps", Side.PLAYER, knights = 3, barbarians = 5, archers = 2, spies = 1, worldX = 4.5f, worldY = 3.5f),
                SquadState(3, "Caesar X", Side.ENEMY, knights = 5, barbarians = 3, archers = 4, spies = 0, worldX = 14.5f, worldY = 5.5f),
                SquadState(4, "Auxilia", Side.ENEMY, knights = 3, barbarians = 4, archers = 3, spies = 0, worldX = 13.5f, worldY = 8.5f),
            )
        },
    )

    private fun buildCampaign4Sherwood(): CampaignSpec = CampaignSpec(
        id = 4,
        title = "Sherwood Ambush",
        commander = CommanderId.GERONIMO,
        lesson = "Use Spies to pierce forest cover and guard supply hubs",
        biomeLabel = "Dense Forest",
        waterDanger = HazardLevel.NONE,
        mountainDanger = HazardLevel.NONE,
        supplyLength = SupplyLength.SHORT,
        fortTrainingRate = FortTrainingRate.OFTEN,
        fogOfWar = true,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.FOREST, HazardLevel.NONE, HazardLevel.NONE, SupplyLength.SHORT, FortTrainingRate.OFTEN, true)
            drawHorizontalRoad(m, 5, 1, 16)
            fillRect(m, 2, 4, 4, 6, TerrainType.PLAINS)
            fillRect(m, 13, 4, 15, 6, TerrainType.PLAINS)
            setTile(m, 2, 5, TerrainType.VILLAGE, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 7, 8, TerrainType.VILLAGE, Side.PLAYER)
            setTile(m, 10, 2, TerrainType.VILLAGE, Side.ENEMY)
            setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Foresters", Side.PLAYER, knights = 3, barbarians = 5, archers = 4, spies = 1, worldX = 2.5f, worldY = 5.5f),
                SquadState(2, "Scout Band", Side.PLAYER, knights = 2, barbarians = 3, archers = 2, spies = 2, worldX = 4.5f, worldY = 7.5f),
                SquadState(3, "Ghost Braves", Side.ENEMY, knights = 2, barbarians = 6, archers = 4, spies = 0, worldX = 13.5f, worldY = 5.5f),
                SquadState(4, "Ambushers", Side.ENEMY, knights = 1, barbarians = 6, archers = 3, spies = 1, worldX = 10.5f, worldY = 2.5f),
            )
        },
    )

    private fun buildCampaign5PhantomSpy(): CampaignSpec = CampaignSpec(
        id = 5,
        title = "The Phantom Spy",
        commander = CommanderId.GENGHIS_KHAN,
        lesson = "Defend unguarded rear banners and track flanking raiders",
        biomeLabel = "Steppe & Hills",
        waterDanger = HazardLevel.LOW,
        mountainDanger = HazardLevel.LOW,
        supplyLength = SupplyLength.MEDIUM,
        fortTrainingRate = FortTrainingRate.OFTEN,
        fogOfWar = true,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.PLAINS, HazardLevel.LOW, HazardLevel.LOW, SupplyLength.MEDIUM, FortTrainingRate.OFTEN, true)
            fillRect(m, 6, 4, 11, 6, TerrainType.HILLS)
            fillRect(m, 4, 1, 6, 2, TerrainType.FOREST)
            setTile(m, 2, 2, TerrainType.VILLAGE, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 2, 8, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 15, 2, TerrainType.VILLAGE, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 8, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Home Guard", Side.PLAYER, knights = 4, barbarians = 3, archers = 4, spies = 0, worldX = 2.5f, worldY = 8.5f),
                SquadState(2, "Spy Patrol", Side.PLAYER, knights = 2, barbarians = 4, archers = 2, spies = 2, worldX = 3.5f, worldY = 2.5f),
                SquadState(3, "Steppe Horde", Side.ENEMY, knights = 3, barbarians = 5, archers = 4, spies = 0, worldX = 14.5f, worldY = 7.5f),
                SquadState(4, "Phantom Wing", Side.ENEMY, knights = 2, barbarians = 5, archers = 3, spies = 2, worldX = 14.5f, worldY = 2.5f),
            )
        },
    )

    private fun buildCampaign6FortressLastStand(): CampaignSpec = CampaignSpec(
        id = 6,
        title = "Fortress Last Stand",
        commander = CommanderId.ALEXANDER,
        lesson = "Garrison Archers on fort walls and hold supply lines",
        biomeLabel = "Central Citadel",
        waterDanger = HazardLevel.MODERATE,
        mountainDanger = HazardLevel.LOW,
        supplyLength = SupplyLength.SHORT,
        fortTrainingRate = FortTrainingRate.VERY_OFTEN,
        fogOfWar = false,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.PLAINS, HazardLevel.MODERATE, HazardLevel.LOW, SupplyLength.SHORT, FortTrainingRate.VERY_OFTEN, false)
            drawHorizontalRoad(m, 5, 1, 16)
            fillRect(m, 5, 2, 6, 3, TerrainType.HILLS)
            fillRect(m, 11, 7, 12, 8, TerrainType.HILLS)
            setTile(m, 4, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 2, 5, TerrainType.VILLAGE, Side.PLAYER)
            setTile(m, 14, 3, TerrainType.VILLAGE, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 7, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Wall Garrison", Side.PLAYER, knights = 4, barbarians = 2, archers = 6, spies = 0, worldX = 4.5f, worldY = 5.5f),
                SquadState(2, "Relief Column", Side.PLAYER, knights = 4, barbarians = 4, archers = 2, spies = 1, worldX = 2.5f, worldY = 5.5f),
                SquadState(3, "Phalanx Prime", Side.ENEMY, knights = 6, barbarians = 3, archers = 3, spies = 0, worldX = 13.5f, worldY = 5.5f),
                SquadState(4, "Siege Wing", Side.ENEMY, knights = 4, barbarians = 5, archers = 3, spies = 0, worldX = 14.5f, worldY = 7.5f),
            )
        },
    )

    private fun buildCampaign7ThreeBridges(): CampaignSpec = CampaignSpec(
        id = 7,
        title = "Three River Bridges",
        commander = CommanderId.NAPOLEON,
        lesson = "Control bridge chokepoints and punish water crossings",
        biomeLabel = "Islands & Bridges",
        waterDanger = HazardLevel.HIGH,
        mountainDanger = HazardLevel.NONE,
        supplyLength = SupplyLength.MEDIUM,
        fortTrainingRate = FortTrainingRate.OFTEN,
        fogOfWar = false,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.PLAINS, HazardLevel.HIGH, HazardLevel.NONE, SupplyLength.MEDIUM, FortTrainingRate.OFTEN, false)
            for (y in 0 until MAP_H) {
                setTile(m, 6, y, TerrainType.RIVER)
                setTile(m, 11, y, TerrainType.RIVER)
            }
            fillRect(m, 7, 1, 10, 2, TerrainType.SWAMP)
            fillRect(m, 7, 8, 10, 9, TerrainType.SWAMP)
            for (bx in intArrayOf(6, 11)) {
                setTile(m, bx, 2, TerrainType.BRIDGE)
                setTile(m, bx, 5, TerrainType.BRIDGE)
                setTile(m, bx, 8, TerrainType.BRIDGE)
            }
            setTile(m, 2, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 4, 2, TerrainType.VILLAGE, Side.PLAYER)
            setTile(m, 8, 5, TerrainType.VILLAGE, Side.NEUTRAL, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Bridge Guard", Side.PLAYER, knights = 4, barbarians = 3, archers = 5, spies = 0, worldX = 3.5f, worldY = 5.5f),
                SquadState(2, "River Raiders", Side.PLAYER, knights = 3, barbarians = 5, archers = 2, spies = 1, worldX = 3.5f, worldY = 2.5f),
                SquadState(3, "Old Guard", Side.ENEMY, knights = 5, barbarians = 3, archers = 5, spies = 0, worldX = 14.5f, worldY = 5.5f),
                SquadState(4, "Voltigeurs", Side.ENEMY, knights = 2, barbarians = 6, archers = 3, spies = 0, worldX = 13.5f, worldY = 8.5f),
            )
        },
    )

    private fun buildCampaign8WuVsChu(): CampaignSpec = CampaignSpec(
        id = 8,
        title = "Wu vs. Ch'u",
        commander = CommanderId.SUN_TZU,
        lesson = "Classic Sun Tzu maneuver: sever enemy village lifelines",
        biomeLabel = "Mixed Theater",
        waterDanger = HazardLevel.MODERATE,
        mountainDanger = HazardLevel.MODERATE,
        supplyLength = SupplyLength.MEDIUM,
        fortTrainingRate = FortTrainingRate.OFTEN,
        fogOfWar = true,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.PLAINS, HazardLevel.MODERATE, HazardLevel.MODERATE, SupplyLength.MEDIUM, FortTrainingRate.OFTEN, true)
            fillRect(m, 7, 6, 9, 9, TerrainType.FOREST)
            fillRect(m, 8, 1, 10, 3, TerrainType.MOUNTAIN)
            drawHorizontalRoad(m, 5, 1, 16)
            setTile(m, 2, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 4, 8, TerrainType.VILLAGE, Side.PLAYER)
            setTile(m, 13, 2, TerrainType.VILLAGE, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 14, 8, TerrainType.VILLAGE, Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Wu Center", Side.PLAYER, knights = 5, barbarians = 4, archers = 4, spies = 1, worldX = 2.5f, worldY = 5.5f),
                SquadState(2, "Wu Vanguard", Side.PLAYER, knights = 3, barbarians = 5, archers = 3, spies = 1, worldX = 4.5f, worldY = 8.5f),
                SquadState(3, "Ch'u Main", Side.ENEMY, knights = 5, barbarians = 4, archers = 4, spies = 0, worldX = 14.5f, worldY = 5.5f),
                SquadState(4, "Ch'u Flank", Side.ENEMY, knights = 3, barbarians = 5, archers = 3, spies = 1, worldX = 13.5f, worldY = 2.5f),
            )
        },
    )

    private fun buildCampaign9MountainPass(): CampaignSpec = CampaignSpec(
        id = 9,
        title = "Mountain Pass",
        commander = CommanderId.GERONIMO,
        lesson = "Manage mountain danger while seizing 2x peak high ground",
        biomeLabel = "Alpine Peaks",
        waterDanger = HazardLevel.NONE,
        mountainDanger = HazardLevel.HIGH,
        supplyLength = SupplyLength.SHORT,
        fortTrainingRate = FortTrainingRate.RARELY,
        fogOfWar = false,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.HILLS, HazardLevel.NONE, HazardLevel.HIGH, SupplyLength.SHORT, FortTrainingRate.RARELY, false)
            fillRect(m, 6, 0, 11, 3, TerrainType.MOUNTAIN)
            fillRect(m, 6, 7, 11, 10, TerrainType.MOUNTAIN)
            drawHorizontalRoad(m, 5, 1, 16)
            setTile(m, 2, 5, TerrainType.VILLAGE, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 4, 8, TerrainType.FORT, Side.PLAYER)
            setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 13, 2, TerrainType.VILLAGE, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "Pass Column", Side.PLAYER, knights = 4, barbarians = 4, archers = 5, spies = 1, worldX = 2.5f, worldY = 5.5f),
                SquadState(2, "Alpine Scouts", Side.PLAYER, knights = 2, barbarians = 6, archers = 3, spies = 1, worldX = 4.5f, worldY = 8.5f),
                SquadState(3, "Peak Stalkers", Side.ENEMY, knights = 3, barbarians = 6, archers = 4, spies = 0, worldX = 13.5f, worldY = 5.5f),
                SquadState(4, "Ridge Guard", Side.ENEMY, knights = 3, barbarians = 5, archers = 4, spies = 0, worldX = 13.5f, worldY = 2.5f),
            )
        },
    )

    private fun buildCampaign10CitadelOfDoom(): CampaignSpec = CampaignSpec(
        id = 10,
        title = "Citadel of Doom",
        commander = CommanderId.SUN_TZU,
        lesson = "Master desert stamina, Spy recon, siege warfare & RPS micro",
        biomeLabel = "Desert & Citadel",
        waterDanger = HazardLevel.HIGH,
        mountainDanger = HazardLevel.HIGH,
        supplyLength = SupplyLength.SHORT,
        fortTrainingRate = FortTrainingRate.VERY_OFTEN,
        fogOfWar = true,
        mapWidth = MAP_W,
        mapHeight = MAP_H,
        mapFactory = {
            val m = buildBlankMap(TerrainType.DESERT, HazardLevel.HIGH, HazardLevel.HIGH, SupplyLength.SHORT, FortTrainingRate.VERY_OFTEN, true)
            fillRect(m, 7, 1, 10, 3, TerrainType.MOUNTAIN)
            fillRect(m, 7, 7, 10, 9, TerrainType.MOUNTAIN)
            for (y in 4..6) setTile(m, 12, y, TerrainType.RIVER)
            setTile(m, 12, 5, TerrainType.BRIDGE)
            drawHorizontalRoad(m, 5, 1, 16)
            setTile(m, 2, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
            setTile(m, 4, 2, TerrainType.VILLAGE, Side.PLAYER)
            setTile(m, 9, 5, TerrainType.VILLAGE, Side.NEUTRAL, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
            setTile(m, 15, 8, TerrainType.VILLAGE, Side.ENEMY)
            m
        },
        initialSquadsFactory = {
            listOf(
                SquadState(1, "First Army", Side.PLAYER, knights = 5, barbarians = 4, archers = 4, spies = 1, worldX = 2.5f, worldY = 5.5f),
                SquadState(2, "Desert Corps", Side.PLAYER, knights = 3, barbarians = 5, archers = 4, spies = 1, worldX = 4.5f, worldY = 2.5f),
                SquadState(3, "Grand Citadel", Side.ENEMY, knights = 6, barbarians = 4, archers = 4, spies = 0, worldX = 15.5f, worldY = 5.5f),
                SquadState(4, "Iron Guard", Side.ENEMY, knights = 4, barbarians = 5, archers = 4, spies = 1, worldX = 13.5f, worldY = 7.5f),
            )
        },
    )

    private fun buildSeededCustomMap(config: CustomBattleConfig): WarMap {
        val baseTerrain = when (config.biome) {
            CustomBiome.PLAINS -> TerrainType.PLAINS
            CustomBiome.FOREST -> TerrainType.FOREST
            CustomBiome.BRIDGES -> TerrainType.PLAINS
            CustomBiome.MOUNTAIN -> TerrainType.HILLS
            CustomBiome.DESERT_CITADEL -> TerrainType.DESERT
        }
        val m = buildBlankMap(
            baseTerrain = baseTerrain,
            waterDanger = config.waterDanger,
            mountainDanger = config.mountainDanger,
            supplyLength = config.supplyLength,
            fortTrainingRate = config.fortTrainingRate,
            fogOfWar = config.fogOfWar,
        )
        val rng = SplitMix64(config.seed)
        val scatterCount = 34
        for (i in 0 until scatterCount) {
            val x = 3 + rng.nextInt(MAP_W - 6)
            val y = 1 + rng.nextInt(MAP_H - 2)
            val terrain = when (config.biome) {
                CustomBiome.PLAINS -> if (i % 3 == 0) TerrainType.FOREST else TerrainType.HILLS
                CustomBiome.FOREST -> if (i % 4 == 0) TerrainType.PLAINS else TerrainType.HILLS
                CustomBiome.BRIDGES -> if (i % 3 == 0) TerrainType.SWAMP else TerrainType.FOREST
                CustomBiome.MOUNTAIN -> if (i % 2 == 0) TerrainType.MOUNTAIN else TerrainType.FOREST
                CustomBiome.DESERT_CITADEL -> if (i % 3 == 0) TerrainType.MOUNTAIN else TerrainType.HILLS
            }
            setTile(m, x, y, terrain)
        }
        if (config.biome == CustomBiome.BRIDGES) {
            for (y in 0 until MAP_H) setTile(m, 9, y, TerrainType.RIVER)
            setTile(m, 9, 2, TerrainType.BRIDGE)
            setTile(m, 9, 5, TerrainType.BRIDGE)
            setTile(m, 9, 8, TerrainType.BRIDGE)
        }
        // Guarantee east-west road & bridge connectivity across the theater
        drawHorizontalRoad(m, 5, 1, MAP_W - 2)
        setTile(m, 2, 5, TerrainType.FORT, Side.PLAYER, hasFlag = true, flagOwner = Side.PLAYER)
        setTile(m, 4, 2, TerrainType.VILLAGE, Side.PLAYER)
        setTile(m, 15, 5, TerrainType.FORT, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
        setTile(m, 13, 8, TerrainType.VILLAGE, Side.ENEMY, hasFlag = true, flagOwner = Side.ENEMY)
        return m
    }

    private fun buildCustomSquads(config: CustomBattleConfig): List<SquadState> {
        val rng = SplitMix64(config.seed xor 0x55AA33L)
        val ek = 4 + rng.nextInt(3)
        val eb = 4 + rng.nextInt(3)
        val ea = 3 + rng.nextInt(2)
        return listOf(
            SquadState(1, "Alpha", Side.PLAYER, knights = 5, barbarians = 4, archers = 4, spies = 1, worldX = 2.5f, worldY = 5.5f),
            SquadState(2, "Bravo", Side.PLAYER, knights = 3, barbarians = 5, archers = 3, spies = 1, worldX = 4.5f, worldY = 2.5f),
            SquadState(3, "Foe Prime", Side.ENEMY, knights = ek, barbarians = eb, archers = ea, spies = 0, worldX = 14.5f, worldY = 5.5f),
            SquadState(4, "Foe Wing", Side.ENEMY, knights = 3, barbarians = 5, archers = 3, spies = 1, worldX = 13.5f, worldY = 8.5f),
        )
    }
}
