package com.happypuppy.bannerandblade

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override BannerBladeTheme.Base",
            stylesV35Xml.contains("BannerBladeTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun manifestDeclaresGameAppCategoryAndLargeScreenConfigChanges() {
        val manifest = File(resolveAppDir(), "src/main/AndroidManifest.xml").readText()
        assertTrue(
            "AndroidManifest.xml must declare android:appCategory=\"game\"",
            manifest.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidManifest.xml must include smallestScreenSize in android:configChanges",
            manifest.contains("smallestScreenSize"),
        )
        assertTrue(
            "AndroidManifest.xml must include uiMode in android:configChanges",
            manifest.contains("uiMode"),
        )
        assertTrue(
            "AndroidManifest.xml must not request INTERNET permission",
            !manifest.contains("android.permission.INTERNET"),
        )
    }

    @Test
    fun inAppPrivacyPolicyUrlMatchesStoreListingExactly() {
        val appDir = resolveAppDir()
        val launcherSrc = File(appDir, "src/main/java/com/happypuppy/bannerandblade/AndroidLauncher.kt").readText()
        val repoRoot = appDir.parentFile ?: appDir
        val storeListing = File(repoRoot, "docs/store-assets/store_listing.md").readText()

        val expectedUrl = "https://guyguy2.github.io/BannerAndBlade/privacy.html"
        assertTrue(
            "store_listing.md must contain canonical privacy URL $expectedUrl",
            storeListing.contains(expectedUrl),
        )
        assertTrue(
            "AndroidLauncher.kt must open canonical privacy URL $expectedUrl (case-sensitive GitHub Pages)",
            launcherSrc.contains(expectedUrl),
        )
    }

    @Test
    fun hotRenderersAvoidPerFrameAllocations() {
        val appDir = resolveAppDir()
        val mapSrc = File(appDir, "src/main/java/com/happypuppy/bannerandblade/render/StrategicMapRenderer.kt").readText()
        val tactSrc = File(appDir, "src/main/java/com/happypuppy/bannerandblade/render/TacticalBattleRenderer.kt").readText()
        val hudSrc = File(appDir, "src/main/java/com/happypuppy/bannerandblade/ui/BannerHudAndModals.kt").readText()

        assertTrue("StrategicMapRenderer must write visibility directly into visibleCache (no System.arraycopy)", !mapSrc.contains("System.arraycopy"))
        assertTrue("TacticalBattleRenderer must use in-place sort (no sortWith)", !tactSrc.contains(".sortWith("))
        assertTrue("BannerHudAndModals must not call .filter in renderStrategicHud", !hudSrc.contains(".filter {"))
    }
}
