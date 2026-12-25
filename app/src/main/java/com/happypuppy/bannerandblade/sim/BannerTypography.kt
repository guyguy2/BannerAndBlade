package com.happypuppy.bannerandblade.sim

/**
 * Pure-Kotlin typography tokens for Banner & Blade (960x540 landscape world, `arcade_ui.fnt`
 * 36px atlas). Every token is <= 1.00 so the bitmap font always downsamples cleanly without
 * upscaling blur, and every interactive screen/modal control uses a single source of truth.
 */
object BannerTypography {
    const val ARCADE_FONT_EM_SIZE: Float = 36f
    const val ARCADE_FONT_CAP_HEIGHT: Float = 27f
    const val ARCADE_FONT_DESCENT: Float = 8f
    const val MAX_CRISP_SCALE: Float = 1.00f
    const val MIN_TOUCH_TARGET: Float = 48f
    const val MIN_PHYSICAL_HIT_TARGET: Float = 64f
    const val EQ_SP_PER_SCALE: Float = 27.43f

    fun fitScale(
        naturalWidth: Float,
        maxWidth: Float,
        baseScale: Float,
        minScale: Float = 0.28f,
    ): Float {
        if (naturalWidth <= 0f || naturalWidth <= maxWidth) return baseScale
        return (baseScale * (maxWidth / naturalWidth)).coerceIn(minScale, baseScale)
    }

    // Startup splash
    const val INTRO_PRESENTER: Float = 0.62f
    const val INTRO_TITLE: Float = 0.86f
    const val INTRO_SKIP: Float = 0.48f

    // Title screen
    const val TITLE_EYEBROW: Float = 0.54f
    const val TITLE_HERO: Float = 1.00f
    const val TITLE_SUBTITLE: Float = 0.50f
    const val TITLE_QUOTE: Float = 0.48f
    const val TITLE_PRIMARY_BTN: Float = 0.72f
    const val TITLE_SECONDARY_BTN: Float = 0.60f
    const val TITLE_ABOUT_BTN: Float = 0.52f

    // Campaign select
    const val CAMPAIGN_HEADER: Float = 0.82f
    const val CAMPAIGN_CARD_ID: Float = 0.48f
    const val CAMPAIGN_CARD_STARS: Float = 0.46f
    const val CAMPAIGN_CARD_TITLE: Float = 0.46f
    const val CAMPAIGN_CARD_COMMANDER: Float = 0.46f
    const val CAMPAIGN_LESSON: Float = 0.48f
    const val CAMPAIGN_BACK_BTN: Float = 0.64f
    const val CAMPAIGN_LAUNCH_BTN: Float = 0.68f

    // Custom battle setup
    const val CUSTOM_HEADER: Float = 0.82f
    const val CUSTOM_ARROW: Float = 0.72f
    const val CUSTOM_SEED: Float = 0.56f
    const val CUSTOM_OPTION: Float = 0.52f
    const val CUSTOM_OPTION_LONG: Float = 0.50f
    const val CUSTOM_BACK_BTN: Float = 0.64f
    const val CUSTOM_LAUNCH_BTN: Float = 0.66f

    // Strategic HUD
    const val HUD_OVERVIEW_BTN: Float = 0.48f
    const val HUD_FLAGS: Float = 0.52f
    const val HUD_SPEED_BTN: Float = 0.48f
    const val HUD_PAUSE_BTN: Float = 0.50f
    const val HUD_SETTINGS_BTN: Float = 0.48f
    const val HUD_ROSTER_CHIP: Float = 0.48f
    const val HUD_SQUAD_INFO: Float = 0.44f
    const val HUD_STRAT_RAIL_BTN: Float = 0.56f
    const val HUD_STRAT_OVERVIEW_BTN: Float = 0.52f
    const val ENCOUNTER_TITLE: Float = 0.56f
    const val ENCOUNTER_BTN: Float = 0.52f

    // Tactical HUD
    const val TACTICAL_FF_BANNER: Float = 0.48f
    const val TACTICAL_FORMATION_LABEL: Float = 0.52f
    const val TACTICAL_STANCE_BTN: Float = 0.48f
    const val TACTICAL_HOLD_FIRE_BTN: Float = 0.48f
    const val TACTICAL_FORM_BTN: Float = 0.50f
    const val TACTICAL_RETREAT_BTN: Float = 0.50f

