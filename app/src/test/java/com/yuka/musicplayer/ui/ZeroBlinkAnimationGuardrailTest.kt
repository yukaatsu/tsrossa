package com.yuka.musicplayer.ui

import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Static source-code regression guardrails (#NOTE 2) enforcing zero-blink animation invariants
 * across every UI file in the application so Round 08 fixes never regress.
 */
class ZeroBlinkAnimationGuardrailTest {

    private fun resolveProjectRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (dir != null) {
            if (File(dir, "app/src/main/java/com/yuka/musicplayer/ui").isDirectory) {
                return dir
            }
            dir = dir.parentFile
        }
        error("Could not locate project root from user.dir=${System.getProperty("user.dir")}")
    }

    private fun uiSourceFiles(): List<File> {
        val uiRoot = File(resolveProjectRoot(), "app/src/main/java/com/yuka/musicplayer/ui")
        return uiRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.sortedBy { it.path }.toList()
    }

    @Test
    fun cyberBottomSheet_mustNotUseAndroidPopupWindowManager() {
        val file = File(
            resolveProjectRoot(),
            "app/src/main/java/com/yuka/musicplayer/ui/components/CyberBottomSheet.kt"
        )
        val source = file.readText()
        if (Regex("""\bPopup\s*\(""").containsMatchIn(source)) {
            fail("CyberBottomSheet.kt must use in-window ModalOverlayHost instead of WindowManager Popup() to prevent 60-140ms Frame-1 EGL stall & blink.")
        }
    }

    @Test
    fun modalBlurContainer_mustKeepConstantGraphicsLayerModifierStructure() {
        val file = File(
            resolveProjectRoot(),
            "app/src/main/java/com/yuka/musicplayer/ui/theme/BackdropBlur.kt"
        )
        val source = file.readText()
        if (source.contains("val blurModifier = if (isBlurred)")) {
            fail("BackdropBlur.kt must keep a constant Modifier.graphicsLayer node instead of swapping modifiers mid-animation.")
        }
    }

    @Test
    fun allAnimatedContentTransitions_mustDisableDefaultSizeTransform() {
        val violations = mutableListOf<String>()
        uiSourceFiles().forEach { file ->
            val lines = file.readLines()
            lines.forEachIndexed { idx, line ->
                if (line.contains("AnimatedContent(")) {
                    val window = lines.subList(idx, minOf(lines.size, idx + 22)).joinToString("\n")
                    if (window.contains("togetherWith") &&
                        !window.contains(".using(null)") &&
                        !window.contains("SizeTransform(clip = false)")
                    ) {
                        violations += "${file.name}:${idx + 1}"
                    }
                }
            }
        }
        if (violations.isNotEmpty()) {
            fail(
                "AnimatedContent without .using(null) triggers 60Hz SizeTransform relayout/clip blink at: ${violations.joinToString()}"
            )
        }
    }

    @Test
    fun animationLaunchEffects_mustNotHaveEmptyWithFrameNanosBarriers() {
        val checkedFiles = listOf(
            "ui/components/CyberBottomSheet.kt",
            "ui/components/nav/OtoNavigationDrawer.kt",
            "ui/components/nav/BottomNavigationBar.kt",
            "ui/views/AppScreenContent.kt",
            "ui/app/NowPlayingSheetHost.kt",
            "ui/dialogs/WarmupHudDialog.kt"
        )
        val mainJava = File(resolveProjectRoot(), "app/src/main/java/com/yuka/musicplayer")
        val violations = mutableListOf<String>()
        checkedFiles.forEach { rel ->
            val file = File(mainJava, rel)
            val source = file.readText()
            if (Regex("""withFrameNanos\s*\{\s*\}""").containsMatchIn(source)) {
                violations += rel
            }
        }
        if (violations.isNotEmpty()) {
            fail("Empty withFrameNanos { } dead-frame barriers found in: ${violations.joinToString()}")
        }
    }

    @Test
    fun folderBrowserAnimatedContent_mustNotShareSingleLazyListStateAcrossTransitions() {
        val file = File(
            resolveProjectRoot(),
            "app/src/main/java/com/yuka/musicplayer/ui/views/library/LibraryFolderBrowserSection.kt"
        )
        val source = file.readText()
        if (Regex("""LazyColumn\s*\([^)]*state\s*=\s*folderLazyListState""").containsMatchIn(source)) {
            fail("LibraryFolderBrowserSection.kt must isolate per-page LazyListState keyed by snapshot path inside AnimatedContent.")
        }
    }
}
