package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards Banner & Blade typography tokens, real `arcade_ui.fnt` glyph fit, optical containment,
 * non-overlap, and >= 48 virtual-unit touch targets across all screens and viewports.
 */
class BannerTypographyAndLayoutTest {

    private data class ViewportCfg(
        val tag: String,
        val worldW: Float,
        val worldH: Float,
        val safeTop: Float,
        val safeBottom: Float,
        val safeLeft: Float = 0f,
        val safeRight: Float = 0f,
    )

    private val viewports = listOf(
        ViewportCfg("16:9-bare", 960f, 540f, 0f, 0f),
        ViewportCfg("16:9-insets", 960f, 540f, 16f, 16f),
        ViewportCfg("16:9-max-insets", 960f, 540f, 32f, 28f),
        ViewportCfg("16:9-cutout", 960f, 540f, 18f, 18f, 44f, 44f),
        ViewportCfg("20:9-pixel10-bare", 1212f, 540f, 0f, 0f),
        ViewportCfg("20:9-pixel10-insets", 1212f, 540f, 24f, 24f, 44f, 44f),
        ViewportCfg("16:10-tablet", 960f, 600f, 16f, 16f, 16f, 16f),
    )

    private val advances: Map<Char, Int> by lazy { loadFontAdvances() }

