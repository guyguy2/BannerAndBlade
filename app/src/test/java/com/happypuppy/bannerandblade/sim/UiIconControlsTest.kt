package com.happypuppy.bannerandblade.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiIconControlsTest {

    private fun overlaps(a: SimRect, b: SimRect): Boolean =
        a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y

    @Test
    fun registryHasUniqueIdsNonEmptyDescriptionsAndMeetsTouchFloor() {
        val viewports = listOf(
            Triple(960f, 540f, 0f to 0f),
            Triple(1212f, 540f, 24f to 24f),
            Triple(960f, 600f, 16f to 16f),
        )
        for ((w, h, insets) in viewports) {
            val layout = BannerLayout().apply { recompute(w, h, insets.first, insets.second) }
            val controls = BannerUiControls.controlsFor(layout)
            assertTrue("Expected non-empty control registry", controls.isNotEmpty())
            assertEquals(
                "Duplicate icon control IDs found",
                controls.size,
                controls.map { it.id }.toSet().size,
            )
            for (ctrl in controls) {
                assertTrue("${ctrl.id} must have non-blank contentDescription", ctrl.contentDescription.isNotBlank())
                assertTrue("${ctrl.id} width ${ctrl.rect.w} < 48", ctrl.rect.w >= BannerUiControls.MIN_TOUCH_SIZE)
                assertTrue("${ctrl.id} height ${ctrl.rect.h} < 48", ctrl.rect.h >= BannerUiControls.MIN_TOUCH_SIZE)
            }

            // Verify no overlap among controls on the same screen
            val byScreen = controls.groupBy { it.screen }
            for ((screen, items) in byScreen) {
                for (i in items.indices) {
                    for (j in i + 1 until items.size) {
                        assertFalse(
                            "$screen (${w}x$h): ${items[i].id} overlaps ${items[j].id}",
                            overlaps(items[i].rect, items[j].rect),
                        )
                    }
                }
            }

            // Top HUD gap check (>= 8u)
            assertTrue(layout.settingsBtn.x - (layout.pauseBtn.x + layout.pauseBtn.w) >= BannerUiControls.MIN_GAP)
            for (i in 0 until 3) {
                assertTrue(
                    "Speed button gap ${i} < 8",
                    layout.speedButtons[i + 1].x - (layout.speedButtons[i].x + layout.speedButtons[i].w) >= BannerUiControls.MIN_GAP,
                )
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
