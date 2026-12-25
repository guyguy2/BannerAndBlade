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
        // Top HUD (icon-only Pause & Settings)
        BannerIconControlSpec("hud_pause", "Pause game", BannerControlTier.ICON_ONLY, "hud", layout.pauseBtn),
        BannerIconControlSpec("hud_settings", "Open settings", BannerControlTier.ICON_ONLY, "hud", layout.settingsBtn),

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
        BannerIconControlSpec("settings_music", "Toggle music", BannerControlTier.ICON_AND_LABEL, "settings", layout.setMusicBtn),
        BannerIconControlSpec("settings_sfx", "Toggle sound effects", BannerControlTier.ICON_AND_LABEL, "settings", layout.setSfxBtn),
        BannerIconControlSpec("settings_haptics", "Toggle haptics", BannerControlTier.ICON_AND_LABEL, "settings", layout.setHapticsBtn),
        BannerIconControlSpec("settings_auto_pause", "Toggle auto-pause on encounter", BannerControlTier.ICON_AND_LABEL, "settings", layout.setAutoPauseBtn),
        BannerIconControlSpec("settings_reduced_motion", "Toggle reduced motion", BannerControlTier.ICON_AND_LABEL, "settings", layout.setReducedMotionBtn),
        BannerIconControlSpec("settings_about", "About Art of War", BannerControlTier.ICON_AND_LABEL, "settings", layout.setAboutBtn),

        // About Modal
        BannerIconControlSpec("about_close_x", "Close about dialog", BannerControlTier.ICON_ONLY, "about", layout.aboutModalCloseXBtn),
    )
}
