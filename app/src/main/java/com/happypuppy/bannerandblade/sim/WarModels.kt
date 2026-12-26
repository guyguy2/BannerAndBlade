package com.happypuppy.bannerandblade.sim

import kotlin.math.abs
import kotlin.math.hypot

data class SimRect(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
) {
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h

    fun expandedToMinSize(minW: Float, minH: Float = minW): SimRect {
        val ew = if (w < minW) minW else w
        val eh = if (h < minH) minH else h
        if (ew == w && eh == h) return this
        return SimRect(centerX - ew * 0.5f, centerY - eh * 0.5f, ew, eh)
    }

    fun containsHit(px: Float, py: Float, minSize: Float = BannerTypography.MIN_PHYSICAL_HIT_TARGET): Boolean {
        val hw = (if (w < minSize) minSize else w) * 0.5f
        val hh = (if (h < minSize) minSize else h) * 0.5f
        return px >= centerX - hw && px <= centerX + hw && py >= centerY - hh && py <= centerY + hh
    }
}

data class GridPos(val x: Int, val y: Int) {
    fun manhattanTo(other: GridPos): Int = abs(x - other.x) + abs(y - other.y)
    fun distanceTo(other: GridPos): Float = hypot((x - other.x).toFloat(), (y - other.y).toFloat())
}

/**
 * Deterministic 64-bit PRNG for battle variance, hazard checks, and seeded custom maps.
 */
class SplitMix64(initialSeed: Long) {
    private var state: Long = initialSeed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216.0f
    }

    fun nextInt(bound: Int): Int {
        if (bound <= 1) return 0
        return ((nextLong() ushr 1) % bound.toLong()).toInt()
    }
}

enum class Side {
    PLAYER,
    ENEMY,
    NEUTRAL,
    ;

    fun opposite(): Side = when (this) {
        PLAYER -> ENEMY
        ENEMY -> PLAYER
        NEUTRAL -> NEUTRAL
    }
}

enum class UnitType(val label: String, val shortCode: String) {
    KNIGHT("Knights", "KNT"),
    BARBARIAN("Barbarians", "BRB"),
    ARCHER("Archers", "ARC"),
    SPY("Spies", "SPY"),
}

enum class TerrainType(
    val label: String,
    val speedFactor: Float,
    val fatigueRate: Float,
    val sightBonus: Int,
    val concealmentFactor: Float,
    val combatModifier: Float,
    val allowsIdleRecovery: Boolean,
    val backdropKey: String,
) {
    PLAINS("Plains", 1.00f, 1.0f, 0, 1.0f, 0.00f, true, "bg_battle_plains"),
    ROAD("Road", 1.15f, 0.85f, 0, 1.0f, 0.00f, true, "bg_battle_plains"),
    BRIDGE("Bridge", 1.00f, 0.95f, 0, 1.0f, 0.00f, true, "bg_battle_bridge"),
    FOREST("Forest", 0.50f, 1.2f, 0, 0.40f, 0.05f, true, "bg_battle_forest"),
    HILLS("Hills", 0.25f, 1.6f, 1, 1.0f, 0.20f, true, "bg_battle_mountain"),
    DESERT("Desert", 1.00f, 2.2f, 0, 1.0f, -0.05f, false, "bg_battle_desert"),
    RIVER("River", 0.10f, 2.1f, 0, 1.0f, -0.35f, false, "bg_battle_bridge"),
    SWAMP("Swamp", 0.10f, 2.3f, 0, 0.70f, -0.35f, false, "bg_battle_forest"),
    MOUNTAIN("Mountain", 0.10f, 2.0f, 2, 1.0f, 0.35f, true, "bg_battle_mountain"),
    VILLAGE("Village", 1.00f, 0.6f, 0, 1.0f, 0.10f, true, "bg_battle_plains"),
    FORT("Fort", 0.85f, 0.7f, 1, 1.0f, 0.20f, true, "bg_battle_fort"),
}

enum class Ruleset(val displayName: String) {
    TACTICAL_16BIT("Tactical 16-Bit"),
    CLASSIC_1984("Classic 1984"),
}

enum class AudioStyle(val displayName: String) {
    ORCHESTRAL_16BIT("16-Bit Orchestral"),
    PC_SPEAKER_1984("PC Speaker 1984"),
    OFF("Off"),
}

enum class SupplyLength(val label: String, val tileRadius: Int) {
    SHORT("Short", 4),
    MEDIUM("Medium", 7),
    LONG("Long", 11),
}

enum class FortTrainingRate(val label: String, val intervalSeconds: Float) {
    RARELY("Rarely", 28f),
    OFTEN("Often", 16f),
    VERY_OFTEN("Very Often", 9f),
}

enum class HazardLevel(val label: String, val attritionPerSecond: Float) {
    NONE("None", 0f),
    LOW("Low", 0.18f),
    MODERATE("Moderate", 0.42f),
    HIGH("High", 0.75f),
}

enum class CommanderId(
    val displayName: String,
    val title: String,
    val portraitKey: String,
    val difficultyStars: Int,
    val quote: String,
) {
    CRAZY_IVAN(
        "Ivan the Reckless",
        "Wild Warlord",
        "portrait_ivan",
        1,
        "Charge first, count the rations after sunset!",
    ),
    ATHENA(
        "Athena",
        "Relentless Champion",
        "portrait_athena",
        2,
        "No retreat, no surrender, banners forward!",
    ),
    ALEXANDER(
        "Alexander",
        "Phalanx Conqueror",
        "portrait_alexander",
        2,
        "Hold the line on open ground and strike as one.",
    ),
    CAESAR(
        "Julius Caesar",
        "Legion Strategist",
        "portrait_caesar",
        3,
        "Order and discipline conquer hasty numbers.",
    ),
    GENGHIS_KHAN(
        "Genghis Khan",
        "Steppe Raider",
        "portrait_genghis",
        3,
        "Strike the villages and let hunger break their shield wall.",
    ),
    NAPOLEON(
        "Napoleon",
        "Grand Tactician",
        "portrait_napoleon",
        4,
        "Concentrate force on the decisive bridge and high ground.",
    ),
    GERONIMO(
        "Geronimo",
        "Ghost of the Peaks",
        "portrait_geronimo",
        4,
        "Forest and mountain hide the patient blade.",
    ),
    SUN_TZU(
        "Sun Tzu",
        "Grandmaster of War",
        "portrait_suntzu",
        5,
        "Know the terrain, guard your supply, and strike only to win.",
    ),
}

