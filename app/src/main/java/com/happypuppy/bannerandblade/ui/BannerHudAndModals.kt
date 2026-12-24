package com.happypuppy.bannerandblade.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.bannerandblade.render.BannerSprites
import com.happypuppy.bannerandblade.sim.ActiveModal
import com.happypuppy.bannerandblade.sim.BannerEngine
import com.happypuppy.bannerandblade.sim.CampaignCatalog
import com.happypuppy.bannerandblade.sim.ClassStance
import com.happypuppy.bannerandblade.sim.FormationId
import com.happypuppy.bannerandblade.sim.GamePhase
import com.happypuppy.bannerandblade.sim.Ruleset
import com.happypuppy.bannerandblade.sim.Side
import com.happypuppy.bannerandblade.sim.SimRect
import com.happypuppy.bannerandblade.sim.SquadAndVisibilitySystem
import com.happypuppy.bannerandblade.sim.TerrainType

/**
 * HappyPuppyApps Option A HUD, Title, Campaign Select, Custom Battle Generator,
 * Formation Editor, Split Squad, Settings, About, and End-of-Battle modals.
 * All touch geometry is shared with BannerInputController.
 */
class BannerHudAndModals(
    private val sprites: BannerSprites,
    private val buildInfo: AppBuildInfo,
) {
    private val layout = GlyphLayout()
    private val tmpColor = Color()

    // Title screen hit rects
    var titleCampaignBtn = SimRect()
    var titleCustomBtn = SimRect()
    var titleSettingsBtn = SimRect()
    var titleAboutBtn = SimRect()

    // Campaign Select hit rects
    val campaignCardRects = Array(10) { SimRect() }
    var campaignLaunchBtn = SimRect()
    var campaignBackBtn = SimRect()

    // Custom Battle Generator hit rects
    var customSeedPrevBtn = SimRect()
    var customSeedNextBtn = SimRect()
    var customBiomeBtn = SimRect()
    var customCommanderBtn = SimRect()
    var customSupplyBtn = SimRect()
    var customFortBtn = SimRect()
    var customWaterBtn = SimRect()
    var customMountainBtn = SimRect()
    var customFogBtn = SimRect()
    var customLaunchBtn = SimRect()
    var customBackBtn = SimRect()

    // Pause / Victory / Defeat modal rects
    var modalPrimaryBtn = SimRect()
    var modalSecondaryBtn = SimRect()
    var modalTertiaryBtn = SimRect()
    var modalQuaternaryBtn = SimRect()

    // Settings rows
    var setAudioStyleBtn = SimRect()
    var setMusicBtn = SimRect()
    var setSfxBtn = SimRect()
    var setHapticsBtn = SimRect()
    var setRulesetBtn = SimRect()
    var setAutoPauseBtn = SimRect()
    var setReducedMotionBtn = SimRect()
    var setResetBtn = SimRect()
    var setAboutBtn = SimRect()
    var setCloseBtn = SimRect()

    // About & Reset Confirm rects
    var aboutPrivacyBtn = SimRect()
    var aboutRateBtn = SimRect()
    var aboutCloseBtn = SimRect()
    var resetCancelBtn = SimRect()
    var resetConfirmBtn = SimRect()

    // Formation editor rects
    val formationSlotRects = Array(9) { SimRect() }
    var formationGridRect = SimRect()
    var formationCloseBtn = SimRect()

    // Split squad modal rects & state
    var splitKnightsMinus = SimRect()
    var splitKnightsPlus = SimRect()
    var splitBarbMinus = SimRect()
    var splitBarbPlus = SimRect()
    var splitArchMinus = SimRect()
    var splitArchPlus = SimRect()
    var splitSpyMinus = SimRect()
    var splitSpyPlus = SimRect()
    var splitConfirmBtn = SimRect()
    var splitCancelBtn = SimRect()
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
            scale = 0.62f,
            color = tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, alpha),
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "ART OF WAR: BANNER & BLADE",
            w * 0.5f,
            h * 0.34f,
            scale = 0.86f * splash.contentScale,
            color = tmpColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, alpha),
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "TAP TO SKIP",
            w * 0.5f,
            h * 0.13f,
            scale = 0.48f,
            color = tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, alpha * 0.8f),
        )
        batch.color = Color.WHITE
        batch.end()
    }

    private fun renderReady(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        val bg = sprites.backdropFor(TerrainType.PLAINS)
        val scale = maxOf(w / bg.width.toFloat(), h / bg.height.toFloat())
        val dw = bg.width * scale
        val dh = bg.height * scale

        batch.begin()
        batch.color = tmpColor.set(0.82f, 0.84f, 0.92f, 1f)
        batch.draw(bg, (w - dw) * 0.5f, (h - dh) * 0.5f, dw, dh)
        batch.color = Color.WHITE
        batch.end()

        val cardW = 640f.coerceAtMost(w - 40f)
        val cardH = 380f.coerceAtMost(h - 40f)
        val cx = (w - cardW) * 0.5f
        val cy = (h - cardH) * 0.5f
        val card = SimRect(cx, cy, cardW, cardH)

        titleCampaignBtn = SimRect(cx + 36f, cy + 128f, cardW - 72f, 54f)
        titleCustomBtn = SimRect(cx + 36f, cy + 66f, (cardW - 84f) * 0.5f, 50f)
        titleSettingsBtn = SimRect(titleCustomBtn.x + titleCustomBtn.w + 12f, cy + 66f, (cardW - 84f) * 0.5f, 50f)
        titleAboutBtn = SimRect(cx + cardW * 0.5f - 100f, cy + 12f, 200f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, w, h, card, GameUiPalette.ACCENT_WARN)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, titleCampaignBtn, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, titleCustomBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, titleSettingsBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, titleAboutBtn, GameUiPalette.BORDER_SUBTLE)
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

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ART OF WAR", w * 0.5f, cy + cardH - 32f, 0.54f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BANNER & BLADE", w * 0.5f, cy + cardH - 66f, 1.04f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "16-BIT TACTICAL MANEUVER WARFARE", w * 0.5f, cy + cardH - 106f, 0.50f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "\"Know terrain, guard supply, strike as one.\"", w * 0.5f, cy + cardH - 140f, 0.48f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CAMPAIGN (10 THEATERS)", titleCampaignBtn.centerX, titleCampaignBtn.centerY, 0.72f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CUSTOM BATTLE", titleCustomBtn.centerX, titleCustomBtn.centerY, 0.60f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", titleSettingsBtn.centerX, titleSettingsBtn.centerY, 0.60f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ABOUT & CREDITS", titleAboutBtn.centerX, titleAboutBtn.centerY, 0.52f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderCampaignSelect(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.rect(0f, 0f, w, h)

        val padX = 24f
        val gapX = 10f
        val gapY = 12f
        val cardW = (w - padX * 2f - gapX * 4f) / 5f
        val cardH = 126f
        val topRowY = h - 72f - cardH
        val botRowY = topRowY - gapY - cardH

        for (i in 0 until 10) {
            val row = i / 5
            val col = i % 5
            val rx = padX + col * (cardW + gapX)
            val ry = if (row == 0) topRowY else botRowY
            campaignCardRects[i] = SimRect(rx, ry, cardW, cardH)
            val camp = CampaignCatalog.campaigns[i]
            val unlocked = camp.id <= engine.saveData.unlockedCampaignId
            val selected = camp.id == engine.selectedCampaignId

            val border = when {
                selected -> GameUiPalette.ACCENT_PRIMARY
                unlocked -> GameUiPalette.BORDER_SUBTLE
                else -> tmpColor.set(0.14f, 0.17f, 0.25f, 1f)
            }
            val fill = if (selected) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.SURFACE_CARD
            GameUiPrimitives.drawRoundedRectFilled(shapes, rx - 2f, ry - 2f, cardW + 4f, cardH + 4f, 12f, border)
            GameUiPrimitives.drawRoundedRectFilled(shapes, rx, ry, cardW, cardH, 10f, fill)
        }

        campaignBackBtn = SimRect(24f, 16f, 148f, 52f)
        campaignLaunchBtn = SimRect(w - 24f - 230f, 16f, 230f, 52f)
        GameUiPrimitives.drawButtonFilled(shapes, campaignBackBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, campaignLaunchBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SELECT CAMPAIGN THEATER", w * 0.5f, h - 34f, 0.85f, GameUiPalette.ACCENT_PRIMARY)

        for (i in 0 until 10) {
            val rect = campaignCardRects[i]
            val camp = CampaignCatalog.campaigns[i]
            val unlocked = camp.id <= engine.saveData.unlockedCampaignId
            val stars = engine.saveData.campaignStars[camp.id] ?: 0
            val pTex = sprites.portraitFor(camp.commander)
            batch.color = if (unlocked) Color.WHITE else tmpColor.set(0.45f, 0.45f, 0.52f, 0.7f)
            batch.draw(pTex, rect.centerX - 24f, rect.y + rect.h - 62f, 48f, 48f)
            batch.color = Color.WHITE

            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "#${camp.id}", rect.x + 8f, rect.y + rect.h - 14f, 0.45f, GameUiPalette.ACCENT_WARN)
            val starStr = if (unlocked) "*".repeat(stars) + "-".repeat(3 - stars) else "LOCKED"
            GameUiPrimitives.drawRightText(
                batch,
                sprites.font,
                layout,
                starStr,
                rect.x + rect.w - 8f,
                rect.y + rect.h - 14f,
                0.42f,
                if (stars > 0) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, camp.title.take(20), rect.centerX, rect.y + 40f, 0.39f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, camp.commander.displayName, rect.centerX, rect.y + 18f, 0.38f, GameUiPalette.TEXT_SECONDARY)
        }

        val active = CampaignCatalog.campaignById(engine.selectedCampaignId)
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "${active.title} (${active.biomeLabel}) - ${active.lesson}",
            w * 0.5f,
            96f,
            0.48f,
            GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BACK", campaignBackBtn.centerX, campaignBackBtn.centerY, 0.64f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MARCH TO WAR", campaignLaunchBtn.centerX, campaignLaunchBtn.centerY, 0.68f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderCustomBattle(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        val cfg = engine.customConfig
        val card = SimRect(44f, 24f, w - 88f, h - 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, w, h, card, GameUiPalette.ACCENT_PRIMARY)

        val rowH = 50f
        val col1X = card.x + 24f
        val col2X = card.x + card.w * 0.52f
        val halfW = card.w * 0.44f

        customSeedPrevBtn = SimRect(col1X, card.y + card.h - 118f, 52f, rowH)
        customSeedNextBtn = SimRect(col1X + halfW - 52f, card.y + card.h - 118f, 52f, rowH)
        customBiomeBtn = SimRect(col1X, card.y + card.h - 180f, halfW, rowH)
        customCommanderBtn = SimRect(col1X, card.y + card.h - 242f, halfW, rowH)
        customSupplyBtn = SimRect(col1X, card.y + card.h - 304f, halfW, rowH)

        customFortBtn = SimRect(col2X, card.y + card.h - 118f, halfW, rowH)
        customWaterBtn = SimRect(col2X, card.y + card.h - 180f, halfW, rowH)
        customMountainBtn = SimRect(col2X, card.y + card.h - 242f, halfW, rowH)
        customFogBtn = SimRect(col2X, card.y + card.h - 304f, halfW, rowH)

        customBackBtn = SimRect(col1X, card.y + 18f, 160f, 52f)
        customLaunchBtn = SimRect(card.x + card.w - 24f - 230f, card.y + 18f, 230f, 52f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (r in listOf(
            customSeedPrevBtn, customSeedNextBtn, customBiomeBtn, customCommanderBtn,
            customSupplyBtn, customFortBtn, customWaterBtn, customMountainBtn, customFogBtn,
            customBackBtn,
        )) {
            GameUiPrimitives.drawButtonFilled(shapes, r, GameUiPalette.SURFACE_ELEVATED)
        }
        GameUiPrimitives.drawButtonFilled(shapes, customLaunchBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CUSTOM BATTLE GENERATOR", card.centerX, card.y + card.h - 34f, 0.82f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "<", customSeedPrevBtn.centerX, customSeedPrevBtn.centerY, 0.72f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, ">", customSeedNextBtn.centerX, customSeedNextBtn.centerY, 0.72f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SEED: ${cfg.seed}", col1X + halfW * 0.5f, customSeedPrevBtn.centerY, 0.56f, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BIOME: ${cfg.biome.label}", customBiomeBtn.centerX, customBiomeBtn.centerY, 0.52f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FOE: ${cfg.commander.displayName}", customCommanderBtn.centerX, customCommanderBtn.centerY, 0.52f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SUPPLY: ${cfg.supplyLength.label}", customSupplyBtn.centerX, customSupplyBtn.centerY, 0.52f)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FORT TRAIN: ${cfg.fortTrainingRate.label}", customFortBtn.centerX, customFortBtn.centerY, 0.52f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "WATER DANGER: ${cfg.waterDanger.label}", customWaterBtn.centerX, customWaterBtn.centerY, 0.52f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MOUNTAIN DANGER: ${cfg.mountainDanger.label}", customMountainBtn.centerX, customMountainBtn.centerY, 0.50f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FOG OF WAR: ${if (cfg.fogOfWar) "ON" else "OFF"}", customFogBtn.centerX, customFogBtn.centerY, 0.52f)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BACK", customBackBtn.centerX, customBackBtn.centerY, 0.64f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "START SKIRMISH", customLaunchBtn.centerX, customLaunchBtn.centerY, 0.66f, GameUiPalette.BG_CANVAS)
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

        GameUiPrimitives.drawButtonFilled(
            shapes,
            lay.overviewBtn,
            if (engine.overviewOpen) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawButtonFilled(shapes, lay.pauseBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.settingsBtn, GameUiPalette.SURFACE_ELEVATED)

        val speeds = floatArrayOf(0f, 0.5f, 1.0f, 2.0f)
        for (i in 0 until 4) {
            val active = kotlin.math.abs(engine.timeScale - speeds[i]) < 0.05f
            GameUiPrimitives.drawButtonFilled(
                shapes,
                lay.speedButtons[i],
                if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                8f,
            )
        }

        // Squad roster chips
        val playerSquads = engine.squads.filter { it.side == Side.PLAYER && it.totalSoldiers > 0 }
        val chipCount = minOf(playerSquads.size, lay.rosterChips.size)
        for (i in 0 until chipCount) {
            val sq = playerSquads[i]
            val chip = lay.rosterChips[i]
            val selected = sq.id == engine.selectedSquadId
            val chipColor = when {
                sq.isRationing -> GameUiPalette.ACCENT_DANGER
                sq.condition < 30f -> GameUiPalette.ACCENT_WARN
                selected -> GameUiPalette.ACCENT_PRIMARY
                else -> GameUiPalette.SURFACE_ELEVATED
            }
            GameUiPrimitives.drawButtonFilled(shapes, chip, chipColor, 6f)
        }

        // Bottom rail buttons
        for (btn in listOf(
            lay.stratSplitBtn, lay.stratJoinBtn, lay.stratFormationBtn, lay.stratHaltBtn, lay.stratOverviewBtn
        )) {
            GameUiPrimitives.drawButtonFilled(shapes, btn, GameUiPalette.SURFACE_ELEVATED)
        }

        // Encounter alert banner
        if (engine.activeEncounter != null) {
            val encCard = SimRect(lay.encounterCommandBtn.x - 16f, lay.encounterCommandBtn.y - 10f, 430f, 90f)
            GameUiPrimitives.drawRoundedRectFilled(shapes, encCard.x - 2f, encCard.y - 2f, encCard.w + 4f, encCard.h + 4f, 14f, GameUiPalette.ACCENT_WARN)
            GameUiPrimitives.drawRoundedRectFilled(shapes, encCard.x, encCard.y, encCard.w, encCard.h, 12f, GameUiPalette.SURFACE_CARD)
            GameUiPrimitives.drawButtonFilled(shapes, lay.encounterCommandBtn, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawButtonFilled(shapes, lay.encounterAutoBtn, GameUiPalette.SURFACE_ELEVATED)
            GameUiPrimitives.drawButtonFilled(shapes, lay.encounterRetreatBtn, GameUiPalette.ACCENT_DANGER)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            if (engine.overviewOpen) "MAP" else "OVERVIEW",
            lay.overviewBtn.centerX, lay.overviewBtn.centerY, 0.48f,
            if (engine.overviewOpen) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
        )

        val pFlags = engine.map.countFlags(Side.PLAYER)
        val eFlags = engine.map.countFlags(Side.ENEMY)
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout,
            "FLAGS $pFlags-$eFlags",
            lay.overviewBtn.x + lay.overviewBtn.w + 14f,
            top.centerY, 0.56f, GameUiPalette.ACCENT_WARN,
        )

        val speedLabels = arrayOf("0x", ".5x", "1x", "2x")
        for (i in 0 until 4) {
            val active = kotlin.math.abs(engine.timeScale - speeds[i]) < 0.05f
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                speedLabels[i], lay.speedButtons[i].centerX, lay.speedButtons[i].centerY,
                0.46f, if (active) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
            )
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PAUSE", lay.pauseBtn.centerX, lay.pauseBtn.centerY, 0.48f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SET", lay.settingsBtn.centerX, lay.settingsBtn.centerY, 0.46f)

        for (i in 0 until chipCount) {
            val sq = playerSquads[i]
            val chip = lay.rosterChips[i]
            val selected = sq.id == engine.selectedSquadId
            val darkTxt = selected || sq.isRationing || sq.condition < 30f
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                "S${i + 1}:${sq.totalSoldiers}",
                chip.centerX, chip.centerY, 0.40f,
                if (darkTxt) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
            )
        }

        val sel = engine.selectedSquad()
        val selInfo = if (sel != null) {
            "${sel.name}: K${sel.knights} B${sel.barbarians} A${sel.archers} S${sel.spies}  Food ${sel.food.toInt()}%  Cond ${sel.condition.toInt()}%"
        } else {
            "Tap a squad and drag to march"
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, selInfo, (lay.overviewBtn.x + lay.overviewBtn.w + 150f + lay.speedButtons[0].x) * 0.5f, top.centerY, 0.43f, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SPLIT", lay.stratSplitBtn.centerX, lay.stratSplitBtn.centerY, 0.56f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "JOIN", lay.stratJoinBtn.centerX, lay.stratJoinBtn.centerY, 0.56f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FORM", lay.stratFormationBtn.centerX, lay.stratFormationBtn.centerY, 0.56f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HALT", lay.stratHaltBtn.centerX, lay.stratHaltBtn.centerY, 0.56f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "OVERVIEW", lay.stratOverviewBtn.centerX, lay.stratOverviewBtn.centerY, 0.50f)

        engine.activeEncounter?.let { enc ->
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                "ENCOUNTER ON ${enc.terrain.label.uppercase()}!",
                lay.encounterAutoBtn.centerX,
                lay.encounterAutoBtn.y + 66f,
                0.56f,
                GameUiPalette.ACCENT_WARN,
            )
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "COMMAND", lay.encounterCommandBtn.centerX, lay.encounterCommandBtn.centerY, 0.52f, GameUiPalette.BG_CANVAS)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "AUTO", lay.encounterAutoBtn.centerX, lay.encounterAutoBtn.centerY, 0.52f)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RETREAT", lay.encounterRetreatBtn.centerX, lay.encounterRetreatBtn.centerY, 0.52f, GameUiPalette.BG_CANVAS)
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

        val orders = battle?.playerOrders
        val kAdv = orders?.knightsStance == ClassStance.ADVANCE
        val bAdv = orders?.barbariansStance == ClassStance.ADVANCE
        val aVol = orders?.archersStance == ClassStance.VOLLEY

        GameUiPrimitives.drawButtonFilled(shapes, lay.knightAdvanceBtn, if (kAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.knightHoldBtn, if (!kAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.barbAdvanceBtn, if (bAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.barbHoldBtn, if (!bAdv) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.archerVolleyBtn, if (aVol) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.archerHoldFireBtn, if (!aVol) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.tacticalFormationBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, lay.tacticalRetreatAllBtn, GameUiPalette.ACCENT_DANGER)

        if (battle?.friendlyFireRiskActive == true) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, top.x + 18f, top.y + 8f, 340f, 36f, 8f, GameUiPalette.ACCENT_DANGER)
        }
        shapes.end()

        batch.begin()
        if (battle?.friendlyFireRiskActive == true) {
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "FRIENDLY FIRE RISK! HOLD FIRE", top.x + 28f, top.centerY, 0.46f, GameUiPalette.BG_CANVAS)
        } else if (battle != null) {
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, battle.playerFormation.label, top.x + 18f, top.centerY, 0.52f, GameUiPalette.ACCENT_PRIMARY)
        }

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PAUSE", lay.pauseBtn.centerX, lay.pauseBtn.centerY, 0.48f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SET", lay.settingsBtn.centerX, lay.settingsBtn.centerY, 0.46f)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "KNT ADV", lay.knightAdvanceBtn.centerX, lay.knightAdvanceBtn.centerY, 0.42f, if (kAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "KNT HLD", lay.knightHoldBtn.centerX, lay.knightHoldBtn.centerY, 0.42f, if (!kAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BRB ADV", lay.barbAdvanceBtn.centerX, lay.barbAdvanceBtn.centerY, 0.42f, if (bAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BRB HLD", lay.barbHoldBtn.centerX, lay.barbHoldBtn.centerY, 0.42f, if (!bAdv) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "VOLLEY", lay.archerVolleyBtn.centerX, lay.archerVolleyBtn.centerY, 0.42f, if (aVol) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HOLD FIRE", lay.archerHoldFireBtn.centerX, lay.archerHoldFireBtn.centerY, 0.40f, if (!aVol) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FORM", lay.tacticalFormationBtn.centerX, lay.tacticalFormationBtn.centerY, 0.46f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RETREAT", lay.tacticalRetreatAllBtn.centerX, lay.tacticalRetreatAllBtn.centerY, 0.44f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderPauseModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val card = engine.layout.modalCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, engine.layout.worldW, engine.layout.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        val bw = card.w - 64f
        val bx = card.x + 32f
        modalPrimaryBtn = SimRect(bx, card.y + 228f, bw, 52f)
        modalSecondaryBtn = SimRect(bx, card.y + 166f, bw, 52f)
        modalTertiaryBtn = SimRect(bx, card.y + 104f, bw, 52f)
        modalQuaternaryBtn = SimRect(bx, card.y + 42f, bw, 52f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalPrimaryBtn, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, modalSecondaryBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, modalTertiaryBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, modalQuaternaryBtn, GameUiPalette.SURFACE_ELEVATED)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "COMMAND PAUSED", card.centerX, card.y + card.h - 46f, 0.88f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, engine.currentCampaign.title, card.centerX, card.y + card.h - 86f, 0.54f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME CAMPAIGN", modalPrimaryBtn.centerX, modalPrimaryBtn.centerY, 0.64f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESTART THEATER", modalSecondaryBtn.centerX, modalSecondaryBtn.centerY, 0.58f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", modalTertiaryBtn.centerX, modalTertiaryBtn.centerY, 0.58f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", modalQuaternaryBtn.centerX, modalQuaternaryBtn.centerY, 0.58f)
        batch.end()
    }

    private fun renderEndModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val win = engine.phase == GamePhase.VICTORY
        val card = engine.layout.modalCard
        val accent = if (win) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER
        GameUiPrimitives.drawModalBackdropAndCard(shapes, engine.layout.worldW, engine.layout.worldH, card, accent)

        val bw = card.w - 64f
        val bx = card.x + 32f
        modalPrimaryBtn = SimRect(bx, card.y + 104f, bw, 54f)
        modalSecondaryBtn = SimRect(bx, card.y + 38f, bw, 52f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalPrimaryBtn, accent)
        GameUiPrimitives.drawButtonFilled(shapes, modalSecondaryBtn, GameUiPalette.SURFACE_ELEVATED)
        shapes.end()

        batch.begin()
        val pTex = sprites.portraitFor(engine.currentCampaign.commander)
        batch.draw(pTex, card.centerX - 32f, card.y + card.h - 148f, 64f, 64f)

        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            if (win) "VICTORY!" else "DEFEAT",
            card.centerX, card.y + card.h - 46f, 1.05f, accent,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, engine.victoryReason, card.centerX, card.y + card.h - 178f, 0.52f, GameUiPalette.TEXT_PRIMARY)
        if (win) {
            GameUiPrimitives.drawCenteredText(
                batch, sprites.font, layout,
                "RATING: ${"*".repeat(engine.lastEarnedStars)} (${engine.lastEarnedStars}/3 STARS)",
                card.centerX, card.y + card.h - 210f, 0.56f, GameUiPalette.ACCENT_WARN,
            )
        }
        val primaryLabel = if (win && engine.currentCampaign.id < 10) "NEXT CAMPAIGN" else "PLAY AGAIN"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, primaryLabel, modalPrimaryBtn.centerX, modalPrimaryBtn.centerY, 0.64f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CAMPAIGN SELECT", modalSecondaryBtn.centerX, modalSecondaryBtn.centerY, 0.58f)
        batch.end()
    }

    private fun renderSettingsModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        val card = SimRect((w - 680f) * 0.5f, (h - 430f) * 0.5f, 680f, 430f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, w, h, card, GameUiPalette.ACCENT_PRIMARY)

        val s = engine.settings
        val col1 = card.x + 24f
        val col2 = card.x + card.w * 0.51f
        val bw = card.w * 0.45f
        val bh = 48f

        setAudioStyleBtn = SimRect(col1, card.y + 300f, bw, bh)
        setMusicBtn = SimRect(col1, card.y + 242f, bw, bh)
        setSfxBtn = SimRect(col1, card.y + 184f, bw, bh)
        setHapticsBtn = SimRect(col1, card.y + 126f, bw, bh)

        setRulesetBtn = SimRect(col2, card.y + 300f, bw, bh)
        setAutoPauseBtn = SimRect(col2, card.y + 242f, bw, bh)
        setReducedMotionBtn = SimRect(col2, card.y + 184f, bw, bh)
        setAboutBtn = SimRect(col2, card.y + 126f, bw, bh)

        setResetBtn = SimRect(col1, card.y + 26f, 200f, 50f)
        setCloseBtn = SimRect(card.x + card.w - 24f - 200f, card.y + 26f, 200f, 50f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (btn in listOf(
            setAudioStyleBtn, setMusicBtn, setSfxBtn, setHapticsBtn,
            setRulesetBtn, setAutoPauseBtn, setReducedMotionBtn, setAboutBtn,
        )) {
            GameUiPrimitives.drawButtonFilled(shapes, btn, GameUiPalette.SURFACE_ELEVATED)
        }
        GameUiPrimitives.drawButtonFilled(shapes, setResetBtn, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawButtonFilled(shapes, setCloseBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", card.centerX, card.y + card.h - 30f, 0.84f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AUDIO & FEEDBACK", col1, card.y + 366f, 0.44f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "GAMEPLAY & ACCESSIBILITY", col2, card.y + 366f, 0.44f, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "STYLE: ${s.audioStyle.displayName}", setAudioStyleBtn.centerX, setAudioStyleBtn.centerY, 0.46f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MUSIC: ${if (s.musicEnabled) "ON" else "OFF"}", setMusicBtn.centerX, setMusicBtn.centerY, 0.48f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SFX: ${if (s.sfxEnabled) "ON" else "OFF"}", setSfxBtn.centerX, setSfxBtn.centerY, 0.48f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPTICS: ${if (s.hapticsEnabled) "ON" else "OFF"}", setHapticsBtn.centerX, setHapticsBtn.centerY, 0.48f)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RULES: ${s.ruleset.displayName}", setRulesetBtn.centerX, setRulesetBtn.centerY, 0.46f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "AUTO-PAUSE: ${if (s.autoPauseOnEncounter) "ON" else "OFF"}", setAutoPauseBtn.centerX, setAutoPauseBtn.centerY, 0.46f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "REDUCED MOTION: ${if (s.reducedMotion) "ON" else "OFF"}", setReducedMotionBtn.centerX, setReducedMotionBtn.centerY, 0.44f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ABOUT ART OF WAR", setAboutBtn.centerX, setAboutBtn.centerY, 0.44f)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET SAVE", setResetBtn.centerX, setResetBtn.centerY, 0.52f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", setCloseBtn.centerX, setCloseBtn.centerY, 0.56f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderAboutModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val card = engine.layout.modalCard
        GameUiPrimitives.drawModalBackdropAndCard(shapes, engine.layout.worldW, engine.layout.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        aboutPrivacyBtn = SimRect(card.x + 28f, card.y + 88f, (card.w - 68f) * 0.5f, 48f)
        aboutRateBtn = SimRect(aboutPrivacyBtn.x + aboutPrivacyBtn.w + 12f, card.y + 88f, (card.w - 68f) * 0.5f, 48f)
        aboutCloseBtn = SimRect(card.centerX - 110f, card.y + 24f, 220f, 50f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, card.centerX - 182f, card.y + card.h - 202f, 364f, 28f, 14f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, aboutPrivacyBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, aboutRateBtn, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, aboutCloseBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        val logo = sprites.happyPuppyLogo
        val lh = 76f
        val lw = lh * (logo.width.toFloat() / logo.height.coerceAtLeast(1).toFloat())
        batch.draw(logo, card.centerX - lw * 0.5f, card.y + card.h - 108f, lw, lh)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ART OF WAR: BANNER & BLADE", card.centerX, card.y + card.h - 126f, 0.60f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout,
            "v${buildInfo.versionName} (${buildInfo.versionCode}) | MIT License",
            card.centerX, card.y + card.h - 158f, 0.48f, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", card.centerX, card.y + card.h - 188f, 0.50f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Happy Puppy Apps | Homage to 1984 Tactical RTT", card.centerX, card.y + card.h - 224f, 0.44f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", aboutPrivacyBtn.centerX, aboutPrivacyBtn.centerY, 0.48f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", aboutRateBtn.centerX, aboutRateBtn.centerY, 0.48f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", aboutCloseBtn.centerX, aboutCloseBtn.centerY, 0.56f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderResetConfirmModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        val card = SimRect((w - 440f) * 0.5f, (h - 240f) * 0.5f, 440f, 240f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, w, h, card, GameUiPalette.ACCENT_DANGER)

        resetCancelBtn = SimRect(card.x + 28f, card.y + 28f, 180f, 52f)
        resetConfirmBtn = SimRect(card.x + card.w - 28f - 180f, card.y + 28f, 180f, 52f)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, resetCancelBtn, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, resetConfirmBtn, GameUiPalette.ACCENT_DANGER)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET ALL PROGRESS?", card.centerX, card.y + card.h - 46f, 0.72f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears campaign stars and unlocks.", card.centerX, card.y + card.h - 98f, 0.50f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL (SAFE)", resetCancelBtn.centerX, resetCancelBtn.centerY, 0.50f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", resetConfirmBtn.centerX, resetConfirmBtn.centerY, 0.54f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderFormationModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        val card = SimRect((w - 680f) * 0.5f, (h - 420f) * 0.5f, 680f, 420f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, w, h, card, GameUiPalette.ACCENT_PRIMARY)

        val current = engine.activeBattle?.playerFormation ?: engine.selectedSquad()?.formation ?: FormationId.ARCHER_GUARD
        val slotW = 196f
        val sx = card.x + 22f
        for (i in 0 until 9) {
            formationSlotRects[i] = SimRect(sx, card.y + card.h - 86f - i * 38f, slotW, 34f)
        }
        formationGridRect = SimRect(card.x + 240f, card.y + 88f, 412f, 260f)
        formationCloseBtn = SimRect(card.x + card.w - 220f, card.y + 22f, 196f, 50f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 9) {
            val f = FormationId.entries[i]
            val active = f == current
            GameUiPrimitives.drawButtonFilled(shapes, formationSlotRects[i], if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED, 6f)
        }
        GameUiPrimitives.drawRoundedRectFilled(shapes, formationGridRect.x, formationGridRect.y, formationGridRect.w, formationGridRect.h, 10f, GameUiPalette.SURFACE_ELEVATED)

        // Show unit anchors inside formation editor grid
        val custom = engine.saveData.customFormations[current]
        val kx = formationGridRect.x + formationGridRect.w * (custom?.knightX ?: 0.72f)
        val ky = formationGridRect.y + formationGridRect.h * (custom?.knightY ?: 0.50f)
        val bx = formationGridRect.x + formationGridRect.w * (custom?.barbarianX ?: 0.84f)
        val by = formationGridRect.y + formationGridRect.h * (custom?.barbarianY ?: 0.30f)
        val ax = formationGridRect.x + formationGridRect.w * (custom?.archerX ?: 0.25f)
        val ay = formationGridRect.y + formationGridRect.h * (custom?.archerY ?: 0.55f)

        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.circle(kx, ky, 18f, 18)
        shapes.color = GameUiPalette.ACCENT_DANGER
        shapes.circle(bx, by, 18f, 18)
        shapes.color = GameUiPalette.ACCENT_SUCCESS
        shapes.circle(ax, ay, 18f, 18)

        GameUiPrimitives.drawButtonFilled(shapes, formationCloseBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FORMATIONS (1-5 PRESET, 6-9 CUSTOM DRAG)", card.centerX, card.y + card.h - 26f, 0.62f, GameUiPalette.ACCENT_WARN)
        for (i in 0 until 9) {
            val f = FormationId.entries[i]
            val active = f == current
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, f.label, formationSlotRects[i].centerX, formationSlotRects[i].centerY, 0.42f, if (active) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "K", kx, ky, 0.52f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "B", bx, by, 0.52f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "A", ax, ay, 0.52f, GameUiPalette.BG_CANVAS)
        val hint = if (current.isCustom) "Drag K / B / A markers to customize" else "Select slots 6-9 to customize positions"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, hint, formationGridRect.centerX, formationGridRect.y - 16f, 0.42f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "APPLY", formationCloseBtn.centerX, formationCloseBtn.centerY, 0.56f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderSplitModal(engine: BannerEngine, batch: SpriteBatch, shapes: ShapeRenderer) {
        val sq = engine.selectedSquad() ?: return
        val w = engine.layout.worldW
        val h = engine.layout.worldH
        val card = SimRect((w - 480f) * 0.5f, (h - 360f) * 0.5f, 480f, 360f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, w, h, card, GameUiPalette.ACCENT_PRIMARY)

        val btnW = 54f
        val btnH = 48f
        val minusX = card.x + card.w - 170f
        val plusX = card.x + card.w - 78f
        val r1 = card.y + 236f
        val r2 = card.y + 182f
        val r3 = card.y + 128f
        val r4 = card.y + 74f

        splitKnightsMinus = SimRect(minusX, r1, btnW, btnH)
        splitKnightsPlus = SimRect(plusX, r1, btnW, btnH)
        splitBarbMinus = SimRect(minusX, r2, btnW, btnH)
        splitBarbPlus = SimRect(plusX, r2, btnW, btnH)
        splitArchMinus = SimRect(minusX, r3, btnW, btnH)
        splitArchPlus = SimRect(plusX, r3, btnW, btnH)
        splitSpyMinus = SimRect(minusX, r4, btnW, btnH)
        splitSpyPlus = SimRect(plusX, r4, btnW, btnH)

        splitCancelBtn = SimRect(card.x + 28f, card.y + 16f, 180f, 48f)
        splitConfirmBtn = SimRect(card.x + card.w - 28f - 200f, card.y + 16f, 200f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (b in listOf(
            splitKnightsMinus, splitKnightsPlus, splitBarbMinus, splitBarbPlus,
            splitArchMinus, splitArchPlus, splitSpyMinus, splitSpyPlus, splitCancelBtn,
        )) {
            GameUiPrimitives.drawButtonFilled(shapes, b, GameUiPalette.SURFACE_ELEVATED)
        }
        GameUiPrimitives.drawButtonFilled(shapes, splitConfirmBtn, GameUiPalette.ACCENT_PRIMARY)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SPLIT ${sq.name.uppercase()}", card.centerX, card.y + card.h - 32f, 0.72f, GameUiPalette.ACCENT_WARN)
        val rows = listOf(
            Triple("KNIGHTS (${sq.knights})", splitTransfer.knights, splitKnightsMinus to splitKnightsPlus),
            Triple("BARBARIANS (${sq.barbarians})", splitTransfer.barbarians, splitBarbMinus to splitBarbPlus),
            Triple("ARCHERS (${sq.archers})", splitTransfer.archers, splitArchMinus to splitArchPlus),
            Triple("SPIES (${sq.spies})", splitTransfer.spies, splitSpyMinus to splitSpyPlus),
        )
        for ((label, count, btns) in rows) {
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, label, card.x + 28f, btns.first.centerY, 0.48f)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "-", btns.first.centerX, btns.first.centerY, 0.68f)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, count.toString(), (btns.first.x + btns.first.w + btns.second.x) * 0.5f, btns.first.centerY, 0.56f, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "+", btns.second.centerX, btns.second.centerY, 0.68f)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", splitCancelBtn.centerX, splitCancelBtn.centerY, 0.52f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DETACH (${splitTransfer.total})", splitConfirmBtn.centerX, splitConfirmBtn.centerY, 0.52f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderToast(
        engine: BannerEngine,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        msg: String,
        warn: Boolean,
    ) {
        val w = engine.layout.worldW
        val rect = SimRect(w * 0.5f - 180f, engine.layout.topHudRect.y - 44f, 360f, 34f)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, rect.x, rect.y, rect.w, rect.h, 8f,
            if (warn) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED,
        )
        shapes.end()
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout, msg, rect.centerX, rect.centerY, 0.46f,
            if (warn) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }
}
