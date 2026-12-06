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

    fun recompute(worldW: Float, worldH: Float, safeTopInset: Float = 0f, safeBottomInset: Float = 0f) {
        this.worldW = worldW
        this.worldH = worldH
        this.safeTopInset = safeTopInset.coerceIn(0f, 32f)
        this.safeBottomInset = safeBottomInset.coerceIn(0f, 28f)

        val topBarH = 52f
        val topY = worldH - topBarH - this.safeTopInset
        val botH = 76f
        val botY = this.safeBottomInset

        topHudRect = SimRect(0f, topY, worldW, topBarH)
        bottomRailRect = SimRect(0f, botY, worldW, botH)
        playfieldRect = SimRect(0f, botY + botH, worldW, (topY - (botY + botH)).coerceAtLeast(240f))

        val pad = 12f
        val hudBtnH = 48f
        val hudBtnY = topY + (topBarH - hudBtnH) * 0.5f

        overviewBtn = SimRect(pad, hudBtnY, 108f, hudBtnH)
        settingsBtn = SimRect(worldW - pad - 52f, hudBtnY, 52f, hudBtnH)
        pauseBtn = SimRect(settingsBtn.x - 8f - 82f, hudBtnY, 82f, hudBtnH)

        val speedW = 48f
        val speedGap = 6f
        var sx = pauseBtn.x - 10f - (speedW * 4 + speedGap * 3)
        for (i in 0 until 4) {
            speedButtons[i] = SimRect(sx, hudBtnY, speedW, hudBtnH)
            sx += speedW + speedGap
        }

        // Squad roster strip just below Top HUD
        val chipW = 54f
        val chipH = 30f
        val chipY = topY - chipH - 6f
        var cx = pad
        for (i in rosterChips.indices) {
            rosterChips[i] = SimRect(cx, chipY, chipW, chipH)
            cx += chipW + 8f
        }

        // Encounter banner centered below roster
        val encY = topY - 88f
        val encBtnW = 126f
        val encStartX = worldW * 0.5f - (encBtnW * 3 + 20f) * 0.5f
        encounterCommandBtn = SimRect(encStartX, encY, encBtnW, 48f)
        encounterAutoBtn = SimRect(encStartX + encBtnW + 10f, encY, encBtnW, 48f)
        encounterRetreatBtn = SimRect(encStartX + (encBtnW + 10f) * 2f, encY, encBtnW, 48f)

        // Strategic bottom rail (5 wide >=48u tall buttons)
        val railBtnH = 56f
        val railBtnY = botY + (botH - railBtnH) * 0.5f
        val stratGap = 12f
        val stratW = ((worldW - pad * 2f - stratGap * 4f) / 5f).coerceIn(110f, 168f)
        val stratStartX = worldW * 0.5f - (stratW * 5f + stratGap * 4f) * 0.5f
        stratSplitBtn = SimRect(stratStartX, railBtnY, stratW, railBtnH)
        stratJoinBtn = SimRect(stratStartX + (stratW + stratGap), railBtnY, stratW, railBtnH)
        stratFormationBtn = SimRect(stratStartX + (stratW + stratGap) * 2f, railBtnY, stratW, railBtnH)
        stratHaltBtn = SimRect(stratStartX + (stratW + stratGap) * 3f, railBtnY, stratW, railBtnH)
        stratOverviewBtn = SimRect(stratStartX + (stratW + stratGap) * 4f, railBtnY, stratW, railBtnH)

        // Tactical bottom stance deck (3 unit class groups + Formation + Retreat All)
        val tGap = 8f
        val stanceW = 84f
        val totalDeckW = stanceW * 6 + tGap * 7 + 96f * 2
        val deckScale = ((worldW - pad * 2f) / totalDeckW).coerceAtMost(1f)
        val wStance = stanceW * deckScale
        val wAction = 96f * deckScale
        val g = tGap * deckScale
        var tx = worldW * 0.5f - (wStance * 6 + g * 7 + wAction * 2) * 0.5f
        knightAdvanceBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + g
        knightHoldBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + g * 1.4f
        barbAdvanceBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + g
        barbHoldBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + g * 1.4f
        archerVolleyBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + g
        archerHoldFireBtn = SimRect(tx, railBtnY, wStance, railBtnH); tx += wStance + g * 1.4f
        tacticalFormationBtn = SimRect(tx, railBtnY, wAction, railBtnH); tx += wAction + g
        tacticalRetreatAllBtn = SimRect(tx, railBtnY, wAction, railBtnH)

        val cw = 520f.coerceAtMost(worldW - 40f)
        val ch = 410f.coerceAtMost(worldH - 40f)
        modalCard = SimRect((worldW - cw) * 0.5f, (worldH - ch) * 0.5f, cw, ch)
    }

    companion object {
        const val BASE_WORLD_W = 960f
        const val BASE_WORLD_H = 540f
    }
}
