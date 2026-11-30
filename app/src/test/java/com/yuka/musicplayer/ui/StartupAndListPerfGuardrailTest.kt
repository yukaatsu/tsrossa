package com.yuka.musicplayer.ui

import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Static source-code guardrails (#NOTE 2) protecting cold startup speed,
 * 0ms navbar indicator responsiveness, and 60 FPS skippable song list rows.
 */
class StartupAndListPerfGuardrailTest {

    private fun resolveProjectRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (dir != null) {
            if (File(dir, "app/src/main/AndroidManifest.xml").isFile) {
                return dir
            }
            dir = dir.parentFile
        }
        error("Could not locate project root from user.dir=${System.getProperty("user.dir")}")
    }

    @Test
    fun mainActivity_mustNotBlockMainThreadOnCreateOrResume() {
        val file = File(resolveProjectRoot(), "app/src/main/java/com/yuka/musicplayer/MainActivity.kt")
        val source = file.readText()
        if (source.contains("AudioPlayerManager.initialize(applicationContext)")) {
            fail("MainActivity.onCreate must use non-blocking AudioPlayerManager.initializeAsync(applicationContext) before setContent.")
        }
        if (Regex("""override fun onResume[\s\S]*?scanAndRequestPermission\(\)""").containsMatchIn(source)) {
            fail("MainActivity.onResume must not synchronously call scanAndRequestPermission() on Main Thread; use requestUsbScanAsync().")
        }
    }

    @Test
    fun androidManifest_mustUseCustomDarkLaunchTheme() {
        val manifest = File(resolveProjectRoot(), "app/src/main/AndroidManifest.xml").readText()
        if (!manifest.contains("@style/Theme.Tsrossa.Launch")) {
            fail("AndroidManifest.xml must specify @style/Theme.Tsrossa.Launch with dark windowBackground for instant cold launch.")
        }
    }

    @Test
    fun libraryTrackRow_mustStaySkippableWithoutShapeOrHapticParamsOrUnconditionalClip() {
        val file = File(
            resolveProjectRoot(),
            "app/src/main/java/com/yuka/musicplayer/ui/views/library/LibraryTrackRow.kt"
        )
        val source = file.readText()
        if (source.contains("cardShape: Shape")) {
            fail("LibraryTrackRow must not accept unstable Shape parameter (breaks Compose 1.5.3 skippability).")
        }
        if (source.contains("haptic: HapticFeedback")) {
            fail("LibraryTrackRow must not accept unstable HapticFeedback parameter (breaks Compose 1.5.3 skippability).")
        }
        if (Regex("""\.clip\s*\(\s*cardShape\s*\)""").containsMatchIn(source)) {
            fail("LibraryTrackRow must draw rounded selection/playing highlight via drawBehind rather than unconditional .clip().")
        }
    }

    @Test
    fun expandShrinkRelayoutAnimations_mustNotRunOnScrollableSettingsOrSearchOrDsp() {
        val files = listOf(
            "app/src/main/java/com/yuka/musicplayer/ui/views/library/LibraryAllSongsSection.kt",
            "app/src/main/java/com/yuka/musicplayer/ui/views/search/GlobalSearchScreen.kt",
            "app/src/main/java/com/yuka/musicplayer/ui/views/settings/ThemeSettingsSection.kt",
            "app/src/main/java/com/yuka/musicplayer/ui/dialogs/peq/ParametricEqModalSheet.kt",
            "app/src/main/java/com/yuka/musicplayer/ui/dialogs/compressor/DynamicsCompressorTabContent.kt"
        )
        val root = resolveProjectRoot()
        val violations = mutableListOf<String>()
        files.forEach { rel ->
            val source = File(root, rel).readText()
            if (source.contains("expandVertically(") || source.contains("shrinkVertically(")) {
                violations += File(rel).name
            }
        }
        if (violations.isNotEmpty()) {
            fail("Parent-relayout expandVertically/shrinkVertically still present in: ${violations.joinToString()}")
        }
    }
}
