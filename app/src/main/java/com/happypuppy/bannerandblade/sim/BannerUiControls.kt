package com.happypuppy.bannerandblade.sim

/**
 * Pure-Kotlin registry of icon-backed controls for Banner & Blade (zero libGDX/Android imports).
 * Aligns with common_ui/STANDARDS.md Section 2.4 for JVM unit test verification.
 */
enum class BannerControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

data class BannerIconControlSpec(
    val id: String,
    val contentDescription: String,
    val tier: BannerControlTier,
    val screen: String,
    val rect: SimRect,
)

object BannerUiControls {
    const val MIN_TOUCH_SIZE: Float = 48f
    const val MIN_GAP: Float = 8f

    fun controlsFor(layout: BannerLayout): List<BannerIconControlSpec> = listOf(
        // Top HUD (icon-only overview, speed controls, pause & settings; .5x uses icon + micro-badge)
        BannerIconControlSpec("hud_overview", "Toggle theater overview map", BannerControlTier.ICON_ONLY, "hud", layout.overviewBtn),
        BannerIconControlSpec("hud_speed_0x", "Freeze simulation time (0x speed)", BannerControlTier.ICON_ONLY, "hud", layout.speedButtons[0]),
        BannerIconControlSpec("hud_speed_05x", "Half simulation speed (0.5x)", BannerControlTier.ICON_AND_LABEL, "hud", layout.speedButtons[1]),
        BannerIconControlSpec("hud_speed_1x", "Normal simulation speed (1x)", BannerControlTier.ICON_ONLY, "hud", layout.speedButtons[2]),
        BannerIconControlSpec("hud_speed_2x", "Double simulation speed (2x)", BannerControlTier.ICON_ONLY, "hud", layout.speedButtons[3]),
        BannerIconControlSpec("hud_pause", "Pause game", BannerControlTier.ICON_ONLY, "hud", layout.pauseBtn),
        BannerIconControlSpec("hud_settings", "Open settings", BannerControlTier.ICON_ONLY, "hud", layout.settingsBtn),

        // Strategic Map bottom rail & Encounter Alert banner
        BannerIconControlSpec("strat_split", "Split selected squad", BannerControlTier.ICON_AND_LABEL, "strategic", layout.stratSplitBtn),
        BannerIconControlSpec("strat_join", "Join nearby friendly squad", BannerControlTier.ICON_AND_LABEL, "strategic", layout.stratJoinBtn),
        BannerIconControlSpec("strat_formation", "Edit squad formation", BannerControlTier.ICON_AND_LABEL, "strategic", layout.stratFormationBtn),
        BannerIconControlSpec("strat_halt", "Halt selected squad", BannerControlTier.ICON_AND_LABEL, "strategic", layout.stratHaltBtn),
        BannerIconControlSpec("strat_overview", "Toggle theater overview map", BannerControlTier.ICON_AND_LABEL, "strategic", layout.stratOverviewBtn),
        BannerIconControlSpec("encounter_command", "Command tactical battle", BannerControlTier.ICON_AND_LABEL, "strategic", layout.encounterCommandBtn),
        BannerIconControlSpec("encounter_auto", "Auto-resolve encounter", BannerControlTier.ICON_AND_LABEL, "strategic", layout.encounterAutoBtn),
        BannerIconControlSpec("encounter_retreat", "Retreat from encounter", BannerControlTier.ICON_AND_LABEL, "strategic", layout.encounterRetreatBtn),

        // Tactical Battle bottom stance deck (dual-glyph & single-glyph icon-only controls)
        BannerIconControlSpec("tactical_knight_advance", "Order knights to advance", BannerControlTier.ICON_ONLY, "tactical", layout.knightAdvanceBtn),
        BannerIconControlSpec("tactical_knight_hold", "Order knights to hold ground", BannerControlTier.ICON_ONLY, "tactical", layout.knightHoldBtn),
        BannerIconControlSpec("tactical_barb_advance", "Order barbarians to advance", BannerControlTier.ICON_ONLY, "tactical", layout.barbAdvanceBtn),
        BannerIconControlSpec("tactical_barb_hold", "Order barbarians to hold ground", BannerControlTier.ICON_ONLY, "tactical", layout.barbHoldBtn),
        BannerIconControlSpec("tactical_archer_volley", "Order archers to fire volley", BannerControlTier.ICON_ONLY, "tactical", layout.archerVolleyBtn),
        BannerIconControlSpec("tactical_archer_hold_fire", "Order archers to hold fire", BannerControlTier.ICON_ONLY, "tactical", layout.archerHoldFireBtn),
        BannerIconControlSpec("tactical_formation", "Change tactical formation", BannerControlTier.ICON_ONLY, "tactical", layout.tacticalFormationBtn),
        BannerIconControlSpec("tactical_retreat_all", "Order all units to retreat", BannerControlTier.ICON_ONLY, "tactical", layout.tacticalRetreatAllBtn),

        // Split Squad modal steppers
        BannerIconControlSpec("split_knights_minus", "Decrease detached knights", BannerControlTier.ICON_ONLY, "split", layout.splitKnightsMinus),
        BannerIconControlSpec("split_knights_plus", "Increase detached knights", BannerControlTier.ICON_ONLY, "split", layout.splitKnightsPlus),
        BannerIconControlSpec("split_barb_minus", "Decrease detached barbarians", BannerControlTier.ICON_ONLY, "split", layout.splitBarbMinus),
        BannerIconControlSpec("split_barb_plus", "Increase detached barbarians", BannerControlTier.ICON_ONLY, "split", layout.splitBarbPlus),
        BannerIconControlSpec("split_arch_minus", "Decrease detached archers", BannerControlTier.ICON_ONLY, "split", layout.splitArchMinus),
        BannerIconControlSpec("split_arch_plus", "Increase detached archers", BannerControlTier.ICON_ONLY, "split", layout.splitArchPlus),
        BannerIconControlSpec("split_spy_minus", "Decrease detached spies", BannerControlTier.ICON_ONLY, "split", layout.splitSpyMinus),
        BannerIconControlSpec("split_spy_plus", "Increase detached spies", BannerControlTier.ICON_ONLY, "split", layout.splitSpyPlus),

        // Title screen
        BannerIconControlSpec("title_settings", "Open settings", BannerControlTier.ICON_AND_LABEL, "title", layout.titleSettingsBtn),
        BannerIconControlSpec("title_about", "About Banner and Blade", BannerControlTier.ICON_AND_LABEL, "title", layout.titleAboutBtn),

        // Campaign Select
        BannerIconControlSpec("campaign_back", "Back to title", BannerControlTier.ICON_AND_LABEL, "campaign", layout.campaignBackBtn),

        // Custom Battle Setup
        BannerIconControlSpec("custom_seed_prev", "Previous map seed", BannerControlTier.ICON_ONLY, "custom", layout.customSeedPrevBtn),
        BannerIconControlSpec("custom_seed_next", "Next map seed", BannerControlTier.ICON_ONLY, "custom", layout.customSeedNextBtn),
        BannerIconControlSpec("custom_back", "Back to title", BannerControlTier.ICON_AND_LABEL, "custom", layout.customBackBtn),

        // Pause Modal
        BannerIconControlSpec("pause_restart", "Restart theater", BannerControlTier.ICON_AND_LABEL, "pause", layout.pauseSecondaryBtn),
        BannerIconControlSpec("pause_settings", "Open settings", BannerControlTier.ICON_AND_LABEL, "pause", layout.pauseTertiaryBtn),
        BannerIconControlSpec("pause_menu", "Return to main menu", BannerControlTier.ICON_AND_LABEL, "pause", layout.pauseQuaternaryBtn),

        // Settings Modal
        BannerIconControlSpec("settings_close_x", "Close settings", BannerControlTier.ICON_ONLY, "settings", layout.setModalCloseXBtn),
        BannerIconControlSpec("settings_audio_style", "Cycle audio style", BannerControlTier.ICON_AND_LABEL, "settings", layout.setAudioStyleBtn),
        BannerIconControlSpec("settings_music", "Toggle music", BannerControlTier.ICON_AND_LABEL, "settings", layout.setMusicBtn),
        BannerIconControlSpec("settings_sfx", "Toggle sound effects", BannerControlTier.ICON_AND_LABEL, "settings", layout.setSfxBtn),
        BannerIconControlSpec("settings_haptics", "Toggle haptics", BannerControlTier.ICON_AND_LABEL, "settings", layout.setHapticsBtn),
        BannerIconControlSpec("settings_ruleset", "Switch combat ruleset", BannerControlTier.ICON_AND_LABEL, "settings", layout.setRulesetBtn),
        BannerIconControlSpec("settings_auto_pause", "Toggle auto-pause on encounter", BannerControlTier.ICON_AND_LABEL, "settings", layout.setAutoPauseBtn),
        BannerIconControlSpec("settings_reduced_motion", "Toggle reduced motion", BannerControlTier.ICON_AND_LABEL, "settings", layout.setReducedMotionBtn),
        BannerIconControlSpec("settings_about", "About Art of War", BannerControlTier.ICON_AND_LABEL, "settings", layout.setAboutBtn),

        // About Modal
        BannerIconControlSpec("about_close_x", "Close about dialog", BannerControlTier.ICON_ONLY, "about", layout.aboutModalCloseXBtn),
    )
}