enum class FormationId(val slotNumber: Int, val label: String, val isCustom: Boolean = false) {
    ARCHER_GUARD(1, "1: Archer Guard"),
    LEGION(2, "2: Legion"),
    PHALANX(3, "3: Phalanx"),
    ANTI_ARCHER_RUSH(4, "4: Anti-Archer"),
    SKIRMISH_RUMBLE(5, "5: Skirmish"),
    CUSTOM_6(6, "6: Custom A", true),
    CUSTOM_7(7, "7: Custom B", true),
    CUSTOM_8(8, "8: Custom C", true),
    CUSTOM_9(9, "9: Custom D", true),
}

/**
 * Normalized formation anchors inside a side's half of the tactical battlefield.
 * xNorm in [0f..1f] where 0f is backline and 1f is frontline.
 * yNorm in [0f..1f] from bottom lane to top lane.
 */
data class CustomFormationLayout(
    val slot: FormationId,
    val knightX: Float = 0.70f,
    val knightY: Float = 0.50f,
    val barbarianX: Float = 0.82f,
    val barbarianY: Float = 0.30f,
    val archerX: Float = 0.25f,
    val archerY: Float = 0.60f,
)

enum class ClassStance(val label: String) {
    ADVANCE("ADVANCE"),
    HOLD("HOLD"),
    VOLLEY("VOLLEY"),
    HOLD_FIRE("HOLD FIRE"),
    RETREAT("RETREAT"),
}

data class TacticalOrders(
    var knightsStance: ClassStance = ClassStance.ADVANCE,
    var barbariansStance: ClassStance = ClassStance.ADVANCE,
    var archersStance: ClassStance = ClassStance.VOLLEY,
)

data class SquadState(
    val id: Int,
    val name: String,
    val side: Side,
    var knights: Int,
    var barbarians: Int,
    var archers: Int,
    var spies: Int,
    var worldX: Float,
    var worldY: Float,
    var food: Float = 100f,
    var condition: Float = 100f,
    var formation: FormationId = FormationId.ARCHER_GUARD,
    val orders: TacticalOrders = TacticalOrders(),
    val waypoints: MutableList<GridPos> = mutableListOf(),
    var inSupply: Boolean = true,
    var tetherTile: GridPos? = null,
    var hazardAccum: Float = 0f,
    var retreatCooldown: Float = 0f,
    var mergeTargetSquadId: Int? = null,
) {
    val totalSoldiers: Int
        get() = knights + barbarians + archers + spies

    val armedSoldiers: Int
        get() = knights + barbarians + archers

    val hasSpy: Boolean
        get() = spies > 0

    val isSoloSpy: Boolean
        get() = spies > 0 && armedSoldiers == 0

    val isRationing: Boolean
        get() = food < RATIONING_FOOD_THRESHOLD

    val tilePos: GridPos
        get() = GridPos(worldX.toInt(), worldY.toInt())

    fun clampToCap() {
        var excess = totalSoldiers - MAX_SOLDIERS_PER_SQUAD
        while (excess > 0) {
            when {
                barbarians > 0 -> barbarians--
                archers > 0 -> archers--
                knights > 0 -> knights--
                spies > 0 -> spies--
            }
            excess--
        }
    }

    fun countOf(type: UnitType): Int = when (type) {
        UnitType.KNIGHT -> knights
        UnitType.BARBARIAN -> barbarians
        UnitType.ARCHER -> archers
        UnitType.SPY -> spies
    }

    companion object {
        const val MAX_SOLDIERS_PER_SQUAD = 14
        const val MAX_TOTAL_SQUADS = 20
        const val RATIONING_FOOD_THRESHOLD = 20f
    }
}

data class MapTile(
    val x: Int,
    val y: Int,
    val terrain: TerrainType,
    var owner: Side = Side.NEUTRAL,
    var hasFlag: Boolean = false,
    var flagOwner: Side = Side.NEUTRAL,
    var fortRecruitTimer: Float = 0f,
)

class WarMap(
    val width: Int,
    val height: Int,
    val tiles: Array<MapTile>,
    var waterDanger: HazardLevel = HazardLevel.LOW,
    var mountainDanger: HazardLevel = HazardLevel.LOW,
    var supplyLength: SupplyLength = SupplyLength.MEDIUM,
    var fortTrainingRate: FortTrainingRate = FortTrainingRate.OFTEN,
    var fogOfWar: Boolean = false,
) {
    fun inBounds(x: Int, y: Int): Boolean = x in 0 until width && y in 0 until height

    fun tileAt(x: Int, y: Int): MapTile {
        val cx = x.coerceIn(0, width - 1)
        val cy = y.coerceIn(0, height - 1)
        return tiles[cy * width + cx]
    }

    fun tileAt(pos: GridPos): MapTile = tileAt(pos.x, pos.y)

    fun countFlags(side: Side): Int {
        var count = 0
        for (tile in tiles) {
            if (tile.hasFlag && tile.flagOwner == side) count++
        }
        return count
    }

    fun copyTiles(): Array<MapTile> = Array(tiles.size) { idx -> tiles[idx].copy() }
}

