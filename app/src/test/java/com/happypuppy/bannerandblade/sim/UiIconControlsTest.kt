package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiIconControlsTest {

    private fun overlaps(a: SimRect, b: SimRect): Boolean =
        a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y

    private data class ViewportSpec(
        val w: Float,
        val h: Float,
        val top: Float,
        val bottom: Float,
        val left: Float = 0f,
        val right: Float = 0f,
    )

    @Test
    fun registryHasUniqueIdsNonEmptyDescriptionsAndMeetsTouchFloor() {
        val viewports = listOf(
            ViewportSpec(960f, 540f, 0f, 0f),
            ViewportSpec(960f, 540f, 18f, 18f, 44f, 44f),
            ViewportSpec(1212f, 540f, 24f, 24f, 44f, 44f),
            ViewportSpec(960f, 600f, 16f, 16f, 16f, 16f),
        )
        val expectedGameplayIds = setOf(
            "hud_overview",
            "hud_speed_0x",
            "hud_speed_05x",
            "hud_speed_1x",
            "hud_speed_2x",
            "hud_pause",
            "hud_settings",
            "strat_split",
            "strat_join",
            "strat_formation",
            "strat_halt",
            "strat_overview",
            "encounter_command",
            "encounter_auto",
            "encounter_retreat",
            "tactical_knight_advance",
            "tactical_knight_hold",
            "tactical_barb_advance",
            "tactical_barb_hold",
            "tactical_archer_volley",
            "tactical_archer_hold_fire",
            "tactical_formation",
            "tactical_retreat_all",
            "split_knights_minus",
            "split_knights_plus",
            "split_barb_minus",
            "split_barb_plus",
            "split_arch_minus",
            "split_arch_plus",
            "split_spy_minus",
            "split_spy_plus",
            "settings_audio_style",
            "settings_ruleset",
        )
        for (vp in viewports) {
            val tag = "${vp.w}x${vp.h}(l=${vp.left},r=${vp.right})"
            val layout = BannerLayout().apply { recompute(vp.w, vp.h, vp.top, vp.bottom, vp.left, vp.right) }
            val controls = BannerUiControls.controlsFor(layout)
            assertTrue("Expected non-empty control registry", controls.isNotEmpty())
            val ids = controls.map { it.id }.toSet()
            assertEquals("Duplicate icon control IDs found", controls.size, ids.size)
            for (requiredId in expectedGameplayIds) {
                assertTrue("Expected icon control '$requiredId' to be registered", requiredId in ids)
            }
            for (ctrl in controls) {
                assertTrue("${ctrl.id} must have non-blank contentDescription", ctrl.contentDescription.isNotBlank())
                assertTrue("$tag ${ctrl.id} width ${ctrl.rect.w} < 48", ctrl.rect.w >= BannerUiControls.MIN_TOUCH_SIZE)
                assertTrue("$tag ${ctrl.id} height ${ctrl.rect.h} < 48", ctrl.rect.h >= BannerUiControls.MIN_TOUCH_SIZE)
            }

            // Verify no overlap among controls on the same screen
            val byScreen = controls.groupBy { it.screen }
            for ((screen, items) in byScreen) {
                for (i in items.indices) {
                    for (j in i + 1 until items.size) {
                        assertFalse(
                            "$screen ($tag): ${items[i].id} overlaps ${items[j].id}",
                            overlaps(items[i].rect, items[j].rect),
                        )
                    }
                }
            }

            // Top HUD never overlaps Strategic or Tactical screen controls
            val hudControls = byScreen["hud"].orEmpty()
            for (otherScreen in listOf("strategic", "tactical")) {
                for (h in hudControls) {
                    for (c in byScreen[otherScreen].orEmpty()) {
                        assertFalse(
                            "$tag: ${h.id} overlaps ${c.id}",
                            overlaps(h.rect, c.rect),
                        )
                    }
                }
            }

            // Top HUD gap checks (>= 8u)
            assertTrue(
                "$tag: pause/settings gap < 8",
                layout.settingsBtn.x - (layout.pauseBtn.x + layout.pauseBtn.w) >= BannerUiControls.MIN_GAP,
            )
            assertTrue(
                "$tag: speed[3]/pause gap < 8",
                layout.pauseBtn.x - (layout.speedButtons[3].x + layout.speedButtons[3].w) >= BannerUiControls.MIN_GAP,
            )
            for (i in 0 until 3) {
                assertTrue(
                    "$tag: Speed button gap $i < 8",
                    layout.speedButtons[i + 1].x - (layout.speedButtons[i].x + layout.speedButtons[i].w) >= BannerUiControls.MIN_GAP,
                )
            }

            // Strategic bottom rail gap checks (>= 8u)
            val stratRail = listOf(
                layout.stratSplitBtn,
                layout.stratJoinBtn,
                layout.stratFormationBtn,
                layout.stratHaltBtn,
                layout.stratOverviewBtn,
            )
            for (i in 0 until stratRail.size - 1) {
                val gap = stratRail[i + 1].x - (stratRail[i].x + stratRail[i].w)
                assertTrue("$tag: Strategic rail gap $i ($gap) < 8", gap >= BannerUiControls.MIN_GAP)
            }

            // Encounter banner CTA gap checks (>= 8u)
            val encBtns = listOf(layout.encounterCommandBtn, layout.encounterAutoBtn, layout.encounterRetreatBtn)
            for (i in 0 until encBtns.size - 1) {
                val gap = encBtns[i + 1].x - (encBtns[i].x + encBtns[i].w)
                assertTrue("$tag: Encounter CTA gap $i ($gap) < 8", gap >= BannerUiControls.MIN_GAP)
            }

            // Tactical bottom rail gap checks (>= 8u)
            val tacticalRail = listOf(
                layout.knightAdvanceBtn,
                layout.knightHoldBtn,
                layout.barbAdvanceBtn,
                layout.barbHoldBtn,
                layout.archerVolleyBtn,
                layout.archerHoldFireBtn,
                layout.tacticalFormationBtn,
                layout.tacticalRetreatAllBtn,
            )
            for (i in 0 until tacticalRail.size - 1) {
                val gap = tacticalRail[i + 1].x - (tacticalRail[i].x + tacticalRail[i].w)
                assertTrue("$tag: Tactical rail gap $i ($gap) < 8", gap >= BannerUiControls.MIN_GAP - 0.01f)
            }

            // Split Squad stepper gap checks (>= 8u horizontal and vertical)
            val splitPairs = listOf(
                layout.splitKnightsMinus to layout.splitKnightsPlus,
                layout.splitBarbMinus to layout.splitBarbPlus,
                layout.splitArchMinus to layout.splitArchPlus,
                layout.splitSpyMinus to layout.splitSpyPlus,
            )
            for ((idx, pair) in splitPairs.withIndex()) {
                val hGap = pair.second.x - (pair.first.x + pair.first.w)
                assertTrue("$tag: Split row $idx minus/plus gap ($hGap) < 8", hGap >= BannerUiControls.MIN_GAP)
                if (idx + 1 < splitPairs.size) {
                    val vGap = pair.first.y - (splitPairs[idx + 1].first.y + splitPairs[idx + 1].first.h)
                    assertTrue("$tag: Split row $idx vertical gap ($vGap) < 8", vGap >= BannerUiControls.MIN_GAP)
                }
            }

            // Symmetric clearance of modal title centers from top-right X buttons
            val setTitleGap = layout.setModalCloseXBtn.x - (layout.settingsCard.centerX + 80f)
            assertTrue("Settings close X clears centered title: gap=$setTitleGap", setTitleGap >= 16f)
            val aboutLogoHalf = 35f
            val aboutGap = layout.aboutModalCloseXBtn.x - (layout.aboutCard.centerX + aboutLogoHalf)
            assertTrue("About close X clears centered logo: gap=$aboutGap", aboutGap >= 16f)
        }
    }

    @Test
    fun bannerUiControlsStaysPureKotlin() {
        val file = listOf(
            File("src/main/java/com/happypuppy/bannerandblade/sim/BannerUiControls.kt"),
            File("app/src/main/java/com/happypuppy/bannerandblade/sim/BannerUiControls.kt"),
        ).firstOrNull { it.exists() } ?: error("BannerUiControls.kt not found")
        val text = file.readText()
        assertFalse(text.contains("import android."))
        assertFalse(text.contains("import androidx."))
        assertFalse(text.contains("import com.badlogic.gdx."))
    }
}
