package com.happypuppy.bannerandblade.sim

import com.happypuppy.bannerandblade.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveCodecAndContrastTest {

    @Test
    fun saveCodecRoundTripsProgressSettingsAndCustomFormations() {
        val original = SaveData(
            unlockedCampaignId = 7,
            campaignStars = mutableMapOf(1 to 3, 2 to 2, 5 to 1),
            settings = GameSettings(
                audioStyle = AudioStyle.PC_SPEAKER_1984,
                musicEnabled = false,
                sfxEnabled = true,
                hapticsEnabled = false,
                ruleset = Ruleset.CLASSIC_1984,
                autoPauseOnEncounter = false,
                reducedMotion = true,
            ),
            customFormations = SaveData.defaultCustomFormations().apply {
                this[FormationId.CUSTOM_6] = CustomFormationLayout(FormationId.CUSTOM_6, 0.85f, 0.25f, 0.90f, 0.75f, 0.15f, 0.50f)
            },
        )
        val encoded = BannerSaveCodec.encode(original)
        val decoded = BannerSaveCodec.decode(encoded)

        assertEquals(7, decoded.unlockedCampaignId)
        assertEquals(3, decoded.campaignStars[1])
        assertEquals(2, decoded.campaignStars[2])
        assertEquals(AudioStyle.PC_SPEAKER_1984, decoded.settings.audioStyle)
        assertFalse(decoded.settings.musicEnabled)
        assertEquals(Ruleset.CLASSIC_1984, decoded.settings.ruleset)
        assertTrue(decoded.settings.reducedMotion)
        assertEquals(0.85f, decoded.customFormations[FormationId.CUSTOM_6]!!.knightX, 0.001f)
    }

    @Test
    fun saveCodecFallsBackSafelyOnCorruptOrEmptyInput() {
        val empty = BannerSaveCodec.decode("")
        assertEquals(1, empty.unlockedCampaignId)
        assertTrue(empty.settings.musicEnabled)

        val corrupt = BannerSaveCodec.decode("GARBAGE\nunlocked=abc\nstars=999:99")
        assertEquals(1, corrupt.unlockedCampaignId)
        assertEquals(Ruleset.TACTICAL_16BIT, corrupt.settings.ruleset)
    }

    @Test
    fun saveCodecClampsOutOfRangeValuesSafely() {
        val raw = "BNB1\nunlocked=999\nstars=1:9\nform_CUSTOM_6=9.9,-2.0,0.5,0.5,0.2,0.5\n"
        val decoded = BannerSaveCodec.decode(raw)
        assertEquals(CampaignCatalog.campaigns.size, decoded.unlockedCampaignId)
        assertEquals(3, decoded.campaignStars[1])
        val c6 = decoded.customFormations[FormationId.CUSTOM_6]!!
        assertTrue(c6.knightX in 0.05f..0.95f)
        assertTrue(c6.knightY in 0.10f..0.90f)
    }

    @Test
    fun optionATextColorsMeetWcagAaFourPointFiveToOne() {
        val surfaces = listOf("#0B1020", "#11182C", "#18223D")
        for (bg in surfaces) {
            val primaryRatio = WcagContrast.ratio("#F8FAFC", bg)
            val secondaryRatio = WcagContrast.ratio("#94A3B8", bg)
            assertTrue("Primary text contrast $primaryRatio < 4.5 on $bg", primaryRatio >= 4.5)
            assertTrue("Secondary text contrast $secondaryRatio < 4.5 on $bg", secondaryRatio >= 4.5)
        }
    }

    @Test
    fun optionAAccentsMeetThreeToOneUiContrast() {
        val accents = listOf("#22D3EE", "#F59E0B", "#FB7185", "#34D399")
        val surfaces = listOf("#0B1020", "#11182C", "#18223D")
        for (accent in accents) {
            for (bg in surfaces) {
                val r = WcagContrast.ratio(accent, bg)
                assertTrue("Accent $accent contrast $r < 3.0 on $bg", r >= 3.0)
            }
        }
    }

    @Test
    fun layoutEnforcesMinimumFortyEightUnitTouchTargetsAndEightUnitGaps() {
        val layout = BannerLayout()
        layout.recompute(960f, 540f, safeTopInset = 0f, safeBottomInset = 0f)

        val buttons = listOf(
            layout.overviewBtn,
            layout.pauseBtn,
            layout.settingsBtn,
            layout.stratSplitBtn,
            layout.stratJoinBtn,
            layout.stratFormationBtn,
            layout.stratHaltBtn,
            layout.stratOverviewBtn,
            layout.knightAdvanceBtn,
            layout.knightHoldBtn,
            layout.barbAdvanceBtn,
            layout.barbHoldBtn,
            layout.archerVolleyBtn,
            layout.archerHoldFireBtn,
            layout.tacticalFormationBtn,
            layout.tacticalRetreatAllBtn,
        )
        for (btn in buttons) {
            assertTrue("Width ${btn.w} < 48", btn.w >= 48f)
            assertTrue("Height ${btn.h} < 48", btn.h >= 48f)
        }
        assertTrue(layout.stratJoinBtn.x - (layout.stratSplitBtn.x + layout.stratSplitBtn.w) >= 8f)
    }

    @Test
    fun startupSplashControllerHonorsTimingAndTapToSkip() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        splash.step(0.05f, reducedMotion = false)
        assertTrue(splash.contentAlpha > 0f)
        assertTrue(splash.skip())
        assertFalse(splash.isActive)
    }

    @Test
    fun startupSplashControllerDisablesScaleAnimationWhenReducedMotionEnabled() {
        val splash = StartupSplashController()
        splash.step(0.05f, reducedMotion = true)
        assertEquals(1f, splash.contentScale, 0.001f)
        assertEquals(1f, splash.contentAlpha, 0.001f)
    }

    @Test
    fun horizontalSafeInsetsKeepAllHudControlsInsideSafeBounds() {
        val layout = BannerLayout()
        val left = 44f
        val right = 44f
        val top = 18f
        val bottom = 18f
        layout.recompute(1200f, 540f, safeTopInset = top, safeBottomInset = bottom, safeLeftInset = left, safeRightInset = right)

        val hudControls = listOf(
            layout.overviewBtn,
            layout.pauseBtn,
            layout.settingsBtn,
            layout.stratSplitBtn,
            layout.stratJoinBtn,
            layout.stratFormationBtn,
            layout.stratHaltBtn,
            layout.stratOverviewBtn,
            layout.campaignBackBtn,
            layout.campaignLaunchBtn,
            layout.customBackBtn,
            layout.customLaunchBtn,
            layout.encounterCommandBtn,
            layout.encounterAutoBtn,
            layout.encounterRetreatBtn,
        ) + layout.speedButtons.toList() + layout.rosterChips.toList()

        for (btn in hudControls) {
            assertTrue("Control $btn violates left safe inset $left", btn.x >= left - 0.01f)
            assertTrue("Control $btn violates right safe inset ${1200f - right}", btn.x + btn.w <= 1200f - right + 0.01f)
            assertTrue("Control $btn violates bottom safe inset $bottom", btn.y >= bottom - 0.01f)
            assertTrue("Control $btn violates top safe inset ${540f - top}", btn.y + btn.h <= 540f - top + 0.01f)
        }
    }

    @Test
    fun physicalTouchHitRectsMeetFortyEightDpEquivalentOnPhoneHeight() {
        // On Pixel_10 (411.4dp landscape height -> 540u), 48dp = 63.0u; touchHitRect enforces >= 64u (48.7dp).
        val layout = BannerLayout()
        layout.recompute(1212f, 540f, safeTopInset = 18f, safeBottomInset = 18f, safeLeftInset = 44f, safeRightInset = 44f)
        val minPhysicalUnits = 48f * (540f / 411.43f)
        val controls = listOf(
            layout.overviewBtn, layout.pauseBtn, layout.settingsBtn,
            layout.encounterCommandBtn, layout.encounterAutoBtn, layout.encounterRetreatBtn,
            layout.setMusicBtn, layout.setReducedMotionBtn, layout.setModalCloseXBtn,
            layout.aboutPrivacyBtn, layout.aboutRateBtn, layout.aboutModalCloseXBtn,
            layout.formationCloseBtn, layout.splitKnightsMinus, layout.splitKnightsPlus,
        ) + layout.speedButtons.toList() + layout.rosterChips.toList() + layout.formationSlotRects.toList()

        for (ctrl in controls) {
            val hit = BannerLayout.touchHitRect(ctrl)
            assertTrue("Physical hit width ${hit.w} < $minPhysicalUnits for $ctrl", hit.w >= minPhysicalUnits)
            assertTrue("Physical hit height ${hit.h} < $minPhysicalUnits for $ctrl", hit.h >= minPhysicalUnits)
        }
    }

    @Test
    fun systemReducedMotionDoesNotClobberPersistedUserPreference() {
        val engine = BannerEngine()
        val saved = SaveData(settings = GameSettings(reducedMotion = false))
        engine.loadSaveData(saved)
        engine.systemReducedMotion = true

        assertTrue(engine.effectiveReducedMotion)
        assertFalse(engine.exportSaveData().settings.reducedMotion)

        // When OS re-enables animations, effectiveReducedMotion returns to user preference (false)
        engine.systemReducedMotion = false
        assertFalse(engine.effectiveReducedMotion)
    }
}