data class PathPreview(
    val waypoints: List<GridPos>,
    val etaSeconds: Float,
    val estimatedFatigue: Float,
    val waterHazardTiles: Int,
    val mountainHazardTiles: Int,
    val reachable: Boolean,
)

data class EncounterState(
    val playerSquadId: Int,
    val enemySquadId: Int,
    val tile: GridPos,
    val terrain: TerrainType,
    val isFortSiege: Boolean,
    val fortOwner: Side = Side.NEUTRAL,
    val autoCountdown: Float = 4.0f,
)

data class TacticalSoldier(
    val id: Int,
    val side: Side,
    val type: UnitType,
    var x: Float,
    var y: Float,
    var hp: Float,
    val maxHp: Float,
    var attackCooldown: Float = 0f,
    var slashTimer: Float = 0f,
    var retreated: Boolean = false,
    var targetId: Int = -1,
    var anchorX: Float = x,
    var anchorY: Float = y,
) {
    val alive: Boolean get() = hp > 0f && !retreated
}

data class ArrowProjectile(
    val id: Int,
    val shooterSide: Side,
    val startX: Float,
    val startY: Float,
    val targetX: Float,
    val targetY: Float,
    var elapsed: Float,
    val flightDuration: Float,
    val damage: Float,
    val targetSoldierId: Int,
) {
    val progress: Float get() = (elapsed / flightDuration).coerceIn(0f, 1f)
    val currentX: Float get() = startX + (targetX - startX) * progress
    val currentY: Float
        get() {
            val p = progress
            val arc = 4f * 36f * p * (1f - p)
            return startY + (targetY - startY) * p + arc
        }
}

data class TacticalBattleState(
    val playerSquadId: Int,
    val enemySquadId: Int,
    val tile: GridPos,
    val terrain: TerrainType,
    val isFortSiege: Boolean,
    val fortOwner: Side = Side.NEUTRAL,
    val ruleset: Ruleset,
    val soldiers: MutableList<TacticalSoldier>,
    val arrows: MutableList<ArrowProjectile>,
    var elapsed: Float = 0f,
    var friendlyFireRiskActive: Boolean = false,
    var friendlyFireHits: Int = 0,
    var dustSpawnTimer: Float = 0f,
    var playerOrders: TacticalOrders = TacticalOrders(),
    var enemyOrders: TacticalOrders = TacticalOrders(),
    var playerFormation: FormationId = FormationId.ARCHER_GUARD,
    var enemyFormation: FormationId = FormationId.LEGION,
    var resolvedWinner: Side? = null,
    var retreatSide: Side? = null,
    var playerInitialCount: Int = 0,
    var enemyInitialCount: Int = 0,
) {
    fun aliveCount(side: Side): Int = soldiers.count { it.side == side && it.alive }
    fun aliveCount(side: Side, type: UnitType): Int =
        soldiers.count { it.side == side && it.type == type && it.alive }
}

data class CampaignSpec(
    val id: Int,
    val title: String,
    val commander: CommanderId,
    val lesson: String,
    val biomeLabel: String,
    val waterDanger: HazardLevel,
    val mountainDanger: HazardLevel,
    val supplyLength: SupplyLength,
    val fortTrainingRate: FortTrainingRate,
    val fogOfWar: Boolean,
    val mapWidth: Int,
    val mapHeight: Int,
    val mapFactory: () -> WarMap,
    val initialSquadsFactory: () -> List<SquadState>,
)

enum class CustomBiome(val label: String) {
    PLAINS("Rolling Plains"),
    FOREST("Sherwood Forest"),
    BRIDGES("River Bridges"),
    MOUNTAIN("Alpine Pass"),
    DESERT_CITADEL("Desert Citadel"),
}

data class CustomBattleConfig(
    var seed: Long = 1984L,
    var biome: CustomBiome = CustomBiome.PLAINS,
    var commander: CommanderId = CommanderId.CAESAR,
    var supplyLength: SupplyLength = SupplyLength.MEDIUM,
    var fortTrainingRate: FortTrainingRate = FortTrainingRate.OFTEN,
    var waterDanger: HazardLevel = HazardLevel.LOW,
    var mountainDanger: HazardLevel = HazardLevel.LOW,
    var fogOfWar: Boolean = false,
)

enum class GamePhase {
    INTRO,
    READY,
    CAMPAIGN_SELECT,
    CUSTOM_BATTLE,
    STRATEGIC_MAP,
    TACTICAL_BATTLE,
    PAUSED,
    VICTORY,
    DEFEAT,
}

enum class ActiveModal {
    NONE,
    SETTINGS,
    ABOUT,
    RESET_CONFIRM,
    FORMATION_EDITOR,
    SPLIT_SQUAD,
}

sealed interface SimEvent {
    data object UiClick : SimEvent
    data object EncounterTriggered : SimEvent
    data object BattleZoomStart : SimEvent
    data object SwordClash : SimEvent
    data object HeavyArmorHit : SimEvent
    data object BarbarianCry : SimEvent
    data object BowRelease : SimEvent
    data object ArrowHit : SimEvent
    data object ShieldBlock : SimEvent
    data object FriendlyFireHit : SimEvent
    data object MarchTick : SimEvent
    data object RiverSplash : SimEvent
    data object VillageSupply : SimEvent
    data object FortRecruit : SimEvent
    data object SpyShimmer : SimEvent
    data object SpyCaptured : SimEvent
    data object BannerCaptured : SimEvent
    data object RetreatHorn : SimEvent
    data object FormationSnap : SimEvent
    data object SplitJoinClink : SimEvent
    data object PauseToggle : SimEvent
    data object SurrenderBell : SimEvent
    data object VictoryFanfare : SimEvent
    data object DefeatDirge : SimEvent
}