    // Pause / Victory / Defeat modals
    const val MODAL_TITLE: Float = 0.88f
    const val MODAL_SUBTITLE: Float = 0.54f
    const val MODAL_PRIMARY_BTN: Float = 0.64f
    const val MODAL_SECONDARY_BTN: Float = 0.58f
    const val END_TITLE: Float = 1.00f
    const val END_REASON: Float = 0.52f
    const val END_RATING: Float = 0.56f

    // Settings modal (rows 0.52-0.55 => 14.3-15.1 sp)
    const val SETTINGS_TITLE: Float = 0.86f
    const val SETTINGS_SECTION_HEADER: Float = 0.48f
    const val SETTINGS_ROW_LONG: Float = 0.53f
    const val SETTINGS_ROW_TOGGLE: Float = 0.55f
    const val SETTINGS_RESET_BTN: Float = 0.54f
    const val SETTINGS_DONE_BTN: Float = 0.58f

    // About modal
    const val ABOUT_APP_NAME: Float = 0.72f
    const val ABOUT_VERSION: Float = 0.50f
    const val ABOUT_TRUST: Float = 0.52f
    const val ABOUT_STUDIO: Float = 0.48f
    const val ABOUT_ACTION_BTN: Float = 0.53f
    const val ABOUT_CLOSE_BTN: Float = 0.58f

    // Reset confirm modal
    const val RESET_TITLE: Float = 0.72f
    const val RESET_BODY: Float = 0.50f
    const val RESET_CANCEL_BTN: Float = 0.52f
    const val RESET_CONFIRM_BTN: Float = 0.54f

    // Formation editor modal
    const val FORMATION_TITLE: Float = 0.64f
    const val FORMATION_COL_HEADER: Float = 0.48f
    const val FORMATION_SLOT: Float = 0.50f
    const val FORMATION_MARKER: Float = 0.54f
    const val FORMATION_HINT: Float = 0.46f
    const val FORMATION_APPLY_BTN: Float = 0.58f

    // Split squad modal
    const val SPLIT_TITLE: Float = 0.72f
    const val SPLIT_ROW_LABEL: Float = 0.50f
    const val SPLIT_STEPPER: Float = 0.68f
    const val SPLIT_COUNT: Float = 0.56f
    const val SPLIT_BTN: Float = 0.54f

    // Toast & in-world overlays
    const val TOAST_TEXT: Float = 0.48f
    const val MAP_SQUAD_COUNT: Float = 0.52f
    const val MAP_ETA_BADGE: Float = 0.54f
    const val BATTLE_TOP_BANNER: Float = 0.62f