    private fun loadFontAdvances(): Map<Char, Int> {
        val fnt = listOf(
            File("src/main/assets/fonts/arcade_ui.fnt"),
            File("app/src/main/assets/fonts/arcade_ui.fnt"),
        ).firstOrNull { it.exists() } ?: error("arcade_ui.fnt not found from ${File(".").absolutePath}")
        val map = HashMap<Char, Int>()
        fnt.readLines().filter { it.startsWith("char ") }.forEach { line ->
            val fields = line.split(Regex("\\s+")).mapNotNull { token ->
                val parts = token.split("=")
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val id = fields["id"]?.toIntOrNull() ?: return@forEach
            val adv = fields["xadvance"]?.toIntOrNull() ?: return@forEach
            map[id.toChar()] = adv
        }
        return map
    }

    private fun textWidth(text: String, scale: Float): Float {
        val atlasPx = text.sumOf { ch ->
            advances[ch] ?: error("Glyph '$ch' missing from arcade_ui.fnt")
        } + 4
        return atlasPx * scale
    }

    private fun capHeight(scale: Float): Float = BannerTypography.ARCADE_FONT_CAP_HEIGHT * scale

    private fun inkTop(centerY: Float, scale: Float): Float = centerY + capHeight(scale) * 0.5f

    private fun inkBottom(centerY: Float, scale: Float): Float =
        centerY - capHeight(scale) * 0.5f - BannerTypography.ARCADE_FONT_DESCENT * scale

    private fun centeredInkBox(text: String, centerX: Float, centerY: Float, scale: Float): SimRect {
        val w = textWidth(text, scale)
        val top = inkTop(centerY, scale)
        val bot = inkBottom(centerY, scale)
        return SimRect(centerX - w * 0.5f, bot, w, top - bot)
    }

    private fun leftInkBox(text: String, x: Float, centerY: Float, scale: Float): SimRect {
        val w = textWidth(text, scale)
        val top = inkTop(centerY, scale)
        val bot = inkBottom(centerY, scale)
        return SimRect(x, bot, w, top - bot)
    }

    private fun overlaps(a: SimRect, b: SimRect): Boolean =
        a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y

    private fun inside(inner: SimRect, outer: SimRect, padX: Float = 0f, padY: Float = 0f): Boolean =
        inner.x >= outer.x + padX - 0.01f &&
            inner.y >= outer.y + padY - 0.01f &&
            inner.x + inner.w <= outer.x + outer.w - padX + 0.01f &&
            inner.y + inner.h <= outer.y + outer.h - padY + 0.01f

    private fun assertNoOverlaps(tag: String, items: List<Pair<String, SimRect>>) {
        for (i in items.indices) {
            for (j in i + 1 until items.size) {
                assertFalse(
                    "$tag: '${items[i].first}' ${items[i].second} overlaps '${items[j].first}' ${items[j].second}",
                    overlaps(items[i].second, items[j].second),
                )
            }
        }
    }

    private fun assertMinTouchTarget(tag: String, name: String, rect: SimRect) {
        assertTrue(
            "$tag: $name width ${rect.w} < ${BannerTypography.MIN_TOUCH_TARGET}",
            rect.w >= BannerTypography.MIN_TOUCH_TARGET,
        )
        assertTrue(
            "$tag: $name height ${rect.h} < ${BannerTypography.MIN_TOUCH_TARGET}",
            rect.h >= BannerTypography.MIN_TOUCH_TARGET,
        )
    }

    @Test
    fun allTypographyTokensStayCrispAndHitTargetRanges() {
        for ((name, scale) in BannerTypography.allTokens) {
            assertTrue("$name scale $scale must be positive", scale > 0f)
            assertTrue(
                "$name scale $scale must be <= ${BannerTypography.MAX_CRISP_SCALE} to downsample 36px atlas crisply",
                scale <= BannerTypography.MAX_CRISP_SCALE,
            )
        }

        // Settings rows: 0.52-0.55 (14.3-15.1 sp)
        assertTrue(BannerTypography.SETTINGS_ROW_LONG in 0.52f..0.55f)
        assertTrue(BannerTypography.SETTINGS_ROW_TOGGLE in 0.52f..0.55f)
        assertTrue(BannerTypography.SETTINGS_ROW_LONG * BannerTypography.EQ_SP_PER_SCALE >= 14.2f)
        assertTrue(BannerTypography.SETTINGS_ROW_TOGGLE * BannerTypography.EQ_SP_PER_SCALE >= 15.0f)

        // About modal: App Name 0.72, buttons 0.53
        assertEquals(0.72f, BannerTypography.ABOUT_APP_NAME, 0.001f)
        assertEquals(0.53f, BannerTypography.ABOUT_ACTION_BTN, 0.001f)

        // Campaign cards: titles & commanders in 0.46-0.50
        assertTrue(BannerTypography.CAMPAIGN_CARD_TITLE in 0.46f..0.50f)
        assertTrue(BannerTypography.CAMPAIGN_CARD_COMMANDER in 0.46f..0.50f)
        assertTrue(BannerTypography.CAMPAIGN_CARD_STARS in 0.46f..0.50f)

        // Tactical rail & Formation slots in 0.48-0.50
        assertTrue(BannerTypography.TACTICAL_STANCE_BTN in 0.48f..0.50f)
        assertTrue(BannerTypography.TACTICAL_HOLD_FIRE_BTN in 0.48f..0.50f)
        assertTrue(BannerTypography.TACTICAL_FORM_BTN in 0.48f..0.50f)
        assertTrue(BannerTypography.TACTICAL_RETREAT_BTN in 0.48f..0.50f)
        assertTrue(BannerTypography.FORMATION_SLOT in 0.48f..0.50f)
    }

    @Test
    fun allInteractiveTouchTargetsAcrossAllScreensMeetFortyEightUnitFloor() {
        for (cfg in viewports) {
            val l = BannerLayout().apply { recompute(cfg.worldW, cfg.worldH, cfg.safeTop, cfg.safeBottom, cfg.safeLeft, cfg.safeRight) }
            val allTargets = mutableListOf(
                "titleCampaignBtn" to l.titleCampaignBtn,
                "titleCustomBtn" to l.titleCustomBtn,
                "titleSettingsBtn" to l.titleSettingsBtn,
                "titleAboutBtn" to l.titleAboutBtn,
                "campaignBackBtn" to l.campaignBackBtn,
                "campaignLaunchBtn" to l.campaignLaunchBtn,
                "customSeedPrevBtn" to l.customSeedPrevBtn,
                "customSeedNextBtn" to l.customSeedNextBtn,
                "customBiomeBtn" to l.customBiomeBtn,
                "customCommanderBtn" to l.customCommanderBtn,
                "customSupplyBtn" to l.customSupplyBtn,
                "customFortBtn" to l.customFortBtn,
                "customWaterBtn" to l.customWaterBtn,
                "customMountainBtn" to l.customMountainBtn,
                "customFogBtn" to l.customFogBtn,
                "customBackBtn" to l.customBackBtn,
                "customLaunchBtn" to l.customLaunchBtn,
                "overviewBtn" to l.overviewBtn,
                "pauseBtn" to l.pauseBtn,
                "settingsBtn" to l.settingsBtn,
                "encounterCommandBtn" to l.encounterCommandBtn,
                "encounterAutoBtn" to l.encounterAutoBtn,
                "encounterRetreatBtn" to l.encounterRetreatBtn,
                "stratSplitBtn" to l.stratSplitBtn,
                "stratJoinBtn" to l.stratJoinBtn,
                "stratFormationBtn" to l.stratFormationBtn,
                "stratHaltBtn" to l.stratHaltBtn,
                "stratOverviewBtn" to l.stratOverviewBtn,
                "knightAdvanceBtn" to l.knightAdvanceBtn,
                "knightHoldBtn" to l.knightHoldBtn,
                "barbAdvanceBtn" to l.barbAdvanceBtn,
                "barbHoldBtn" to l.barbHoldBtn,
                "archerVolleyBtn" to l.archerVolleyBtn,
                "archerHoldFireBtn" to l.archerHoldFireBtn,
                "tacticalFormationBtn" to l.tacticalFormationBtn,
                "tacticalRetreatAllBtn" to l.tacticalRetreatAllBtn,
                "pausePrimaryBtn" to l.pausePrimaryBtn,
                "pauseSecondaryBtn" to l.pauseSecondaryBtn,
                "pauseTertiaryBtn" to l.pauseTertiaryBtn,
                "pauseQuaternaryBtn" to l.pauseQuaternaryBtn,
                "endPrimaryBtn" to l.endPrimaryBtn,
                "endSecondaryBtn" to l.endSecondaryBtn,
                "setAudioStyleBtn" to l.setAudioStyleBtn,
                "setMusicBtn" to l.setMusicBtn,
                "setSfxBtn" to l.setSfxBtn,
                "setHapticsBtn" to l.setHapticsBtn,
                "setRulesetBtn" to l.setRulesetBtn,
                "setAutoPauseBtn" to l.setAutoPauseBtn,
                "setReducedMotionBtn" to l.setReducedMotionBtn,
                "setAboutBtn" to l.setAboutBtn,
                "setResetBtn" to l.setResetBtn,
                "setCloseBtn" to l.setCloseBtn,
                "setModalCloseXBtn" to l.setModalCloseXBtn,
                "aboutPrivacyBtn" to l.aboutPrivacyBtn,
                "aboutRateBtn" to l.aboutRateBtn,
                "aboutCloseBtn" to l.aboutCloseBtn,
                "aboutModalCloseXBtn" to l.aboutModalCloseXBtn,
                "resetCancelBtn" to l.resetCancelBtn,
                "resetConfirmBtn" to l.resetConfirmBtn,
                "formationGridRect" to l.formationGridRect,
                "formationCloseBtn" to l.formationCloseBtn,
                "splitKnightsMinus" to l.splitKnightsMinus,
                "splitKnightsPlus" to l.splitKnightsPlus,
                "splitBarbMinus" to l.splitBarbMinus,
                "splitBarbPlus" to l.splitBarbPlus,
                "splitArchMinus" to l.splitArchMinus,
                "splitArchPlus" to l.splitArchPlus,
                "splitSpyMinus" to l.splitSpyMinus,
                "splitSpyPlus" to l.splitSpyPlus,
                "splitCancelBtn" to l.splitCancelBtn,
                "splitConfirmBtn" to l.splitConfirmBtn,
            )
            l.speedButtons.forEachIndexed { idx, rect -> allTargets += "speedButton[$idx]" to rect }
            l.rosterChips.forEachIndexed { idx, rect -> allTargets += "rosterChip[$idx]" to rect }
            l.campaignCardRects.forEachIndexed { idx, rect -> allTargets += "campaignCard[$idx]" to rect }
            l.formationSlotRects.forEachIndexed { idx, rect -> allTargets += "formationSlot[$idx]" to rect }

            for ((name, rect) in allTargets) {
                assertMinTouchTarget(cfg.tag, name, rect)
            }
        }
    }

    @Test
    fun settingsModalTextFitsRowsAndNeverOverlaps() {
        for (cfg in viewports) {
            val l = BannerLayout().apply { recompute(cfg.worldW, cfg.worldH, cfg.safeTop, cfg.safeBottom, cfg.safeLeft, cfg.safeRight) }
            val card = l.settingsCard

            val rowLabels = listOf(
                Triple(l.setAudioStyleBtn, AudioStyle.entries.map { "STYLE: ${it.displayName}" }, BannerTypography.SETTINGS_ROW_LONG),
                Triple(l.setMusicBtn, listOf("MUSIC"), BannerTypography.SETTINGS_ROW_TOGGLE),
                Triple(l.setSfxBtn, listOf("SFX"), BannerTypography.SETTINGS_ROW_TOGGLE),
                Triple(l.setHapticsBtn, listOf("HAPTICS"), BannerTypography.SETTINGS_ROW_TOGGLE),
                Triple(l.setRulesetBtn, Ruleset.entries.map { "RULES: ${it.displayName}" }, BannerTypography.SETTINGS_ROW_LONG),
                Triple(l.setAutoPauseBtn, listOf("AUTO-PAUSE"), BannerTypography.SETTINGS_ROW_LONG),
                Triple(l.setReducedMotionBtn, listOf("REDUCED MOTION"), BannerTypography.SETTINGS_ROW_LONG),
                Triple(l.setAboutBtn, listOf("ABOUT ART OF WAR"), BannerTypography.SETTINGS_ROW_LONG),
                Triple(l.setResetBtn, listOf("RESET SAVE"), BannerTypography.SETTINGS_RESET_BTN),
                Triple(l.setCloseBtn, listOf("DONE"), BannerTypography.SETTINGS_DONE_BTN),
            )
            val toggleRowBtns = setOf(l.setMusicBtn, l.setSfxBtn, l.setHapticsBtn, l.setAutoPauseBtn, l.setReducedMotionBtn)
            val leadingIconBtns = setOf(l.setAudioStyleBtn, l.setRulesetBtn, l.setAboutBtn)
            val elements = mutableListOf<Pair<String, SimRect>>()
            for ((btn, labels, scale) in rowLabels) {
                assertTrue("${cfg.tag}: button $btn inside settings card $card", inside(btn, card, 12f, 12f))
                for (text in labels) {
                    val box = when {
                        btn in toggleRowBtns || btn in leadingIconBtns -> leftInkBox(text, btn.x + 48f, btn.centerY, scale)
                        else -> centeredInkBox(text, btn.centerX, btn.centerY, scale)
                    }
                    val padRight = if (btn in toggleRowBtns) 68f else 8f
                    assertTrue(
                        "${cfg.tag}: Settings '$text' ($box) must fit inside $btn with icon/switch clearance",
                        box.x >= btn.x + 8f && box.x + box.w <= btn.x + btn.w - padRight,
                    )
                }
                elements += labels.first() to btn
            }

            val titleBox = centeredInkBox("SETTINGS", card.centerX, l.settingsTitleY, BannerTypography.SETTINGS_TITLE)
            val audioHdr = leftInkBox("AUDIO & FEEDBACK", l.setAudioStyleBtn.x, l.settingsSectionHeaderY, BannerTypography.SETTINGS_SECTION_HEADER)
            val gameHdr = leftInkBox("GAMEPLAY & ACCESSIBILITY", l.setRulesetBtn.x, l.settingsSectionHeaderY, BannerTypography.SETTINGS_SECTION_HEADER)
            assertTrue("${cfg.tag}: Settings title inside card", inside(titleBox, card, 12f, 8f))
            assertTrue("${cfg.tag}: Audio header inside card", inside(audioHdr, card, 12f, 8f))
            assertTrue("${cfg.tag}: Gameplay header inside card", inside(gameHdr, card, 12f, 8f))
            assertTrue("${cfg.tag}: Settings close X inside card", inside(l.setModalCloseXBtn, card, 6f, 6f))

            elements += "title" to titleBox
            elements += "closeX" to l.setModalCloseXBtn
            elements += "audioHdr" to audioHdr
            elements += "gameHdr" to gameHdr
            assertNoOverlaps("${cfg.tag}-Settings", elements)
        }
    }

    @Test
    fun aboutModalTextFitsCardAndNeverOverlaps() {
        for (cfg in viewports) {
            val l = BannerLayout().apply { recompute(cfg.worldW, cfg.worldH, cfg.safeTop, cfg.safeBottom, cfg.safeLeft, cfg.safeRight) }
            val card = l.aboutCard

            val logoBox = SimRect(card.centerX - 35f, l.aboutLogoBottomY, 70f, 70f)
            val nameBox = centeredInkBox("ART OF WAR: BANNER & BLADE", card.centerX, l.aboutAppNameY, BannerTypography.ABOUT_APP_NAME)
            val verBox = centeredInkBox("v10.10.10 (1000) | MIT License", card.centerX, l.aboutVersionY, BannerTypography.ABOUT_VERSION)
            val trustText = centeredInkBox("Offline - Ad-free - No data collected", l.aboutTrustPill.centerX, l.aboutTrustPill.centerY, BannerTypography.ABOUT_TRUST)
            val studioBox = centeredInkBox("Happy Puppy Apps | Homage to 1984 Tactical RTT", card.centerX, l.aboutStudioY, BannerTypography.ABOUT_STUDIO)
            val privText = centeredInkBox("PRIVACY POLICY", l.aboutPrivacyBtn.centerX, l.aboutPrivacyBtn.centerY, BannerTypography.ABOUT_ACTION_BTN)
            val rateText = centeredInkBox("RATE ON PLAY", l.aboutRateBtn.centerX, l.aboutRateBtn.centerY, BannerTypography.ABOUT_ACTION_BTN)
            val closeText = centeredInkBox("CLOSE", l.aboutCloseBtn.centerX, l.aboutCloseBtn.centerY, BannerTypography.ABOUT_CLOSE_BTN)

            for ((label, box) in listOf("logo" to logoBox, "name" to nameBox, "version" to verBox, "studio" to studioBox)) {
                assertTrue("${cfg.tag}: About $label $box must fit inside card $card", inside(box, card, 16f, 8f))
            }
            assertTrue("${cfg.tag}: About trust text fits pill", inside(trustText, l.aboutTrustPill, padX = 12f, padY = 4f))
            assertTrue("${cfg.tag}: About PRIVACY POLICY fits button", inside(privText, l.aboutPrivacyBtn, padX = 10f, padY = 4f))
            assertTrue("${cfg.tag}: About RATE ON PLAY fits button", inside(rateText, l.aboutRateBtn, padX = 10f, padY = 4f))
            assertTrue("${cfg.tag}: About CLOSE fits button", inside(closeText, l.aboutCloseBtn, padX = 10f, padY = 4f))

            assertNoOverlaps(
                "${cfg.tag}-About",
                listOf(
                    "closeX" to l.aboutModalCloseXBtn,
                    "logo" to logoBox,
                    "name" to nameBox,
                    "version" to verBox,
                    "trustPill" to l.aboutTrustPill,
                    "studio" to studioBox,
                    "privacyBtn" to l.aboutPrivacyBtn,
                    "rateBtn" to l.aboutRateBtn,
                    "closeBtn" to l.aboutCloseBtn,
                ),
            )
        }
    }

    @Test
    fun campaignCardsFitAllTenTitlesCommandersAndMetadataWithoutOverlap() {
        for (cfg in viewports) {
            val l = BannerLayout().apply { recompute(cfg.worldW, cfg.worldH, cfg.safeTop, cfg.safeBottom, cfg.safeLeft, cfg.safeRight) }
            val worldBounds = SimRect(0f, 0f, cfg.worldW, cfg.worldH)

            val headerBox = centeredInkBox("SELECT CAMPAIGN THEATER", l.usableCenterX, l.campaignHeaderY, BannerTypography.CAMPAIGN_HEADER)
            assertTrue("${cfg.tag}: campaign header inside screen", inside(headerBox, worldBounds, 12f, 4f))

            val screenElements = mutableListOf<Pair<String, SimRect>>(
                "header" to headerBox,
                "backBtn" to l.campaignBackBtn,
                "launchBtn" to l.campaignLaunchBtn,
            )

            for (i in CampaignCatalog.campaigns.indices) {
                val camp = CampaignCatalog.campaigns[i]
                val rect = l.campaignCardRects[i]
                assertTrue("${cfg.tag}: campaign card $i inside screen", inside(rect, worldBounds, 8f, 4f))
                screenElements += "card$i" to rect

                val topMetaY = rect.y + rect.h - 15f
                val idBox = leftInkBox("#${camp.id}", rect.x + 8f, topMetaY, BannerTypography.CAMPAIGN_CARD_ID)
                // Locked cards draw a vector padlock at (rect.x + rect.w - 16f, topMetaY, scale = 0.72f)
                val padlockW = 16.4f * 0.72f
                val padlockH = 20.0f * 0.72f
                val padlockBox = SimRect(rect.x + rect.w - 16f - padlockW * 0.5f, topMetaY - padlockH * 0.5f, padlockW, padlockH)
                val portraitBox = SimRect(rect.centerX - 23f, rect.y + 62f, 46f, 46f)
                val cardTitle = camp.title.take(20)
                val titleScale = BannerTypography.fitScale(textWidth(cardTitle, BannerTypography.CAMPAIGN_CARD_TITLE), rect.w - 8f, BannerTypography.CAMPAIGN_CARD_TITLE)
                val cmdrScale = BannerTypography.fitScale(textWidth(camp.commander.displayName, BannerTypography.CAMPAIGN_CARD_COMMANDER), rect.w - 8f, BannerTypography.CAMPAIGN_CARD_COMMANDER)
                val titleBox = centeredInkBox(cardTitle, rect.centerX, rect.y + 44f, titleScale)
                val cmdrBox = centeredInkBox(camp.commander.displayName, rect.centerX, rect.y + 18f, cmdrScale)

                assertTrue("${cfg.tag}: #${camp.id} inside card", inside(idBox, rect, 4f, 2f))
                assertTrue("${cfg.tag}: Padlock badge inside card", inside(padlockBox, rect, 4f, 2f))
                assertTrue("${cfg.tag}: '${camp.title}' ($titleBox) fits card $rect", inside(titleBox, rect, 4f, 2f))
                assertTrue("${cfg.tag}: '${camp.commander.displayName}' ($cmdrBox) fits card $rect", inside(cmdrBox, rect, 4f, 2f))

                assertNoOverlaps(
                    "${cfg.tag}-CampaignCard#${camp.id}",
                    listOf(
                        "id" to idBox,
                        "padlock" to padlockBox,
                        "portrait" to portraitBox,
                        "title" to titleBox,
                        "commander" to cmdrBox,
                    ),
                )

                val lessonText = "${camp.title} (${camp.biomeLabel}) - ${camp.lesson}"
                val lessonScale = BannerTypography.fitScale(
                    textWidth(lessonText, BannerTypography.CAMPAIGN_LESSON),
                    l.usableW - 24f,
                    BannerTypography.CAMPAIGN_LESSON,
                )
                val lessonBox = centeredInkBox(lessonText, l.usableCenterX, l.campaignLessonY, lessonScale)
                assertTrue("${cfg.tag}: lesson '$lessonText' fits screen", inside(lessonBox, worldBounds, 12f, 4f))
                assertFalse("${cfg.tag}: lesson overlaps card $i", overlaps(lessonBox, rect))
                assertFalse("${cfg.tag}: lesson overlaps back", overlaps(lessonBox, l.campaignBackBtn))
                assertFalse("${cfg.tag}: lesson overlaps launch", overlaps(lessonBox, l.campaignLaunchBtn))
            }

            assertNoOverlaps("${cfg.tag}-CampaignScreen", screenElements)
        }
    }

    @Test
    fun tacticalRailAndFormationModalFitLabelsAndPreventOverlap() {
        for (cfg in viewports) {
            val l = BannerLayout().apply { recompute(cfg.worldW, cfg.worldH, cfg.safeTop, cfg.safeBottom, cfg.safeLeft, cfg.safeRight) }

            // Tactical bottom rail icon-only buttons (dual-glyph & single-glyph containment + >= 8u gaps)
            val dualGlyphW = 55f
            val singleGlyphW = 26f
            val glyphH = 26f
            val tacticalButtons = listOf(
                Triple("knightAdvance", l.knightAdvanceBtn, dualGlyphW),
                Triple("knightHold", l.knightHoldBtn, dualGlyphW),
                Triple("barbAdvance", l.barbAdvanceBtn, dualGlyphW),
                Triple("barbHold", l.barbHoldBtn, dualGlyphW),
                Triple("archerVolley", l.archerVolleyBtn, singleGlyphW),
                Triple("archerHoldFire", l.archerHoldFireBtn, singleGlyphW),
                Triple("tacticalFormation", l.tacticalFormationBtn, singleGlyphW),
                Triple("tacticalRetreatAll", l.tacticalRetreatAllBtn, dualGlyphW),
            )
            for ((name, btn, iconW) in tacticalButtons) {
                val glyphBox = SimRect(btn.centerX - iconW * 0.5f, btn.centerY - glyphH * 0.5f, iconW, glyphH)
                assertTrue(
                    "${cfg.tag}: Tactical icon '$name' ($glyphBox) fits $btn with >= 8u padding",
                    inside(glyphBox, btn, padX = 8f, padY = 8f),
                )
            }
            assertNoOverlaps("${cfg.tag}-TacticalRail", tacticalButtons.map { it.first to it.second })

            // Formation modal 2-column slots + grid + hint + apply
            val fCard = l.formationCard
            val fElements = mutableListOf<Pair<String, SimRect>>()
            val titleBox = centeredInkBox("FORMATIONS (1-5 PRESET, 6-9 CUSTOM DRAG)", fCard.centerX, l.formationTitleY, BannerTypography.FORMATION_TITLE)
            val pHdr = leftInkBox("PRESETS (1-5)", l.formationSlotRects[0].x, l.formationColHeaderY, BannerTypography.FORMATION_COL_HEADER)
            val cHdr = leftInkBox("CUSTOM (6-9)", l.formationSlotRects[5].x, l.formationColHeaderY, BannerTypography.FORMATION_COL_HEADER)
            val hintBox = centeredInkBox("Select slots 6-9 to customize positions", l.formationGridRect.centerX, l.formationHintY, BannerTypography.FORMATION_HINT)
            val applyText = centeredInkBox("APPLY", l.formationCloseBtn.centerX, l.formationCloseBtn.centerY, BannerTypography.FORMATION_APPLY_BTN)

            assertTrue("${cfg.tag}: Formation title fits card", inside(titleBox, fCard, 12f, 6f))
            assertTrue("${cfg.tag}: Formation presets header fits card", inside(pHdr, fCard, 12f, 6f))
            assertTrue("${cfg.tag}: Formation custom header fits card", inside(cHdr, fCard, 12f, 6f))
            assertTrue("${cfg.tag}: Formation hint fits card", inside(hintBox, fCard, 12f, 6f))
            assertTrue("${cfg.tag}: Formation APPLY fits button", inside(applyText, l.formationCloseBtn, 10f, 4f))

            fElements += "title" to titleBox
            fElements += "presetHdr" to pHdr
            fElements += "customHdr" to cHdr
            fElements += "grid" to l.formationGridRect
            fElements += "hint" to hintBox
            fElements += "applyBtn" to l.formationCloseBtn

            for (i in FormationId.entries.indices) {
                val f = FormationId.entries[i]
                val slot = l.formationSlotRects[i]
                assertTrue("${cfg.tag}: formation slot $i inside card", inside(slot, fCard, 12f, 12f))
                val labelBox = centeredInkBox(f.label, slot.centerX, slot.centerY, BannerTypography.FORMATION_SLOT)
                assertTrue(
                    "${cfg.tag}: Formation slot '${f.label}' ($labelBox) fits $slot",
                    inside(labelBox, slot, padX = 10f, padY = 4f),
                )
                fElements += "slot$i" to slot
            }
            assertNoOverlaps("${cfg.tag}-FormationModal", fElements)
        }
    }

    @Test
    fun strategicRosterChipsEncounterBannerAndTopHudNeverOverlap() {
        val allCampaignSquadNames = CampaignCatalog.campaigns.flatMap { spec ->
            spec.initialSquadsFactory().filter { it.side == Side.PLAYER }.map { it.name }
        } + listOf("Alpha", "Bravo", "River Raiders", "Wall Garrison")

        for (cfg in viewports) {
            val l = BannerLayout().apply { recompute(cfg.worldW, cfg.worldH, cfg.safeTop, cfg.safeBottom, cfg.safeLeft, cfg.safeRight) }
            val flagsBox = leftInkBox("FLAGS 10-10", l.overviewBtn.x + l.overviewBtn.w + 14f, l.topHudRect.centerY, BannerTypography.HUD_FLAGS)
            val spanLeft = flagsBox.x + flagsBox.w + 10f
            val spanRight = l.speedButtons[0].x - 10f
            val availSelW = (spanRight - spanLeft).coerceAtLeast(40f)

            for (name in allCampaignSquadNames) {
                val selInfo = "$name: K10 B2 A1 S1 F100 C100"
                val selScale = BannerTypography.fitScale(textWidth(selInfo, BannerTypography.HUD_SQUAD_INFO), availSelW, BannerTypography.HUD_SQUAD_INFO)
                val selBox = centeredInkBox(selInfo, (spanLeft + spanRight) * 0.5f, l.topHudRect.centerY, selScale)
                val topElements = mutableListOf<Pair<String, SimRect>>(
                    "overviewBtn" to l.overviewBtn,
                    "pauseBtn" to l.pauseBtn,
                    "settingsBtn" to l.settingsBtn,
                    "flags" to flagsBox,
                    "squadInfo($name)" to selBox,
                )
                l.speedButtons.forEachIndexed { idx, rect -> topElements += "speed$idx" to rect }
                assertNoOverlaps("${cfg.tag}-StrategicTopHud($name)", topElements)
            }

            // Physical 64u hit rects in top HUD must not overlap each other
            val topHitElements = mutableListOf<Pair<String, SimRect>>(
                "overviewHit" to BannerLayout.touchHitRect(l.overviewBtn),
                "pauseHit" to BannerLayout.touchHitRect(l.pauseBtn),
                "settingsHit" to BannerLayout.touchHitRect(l.settingsBtn),
            )
            l.speedButtons.forEachIndexed { idx, rect -> topHitElements += "speedHit$idx" to BannerLayout.touchHitRect(rect) }
            assertNoOverlaps("${cfg.tag}-TopHudHitRects", topHitElements)

            for (i in 0 until 3) {
                val gap = l.speedButtons[i + 1].x - (l.speedButtons[i].x + l.speedButtons[i].w)
                assertTrue("${cfg.tag}: speed button gap $gap < 8f", gap >= 8f)
            }
            assertTrue(
                "${cfg.tag}: pause/settings gap < 8f",
                l.settingsBtn.x - (l.pauseBtn.x + l.pauseBtn.w) >= 8f,
            )

            // All toast messages fit inside dynamically sized toast pill and never overlap roster chips or encounter banner
            val toastMessages = listOf(
                "Cannot split squad (20-squad cap or invalid count)",
                "Move an ally adjacent (<=14 cap) to join",
                "Select slots 6-9 to customize positions",
                "Clear Campaign #9 to unlock!",
                "Enabled by Android system settings",
            )
            for (msg in toastMessages) {
                val naturalW = textWidth(msg, BannerTypography.TOAST_TEXT)
                val toastPill = l.toastRectForTextWidth(naturalW)
                val toastScale = BannerTypography.fitScale(naturalW, toastPill.w - 24f, BannerTypography.TOAST_TEXT)
                val toastInk = centeredInkBox(msg, toastPill.centerX, toastPill.centerY, toastScale)
                assertTrue("${cfg.tag}: toast '$msg' must fit inside $toastPill", inside(toastInk, toastPill, padX = 8f, padY = 2f))
                assertFalse("${cfg.tag}: toast overlaps encounterCard", overlaps(toastPill, l.encounterCard))
                assertFalse("${cfg.tag}: toast overlaps bottomRailRect", overlaps(toastPill, l.bottomRailRect))
                assertFalse("${cfg.tag}: toast overlaps topHudRect", overlaps(toastPill, l.topHudRect))
                for (chip in l.rosterChips) {
                    assertFalse("${cfg.tag}: toast overlaps rosterChip $chip", overlaps(toastPill, chip))
                }
            }

            val stripElements = mutableListOf<Pair<String, SimRect>>("encounterCard" to l.encounterCard)
            for (i in l.rosterChips.indices) {
                val chip = l.rosterChips[i]
                val labelBox = centeredInkBox("S${i + 1}:14", chip.centerX, chip.centerY, BannerTypography.HUD_ROSTER_CHIP)
                assertTrue("${cfg.tag}: roster chip $i label fits $chip", inside(labelBox, chip, padX = 6f, padY = 4f))
                assertFalse("${cfg.tag}: roster chip $i overlaps topHudRect", overlaps(chip, l.topHudRect))
                assertFalse("${cfg.tag}: roster chip $i hit overlaps topHud button hit", overlaps(BannerLayout.touchHitRect(chip), BannerLayout.touchHitRect(l.overviewBtn)))
                stripElements += "chip$i" to chip
            }
            assertNoOverlaps("${cfg.tag}-RosterVsEncounter", stripElements)

            // Strategic bottom rail Tier 2 icon + label lockups fit with >= 8u horizontal padding
            val railIconDiam = 18f
            val railGap = 7f
            val stratRailChecks = listOf(
                Triple("SPLIT", l.stratSplitBtn, BannerTypography.HUD_STRAT_RAIL_BTN),
                Triple("JOIN", l.stratJoinBtn, BannerTypography.HUD_STRAT_RAIL_BTN),
                Triple("FORM", l.stratFormationBtn, BannerTypography.HUD_STRAT_RAIL_BTN),
                Triple("HALT", l.stratHaltBtn, BannerTypography.HUD_STRAT_RAIL_BTN),
                Triple("OVERVIEW", l.stratOverviewBtn, BannerTypography.HUD_STRAT_OVERVIEW_BTN),
            )
            for ((label, btn, baseScale) in stratRailChecks) {
                val maxTextW = (btn.w - 16f - railIconDiam - railGap).coerceAtLeast(24f)
                val sc = BannerTypography.fitScale(textWidth(label, baseScale), maxTextW, baseScale)
                val lockupW = railIconDiam + railGap + textWidth(label, sc)
                val lockupBox = SimRect(btn.centerX - lockupW * 0.5f, btn.centerY - 12f, lockupW, 24f)
                assertTrue("${cfg.tag}: Strategic rail '$label' icon+label fits $btn", inside(lockupBox, btn, padX = 7.5f, padY = 6f))
            }

            // Encounter banner Tier 2 icon + label lockups fit with >= 8u horizontal padding
            val encIconDiam = 16f
            val encGap = 6f
            val encChecks = listOf(
                "COMMAND" to l.encounterCommandBtn,
                "AUTO" to l.encounterAutoBtn,
                "RETREAT" to l.encounterRetreatBtn,
            )
            for ((label, btn) in encChecks) {
                val maxTextW = (btn.w - 16f - encIconDiam - encGap).coerceAtLeast(24f)
                val sc = BannerTypography.fitScale(textWidth(label, BannerTypography.ENCOUNTER_BTN), maxTextW, BannerTypography.ENCOUNTER_BTN)
                val lockupW = encIconDiam + encGap + textWidth(label, sc)
                val lockupBox = SimRect(btn.centerX - lockupW * 0.5f, btn.centerY - 12f, lockupW, 24f)
                assertTrue("${cfg.tag}: Encounter '$label' icon+label fits $btn", inside(lockupBox, btn, padX = 7.5f, padY = 6f))
            }

            // Half-speed button (.5x) stacked play glyph + micro-badge fits without overlap
            val halfBtn = l.speedButtons[1]
            val halfIconBox = SimRect(halfBtn.centerX - 6f, halfBtn.centerY + 9f - 6f, 12f, 12f)
            val halfLabelBox = centeredInkBox(".5x", halfBtn.centerX, halfBtn.centerY - 12f, 0.40f)
            assertTrue("${cfg.tag}: .5x icon inside button", inside(halfIconBox, halfBtn, padX = 4f, padY = 4f))
            assertTrue("${cfg.tag}: .5x badge inside button", inside(halfLabelBox, halfBtn, padX = 4f, padY = 4f))
            assertFalse("${cfg.tag}: .5x icon overlaps .5x badge", overlaps(halfIconBox, halfLabelBox))

            // Settings modal physical hit rects never overlap each other
            val settingsHits = listOf(
                "audioStyle" to BannerLayout.touchHitRect(l.setAudioStyleBtn),
                "music" to BannerLayout.touchHitRect(l.setMusicBtn),
                "sfx" to BannerLayout.touchHitRect(l.setSfxBtn),
                "haptics" to BannerLayout.touchHitRect(l.setHapticsBtn),
                "ruleset" to BannerLayout.touchHitRect(l.setRulesetBtn),
                "autoPause" to BannerLayout.touchHitRect(l.setAutoPauseBtn),
                "reducedMotion" to BannerLayout.touchHitRect(l.setReducedMotionBtn),
                "about" to BannerLayout.touchHitRect(l.setAboutBtn),
                "reset" to BannerLayout.touchHitRect(l.setResetBtn),
                "close" to BannerLayout.touchHitRect(l.setCloseBtn),
                "closeX" to BannerLayout.touchHitRect(l.setModalCloseXBtn),
            )
            assertNoOverlaps("${cfg.tag}-SettingsHitRects", settingsHits)

            // Formation modal slot hit rects never overlap each other or APPLY hit rect
            val formationHits = l.formationSlotRects.mapIndexed { idx, r -> "slotHit$idx" to BannerLayout.touchHitRect(r) } +
                listOf("applyHit" to BannerLayout.touchHitRect(l.formationCloseBtn))
            assertNoOverlaps("${cfg.tag}-FormationHitRects", formationHits)

            // Title screen containment and non-overlap
            val tCard = l.titleCard
            val titleElements = listOf(
                "eyebrow" to centeredInkBox("ART OF WAR", tCard.centerX, tCard.y + tCard.h - 32f, BannerTypography.TITLE_EYEBROW),
                "hero" to centeredInkBox("BANNER & BLADE", tCard.centerX, tCard.y + tCard.h - 68f, BannerTypography.TITLE_HERO),
                "subtitle" to centeredInkBox("16-BIT TACTICAL MANEUVER WARFARE", tCard.centerX, tCard.y + tCard.h - 108f, BannerTypography.TITLE_SUBTITLE),
                "quote" to centeredInkBox("\"Know terrain, guard supply, strike as one.\"", tCard.centerX, tCard.y + tCard.h - 140f, BannerTypography.TITLE_QUOTE),
                "campaignBtn" to l.titleCampaignBtn,
                "customBtn" to l.titleCustomBtn,
                "settingsBtn" to l.titleSettingsBtn,
                "aboutBtn" to l.titleAboutBtn,
            )
            assertNoOverlaps("${cfg.tag}-Title", titleElements)
        }
    }
}
