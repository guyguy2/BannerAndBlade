package com.happypuppy.bannerandblade.sim

import kotlin.math.pow

/**
 * Corruption-safe save codec for campaign progression, custom formation slots (6..9),
 * and Option A settings. Pure Kotlin with zero android.* or com.badlogic.gdx.* imports.
 */
object BannerSaveCodec {

    private const val MAGIC = "BNB1"

    fun encode(data: SaveData): String {
        val sb = StringBuilder(512)
        sb.append(MAGIC).append('\n')
        sb.append("unlocked=").append(data.unlockedCampaignId).append('\n')

        val starsPart = data.campaignStars.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        sb.append("stars=").append(starsPart).append('\n')

        val s = data.settings
        sb.append("audioStyle=").append(s.audioStyle.name).append('\n')
        sb.append("music=").append(s.musicEnabled).append('\n')
        sb.append("sfx=").append(s.sfxEnabled).append('\n')
        sb.append("haptics=").append(s.hapticsEnabled).append('\n')
        sb.append("ruleset=").append(s.ruleset.name).append('\n')
        sb.append("autoPause=").append(s.autoPauseOnEncounter).append('\n')
        sb.append("reducedMotion=").append(s.reducedMotion).append('\n')

        for ((slot, layout) in data.customFormations.entries.sortedBy { it.key.slotNumber }) {
            sb.append("form_").append(slot.name).append('=')
                .append(layout.knightX).append(',')
                .append(layout.knightY).append(',')
                .append(layout.barbarianX).append(',')
                .append(layout.barbarianY).append(',')
                .append(layout.archerX).append(',')
                .append(layout.archerY).append('\n')
        }
        return sb.toString()
    }

    fun decode(raw: String?): SaveData {
        if (raw.isNullOrBlank()) return SaveData()
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.firstOrNull() != MAGIC) return SaveData()

        var unlocked = 1
        val stars = mutableMapOf<Int, Int>()
        val settings = GameSettings()
        val customFormations = SaveData.defaultCustomFormations()

        for (line in lines.drop(1)) {
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq)
            val value = line.substring(eq + 1)

            when {
                key == "unlocked" -> {
                    unlocked = value.toIntOrNull()?.coerceIn(1, CampaignCatalog.campaigns.size) ?: 1
                }
                key == "stars" -> {
                    if (value.isNotBlank()) {
                        for (pair in value.split(',')) {
                            val parts = pair.split(':')
                            if (parts.size == 2) {
                                val cid = parts[0].toIntOrNull()
                                val st = parts[1].toIntOrNull()?.coerceIn(1, 3)
                                if (cid != null && st != null && cid in 1..20) {
                                    stars[cid] = st
                                }
                            }
                        }
                    }
                }
                key == "audioStyle" -> {
                    settings.audioStyle = AudioStyle.entries.firstOrNull { it.name == value } ?: AudioStyle.ORCHESTRAL_16BIT
                }
                key == "music" -> settings.musicEnabled = value.toBooleanStrictOrNull() ?: true
                key == "sfx" -> settings.sfxEnabled = value.toBooleanStrictOrNull() ?: true
                key == "haptics" -> settings.hapticsEnabled = value.toBooleanStrictOrNull() ?: true
                key == "ruleset" -> {
                    settings.ruleset = Ruleset.entries.firstOrNull { it.name == value } ?: Ruleset.TACTICAL_16BIT
                }
                key == "autoPause" -> settings.autoPauseOnEncounter = value.toBooleanStrictOrNull() ?: true
                key == "reducedMotion" -> settings.reducedMotion = value.toBooleanStrictOrNull() ?: false
                key.startsWith("form_") -> {
                    val slotName = key.removePrefix("form_")
                    val slot = FormationId.entries.firstOrNull { it.name == slotName && it.isCustom }
                    val nums = value.split(',').mapNotNull { it.toFloatOrNull() }
                    if (slot != null && nums.size == 6) {
                        customFormations[slot] = CustomFormationLayout(
                            slot = slot,
                            knightX = nums[0].coerceIn(0.05f, 0.95f),
                            knightY = nums[1].coerceIn(0.10f, 0.90f),
                            barbarianX = nums[2].coerceIn(0.05f, 0.95f),
                            barbarianY = nums[3].coerceIn(0.10f, 0.90f),
                            archerX = nums[4].coerceIn(0.05f, 0.95f),
                            archerY = nums[5].coerceIn(0.10f, 0.90f),
                        )
                    }
                }
            }
        }

        return SaveData(
            unlockedCampaignId = unlocked,
            campaignStars = stars,
            settings = settings,
            customFormations = customFormations,
        )
    }
}

/**
 * Pure-Kotlin WCAG 2.1 contrast calculation utility for Option A palette verification.
 */
object WcagContrast {
    fun relativeLuminance(hexRgb: String): Double {
        val clean = hexRgb.removePrefix("#")
        val r = clean.substring(0, 2).toInt(16) / 255.0
        val g = clean.substring(2, 4).toInt(16) / 255.0
        val b = clean.substring(4, 6).toInt(16) / 255.0
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    private fun linearize(c: Double): Double =
        if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    fun ratio(hexA: String, hexB: String): Double {
        val l1 = relativeLuminance(hexA)
        val l2 = relativeLuminance(hexB)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