data class GameSettings(
    var audioStyle: AudioStyle = AudioStyle.ORCHESTRAL_16BIT,
    var musicEnabled: Boolean = true,
    var sfxEnabled: Boolean = true,
    var hapticsEnabled: Boolean = true,
    var ruleset: Ruleset = Ruleset.TACTICAL_16BIT,
    var autoPauseOnEncounter: Boolean = true,
    var reducedMotion: Boolean = false,
)

data class SaveData(
    val unlockedCampaignId: Int = 1,
    val campaignStars: MutableMap<Int, Int> = mutableMapOf(),
    val settings: GameSettings = GameSettings(),
    val customFormations: MutableMap<FormationId, CustomFormationLayout> = defaultCustomFormations(),
) {
    companion object {
        fun defaultCustomFormations(): MutableMap<FormationId, CustomFormationLayout> = mutableMapOf(
            FormationId.CUSTOM_6 to CustomFormationLayout(FormationId.CUSTOM_6, 0.72f, 0.50f, 0.85f, 0.25f, 0.22f, 0.55f),
            FormationId.CUSTOM_7 to CustomFormationLayout(FormationId.CUSTOM_7, 0.68f, 0.65f, 0.82f, 0.35f, 0.28f, 0.75f),
            FormationId.CUSTOM_8 to CustomFormationLayout(FormationId.CUSTOM_8, 0.78f, 0.45f, 0.88f, 0.65f, 0.18f, 0.40f),
            FormationId.CUSTOM_9 to CustomFormationLayout(FormationId.CUSTOM_9, 0.65f, 0.50f, 0.78f, 0.20f, 0.32f, 0.50f),
        )
    }
}

/**
 * Virtual 960x540 Y-up layout engine for Option A HUD, bottom command rail, and modals.
 * All touch buttons enforce >= 48 u dimensions and >= 8 u gaps.
 */
class BannerLayout {
    var worldW: Float = BASE_WORLD_W
        private set
    var worldH: Float = BASE_WORLD_H
        private set
    var safeTopInset: Float = 0f
        private set
    var safeBottomInset: Float = 0f
        private set
    var safeLeftInset: Float = 0f
        private set
    var safeRightInset: Float = 0f
        private set
    var usableLeft: Float = 0f
        private set
    var usableRight: Float = BASE_WORLD_W
        private set
    var usableW: Float = BASE_WORLD_W
        private set
    var usableCenterX: Float = BASE_WORLD_W * 0.5f
        private set

    var topHudRect: SimRect = SimRect()
        private set
    var playfieldRect: SimRect = SimRect()
        private set
    var bottomRailRect: SimRect = SimRect()
        private set

    var overviewBtn: SimRect = SimRect()
        private set
    var pauseBtn: SimRect = SimRect()
        private set
    var settingsBtn: SimRect = SimRect()
        private set
    val speedButtons = Array(4) { SimRect() }

    val rosterChips = Array(8) { SimRect() }

    // Encounter banner CTAs
    var encounterCommandBtn: SimRect = SimRect()
        private set
    var encounterAutoBtn: SimRect = SimRect()
        private set
    var encounterRetreatBtn: SimRect = SimRect()
        private set

    // Strategic bottom rail buttons (>= 48 u tall, >= 8 u gap)
    var stratSplitBtn: SimRect = SimRect()
        private set
    var stratJoinBtn: SimRect = SimRect()
        private set
    var stratFormationBtn: SimRect = SimRect()
        private set
    var stratHaltBtn: SimRect = SimRect()
        private set
    var stratOverviewBtn: SimRect = SimRect()
        private set

    // Tactical bottom deck buttons
    var knightAdvanceBtn: SimRect = SimRect()
        private set
    var knightHoldBtn: SimRect = SimRect()
        private set
    var barbAdvanceBtn: SimRect = SimRect()
        private set
    var barbHoldBtn: SimRect = SimRect()
        private set
    var archerVolleyBtn: SimRect = SimRect()
        private set
    var archerHoldFireBtn: SimRect = SimRect()
        private set
    var tacticalFormationBtn: SimRect = SimRect()
        private set
    var tacticalRetreatAllBtn: SimRect = SimRect()
        private set

    var modalCard: SimRect = SimRect()
        private set

    // Encounter card rect
    var encounterCard: SimRect = SimRect()
        private set

    // Title screen layout
    var titleCard: SimRect = SimRect()
        private set
    var titleCampaignBtn: SimRect = SimRect()
        private set
    var titleCustomBtn: SimRect = SimRect()
        private set
    var titleSettingsBtn: SimRect = SimRect()
        private set
    var titleAboutBtn: SimRect = SimRect()
        private set

    // Campaign Select layout
    val campaignCardRects = Array(10) { SimRect() }
    var campaignHeaderY: Float = 0f
        private set
    var campaignLessonY: Float = 0f
        private set
    var campaignLaunchBtn: SimRect = SimRect()
        private set
    var campaignBackBtn: SimRect = SimRect()
        private set

    // Custom Battle Generator layout
    var customCard: SimRect = SimRect()
        private set
    var customSeedPrevBtn: SimRect = SimRect()
        private set
    var customSeedNextBtn: SimRect = SimRect()
        private set
    var customBiomeBtn: SimRect = SimRect()
        private set
    var customCommanderBtn: SimRect = SimRect()
        private set
    var customSupplyBtn: SimRect = SimRect()
        private set
    var customFortBtn: SimRect = SimRect()
        private set
    var customWaterBtn: SimRect = SimRect()
        private set
    var customMountainBtn: SimRect = SimRect()
        private set
    var customFogBtn: SimRect = SimRect()
        private set
    var customLaunchBtn: SimRect = SimRect()
        private set
    var customBackBtn: SimRect = SimRect()
        private set

