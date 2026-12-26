package com.happypuppy.bannerandblade.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.bannerandblade.render.BannerSprites
import com.happypuppy.bannerandblade.sim.ActiveModal
import com.happypuppy.bannerandblade.sim.AudioStyle
import com.happypuppy.bannerandblade.sim.BannerEngine
import com.happypuppy.bannerandblade.sim.BannerTypography
import com.happypuppy.bannerandblade.sim.CampaignCatalog
import com.happypuppy.bannerandblade.sim.ClassStance
import com.happypuppy.bannerandblade.sim.FormationId
import com.happypuppy.bannerandblade.sim.GamePhase
import com.happypuppy.bannerandblade.sim.Side
import com.happypuppy.bannerandblade.sim.SquadAndVisibilitySystem
import com.happypuppy.bannerandblade.sim.SquadState
import com.happypuppy.bannerandblade.sim.TerrainType

/**
 * HappyPuppyApps Option A HUD, Title, Campaign Select, Custom Battle Generator,
 * Formation Editor, Split Squad, Settings, About, and End-of-Battle modals.
 * All touch geometry is precomputed in BannerLayout and shared with BannerInputController.
 */
class BannerHudAndModals(
    private val sprites: BannerSprites,
    private val buildInfo: AppBuildInfo,
) {
    private val layout = GlyphLayout()
    private val tmpColor = Color()
    private val scratchPlayerSquads = ArrayList<SquadState>(8)
    private val scratchText = StringBuilder(64)

    var splitTransfer = SquadAndVisibilitySystem.SplitTransfer()

    fun render(
        dt: Float,
        engine: BannerEngine,
        splash: StartupSplashController,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        toastMsg: String?,
        toastWarn: Boolean,
    ) {

        when (engine.phase) {
            GamePhase.INTRO -> renderReady(engine, batch, shapes) // underlying backdrop during fade
            GamePhase.READY -> renderReady(engine, batch, shapes)
            GamePhase.CAMPAIGN_SELECT -> renderCampaignSelect(engine, batch, shapes)
            GamePhase.CUSTOM_BATTLE -> renderCustomBattle(engine, batch, shapes)
            GamePhase.STRATEGIC_MAP -> renderStrategicHud(engine, batch, shapes)
            GamePhase.TACTICAL_BATTLE -> renderTacticalHud(engine, batch, shapes)
            GamePhase.PAUSED -> {
                if (engine.phaseBeforePause == GamePhase.TACTICAL_BATTLE) {
                    renderTacticalHud(engine, batch, shapes)
                } else {
                    renderStrategicHud(engine, batch, shapes)
                }
                renderPauseModal(engine, batch, shapes)
            }
            GamePhase.VICTORY, GamePhase.DEFEAT -> renderEndModal(engine, batch, shapes)
        }

        when (engine.activeModal) {
            ActiveModal.NONE -> Unit
            ActiveModal.SETTINGS -> renderSettingsModal(engine, batch, shapes)
            ActiveModal.ABOUT -> renderAboutModal(engine, batch, shapes)
            ActiveModal.RESET_CONFIRM -> renderResetConfirmModal(engine, batch, shapes)
            ActiveModal.FORMATION_EDITOR -> renderFormationModal(engine, batch, shapes)
            ActiveModal.SPLIT_SQUAD -> renderSplitModal(engine, batch, shapes)
        }

        if (!toastMsg.isNullOrBlank()) {
            renderToast(engine, batch, shapes, toastMsg, toastWarn)
        }

        if (splash.isActive) {
            renderIntroOverlay(engine, splash, batch, shapes)
        }
    }

    private fun renderIntroOverlay(
        engine: BannerEngine,
        splash: StartupSplashController,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
    ) {
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = tmpColor.set(
            GameUiPalette.BG_CANVAS.r,
            GameUiPalette.BG_CANVAS.g,
            GameUiPalette.BG_CANVAS.b,
            splash.backdropAlpha,
        )
        shapes.rect(0f, 0f, w, h)

        val alpha = splash.contentAlpha
        val barW = 240f
        val barH = 8f
        val bx = (w - barW) * 0.5f
        val by = h * 0.20f
        shapes.color = tmpColor.set(GameUiPalette.SURFACE_ELEVATED.r, GameUiPalette.SURFACE_ELEVATED.g, GameUiPalette.SURFACE_ELEVATED.b, alpha)
        GameUiPrimitives.drawRoundedRectFilled(shapes, bx, by, barW, barH, 4f, shapes.color)
        shapes.color = tmpColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, alpha)
        GameUiPrimitives.drawRoundedRectFilled(shapes, bx, by, (barW * splash.progress).coerceAtLeast(8f), barH, 4f, shapes.color)
        shapes.end()

        batch.begin()
        val logo = sprites.happyPuppyLogo
        val logoH = 128f * splash.contentScale
        val logoW = logoH * (logo.width.toFloat() / logo.height.coerceAtLeast(1).toFloat())
        batch.color = tmpColor.set(1f, 1f, 1f, alpha)
        batch.draw(logo, (w - logoW) * 0.5f, h * 0.54f, logoW, logoH)

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "HAPPY PUPPY APPS PRESENTS",
            w * 0.5f,
            h * 0.45f,
            scale = BannerTypography.INTRO_PRESENTER,
            color = tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, alpha),
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "ART OF WAR: BANNER & BLADE",
            w * 0.5f,
            h * 0.34f,
            scale = (BannerTypography.INTRO_TITLE * splash.contentScale).coerceAtMost(BannerTypography.MAX_CRISP_SCALE),
            color = tmpColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, alpha),
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "TAP TO SKIP",
            w * 0.5f,
            h * 0.13f,
            scale = BannerTypography.INTRO_SKIP,
            color = tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, alpha * 0.8f),
        )
        batch.color = Color.WHITE
        batch.end()
    }

    private fun renderReady(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val w = lay.worldW
        val h = lay.worldH
        val bg = sprites.backdropFor(TerrainType.PLAINS)
        val scale = maxOf(w / bg.width.toFloat(), h / bg.height.toFloat())
        val dw = bg.width * scale
        val dh = bg.height * scale

        batch.begin()
        batch.color = tmpColor.set(0.82f, 0.84f, 0.92f, 1f)
        batch.draw(bg, (w - dw) * 0.5f, (h - dh) * 0.5f, dw, dh)
        batch.color = Color.WHITE
        batch.end()

        val card = lay.titleCard
        val cx = card.x
        val cy = card.y
        val cardW = card.w
        val cardH = card.h

        GameUiPrimitives.drawModalBackdropAndCard(shapes, w, h, card, GameUiPalette.ACCENT_WARN)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.titleCampaignBtn, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, lay.titleCustomBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.titleSettingsBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.titleAboutBtn, GameUiPalette.BORDER_SUBTLE)
        val titleSetGap = 8f
        val titleSetIconR = 9f
        val titleSetTextW = measureTextWidth("SETTINGS", BannerTypography.TITLE_SECONDARY_BTN)
        val titleSetTotalW = titleSetIconR * 2f + titleSetGap + titleSetTextW
        val titleSetIconCx = lay.titleSettingsBtn.centerX - titleSetTotalW * 0.5f + titleSetIconR
        val titleSetTextCx = titleSetIconCx + titleSetIconR + titleSetGap + titleSetTextW * 0.5f
        UiIcons.drawSettingsGearIcon(shapes, titleSetIconCx, lay.titleSettingsBtn.centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.72f)

        val titleAboutGap = 8f
        val titleAboutIconR = 8.5f
        val titleAboutTextW = measureTextWidth("ABOUT & CREDITS", BannerTypography.TITLE_ABOUT_BTN)
        val titleAboutTotalW = titleAboutIconR * 2f + titleAboutGap + titleAboutTextW
        val titleAboutIconCx = lay.titleAboutBtn.centerX - titleAboutTotalW * 0.5f + titleAboutIconR
        val titleAboutTextCx = titleAboutIconCx + titleAboutIconR + titleAboutGap + titleAboutTextW * 0.5f
        UiIcons.drawInfoIcon(shapes, titleAboutIconCx, lay.titleAboutBtn.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.BORDER_SUBTLE, 0.68f)
        shapes.end()

        batch.begin()
        val kTex = sprites.get("knight_blue_slash")
        val rTex = sprites.get("knight_red_slash")
        val kH = 60f
        val kW = kH * (kTex.width.toFloat() / kTex.height.coerceAtLeast(1).toFloat())
        val rH = 60f
        val rW = rH * (rTex.width.toFloat() / rTex.height.coerceAtLeast(1).toFloat())
        batch.draw(kTex, cx + 56f - kW * 0.5f, cy + cardH - 122f, kW, kH)
        batch.draw(rTex, cx + cardW - 56f - rW * 0.5f, cy + cardH - 122f, rW, rH, 0, 0, rTex.width, rTex.height, true, false)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ART OF WAR", card.centerX, cy + cardH - 32f, BannerTypography.TITLE_EYEBROW, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BANNER & BLADE", card.centerX, cy + cardH - 68f, BannerTypography.TITLE_HERO, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "16-BIT TACTICAL MANEUVER WARFARE", card.centerX, cy + cardH - 108f, BannerTypography.TITLE_SUBTITLE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "\"Know terrain, guard supply, strike as one.\"", card.centerX, cy + cardH - 140f, BannerTypography.TITLE_QUOTE, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CAMPAIGN (10 THEATERS)", lay.titleCampaignBtn.centerX, lay.titleCampaignBtn.centerY, BannerTypography.TITLE_PRIMARY_BTN, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CUSTOM BATTLE", lay.titleCustomBtn.centerX, lay.titleCustomBtn.centerY, BannerTypography.TITLE_SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", titleSetTextCx, lay.titleSettingsBtn.centerY, BannerTypography.TITLE_SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ABOUT & CREDITS", titleAboutTextCx, lay.titleAboutBtn.centerY, BannerTypography.TITLE_ABOUT_BTN, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderCampaignSelect(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val w = lay.worldW
        val h = lay.worldH
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.rect(0f, 0f, w, h)

        for (i in 0 until 10) {
            val rect = lay.campaignCardRects[i]
            val camp = CampaignCatalog.campaigns[i]
            val unlocked = camp.id <= engine.saveData.unlockedCampaignId
            val selected = camp.id == engine.selectedCampaignId

            val border = when {
                selected -> GameUiPalette.ACCENT_PRIMARY
                unlocked -> GameUiPalette.BORDER_SUBTLE
                else -> tmpColor.set(0.14f, 0.17f, 0.25f, 1f)
            }
            val fill = if (selected) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_CARD
            GameUiPrimitives.drawRoundedRectFilled(shapes, rect.x - 2f, rect.y - 2f, rect.w + 4f, rect.h + 4f, 12f, border)
            GameUiPrimitives.drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, 10f, fill)
        }

        GameUiPrimitives.drawButtonFilled(shapes, lay.campaignBackBtn, GameUiPalette.SURFACE_ELEVATED)
        val campBackGap = 8f
        val campBackIconR = 8f
        val campBackTextW = measureTextWidth("BACK", BannerTypography.CAMPAIGN_BACK_BTN)
        val campBackTotalW = campBackIconR * 2f + campBackGap + campBackTextW
        val campBackIconCx = lay.campaignBackBtn.centerX - campBackTotalW * 0.5f + campBackIconR
        val campBackTextCx = campBackIconCx + campBackIconR + campBackGap + campBackTextW * 0.5f
        UiIcons.drawBackArrowIcon(shapes, campBackIconCx, lay.campaignBackBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.72f)
        GameUiPrimitives.drawButtonFilled(shapes, lay.campaignLaunchBtn, GameUiPalette.ACCENT_PRIMARY)

        // Draw crisp vector stars on unlocked campaign cards and padlocks on locked cards
        for (i in 0 until 10) {
            val rect = lay.campaignCardRects[i]
            val camp = CampaignCatalog.campaigns[i]
            val topMetaY = rect.y + rect.h - 15f
            if (camp.id <= engine.saveData.unlockedCampaignId) {
                val stars = engine.saveData.campaignStars[camp.id] ?: 0
                val starStep = 14f
                val rightEdge = rect.x + rect.w - 13f
                for (s in 0 until 3) {
                    val sx = rightEdge - (2 - s) * starStep
                    val earned = s < stars
                    UiIcons.drawStarIcon(
                        shapes,
                        sx,
                        topMetaY,
                        if (earned) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE,
                        0.48f,
                    )
                }
            } else {
                val cardFill = if (camp.id == engine.selectedCampaignId) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_CARD
                UiIcons.drawPadlockIcon(
                    shapes,
                    rect.x + rect.w - 16f,
                    topMetaY,
                    GameUiPalette.TEXT_SECONDARY,
                    cardFill,
                    0.72f,
                )
            }
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SELECT CAMPAIGN THEATER", lay.usableCenterX, lay.campaignHeaderY, BannerTypography.CAMPAIGN_HEADER, GameUiPalette.ACCENT_PRIMARY)

        for (i in 0 until 10) {
            val rect = lay.campaignCardRects[i]
            val camp = CampaignCatalog.campaigns[i]
            val unlocked = camp.id <= engine.saveData.unlockedCampaignId
            val pTex = sprites.portraitFor(camp.commander)
            val portraitSize = 46f
            batch.color = if (unlocked) Color.WHITE else tmpColor.set(0.45f, 0.45f, 0.52f, 0.7f)
            batch.draw(pTex, rect.centerX - portraitSize * 0.5f, rect.y + 62f, portraitSize, portraitSize)
            batch.color = Color.WHITE

            val topMetaY = rect.y + rect.h - 15f
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "#${camp.id}", rect.x + 8f, topMetaY, BannerTypography.CAMPAIGN_CARD_ID, GameUiPalette.ACCENT_WARN)
            val cardTitle = camp.title.take(20)
            val titleScale = BannerTypography.fitScale(
                measureTextWidth(cardTitle, BannerTypography.CAMPAIGN_CARD_TITLE),
                rect.w - 8f,
                BannerTypography.CAMPAIGN_CARD_TITLE,
            )
            val cmdrScale = BannerTypography.fitScale(
                measureTextWidth(camp.commander.displayName, BannerTypography.CAMPAIGN_CARD_COMMANDER),
                rect.w - 8f,
                BannerTypography.CAMPAIGN_CARD_COMMANDER,
            )
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, cardTitle, rect.centerX, rect.y + 44f, titleScale, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, camp.commander.displayName, rect.centerX, rect.y + 18f, cmdrScale, GameUiPalette.TEXT_SECONDARY)
        }

        val active = CampaignCatalog.campaignById(engine.selectedCampaignId)
        val lessonText = "${active.title} (${active.biomeLabel}) - ${active.lesson}"
        val lessonScale = BannerTypography.fitScale(
            measureTextWidth(lessonText, BannerTypography.CAMPAIGN_LESSON),
            lay.usableW - 24f,
            BannerTypography.CAMPAIGN_LESSON,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            lessonText,
            lay.usableCenterX,
            lay.campaignLessonY,
            lessonScale,
            GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BACK", campBackTextCx, lay.campaignBackBtn.centerY, BannerTypography.CAMPAIGN_BACK_BTN, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MARCH TO WAR", lay.campaignLaunchBtn.centerX, lay.campaignLaunchBtn.centerY, BannerTypography.CAMPAIGN_LAUNCH_BTN, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderCustomBattle(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val cfg = engine.customConfig
        val card = lay.customCard

        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customSeedPrevBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customSeedNextBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawBackArrowIcon(shapes, lay.customSeedPrevBtn.centerX, lay.customSeedPrevBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.78f)
        UiIcons.drawForwardArrowIcon(shapes, lay.customSeedNextBtn.centerX, lay.customSeedNextBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.78f)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customBiomeBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customCommanderBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customSupplyBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customFortBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customWaterBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customMountainBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customFogBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customBackBtn, GameUiPalette.SURFACE_ELEVATED)
        val custBackGap = 8f
        val custBackIconR = 8f
        val custBackTextW = measureTextWidth("BACK", BannerTypography.CUSTOM_BACK_BTN)
        val custBackTotalW = custBackIconR * 2f + custBackGap + custBackTextW
        val custBackIconCx = lay.customBackBtn.centerX - custBackTotalW * 0.5f + custBackIconR
        val custBackTextCx = custBackIconCx + custBackIconR + custBackGap + custBackTextW * 0.5f
        UiIcons.drawBackArrowIcon(shapes, custBackIconCx, lay.customBackBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.72f)
        GameUiPrimitives.drawButtonFilled(shapes, lay.customLaunchBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        val seedCenterX = (lay.customSeedPrevBtn.x + lay.customSeedPrevBtn.w + lay.customSeedNextBtn.x) * 0.5f
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CUSTOM BATTLE GENERATOR", card.centerX, card.y + card.h - 34f, BannerTypography.CUSTOM_HEADER, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SEED: ${cfg.seed}", seedCenterX, lay.customSeedPrevBtn.centerY, BannerTypography.CUSTOM_SEED, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BIOME: ${cfg.biome.label}", lay.customBiomeBtn.centerX, lay.customBiomeBtn.centerY, BannerTypography.CUSTOM_OPTION)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FOE: ${cfg.commander.displayName}", lay.customCommanderBtn.centerX, lay.customCommanderBtn.centerY, BannerTypography.CUSTOM_OPTION)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SUPPLY: ${cfg.supplyLength.label}", lay.customSupplyBtn.centerX, lay.customSupplyBtn.centerY, BannerTypography.CUSTOM_OPTION)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FORT TRAIN: ${cfg.fortTrainingRate.label}", lay.customFortBtn.centerX, lay.customFortBtn.centerY, BannerTypography.CUSTOM_OPTION)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "WATER DANGER: ${cfg.waterDanger.label}", lay.customWaterBtn.centerX, lay.customWaterBtn.centerY, BannerTypography.CUSTOM_OPTION)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MOUNTAIN DANGER: ${cfg.mountainDanger.label}", lay.customMountainBtn.centerX, lay.customMountainBtn.centerY, BannerTypography.CUSTOM_OPTION_LONG)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FOG OF WAR: ${if (cfg.fogOfWar) "ON" else "OFF"}", lay.customFogBtn.centerX, lay.customFogBtn.centerY, BannerTypography.CUSTOM_OPTION)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BACK", custBackTextCx, lay.customBackBtn.centerY, BannerTypography.CUSTOM_BACK_BTN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "START SKIRMISH", lay.customLaunchBtn.centerX, lay.customLaunchBtn.centerY, BannerTypography.CUSTOM_LAUNCH_BTN, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderStrategicHud(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val top = lay.topHudRect
        val bot = lay.bottomRailRect

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(top.x, top.y, top.w, top.h)
        shapes.rect(bot.x, bot.y, bot.w, bot.h)

        val overviewBg = if (engine.overviewOpen) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val overviewFg = if (engine.overviewOpen) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        GameUiPrimitives.drawButtonFilled(shapes, lay.overviewBtn, overviewBg)
        UiIcons.drawMapIcon(shapes, lay.overviewBtn.centerX, lay.overviewBtn.centerY, overviewFg, overviewBg, 1.12f)

        GameUiPrimitives.drawButtonFilled(shapes, lay.pauseBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.settingsBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawPauseIcon(shapes, lay.pauseBtn.centerX, lay.pauseBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.96f)
        UiIcons.drawSettingsGearIcon(shapes, lay.settingsBtn.centerX, lay.settingsBtn.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.88f)

        val speedActive0 = kotlin.math.abs(engine.timeScale - SPEEDS[0]) < 0.05f
        val speedActive1 = kotlin.math.abs(engine.timeScale - SPEEDS[1]) < 0.05f
        val speedActive2 = kotlin.math.abs(engine.timeScale - SPEEDS[2]) < 0.05f
        val speedActive3 = kotlin.math.abs(engine.timeScale - SPEEDS[3]) < 0.05f

        for (i in 0 until 4) {
            val active = when (i) {
                0 -> speedActive0
                1 -> speedActive1
                2 -> speedActive2
                else -> speedActive3
            }
            val btn = lay.speedButtons[i]
            val fg = if (active) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
            GameUiPrimitives.drawButtonFilled(
                shapes,
                btn,
                if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                8f,
            )
            when (i) {
                0 -> UiIcons.drawPauseIcon(shapes, btn.centerX, btn.centerY, fg, 0.86f)
                1 -> UiIcons.drawPlayIcon(shapes, btn.centerX, btn.centerY + 9f, fg, 0.62f)
                2 -> UiIcons.drawPlayIcon(shapes, btn.centerX, btn.centerY, fg, 0.94f)
                else -> UiIcons.drawFastForwardIcon(shapes, btn.centerX, btn.centerY, fg, 0.94f)
            }
        }

        // Squad roster chips (zero-alloc scratch list)
        scratchPlayerSquads.clear()
        val allSquads = engine.squads
        for (i in allSquads.indices) {
            val sq = allSquads[i]
            if (sq.side == Side.PLAYER && sq.totalSoldiers > 0) {
                scratchPlayerSquads.add(sq)
                if (scratchPlayerSquads.size >= lay.rosterChips.size) break
            }
        }
        val chipCount = scratchPlayerSquads.size
        for (i in 0 until chipCount) {
            val sq = scratchPlayerSquads[i]
            val chip = lay.rosterChips[i]
            val selected = sq.id == engine.selectedSquadId
            val chipColor = when {
                sq.isRationing -> GameUiPalette.ACCENT_DANGER
                sq.condition < 30f -> GameUiPalette.ACCENT_WARN
                selected -> GameUiPalette.ACCENT_PRIMARY
                else -> GameUiPalette.SURFACE_ELEVATED
            }
            GameUiPrimitives.drawButtonFilled(shapes, chip, chipColor, 8f)
        }

        // Bottom rail buttons (Tier 2: crisp leading icon + concise label)
        val railIconR = 9.0f
        val railGap = 7.0f
        val railIconScale = 0.86f
        val stratOverviewLabel = if (engine.overviewOpen) "MAP" else "OVERVIEW"

        val splitTextScale = fitIconButtonLabelScale("SPLIT", lay.stratSplitBtn.w, railIconR, railGap, BannerTypography.HUD_STRAT_RAIL_BTN)
        val splitTextW = measureTextWidth("SPLIT", splitTextScale)
        val splitIconCx = lay.stratSplitBtn.centerX - (railIconR * 2f + railGap + splitTextW) * 0.5f + railIconR
        val splitTextCx = splitIconCx + railIconR + railGap + splitTextW * 0.5f

        val joinTextScale = fitIconButtonLabelScale("JOIN", lay.stratJoinBtn.w, railIconR, railGap, BannerTypography.HUD_STRAT_RAIL_BTN)
        val joinTextW = measureTextWidth("JOIN", joinTextScale)
        val joinIconCx = lay.stratJoinBtn.centerX - (railIconR * 2f + railGap + joinTextW) * 0.5f + railIconR
        val joinTextCx = joinIconCx + railIconR + railGap + joinTextW * 0.5f

        val formTextScale = fitIconButtonLabelScale("FORM", lay.stratFormationBtn.w, railIconR, railGap, BannerTypography.HUD_STRAT_RAIL_BTN)
        val formTextW = measureTextWidth("FORM", formTextScale)
        val formIconCx = lay.stratFormationBtn.centerX - (railIconR * 2f + railGap + formTextW) * 0.5f + railIconR
        val formTextCx = formIconCx + railIconR + railGap + formTextW * 0.5f

        val haltTextScale = fitIconButtonLabelScale("HALT", lay.stratHaltBtn.w, railIconR, railGap, BannerTypography.HUD_STRAT_RAIL_BTN)
        val haltTextW = measureTextWidth("HALT", haltTextScale)
        val haltIconCx = lay.stratHaltBtn.centerX - (railIconR * 2f + railGap + haltTextW) * 0.5f + railIconR
        val haltTextCx = haltIconCx + railIconR + railGap + haltTextW * 0.5f

        val overTextScale = fitIconButtonLabelScale(stratOverviewLabel, lay.stratOverviewBtn.w, railIconR, railGap, BannerTypography.HUD_STRAT_OVERVIEW_BTN)
        val overTextW = measureTextWidth(stratOverviewLabel, overTextScale)
        val overIconCx = lay.stratOverviewBtn.centerX - (railIconR * 2f + railGap + overTextW) * 0.5f + railIconR
        val overTextCx = overIconCx + railIconR + railGap + overTextW * 0.5f

        GameUiPrimitives.drawButtonFilled(shapes, lay.stratSplitBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawSplitArrowsIcon(shapes, splitIconCx, lay.stratSplitBtn.centerY, GameUiPalette.ACCENT_PRIMARY, railIconScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.stratJoinBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawJoinArrowsIcon(shapes, joinIconCx, lay.stratJoinBtn.centerY, GameUiPalette.ACCENT_SUCCESS, railIconScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.stratFormationBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawFormationGridIcon(shapes, formIconCx, lay.stratFormationBtn.centerY, GameUiPalette.ACCENT_PRIMARY, railIconScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.stratHaltBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawStopIcon(shapes, haltIconCx, lay.stratHaltBtn.centerY, GameUiPalette.ACCENT_WARN, railIconScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.stratOverviewBtn, overviewBg)
        UiIcons.drawMapIcon(shapes, overIconCx, lay.stratOverviewBtn.centerY, overviewFg, overviewBg, railIconScale)

        // Encounter alert banner (Tier 2: icon + action label)
        val encIconR = 8.0f
        val encGap = 6.0f
        val encIconScale = 0.78f
        var encCmdTextCx = lay.encounterCommandBtn.centerX
        var encCmdScale = BannerTypography.ENCOUNTER_BTN
        var encAutoTextCx = lay.encounterAutoBtn.centerX
        var encAutoScale = BannerTypography.ENCOUNTER_BTN
        var encRetTextCx = lay.encounterRetreatBtn.centerX
        var encRetScale = BannerTypography.ENCOUNTER_BTN
        if (engine.activeEncounter != null) {
            val encCard = lay.encounterCard
            GameUiPrimitives.drawRoundedRectFilled(shapes, encCard.x - 2f, encCard.y - 2f, encCard.w + 4f, encCard.h + 4f, 14f, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawRoundedRectFilled(shapes, encCard.x, encCard.y, encCard.w, encCard.h, 12f, GameUiPalette.SURFACE_CARD)

            encCmdScale = fitIconButtonLabelScale("COMMAND", lay.encounterCommandBtn.w, encIconR, encGap, BannerTypography.ENCOUNTER_BTN)
            val cmdW = measureTextWidth("COMMAND", encCmdScale)
            val cmdIconCx = lay.encounterCommandBtn.centerX - (encIconR * 2f + encGap + cmdW) * 0.5f + encIconR
            encCmdTextCx = cmdIconCx + encIconR + encGap + cmdW * 0.5f

            encAutoScale = fitIconButtonLabelScale("AUTO", lay.encounterAutoBtn.w, encIconR, encGap, BannerTypography.ENCOUNTER_BTN)
            val autoW = measureTextWidth("AUTO", encAutoScale)
            val autoIconCx = lay.encounterAutoBtn.centerX - (encIconR * 2f + encGap + autoW) * 0.5f + encIconR
            encAutoTextCx = autoIconCx + encIconR + encGap + autoW * 0.5f

            encRetScale = fitIconButtonLabelScale("RETREAT", lay.encounterRetreatBtn.w, encIconR, encGap, BannerTypography.ENCOUNTER_BTN)
            val retW = measureTextWidth("RETREAT", encRetScale)
            val retIconCx = lay.encounterRetreatBtn.centerX - (encIconR * 2f + encGap + retW) * 0.5f + encIconR
            encRetTextCx = retIconCx + encIconR + encGap + retW * 0.5f

            GameUiPrimitives.drawButtonFilled(shapes, lay.encounterCommandBtn, GameUiPalette.ACCENT_PRIMARY)
            UiIcons.drawCrossedSwordsIcon(shapes, cmdIconCx, lay.encounterCommandBtn.centerY, GameUiPalette.BG_CANVAS, encIconScale)

            GameUiPrimitives.drawButtonFilled(shapes, lay.encounterAutoBtn, GameUiPalette.SURFACE_ELEVATED)
            UiIcons.drawAutoBoltIcon(shapes, autoIconCx, lay.encounterAutoBtn.centerY, GameUiPalette.ACCENT_WARN, encIconScale)

            GameUiPrimitives.drawButtonFilled(shapes, lay.encounterRetreatBtn, GameUiPalette.ACCENT_DANGER)
            UiIcons.drawRetreatIcon(shapes, retIconCx, lay.encounterRetreatBtn.centerY, GameUiPalette.BG_CANVAS, encIconScale)
        }
        shapes.end()

        batch.begin()
        val pFlags = engine.map.countFlags(Side.PLAYER)
        val eFlags = engine.map.countFlags(Side.ENEMY)
        val flagsX = lay.overviewBtn.x + lay.overviewBtn.w + 14f
        scratchText.setLength(0)
        scratchText.append("FLAGS ")
        scratchText.append(pFlags)
        scratchText.append('-')
        scratchText.append(eFlags)
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout,
            scratchText,
            flagsX,
            top.centerY, BannerTypography.HUD_FLAGS, GameUiPalette.ACCENT_WARN,
        )
        val flagsEndX = flagsX + layout.width

        // Half-speed button carries a crisp micro-badge underneath the play glyph
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            ".5x", lay.speedButtons[1].centerX, lay.speedButtons[1].centerY - 12f,
            0.40f, if (speedActive1) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
        )

        for (i in 0 until chipCount) {
            val sq = scratchPlayerSquads[i]
            val chip = lay.rosterChips[i]
            val selected = sq.id == engine.selectedSquadId
            val darkTxt = selected || sq.isRationing || sq.condition < 30f
            scratchText.setLength(0)
            scratchText.append('S')
            scratchText.append(i + 1)
            scratchText.append(':')
            scratchText.append(sq.totalSoldiers)
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                scratchText,
                chip.centerX, chip.centerY, BannerTypography.HUD_ROSTER_CHIP,
                if (darkTxt) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
            )
        }

        val sel = engine.selectedSquad()
        scratchText.setLength(0)
        if (sel != null) {
            scratchText.append(sel.name)
            scratchText.append(": K").append(sel.knights)
            scratchText.append(" B").append(sel.barbarians)
            scratchText.append(" A").append(sel.archers)
            scratchText.append(" S").append(sel.spies)
            scratchText.append(" F").append(sel.food.toInt())
            scratchText.append(" C").append(sel.condition.toInt())
        } else {
            scratchText.append("Tap a squad and drag to march")
        }
        val spanLeft = flagsEndX + 10f
        val spanRight = lay.speedButtons[0].x - 10f
        val availSelW = (spanRight - spanLeft).coerceAtLeast(40f)
        val naturalSelW = measureTextWidth(scratchText, BannerTypography.HUD_SQUAD_INFO)
        val selScale = BannerTypography.fitScale(naturalSelW, availSelW, BannerTypography.HUD_SQUAD_INFO)
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            scratchText,
            (spanLeft + spanRight) * 0.5f,
            top.centerY,
            selScale,
            GameUiPalette.TEXT_PRIMARY,
        )

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SPLIT", splitTextCx, lay.stratSplitBtn.centerY, splitTextScale)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "JOIN", joinTextCx, lay.stratJoinBtn.centerY, joinTextScale)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FORM", formTextCx, lay.stratFormationBtn.centerY, formTextScale)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HALT", haltTextCx, lay.stratHaltBtn.centerY, haltTextScale)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, stratOverviewLabel, overTextCx, lay.stratOverviewBtn.centerY, overTextScale, overviewFg)

        engine.activeEncounter?.let { enc ->
            scratchText.setLength(0)
            scratchText.append("ENCOUNTER ON ")
            val lbl = enc.terrain.label
            for (i in lbl.indices) {
                val c = lbl[i]
                scratchText.append(if (c in 'a'..'z') (c.code - 32).toChar() else c)
            }
            scratchText.append('!')
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                scratchText,
                lay.encounterAutoBtn.centerX,
                lay.encounterAutoBtn.y + lay.encounterAutoBtn.h + 18f,
                BannerTypography.ENCOUNTER_TITLE,
                GameUiPalette.ACCENT_WARN,
            )
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "COMMAND", encCmdTextCx, lay.encounterCommandBtn.centerY, encCmdScale, GameUiPalette.BG_CANVAS)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "AUTO", encAutoTextCx, lay.encounterAutoBtn.centerY, encAutoScale)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RETREAT", encRetTextCx, lay.encounterRetreatBtn.centerY, encRetScale, GameUiPalette.BG_CANVAS)
        }
        batch.end()
    }

    private fun renderTacticalHud(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val top = lay.topHudRect
        val bot = lay.bottomRailRect
        val battle = engine.activeBattle

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(top.x, top.y, top.w, top.h)
        shapes.rect(bot.x, bot.y, bot.w, bot.h)

        GameUiPrimitives.drawButtonFilled(shapes, lay.pauseBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.settingsBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawPauseIcon(shapes, lay.pauseBtn.centerX, lay.pauseBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.96f)
        UiIcons.drawSettingsGearIcon(shapes, lay.settingsBtn.centerX, lay.settingsBtn.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.88f)

        val orders = battle?.playerOrders
        val kAdv = orders?.knightsStance == ClassStance.ADVANCE
        val bAdv = orders?.barbariansStance == ClassStance.ADVANCE
        val aVol = orders?.archersStance == ClassStance.VOLLEY

        val kAdvBg = if (kAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val kAdvFg = if (kAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val kHldBg = if (!kAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val kHldFg = if (!kAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val bAdvBg = if (bAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val bAdvFg = if (bAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val bHldBg = if (!bAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
        val bHldFg = if (!bAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val aVolBg = if (aVol) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED
        val aVolFg = if (aVol) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        val aHldBg = if (!aVol) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.SURFACE_ELEVATED
        val aHldFg = if (!aVol) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY

        // Tactical bottom stance deck (Tier 1 icon-only dual & single vector glyphs)
        val dualOffset = 17.5f
        val dualScale = 0.94f

        GameUiPrimitives.drawButtonFilled(shapes, lay.knightAdvanceBtn, kAdvBg)
        UiIcons.drawCrossedSwordsIcon(shapes, lay.knightAdvanceBtn.centerX - dualOffset, lay.knightAdvanceBtn.centerY, kAdvFg, dualScale)
        UiIcons.drawForwardArrowIcon(shapes, lay.knightAdvanceBtn.centerX + dualOffset, lay.knightAdvanceBtn.centerY, kAdvFg, dualScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.knightHoldBtn, kHldBg)
        UiIcons.drawCrossedSwordsIcon(shapes, lay.knightHoldBtn.centerX - dualOffset, lay.knightHoldBtn.centerY, kHldFg, dualScale)
        UiIcons.drawShieldIcon(shapes, lay.knightHoldBtn.centerX + dualOffset, lay.knightHoldBtn.centerY, kHldFg, kHldBg, dualScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.barbAdvanceBtn, bAdvBg)
        UiIcons.drawAxeIcon(shapes, lay.barbAdvanceBtn.centerX - dualOffset, lay.barbAdvanceBtn.centerY, bAdvFg, dualScale)
        UiIcons.drawForwardArrowIcon(shapes, lay.barbAdvanceBtn.centerX + dualOffset, lay.barbAdvanceBtn.centerY, bAdvFg, dualScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.barbHoldBtn, bHldBg)
        UiIcons.drawAxeIcon(shapes, lay.barbHoldBtn.centerX - dualOffset, lay.barbHoldBtn.centerY, bHldFg, dualScale)
        UiIcons.drawShieldIcon(shapes, lay.barbHoldBtn.centerX + dualOffset, lay.barbHoldBtn.centerY, bHldFg, bHldBg, dualScale)

        GameUiPrimitives.drawButtonFilled(shapes, lay.archerVolleyBtn, aVolBg)
        UiIcons.drawBowIcon(shapes, lay.archerVolleyBtn.centerX, lay.archerVolleyBtn.centerY, aVolFg, 1.16f, holdFire = false)

        GameUiPrimitives.drawButtonFilled(shapes, lay.archerHoldFireBtn, aHldBg)
        UiIcons.drawBowIcon(shapes, lay.archerHoldFireBtn.centerX, lay.archerHoldFireBtn.centerY, aHldFg, 1.16f, holdFire = true, bgCutout = aHldBg)

        GameUiPrimitives.drawButtonFilled(shapes, lay.tacticalFormationBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawFormationGridIcon(shapes, lay.tacticalFormationBtn.centerX, lay.tacticalFormationBtn.centerY, GameUiPalette.TEXT_PRIMARY, 1.12f)

        GameUiPrimitives.drawButtonFilled(shapes, lay.tacticalRetreatAllBtn, GameUiPalette.ACCENT_DANGER)
        UiIcons.drawRetreatIcon(shapes, lay.tacticalRetreatAllBtn.centerX - 16f, lay.tacticalRetreatAllBtn.centerY, GameUiPalette.BG_CANVAS, 0.96f)
        UiIcons.drawFlagIcon(shapes, lay.tacticalRetreatAllBtn.centerX + 16f, lay.tacticalRetreatAllBtn.centerY, GameUiPalette.BG_CANVAS, 0.96f)

        if (battle?.friendlyFireRiskActive == true) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, lay.usableLeft + 18f, top.y + 12f, 360f, 36f, 8f, GameUiPalette.ACCENT_DANGER)
        }
        shapes.end()

        batch.begin()
        if (battle?.friendlyFireRiskActive == true) {
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "FRIENDLY FIRE RISK! HOLD FIRE", lay.usableLeft + 28f, top.centerY, BannerTypography.TACTICAL_FF_BANNER, GameUiPalette.BG_CANVAS)
        } else if (battle != null) {
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, battle.playerFormation.label, lay.usableLeft + 18f, top.centerY, BannerTypography.TACTICAL_FORMATION_LABEL, GameUiPalette.ACCENT_PRIMARY)
        }
        batch.end()
    }

    private fun renderPauseModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val card = lay.modalCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.pausePrimaryBtn, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, lay.pauseSecondaryBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.pauseTertiaryBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.pauseQuaternaryBtn, GameUiPalette.SURFACE_ELEVATED)
        val pGap = 10f
        val pIconR = 9f
        val restartW = measureTextWidth("RESTART THEATER", BannerTypography.MODAL_SECONDARY_BTN)
        val restartIconCx = lay.pauseSecondaryBtn.centerX - (pIconR * 2f + pGap + restartW) * 0.5f + pIconR
        val restartTextCx = restartIconCx + pIconR + pGap + restartW * 0.5f
        UiIcons.drawRestartIcon(shapes, restartIconCx, lay.pauseSecondaryBtn.centerY, GameUiPalette.ACCENT_WARN, 0.78f)

        val setW = measureTextWidth("SETTINGS", BannerTypography.MODAL_SECONDARY_BTN)
        val setIconCx = lay.pauseTertiaryBtn.centerX - (pIconR * 2f + pGap + setW) * 0.5f + pIconR
        val setTextCx = setIconCx + pIconR + pGap + setW * 0.5f
        UiIcons.drawSettingsGearIcon(shapes, setIconCx, lay.pauseTertiaryBtn.centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.74f)

        val menuW = measureTextWidth("MAIN MENU", BannerTypography.MODAL_SECONDARY_BTN)
        val menuIconCx = lay.pauseQuaternaryBtn.centerX - (pIconR * 2f + pGap + menuW) * 0.5f + pIconR
        val menuTextCx = menuIconCx + pIconR + pGap + menuW * 0.5f
        UiIcons.drawHomeIcon(shapes, menuIconCx, lay.pauseQuaternaryBtn.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.74f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "COMMAND PAUSED", card.centerX, card.y + card.h - 46f, BannerTypography.MODAL_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, engine.currentCampaign.title, card.centerX, card.y + card.h - 86f, BannerTypography.MODAL_SUBTITLE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME CAMPAIGN", lay.pausePrimaryBtn.centerX, lay.pausePrimaryBtn.centerY, BannerTypography.MODAL_PRIMARY_BTN, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESTART THEATER", restartTextCx, lay.pauseSecondaryBtn.centerY, BannerTypography.MODAL_SECONDARY_BTN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", setTextCx, lay.pauseTertiaryBtn.centerY, BannerTypography.MODAL_SECONDARY_BTN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", menuTextCx, lay.pauseQuaternaryBtn.centerY, BannerTypography.MODAL_SECONDARY_BTN)
        batch.end()
    }

    private fun renderEndModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val win = engine.phase == GamePhase.VICTORY
        val card = lay.modalCard
        val accent = if (win) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER
        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, accent)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.endPrimaryBtn, accent)
        GameUiPrimitives.drawButtonFilled(shapes, lay.endSecondaryBtn, GameUiPalette.SURFACE_ELEVATED)
        if (win) {
            val starY = card.y + card.h - 210f
            val starStep = 28f
            val startX = card.centerX - starStep
            for (s in 0 until 3) {
                UiIcons.drawStarIcon(
                    shapes,
                    startX + s * starStep,
                    starY,
                    if (s < engine.lastEarnedStars) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE,
                    0.86f,
                )
            }
        }
        shapes.end()

        batch.begin()
        val pTex = sprites.portraitFor(engine.currentCampaign.commander)
        batch.draw(pTex, card.centerX - 32f, card.y + card.h - 148f, 64f, 64f)

        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            if (win) "VICTORY!" else "DEFEAT",
            card.centerX, card.y + card.h - 46f, BannerTypography.END_TITLE, accent,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, engine.victoryReason, card.centerX, card.y + card.h - 178f, BannerTypography.END_REASON, GameUiPalette.TEXT_PRIMARY)
        if (win) {
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                "${engine.lastEarnedStars}/3 STARS",
                card.centerX, card.y + card.h - 234f, BannerTypography.END_RATING, GameUiPalette.ACCENT_WARN,
            )
        }
        val primaryLabel = if (win && engine.currentCampaign.id < 10) "NEXT CAMPAIGN" else "PLAY AGAIN"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, primaryLabel, lay.endPrimaryBtn.centerX, lay.endPrimaryBtn.centerY, BannerTypography.MODAL_PRIMARY_BTN, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CAMPAIGN SELECT", lay.endSecondaryBtn.centerX, lay.endSecondaryBtn.centerY, BannerTypography.MODAL_SECONDARY_BTN)
        batch.end()
    }

    private fun renderSettingsModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val card = lay.settingsCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        val s = engine.settings

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setModalCloseXBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawCloseIcon(shapes, lay.setModalCloseXBtn.centerX, lay.setModalCloseXBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.85f)

        GameUiPrimitives.drawButtonFilled(shapes, lay.setAudioStyleBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setMusicBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setSfxBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setHapticsBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setRulesetBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setAutoPauseBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setReducedMotionBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setAboutBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setResetBtn, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawButtonFilled(shapes, lay.setCloseBtn, GameUiPalette.ACCENT_PRIMARY)

        // Leading icons + pill toggle switches on settings rows
        val styleColor = if (s.audioStyle != AudioStyle.OFF) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        UiIcons.drawMusicIcon(shapes, lay.setAudioStyleBtn.x + 24f, lay.setAudioStyleBtn.centerY, styleColor, s.audioStyle == AudioStyle.OFF, 0.85f)

        val musicColor = if (s.musicEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        UiIcons.drawMusicIcon(shapes, lay.setMusicBtn.x + 24f, lay.setMusicBtn.centerY, musicColor, !s.musicEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, lay.setMusicBtn.x + lay.setMusicBtn.w - 14f, lay.setMusicBtn.centerY, s.musicEnabled)

        val sfxColor = if (s.sfxEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        UiIcons.drawSpeakerIcon(shapes, lay.setSfxBtn.x + 24f, lay.setSfxBtn.centerY, sfxColor, !s.sfxEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, lay.setSfxBtn.x + lay.setSfxBtn.w - 14f, lay.setSfxBtn.centerY, s.sfxEnabled)

        val hapColor = if (s.hapticsEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        UiIcons.drawHapticsIcon(shapes, lay.setHapticsBtn.x + 24f, lay.setHapticsBtn.centerY, hapColor, GameUiPalette.SURFACE_ELEVATED, !s.hapticsEnabled, 0.85f)
        UiIcons.drawToggleSwitch(shapes, lay.setHapticsBtn.x + lay.setHapticsBtn.w - 14f, lay.setHapticsBtn.centerY, s.hapticsEnabled)

        UiIcons.drawScrollIcon(shapes, lay.setRulesetBtn.x + 24f, lay.setRulesetBtn.centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.85f)

        val apColor = if (s.autoPauseOnEncounter) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        UiIcons.drawAutoPauseIcon(shapes, lay.setAutoPauseBtn.x + 24f, lay.setAutoPauseBtn.centerY, apColor, GameUiPalette.SURFACE_ELEVATED, s.autoPauseOnEncounter, 0.85f)
        UiIcons.drawToggleSwitch(shapes, lay.setAutoPauseBtn.x + lay.setAutoPauseBtn.w - 14f, lay.setAutoPauseBtn.centerY, s.autoPauseOnEncounter)

        val rmOn = engine.effectiveReducedMotion
        val rmColor = if (rmOn) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        UiIcons.drawMotionIcon(shapes, lay.setReducedMotionBtn.x + 24f, lay.setReducedMotionBtn.centerY, rmColor, rmOn, 0.85f)
        UiIcons.drawToggleSwitch(shapes, lay.setReducedMotionBtn.x + lay.setReducedMotionBtn.w - 14f, lay.setReducedMotionBtn.centerY, rmOn)

        UiIcons.drawInfoIcon(shapes, lay.setAboutBtn.x + 24f, lay.setAboutBtn.centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.82f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", card.centerX, lay.settingsTitleY, BannerTypography.SETTINGS_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AUDIO & FEEDBACK", lay.setAudioStyleBtn.x, lay.settingsSectionHeaderY, BannerTypography.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "GAMEPLAY & ACCESSIBILITY", lay.setRulesetBtn.x, lay.settingsSectionHeaderY, BannerTypography.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY)

        val styleLabel = "STYLE: ${s.audioStyle.displayName}"
        val styleMaxW = (lay.setAudioStyleBtn.w - 48f - 10f).coerceAtLeast(80f)
        val styleScale = BannerTypography.fitScale(measureTextWidth(styleLabel, BannerTypography.SETTINGS_ROW_LONG), styleMaxW, BannerTypography.SETTINGS_ROW_LONG)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, styleLabel, lay.setAudioStyleBtn.x + 48f, lay.setAudioStyleBtn.centerY, styleScale)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "MUSIC", lay.setMusicBtn.x + 48f, lay.setMusicBtn.centerY, BannerTypography.SETTINGS_ROW_TOGGLE)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SFX", lay.setSfxBtn.x + 48f, lay.setSfxBtn.centerY, BannerTypography.SETTINGS_ROW_TOGGLE)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "HAPTICS", lay.setHapticsBtn.x + 48f, lay.setHapticsBtn.centerY, BannerTypography.SETTINGS_ROW_TOGGLE)

        val rulesLabel = "RULES: ${s.ruleset.displayName}"
        val rulesMaxW = (lay.setRulesetBtn.w - 48f - 10f).coerceAtLeast(80f)
        val rulesScale = BannerTypography.fitScale(measureTextWidth(rulesLabel, BannerTypography.SETTINGS_ROW_LONG), rulesMaxW, BannerTypography.SETTINGS_ROW_LONG)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, rulesLabel, lay.setRulesetBtn.x + 48f, lay.setRulesetBtn.centerY, rulesScale)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AUTO-PAUSE", lay.setAutoPauseBtn.x + 48f, lay.setAutoPauseBtn.centerY, BannerTypography.SETTINGS_ROW_LONG)
        val rmLabel = if (engine.systemReducedMotion) "REDUCED MOTION (SYS)" else "REDUCED MOTION"
        val rmMaxW = (lay.setReducedMotionBtn.w - 48f - 68f).coerceAtLeast(80f)
        val rmScale = BannerTypography.fitScale(measureTextWidth(rmLabel, BannerTypography.SETTINGS_ROW_LONG), rmMaxW, BannerTypography.SETTINGS_ROW_LONG)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, rmLabel, lay.setReducedMotionBtn.x + 48f, lay.setReducedMotionBtn.centerY, rmScale)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "ABOUT ART OF WAR", lay.setAboutBtn.x + 48f, lay.setAboutBtn.centerY, BannerTypography.SETTINGS_ROW_LONG)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET SAVE", lay.setResetBtn.centerX, lay.setResetBtn.centerY, BannerTypography.SETTINGS_RESET_BTN, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", lay.setCloseBtn.centerX, lay.setCloseBtn.centerY, BannerTypography.SETTINGS_DONE_BTN, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderAboutModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val card = lay.aboutCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.aboutModalCloseXBtn, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawCloseIcon(shapes, lay.aboutModalCloseXBtn.centerX, lay.aboutModalCloseXBtn.centerY, GameUiPalette.TEXT_PRIMARY, 0.85f)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            lay.aboutTrustPill.x,
            lay.aboutTrustPill.y,
            lay.aboutTrustPill.w,
            lay.aboutTrustPill.h,
            lay.aboutTrustPill.h * 0.5f,
            GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawButtonFilled(shapes, lay.aboutPrivacyBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.aboutRateBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.aboutCloseBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        val logo = sprites.happyPuppyLogo
        val lh = 70f
        val lw = lh * (logo.width.toFloat() / logo.height.coerceAtLeast(1).toFloat())
        batch.draw(logo, card.centerX - lw * 0.5f, lay.aboutLogoBottomY, lw, lh)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ART OF WAR: BANNER & BLADE", card.centerX, lay.aboutAppNameY, BannerTypography.ABOUT_APP_NAME, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            "v${buildInfo.versionName} (${buildInfo.versionCode}) | MIT License",
            card.centerX, lay.aboutVersionY, BannerTypography.ABOUT_VERSION, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", lay.aboutTrustPill.centerX, lay.aboutTrustPill.centerY, BannerTypography.ABOUT_TRUST, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Happy Puppy Apps | Homage to 1984 Tactical RTT", card.centerX, lay.aboutStudioY, BannerTypography.ABOUT_STUDIO, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", lay.aboutPrivacyBtn.centerX, lay.aboutPrivacyBtn.centerY, BannerTypography.ABOUT_ACTION_BTN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", lay.aboutRateBtn.centerX, lay.aboutRateBtn.centerY, BannerTypography.ABOUT_ACTION_BTN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", lay.aboutCloseBtn.centerX, lay.aboutCloseBtn.centerY, BannerTypography.ABOUT_CLOSE_BTN, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderResetConfirmModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val card = lay.resetCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, GameUiPalette.ACCENT_DANGER)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.resetCancelBtn, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, lay.resetConfirmBtn, GameUiPalette.ACCENT_DANGER)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET ALL PROGRESS?", card.centerX, card.y + card.h - 46f, BannerTypography.RESET_TITLE, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears campaign stars and unlocks.", card.centerX, card.y + card.h - 98f, BannerTypography.RESET_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL (SAFE)", lay.resetCancelBtn.centerX, lay.resetCancelBtn.centerY, BannerTypography.RESET_CANCEL_BTN, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", lay.resetConfirmBtn.centerX, lay.resetConfirmBtn.centerY, BannerTypography.RESET_CONFIRM_BTN, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderFormationModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val lay = engine.layout
        val card = lay.formationCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        val current = engine.activeBattle?.playerFormation ?: engine.selectedSquad()?.formation ?: FormationId.ARCHER_GUARD
        val grid = lay.formationGridRect

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 9) {
            val f = FormationId.entries[i]
            val active = f == current
            GameUiPrimitives.drawButtonFilled(shapes, lay.formationSlotRects[i], if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED, 8f)
        }
        GameUiPrimitives.drawRoundedRectFilled(shapes, grid.x, grid.y, grid.w, grid.h, 10f, GameUiPalette.SURFACE_ELEVATED)

        // Show unit anchors inside formation editor grid
        val custom = engine.saveData.customFormations[current]
        val kx = grid.x + grid.w * (custom?.knightX ?: 0.72f)
        val ky = grid.y + grid.h * (custom?.knightY ?: 0.50f)
        val bx = grid.x + grid.w * (custom?.barbarianX ?: 0.84f)
        val by = grid.y + grid.h * (custom?.barbarianY ?: 0.30f)
        val ax = grid.x + grid.w * (custom?.archerX ?: 0.25f)
        val ay = grid.y + grid.h * (custom?.archerY ?: 0.55f)

        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.circle(kx, ky, 20f, 18)
        shapes.color = GameUiPalette.ACCENT_DANGER
        shapes.circle(bx, by, 20f, 18)
        shapes.color = GameUiPalette.ACCENT_SUCCESS
        shapes.circle(ax, ay, 20f, 18)

        GameUiPrimitives.drawButtonFilled(shapes, lay.formationCloseBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FORMATIONS (1-5 PRESET, 6-9 CUSTOM DRAG)", card.centerX, lay.formationTitleY, BannerTypography.FORMATION_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "PRESETS (1-5)", lay.formationSlotRects[0].x, lay.formationColHeaderY, BannerTypography.FORMATION_COL_HEADER, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "CUSTOM (6-9)", lay.formationSlotRects[5].x, lay.formationColHeaderY, BannerTypography.FORMATION_COL_HEADER, GameUiPalette.ACCENT_PRIMARY)
        for (i in 0 until 9) {
            val f = FormationId.entries[i]
            val active = f == current
            val slot = lay.formationSlotRects[i]
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, f.label, slot.centerX, slot.centerY, BannerTypography.FORMATION_SLOT, if (active) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "K", kx, ky, BannerTypography.FORMATION_MARKER, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "B", bx, by, BannerTypography.FORMATION_MARKER, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "A", ax, ay, BannerTypography.FORMATION_MARKER, GameUiPalette.BG_CANVAS)
        val hint = if (current.isCustom) "Drag K / B / A markers to customize" else "Select slots 6-9 to customize positions"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, hint, grid.centerX, lay.formationHintY, BannerTypography.FORMATION_HINT, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "APPLY", lay.formationCloseBtn.centerX, lay.formationCloseBtn.centerY, BannerTypography.FORMATION_APPLY_BTN, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderSplitModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val sq = engine.selectedSquad() ?: return
        val lay = engine.layout
        val card = lay.splitCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, lay.worldW, lay.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitKnightsMinus, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitKnightsPlus, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitBarbMinus, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitBarbPlus, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitArchMinus, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitArchPlus, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitSpyMinus, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitSpyPlus, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawMinusIcon(shapes, lay.splitKnightsMinus.centerX, lay.splitKnightsMinus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        UiIcons.drawPlusIcon(shapes, lay.splitKnightsPlus.centerX, lay.splitKnightsPlus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        UiIcons.drawMinusIcon(shapes, lay.splitBarbMinus.centerX, lay.splitBarbMinus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        UiIcons.drawPlusIcon(shapes, lay.splitBarbPlus.centerX, lay.splitBarbPlus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        UiIcons.drawMinusIcon(shapes, lay.splitArchMinus.centerX, lay.splitArchMinus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        UiIcons.drawPlusIcon(shapes, lay.splitArchPlus.centerX, lay.splitArchPlus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        UiIcons.drawMinusIcon(shapes, lay.splitSpyMinus.centerX, lay.splitSpyMinus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        UiIcons.drawPlusIcon(shapes, lay.splitSpyPlus.centerX, lay.splitSpyPlus.centerY, GameUiPalette.TEXT_PRIMARY, 1.0f)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitCancelBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.splitConfirmBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SPLIT ${sq.name.uppercase()}", card.centerX, card.y + card.h - 32f, BannerTypography.SPLIT_TITLE, GameUiPalette.ACCENT_WARN)
        drawSplitRow(batch, card.x + 28f, "KNIGHTS (${sq.knights})", splitTransfer.knights, lay.splitKnightsMinus, lay.splitKnightsPlus)
        drawSplitRow(batch, card.x + 28f, "BARBARIANS (${sq.barbarians})", splitTransfer.barbarians, lay.splitBarbMinus, lay.splitBarbPlus)
        drawSplitRow(batch, card.x + 28f, "ARCHERS (${sq.archers})", splitTransfer.archers, lay.splitArchMinus, lay.splitArchPlus)
        drawSplitRow(batch, card.x + 28f, "SPIES (${sq.spies})", splitTransfer.spies, lay.splitSpyMinus, lay.splitSpyPlus)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", lay.splitCancelBtn.centerX, lay.splitCancelBtn.centerY, BannerTypography.SPLIT_BTN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DETACH (${splitTransfer.total})", lay.splitConfirmBtn.centerX, lay.splitConfirmBtn.centerY, BannerTypography.SPLIT_BTN, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun drawSplitRow(
        batch: SpriteBatch,
        labelX: Float,
        label: String,
        count: Int,
        minusBtn: com.happypuppy.bannerandblade.sim.SimRect,
        plusBtn: com.happypuppy.bannerandblade.sim.SimRect,
    ) {
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, label, labelX, minusBtn.centerY, BannerTypography.SPLIT_ROW_LABEL)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, count.toString(), (minusBtn.x + minusBtn.w + plusBtn.x) * 0.5f, minusBtn.centerY, BannerTypography.SPLIT_COUNT, GameUiPalette.ACCENT_PRIMARY)
    }

    private fun renderToast(
        engine: BannerEngine,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        msg: String,
        warn: Boolean,
    ) {
        val lay = engine.layout
        val naturalW = measureTextWidth(msg, BannerTypography.TOAST_TEXT)
        val maxPillW = (lay.usableW - 24f).coerceAtLeast(280f)
        val pillW = (naturalW + 32f).coerceIn(280f, maxPillW)
        val pillX = lay.usableCenterX - pillW * 0.5f
        val pillY = lay.toastRect.y
        val pillH = lay.toastRect.h
        val textScale = BannerTypography.fitScale(naturalW, pillW - 24f, BannerTypography.TOAST_TEXT)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, pillX, pillY, pillW, pillH, 8f,
            if (warn) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
        )
        shapes.end()
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout, msg, lay.usableCenterX, pillY + pillH * 0.5f, textScale,
            if (warn) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun fitIconButtonLabelScale(
        text: CharSequence,
        btnW: Float,
        iconR: Float,
        gap: Float,
        baseScale: Float,
        padX: Float = 8f,
    ): Float {
        val maxTextW = (btnW - padX * 2f - iconR * 2f - gap).coerceAtLeast(24f)
        val naturalW = measureTextWidth(text, baseScale)
        return BannerTypography.fitScale(naturalW, maxTextW, baseScale)
    }

    private fun measureTextWidth(text: CharSequence, scale: Float): Float {
        sprites.font.data.setScale(scale)
        layout.setText(sprites.font, text)
        return layout.width
    }

    companion object {
        private val SPEEDS = floatArrayOf(0f, 0.5f, 1.0f, 2.0f)
    }
}