    val allTokens: Map<String, Float> = linkedMapOf(
        "INTRO_PRESENTER" to INTRO_PRESENTER,
        "INTRO_TITLE" to INTRO_TITLE,
        "INTRO_SKIP" to INTRO_SKIP,
        "TITLE_EYEBROW" to TITLE_EYEBROW,
        "TITLE_HERO" to TITLE_HERO,
        "TITLE_SUBTITLE" to TITLE_SUBTITLE,
        "TITLE_QUOTE" to TITLE_QUOTE,
        "TITLE_PRIMARY_BTN" to TITLE_PRIMARY_BTN,
        "TITLE_SECONDARY_BTN" to TITLE_SECONDARY_BTN,
        "TITLE_ABOUT_BTN" to TITLE_ABOUT_BTN,
        "CAMPAIGN_HEADER" to CAMPAIGN_HEADER,
        "CAMPAIGN_CARD_ID" to CAMPAIGN_CARD_ID,
        "CAMPAIGN_CARD_STARS" to CAMPAIGN_CARD_STARS,
        "CAMPAIGN_CARD_TITLE" to CAMPAIGN_CARD_TITLE,
        "CAMPAIGN_CARD_COMMANDER" to CAMPAIGN_CARD_COMMANDER,
        "CAMPAIGN_LESSON" to CAMPAIGN_LESSON,
        "CAMPAIGN_BACK_BTN" to CAMPAIGN_BACK_BTN,
        "CAMPAIGN_LAUNCH_BTN" to CAMPAIGN_LAUNCH_BTN,
        "CUSTOM_HEADER" to CUSTOM_HEADER,
        "CUSTOM_ARROW" to CUSTOM_ARROW,
        "CUSTOM_SEED" to CUSTOM_SEED,
        "CUSTOM_OPTION" to CUSTOM_OPTION,
        "CUSTOM_OPTION_LONG" to CUSTOM_OPTION_LONG,
        "CUSTOM_BACK_BTN" to CUSTOM_BACK_BTN,
        "CUSTOM_LAUNCH_BTN" to CUSTOM_LAUNCH_BTN,
        "HUD_OVERVIEW_BTN" to HUD_OVERVIEW_BTN,
        "HUD_FLAGS" to HUD_FLAGS,
        "HUD_SPEED_BTN" to HUD_SPEED_BTN,
        "HUD_PAUSE_BTN" to HUD_PAUSE_BTN,
        "HUD_SETTINGS_BTN" to HUD_SETTINGS_BTN,
        "HUD_ROSTER_CHIP" to HUD_ROSTER_CHIP,
        "HUD_SQUAD_INFO" to HUD_SQUAD_INFO,
        "HUD_STRAT_RAIL_BTN" to HUD_STRAT_RAIL_BTN,
        "HUD_STRAT_OVERVIEW_BTN" to HUD_STRAT_OVERVIEW_BTN,
        "ENCOUNTER_TITLE" to ENCOUNTER_TITLE,
        "ENCOUNTER_BTN" to ENCOUNTER_BTN,
        "TACTICAL_FF_BANNER" to TACTICAL_FF_BANNER,
        "TACTICAL_FORMATION_LABEL" to TACTICAL_FORMATION_LABEL,
        "TACTICAL_STANCE_BTN" to TACTICAL_STANCE_BTN,
        "TACTICAL_HOLD_FIRE_BTN" to TACTICAL_HOLD_FIRE_BTN,
        "TACTICAL_FORM_BTN" to TACTICAL_FORM_BTN,
        "TACTICAL_RETREAT_BTN" to TACTICAL_RETREAT_BTN,
        "MODAL_TITLE" to MODAL_TITLE,
        "MODAL_SUBTITLE" to MODAL_SUBTITLE,
        "MODAL_PRIMARY_BTN" to MODAL_PRIMARY_BTN,
        "MODAL_SECONDARY_BTN" to MODAL_SECONDARY_BTN,
        "END_TITLE" to END_TITLE,
        "END_REASON" to END_REASON,
        "END_RATING" to END_RATING,
        "SETTINGS_TITLE" to SETTINGS_TITLE,
        "SETTINGS_SECTION_HEADER" to SETTINGS_SECTION_HEADER,
        "SETTINGS_ROW_LONG" to SETTINGS_ROW_LONG,
        "SETTINGS_ROW_TOGGLE" to SETTINGS_ROW_TOGGLE,
        "SETTINGS_RESET_BTN" to SETTINGS_RESET_BTN,
        "SETTINGS_DONE_BTN" to SETTINGS_DONE_BTN,
        "ABOUT_APP_NAME" to ABOUT_APP_NAME,
        "ABOUT_VERSION" to ABOUT_VERSION,
        "ABOUT_TRUST" to ABOUT_TRUST,
        "ABOUT_STUDIO" to ABOUT_STUDIO,
        "ABOUT_ACTION_BTN" to ABOUT_ACTION_BTN,
        "ABOUT_CLOSE_BTN" to ABOUT_CLOSE_BTN,
        "RESET_TITLE" to RESET_TITLE,
        "RESET_BODY" to RESET_BODY,
        "RESET_CANCEL_BTN" to RESET_CANCEL_BTN,
        "RESET_CONFIRM_BTN" to RESET_CONFIRM_BTN,
        "FORMATION_TITLE" to FORMATION_TITLE,
        "FORMATION_COL_HEADER" to FORMATION_COL_HEADER,
        "FORMATION_SLOT" to FORMATION_SLOT,
        "FORMATION_MARKER" to FORMATION_MARKER,
        "FORMATION_HINT" to FORMATION_HINT,
        "FORMATION_APPLY_BTN" to FORMATION_APPLY_BTN,
        "SPLIT_TITLE" to SPLIT_TITLE,
        "SPLIT_ROW_LABEL" to SPLIT_ROW_LABEL,
        "SPLIT_STEPPER" to SPLIT_STEPPER,
        "SPLIT_COUNT" to SPLIT_COUNT,
        "SPLIT_BTN" to SPLIT_BTN,
        "TOAST_TEXT" to TOAST_TEXT,
        "MAP_SQUAD_COUNT" to MAP_SQUAD_COUNT,
        "MAP_ETA_BADGE" to MAP_ETA_BADGE,
        "BATTLE_TOP_BANNER" to BATTLE_TOP_BANNER,
    )
}