    // Pause / End modal button rects
    var pausePrimaryBtn: SimRect = SimRect()
        private set
    var pauseSecondaryBtn: SimRect = SimRect()
        private set
    var pauseTertiaryBtn: SimRect = SimRect()
        private set
    var pauseQuaternaryBtn: SimRect = SimRect()
        private set
    var endPrimaryBtn: SimRect = SimRect()
        private set
    var endSecondaryBtn: SimRect = SimRect()
        private set

    // Settings modal layout
    var settingsCard: SimRect = SimRect()
        private set
    var settingsTitleY: Float = 0f
        private set
    var settingsSectionHeaderY: Float = 0f
        private set
    var setAudioStyleBtn: SimRect = SimRect()
        private set
    var setMusicBtn: SimRect = SimRect()
        private set
    var setSfxBtn: SimRect = SimRect()
        private set
    var setHapticsBtn: SimRect = SimRect()
        private set
    var setRulesetBtn: SimRect = SimRect()
        private set
    var setAutoPauseBtn: SimRect = SimRect()
        private set
    var setReducedMotionBtn: SimRect = SimRect()
        private set
    var setAboutBtn: SimRect = SimRect()
        private set
    var setResetBtn: SimRect = SimRect()
        private set
    var setCloseBtn: SimRect = SimRect()
        private set
    var setModalCloseXBtn: SimRect = SimRect()
        private set

    // About modal layout
    var aboutCard: SimRect = SimRect()
        private set
    var aboutModalCloseXBtn: SimRect = SimRect()
        private set
    var aboutLogoBottomY: Float = 0f
        private set
    var aboutAppNameY: Float = 0f
        private set
    var aboutVersionY: Float = 0f
        private set
    var aboutTrustPill: SimRect = SimRect()
        private set
    var aboutStudioY: Float = 0f
        private set
    var aboutPrivacyBtn: SimRect = SimRect()
        private set
    var aboutRateBtn: SimRect = SimRect()
        private set
    var aboutCloseBtn: SimRect = SimRect()
        private set

    // Reset confirm modal layout
    var resetCard: SimRect = SimRect()
        private set
    var resetCancelBtn: SimRect = SimRect()
        private set
    var resetConfirmBtn: SimRect = SimRect()
        private set

    // Formation editor modal layout (2-column 9 slots, each >= 48u tall)
    var formationCard: SimRect = SimRect()
        private set
    var formationTitleY: Float = 0f
        private set
    var formationColHeaderY: Float = 0f
        private set
    val formationSlotRects = Array(9) { SimRect() }
    var formationGridRect: SimRect = SimRect()
        private set
    var formationHintY: Float = 0f
        private set
    var formationCloseBtn: SimRect = SimRect()
        private set

    // Split squad modal layout
    var splitCard: SimRect = SimRect()
        private set
    var splitKnightsMinus: SimRect = SimRect()
        private set
    var splitKnightsPlus: SimRect = SimRect()
        private set
    var splitBarbMinus: SimRect = SimRect()
        private set
    var splitBarbPlus: SimRect = SimRect()
        private set
    var splitArchMinus: SimRect = SimRect()
        private set
    var splitArchPlus: SimRect = SimRect()
        private set
    var splitSpyMinus: SimRect = SimRect()
        private set
    var splitSpyPlus: SimRect = SimRect()
        private set
    var splitConfirmBtn: SimRect = SimRect()
        private set
    var splitCancelBtn: SimRect = SimRect()
        private set

    // Toast banner rect
    var toastRect: SimRect = SimRect()
        private set

    init {
        recompute(BASE_WORLD_W, BASE_WORLD_H)
    }

