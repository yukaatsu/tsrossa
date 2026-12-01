package com.yuka.musicplayer.ui.components

import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Guardrail ensuring TactileBox callers pass inner padding via `contentPadding = PaddingValues(...)`
 * rather than chaining `.padding(...)` after `.clip()`/`.background()` in `modifier`, so ripple
 * highlights and hit-test bounds always cover 100% of the button surface (BUG-23).
 */
class TactileBoxPaddingGuardrailTest {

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

    @Test
    fun allTactileBoxCalls_mustNotPutInnerPaddingAfterClipOrBackgroundInModifier() {
        val uiRoot = File(resolveProjectRoot(), "app/src/main/java/com/yuka/musicplayer/ui")
        val violations = mutableListOf<String>()

        uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.path }
            .forEach { file ->
                val text = file.readText()
                var searchFrom = 0
                while (true) {
                    val idx = text.indexOf("TactileBox(", searchFrom)
                    if (idx < 0) break
                    // Skip definition `fun TactileBox(`
                    val prefix = text.substring((idx - 10).coerceAtLeast(0), idx)
                    if (prefix.contains("fun ")) {
                        searchFrom = idx + 11
                        continue
                    }
                    // Scan balanced parentheses for TactileBox(...) header arguments
                    var depth = 0
                    var end = idx + "TactileBox".length
                    while (end < text.length) {
                        val c = text[end]
                        if (c == '(') depth++
                        else if (c == ')') {
                            depth--
                            if (depth == 0) break
                        }
                        end++
                    }
                    val callHeader = text.substring(idx, (end + 1).coerceAtMost(text.length))
                    val modStart = callHeader.indexOf("modifier")
                    if (modStart >= 0) {
                        val modSlice = callHeader.substring(modStart)
                        val clipOrBgIdx = listOf(
                            modSlice.indexOf(".clip("),
                            modSlice.indexOf(".background("),
                            modSlice.indexOf(".border(")
                        ).filter { it >= 0 }.maxOrNull() ?: -1
                        if (clipOrBgIdx >= 0) {
                            val padIdx = modSlice.indexOf(".padding(", startIndex = clipOrBgIdx)
                            if (padIdx >= 0) {
                                val line = text.substring(0, idx).count { it == '\n' } + 1
                                violations += "${file.relativeTo(resolveProjectRoot()).path}:$line"
                            }
                        }
                    }
                    searchFrom = idx + 11
                }
            }

        if (violations.isNotEmpty()) {
            fail(
                "Found ${violations.size} TactileBox call(s) placing .padding() after .clip()/.background()/.border() " +
                    "instead of using `contentPadding = PaddingValues(...)`:\n" +
                    violations.joinToString("\n")
            )
        }
    }
}