    fun recompute(
        worldW: Float,
        worldH: Float,
        safeTopInset: Float = 0f,
        safeBottomInset: Float = 0f,
        safeLeftInset: Float = 0f,
        safeRightInset: Float = 0f,
    ) {
        this.worldW = worldW
        this.worldH = worldH
        this.safeTopInset = safeTopInset.coerceIn(0f, 32f)
        this.safeBottomInset = safeBottomInset.coerceIn(0f, 28f)
        this.safeLeftInset = safeLeftInset.coerceIn(0f, 64f)
        this.safeRightInset = safeRightInset.coerceIn(0f, 64f)

        val usableBottom = this.safeBottomInset
        val usableTop = worldH - this.safeTopInset
        val usableH = (usableTop - usableBottom).coerceAtLeast(360f)
        this.usableLeft = this.safeLeftInset
        this.usableRight = worldW - this.safeRightInset
        this.usableW = (this.usableRight - this.usableLeft).coerceAtLeast(760f)
        this.usableCenterX = this.usableLeft + this.usableW * 0.5f

        val topBarH = 60f
        val topY = usableTop - topBarH
        val botH = 76f
        val botY = usableBottom

        topHudRect = SimRect(0f, topY, worldW, topBarH)
        bottomRailRect = SimRect(0f, botY, worldW, botH)
        playfieldRect = SimRect(0f, botY + botH, worldW, (topY - (botY + botH)).coerceAtLeast(240f))

        val pad = 12f
        val hudBtnH = 54f
        val hudBtnY = topY + (topBarH - hudBtnH) * 0.5f

        overviewBtn = SimRect(usableLeft + pad, hudBtnY, 108f, hudBtnH)
        settingsBtn = SimRect(usableRight - pad - 56f, hudBtnY, 56f, hudBtnH)
        pauseBtn = SimRect(settingsBtn.x - 8f - 56f, hudBtnY, 56f, hudBtnH)

        val speedW = 56f
        val speedGap = 8f
        var sx = pauseBtn.x - 10f - (speedW * 4 + speedGap * 3)
        for (i in 0 until 4) {
            speedButtons[i] = SimRect(sx, hudBtnY, speedW, hudBtnH)
            sx += speedW + speedGap
        }

        // Squad roster strip below Top HUD (68x52u visual, 68x64u physical touch target, clear of top HUD hit rect)
        val chipW = 68f
        val chipH = 52f
        val chipY = topY - chipH - 12f
        var cx = usableLeft + pad
        for (i in rosterChips.indices) {
            rosterChips[i] = SimRect(cx, chipY, chipW, chipH)
            cx += chipW + 8f
        }

        // Encounter banner centered cleanly below roster strip (>= 12u gap below rosterChips)
        val encBtnW = 144f
        val encBtnH = 56f
        val encCardH = 100f
        val encCardTop = chipY - 12f
        val encY = encCardTop - encCardH + 10f
        val encStartX = usableCenterX - (encBtnW * 3 + 20f) * 0.5f
        encounterCommandBtn = SimRect(encStartX, encY, encBtnW, encBtnH)
        encounterAutoBtn = SimRect(encStartX + encBtnW + 10f, encY, encBtnW, encBtnH)
        encounterRetreatBtn = SimRect(encStartX + (encBtnW + 10f) * 2f, encY, encBtnW, encBtnH)
        encounterCard = SimRect(encStartX - 16f, encY - 10f, encBtnW * 3f + 20f + 32f, encCardH)

        // Strategic bottom rail (5 wide >= 64u tall buttons = >= 48.7dp on phones)
        val railBtnH = 64f
        val railBtnY = botY + (botH - railBtnH) * 0.5f
        val stratGap = 12f
        val stratW = ((usableW - pad * 2f - stratGap * 4f) / 5f).coerceIn(110f, 168f)
        val stratStartX = usableCenterX - (stratW * 5f + stratGap * 4f) * 0.5f
        stratSplitBtn = SimRect(stratStartX, railBtnY, stratW, railBtnH)
        stratJoinBtn = SimRect(stratStartX + (stratW + stratGap), railBtnY, stratW, railBtnH)
        stratFormationBtn = SimRect(stratStartX + (stratW + stratGap) * 2f, railBtnY, stratW, railBtnH)
        stratHaltBtn = SimRect(stratStartX + (stratW + stratGap) * 3f, railBtnY, stratW, railBtnH)
        stratOverviewBtn = SimRect(stratStartX + (stratW + stratGap) * 4f, railBtnY, stratW, railBtnH)

        // Tactical bottom stance deck (3 unit class groups + Formation + Retreat All; >= 8u gaps preserved)
        val pairGap = 8f
        val groupGap = 12f
        val stanceW = 102f
        val holdFireW = 120f
        val formW = 76f
        val retreatW = 112f
        val totalGaps = pairGap * 4f + groupGap * 3f
        val totalBtnW = stanceW * 5f + holdFireW + formW + retreatW
        val btnScale = ((usableW - pad * 2f - totalGaps) / totalBtnW).coerceAtMost(1f)
        val wStance = stanceW * btnScale
        val wHoldFire = holdFireW * btnScale
        val wForm = formW * btnScale
        val wRetreat = retreatW * btnScale
        val totalDeckW = totalBtnW * btnScale + totalGaps
        var tx = usableCenterX - totalDeckW * 0.5f
        knightAdvanceBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + pairGap
        knightHoldBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + groupGap
        barbAdvanceBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + pairGap
        barbHoldBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + groupGap
        archerVolleyBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + pairGap
        archerHoldFireBtn = SimRect(tx, railBtnY, wHoldFire, railBtnH); tx += wHoldFire + groupGap
        tacticalFormationBtn = SimRect(tx, railBtnY, wForm, railBtnH); tx += wForm + pairGap
        tacticalRetreatAllBtn = SimRect(tx, railBtnY, wRetreat, railBtnH)

        // Generic Pause / End modal card (64u vertical button pitch for >= 48dp touch targets)
        val cw = 520f.coerceAtMost(usableW - 40f)
        val ch = 428f.coerceAtMost(usableH - 16f)
        modalCard = SimRect(usableCenterX - cw * 0.5f, usableBottom + (usableH - ch) * 0.5f, cw, ch)

        val modalBtnW = modalCard.w - 64f
        val modalBtnX = modalCard.x + 32f
        pausePrimaryBtn = SimRect(modalBtnX, modalCard.y + 216f, modalBtnW, 56f)
        pauseSecondaryBtn = SimRect(modalBtnX, modalCard.y + 152f, modalBtnW, 56f)
        pauseTertiaryBtn = SimRect(modalBtnX, modalCard.y + 88f, modalBtnW, 56f)
        pauseQuaternaryBtn = SimRect(modalBtnX, modalCard.y + 24f, modalBtnW, 56f)
        endPrimaryBtn = SimRect(modalBtnX, modalCard.y + 102f, modalBtnW, 58f)
        endSecondaryBtn = SimRect(modalBtnX, modalCard.y + 32f, modalBtnW, 56f)

        // Title screen card
        val tCardW = 640f.coerceAtMost(usableW - 40f)
        val tCardH = 404f.coerceAtMost(usableH - 16f)
        val tcx = usableCenterX - tCardW * 0.5f
        val tcy = usableBottom + (usableH - tCardH) * 0.5f
        titleCard = SimRect(tcx, tcy, tCardW, tCardH)
        titleCampaignBtn = SimRect(tcx + 36f, tcy + 150f, tCardW - 72f, 58f)
        titleCustomBtn = SimRect(tcx + 36f, tcy + 82f, (tCardW - 84f) * 0.5f, 56f)
        titleSettingsBtn = SimRect(titleCustomBtn.x + titleCustomBtn.w + 12f, tcy + 82f, (tCardW - 84f) * 0.5f, 56f)
        titleAboutBtn = SimRect(tcx + tCardW * 0.5f - 110f, tcy + 14f, 220f, 56f)

        // Campaign Select layout (10 cards in 2x5 grid within horizontal & vertical safe insets)
        val cPadX = 14f
        val cGapX = 8f
        val cGapY = 10f
        val cCardW = (usableW - cPadX * 2f - cGapX * 4f) / 5f
        campaignHeaderY = usableTop - 22f
        val cBackY = usableBottom + 12f
        campaignBackBtn = SimRect(usableLeft + 24f, cBackY, 148f, 56f)
        campaignLaunchBtn = SimRect(usableRight - 24f - 230f, cBackY, 230f, 56f)
        val cGridTop = campaignHeaderY - 22f
        val cLessonBand = 44f
        val cAvailGridH = (cGridTop - (cBackY + campaignBackBtn.h + cLessonBand)).coerceAtLeast(256f)
        val cCardH = ((cAvailGridH - cGapY) * 0.5f).coerceIn(128f, 146f)
        val cTopRowY = cGridTop - cCardH
        val cBotRowY = cTopRowY - cGapY - cCardH
        campaignLessonY = (cBotRowY + cBackY + campaignBackBtn.h) * 0.5f
        for (i in 0 until 10) {
            val row = i / 5
            val col = i % 5
            val rx = usableLeft + cPadX + col * (cCardW + cGapX)
            val ry = if (row == 0) cTopRowY else cBotRowY
            campaignCardRects[i] = SimRect(rx, ry, cCardW, cCardH)
        }

        // Custom Battle Generator layout (64u vertical pitch)
        val cbCardW = (usableW - 40f).coerceAtMost(920f)
        val cbCardH = (usableH - 16f).coerceAtMost(480f)
        customCard = SimRect(usableCenterX - cbCardW * 0.5f, usableBottom + (usableH - cbCardH) * 0.5f, cbCardW, cbCardH)
        val cbRowH = 54f
        val cbCol1X = customCard.x + 24f
        val cbCol2X = customCard.x + customCard.w * 0.52f
        val cbHalfW = customCard.w * 0.44f
        customSeedPrevBtn = SimRect(cbCol1X, customCard.y + 284f, 58f, cbRowH)
        customSeedNextBtn = SimRect(cbCol1X + cbHalfW - 58f, customCard.y + 284f, 58f, cbRowH)
        customBiomeBtn = SimRect(cbCol1X, customCard.y + 220f, cbHalfW, cbRowH)
        customCommanderBtn = SimRect(cbCol1X, customCard.y + 156f, cbHalfW, cbRowH)
        customSupplyBtn = SimRect(cbCol1X, customCard.y + 92f, cbHalfW, cbRowH)
        customFortBtn = SimRect(cbCol2X, customCard.y + 284f, cbHalfW, cbRowH)
        customWaterBtn = SimRect(cbCol2X, customCard.y + 220f, cbHalfW, cbRowH)
        customMountainBtn = SimRect(cbCol2X, customCard.y + 156f, cbHalfW, cbRowH)
        customFogBtn = SimRect(cbCol2X, customCard.y + 92f, cbHalfW, cbRowH)
        customBackBtn = SimRect(cbCol1X, customCard.y + 18f, 160f, 56f)
        customLaunchBtn = SimRect(customCard.x + customCard.w - 24f - 230f, customCard.y + 18f, 230f, 56f)

        // Settings modal layout (700x464, 54u rows on 64u vertical pitch + top-right X close)
        val sCardW = 700f.coerceAtMost(usableW - 40f)
        val sCardH = 464f.coerceAtMost(usableH - 16f)
        settingsCard = SimRect(usableCenterX - sCardW * 0.5f, usableBottom + (usableH - sCardH) * 0.5f, sCardW, sCardH)
        val sCol1 = settingsCard.x + 24f
        val sBtnW = (settingsCard.w - 64f) * 0.5f
        val sCol2 = sCol1 + sBtnW + 16f
        val sBtnH = 54f
        setModalCloseXBtn = SimRect(settingsCard.x + settingsCard.w - 10f - 54f, settingsCard.y + settingsCard.h - 10f - 54f, 54f, 54f)
        settingsTitleY = setModalCloseXBtn.centerY
        settingsSectionHeaderY = settingsCard.y + 368f
        setAudioStyleBtn = SimRect(sCol1, settingsCard.y + 288f, sBtnW, sBtnH)
        setMusicBtn = SimRect(sCol1, settingsCard.y + 224f, sBtnW, sBtnH)
        setSfxBtn = SimRect(sCol1, settingsCard.y + 160f, sBtnW, sBtnH)
        setHapticsBtn = SimRect(sCol1, settingsCard.y + 96f, sBtnW, sBtnH)
        setRulesetBtn = SimRect(sCol2, settingsCard.y + 288f, sBtnW, sBtnH)
        setAutoPauseBtn = SimRect(sCol2, settingsCard.y + 224f, sBtnW, sBtnH)
        setReducedMotionBtn = SimRect(sCol2, settingsCard.y + 160f, sBtnW, sBtnH)
        setAboutBtn = SimRect(sCol2, settingsCard.y + 96f, sBtnW, sBtnH)
        setResetBtn = SimRect(sCol1, settingsCard.y + 20f, 204f, 56f)
        setCloseBtn = SimRect(settingsCard.x + settingsCard.w - 24f - 204f, settingsCard.y + 20f, 204f, 56f)

        // About modal layout (560x436, App Name 0.72, Privacy/Rate buttons 0.53 + top-right X close)
        val aCardW = 560f.coerceAtMost(usableW - 40f)
        val aCardH = 436f.coerceAtMost(usableH - 16f)
        aboutCard = SimRect(usableCenterX - aCardW * 0.5f, usableBottom + (usableH - aCardH) * 0.5f, aCardW, aCardH)
        aboutModalCloseXBtn = SimRect(aboutCard.x + aboutCard.w - 10f - 54f, aboutCard.y + aboutCard.h - 10f - 54f, 54f, 54f)
        val aTop = aboutCard.y + aboutCard.h
        aboutLogoBottomY = aTop - 86f
        aboutAppNameY = aTop - 114f
        aboutVersionY = aTop - 146f
        val trustW = 396f.coerceAtMost(aboutCard.w - 40f)
        aboutTrustPill = SimRect(aboutCard.centerX - trustW * 0.5f, aTop - 204f, trustW, 36f)
        aboutStudioY = aTop - 230f
        val aActionW = (aboutCard.w - 68f) * 0.5f
        aboutPrivacyBtn = SimRect(aboutCard.x + 28f, aboutCard.y + 100f, aActionW, 56f)
        aboutRateBtn = SimRect(aboutPrivacyBtn.x + aActionW + 12f, aboutCard.y + 100f, aActionW, 56f)
        aboutCloseBtn = SimRect(aboutCard.centerX - 110f, aboutCard.y + 22f, 220f, 56f)

        // Reset confirm modal layout
        val rCardW = 440f.coerceAtMost(usableW - 40f)
        val rCardH = 248f.coerceAtMost(usableH - 16f)
        resetCard = SimRect(usableCenterX - rCardW * 0.5f, usableBottom + (usableH - rCardH) * 0.5f, rCardW, rCardH)
        resetCancelBtn = SimRect(resetCard.x + 28f, resetCard.y + 24f, 180f, 58f)
        resetConfirmBtn = SimRect(resetCard.x + resetCard.w - 28f - 180f, resetCard.y + 24f, 180f, 58f)

        // Formation editor modal layout (880x468, 2-column 54u-tall formation slots on 64u pitch + drag grid)
        val fCardW = 880f.coerceAtMost(usableW - 24f)
        val fCardH = 468f.coerceAtMost(usableH - 12f)
        formationCard = SimRect(usableCenterX - fCardW * 0.5f, usableBottom + (usableH - fCardH) * 0.5f, fCardW, fCardH)
        formationTitleY = formationCard.y + formationCard.h - 24f
        formationColHeaderY = formationCard.y + formationCard.h - 54f
        val fSlotW = 196f
        val fSlotH = 54f
        val fSlotGapY = 10f
        val fColGapX = 12f
        val fCol1X = formationCard.x + 24f
        val fCol2X = fCol1X + fSlotW + fColGapX
        val fTopSlotY = formationCard.y + formationCard.h - 74f - fSlotH
        for (i in 0 until 9) {
            val isCustom = i >= 5
            val colX = if (isCustom) fCol2X else fCol1X
            val rowIdx = if (isCustom) i - 5 else i
            formationSlotRects[i] = SimRect(colX, fTopSlotY - rowIdx * (fSlotH + fSlotGapY), fSlotW, fSlotH)
        }
        val fGridX = fCol2X + fSlotW + 18f
        val fGridW = (formationCard.x + formationCard.w - 20f - fGridX).coerceAtLeast(240f)
        val fGridBottom = formationCard.y + 120f
        val fGridTop = fTopSlotY + fSlotH
        formationGridRect = SimRect(fGridX, fGridBottom, fGridW, (fGridTop - fGridBottom).coerceAtLeast(200f))
        formationHintY = formationCard.y + 98f
        formationCloseBtn = SimRect(formationCard.x + formationCard.w - 20f - 200f, formationCard.y + 18f, 200f, 56f)

        // Split squad modal layout (64u vertical pitch)
        val spCardW = 480f.coerceAtMost(usableW - 40f)
        val spCardH = 416f.coerceAtMost(usableH - 16f)
        splitCard = SimRect(usableCenterX - spCardW * 0.5f, usableBottom + (usableH - spCardH) * 0.5f, spCardW, spCardH)
        val spBtnW = 58f
        val spBtnH = 54f
        val spMinusX = splitCard.x + splitCard.w - 186f
        val spPlusX = splitCard.x + splitCard.w - 82f
        splitKnightsMinus = SimRect(spMinusX, splitCard.y + 282f, spBtnW, spBtnH)
        splitKnightsPlus = SimRect(spPlusX, splitCard.y + 282f, spBtnW, spBtnH)
        splitBarbMinus = SimRect(spMinusX, splitCard.y + 218f, spBtnW, spBtnH)
        splitBarbPlus = SimRect(spPlusX, splitCard.y + 218f, spBtnW, spBtnH)
        splitArchMinus = SimRect(spMinusX, splitCard.y + 154f, spBtnW, spBtnH)
        splitArchPlus = SimRect(spPlusX, splitCard.y + 154f, spBtnW, spBtnH)
        splitSpyMinus = SimRect(spMinusX, splitCard.y + 90f, spBtnW, spBtnH)
        splitSpyPlus = SimRect(spPlusX, splitCard.y + 90f, spBtnW, spBtnH)
        splitCancelBtn = SimRect(splitCard.x + 28f, splitCard.y + 18f, 180f, 56f)
        splitConfirmBtn = SimRect(splitCard.x + splitCard.w - 28f - 200f, splitCard.y + 18f, 200f, 56f)

        // Toast rect anchored cleanly above bottom rail (never overlaps rosterChips or encounterCard)
        toastRect = toastRectForTextWidth(368f)
    }

    fun toastRectForTextWidth(textWidth: Float): SimRect {
        val toastW = (textWidth + 32f).coerceIn(280f, (usableW - 24f).coerceAtLeast(280f))
        return SimRect(usableCenterX - toastW * 0.5f, bottomRailRect.y + bottomRailRect.h + 10f, toastW, 38f)
    }

    companion object {
        const val BASE_WORLD_W = 960f
        const val BASE_WORLD_H = 540f

        fun touchHitRect(rect: SimRect, minSize: Float = BannerTypography.MIN_PHYSICAL_HIT_TARGET): SimRect =
            rect.expandedToMinSize(minSize, minSize)
    }
}
