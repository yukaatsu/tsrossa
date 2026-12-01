package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs

/**
 * Pure range-selection transformation supporting downward sweeps, upward sweeps,
 * and reversible backtrack back toward [initialSelection].
 */
internal fun applyMultiSelectSweepRange(
    initialSelection: Set<String>,
    selectablePaths: List<String>,
    anchorIndex: Int,
    currentIndex: Int,
    targetSelect: Boolean
): Set<String> {
    if (selectablePaths.isEmpty()) return initialSelection
    val clampedAnchor = anchorIndex.coerceIn(0, selectablePaths.lastIndex)
    val clampedCurrent = currentIndex.coerceIn(0, selectablePaths.lastIndex)
    val start = minOf(clampedAnchor, clampedCurrent)
    val end = maxOf(clampedAnchor, clampedCurrent)
    val result = LinkedHashSet(initialSelection)
    for (idx in start..end) {
        val path = selectablePaths[idx]
        if (targetSelect) {
            result.add(path)
        } else {
            result.remove(path)
        }
    }
    return result
}

@Composable
internal fun Modifier.multiSelectDragSweep(
    enabled: Boolean,
    listState: LazyListState,
    selectablePaths: List<String>,
    selectedPaths: Set<String>,
    itemKeyToPath: (Any) -> String?,
    onSelectedPathsChange: (Set<String>) -> Unit
): Modifier {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentSelectablePaths by rememberUpdatedState(selectablePaths)
    val currentSelectedPaths by rememberUpdatedState(selectedPaths)
    val currentKeyToPath by rememberUpdatedState(itemKeyToPath)
    val currentOnSelectedPathsChange by rememberUpdatedState(onSelectedPathsChange)
    val haptic = LocalHapticFeedback.current
    val edgeZonePx = with(LocalDensity.current) { 56.dp.toPx() }
    val maxScrollPerFramePx = with(LocalDensity.current) { 18.dp.toPx() }

    var isDragging by remember { mutableStateOf(false) }
    var anchorIndex by remember { mutableIntStateOf(-1) }
    var lastAppliedIndex by remember { mutableIntStateOf(-1) }
    var initialSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var targetSelect by remember { mutableStateOf(true) }
    var latestPointerY by remember { mutableFloatStateOf(0f) }
    var autoScrollSpeedPx by remember { mutableFloatStateOf(0f) }

    val resolveTrackIndexAtY: (Float) -> Int = { pointerY ->
        val paths = currentSelectablePaths
        if (paths.isEmpty()) {
            -1
        } else {
            val trackItems = listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                val path = currentKeyToPath(info.key) ?: return@mapNotNull null
                val idx = paths.indexOf(path)
                if (idx >= 0) info to idx else null
            }
            if (trackItems.isEmpty()) {
                -1
            } else {
                val exact = trackItems.firstOrNull { (info, _) ->
                    pointerY >= info.offset && pointerY <= info.offset + info.size
                }
                when {
                    exact != null -> exact.second
                    pointerY < trackItems.first().first.offset -> trackItems.first().second
                    else -> trackItems.last().second
                }
            }
        }
    }

    LaunchedEffect(isDragging, autoScrollSpeedPx) {
        if (!isDragging || abs(autoScrollSpeedPx) < 0.5f) return@LaunchedEffect
        while (isActive && isDragging && abs(autoScrollSpeedPx) >= 0.5f) {
            delay(16L)
            listState.scrollBy(autoScrollSpeedPx)
            val idx = resolveTrackIndexAtY(latestPointerY)
            if (idx >= 0 && anchorIndex >= 0 && idx != lastAppliedIndex) {
                lastAppliedIndex = idx
                currentOnSelectedPathsChange(
                    applyMultiSelectSweepRange(
                        initialSelection = initialSelection,
                        selectablePaths = currentSelectablePaths,
                        anchorIndex = anchorIndex,
                        currentIndex = idx,
                        targetSelect = targetSelect
                    )
                )
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    return this.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                if (!currentEnabled) return@detectDragGesturesAfterLongPress
                val idx = resolveTrackIndexAtY(offset.y)
                if (idx < 0) return@detectDragGesturesAfterLongPress
                val paths = currentSelectablePaths
                val anchorPath = paths.getOrNull(idx) ?: return@detectDragGesturesAfterLongPress
                val init = currentSelectedPaths
                val selectMode = !init.contains(anchorPath)
                initialSelection = init
                anchorIndex = idx
                lastAppliedIndex = idx
                targetSelect = selectMode
                latestPointerY = offset.y
                autoScrollSpeedPx = 0f
                isDragging = true
                currentOnSelectedPathsChange(
                    applyMultiSelectSweepRange(
                        initialSelection = init,
                        selectablePaths = paths,
                        anchorIndex = idx,
                        currentIndex = idx,
                        targetSelect = selectMode
                    )
                )
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onDragEnd = {
                isDragging = false
                autoScrollSpeedPx = 0f
                anchorIndex = -1
                lastAppliedIndex = -1
            },
            onDragCancel = {
                isDragging = false
                autoScrollSpeedPx = 0f
                anchorIndex = -1
                lastAppliedIndex = -1
            },
            onDrag = { change, _ ->
                if (!isDragging || anchorIndex < 0) return@detectDragGesturesAfterLongPress
                change.consume()
                val y = change.position.y
                latestPointerY = y
                val viewportH = listState.layoutInfo.viewportSize.height.toFloat().coerceAtLeast(1f)
                autoScrollSpeedPx = when {
                    y < edgeZonePx -> -((edgeZonePx - y) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                    y > viewportH - edgeZonePx -> ((y - (viewportH - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                    else -> 0f
                }
                val idx = resolveTrackIndexAtY(y)
                if (idx >= 0 && idx != lastAppliedIndex) {
                    lastAppliedIndex = idx
                    currentOnSelectedPathsChange(
                        applyMultiSelectSweepRange(
                            initialSelection = initialSelection,
                            selectablePaths = currentSelectablePaths,
                            anchorIndex = anchorIndex,
                            currentIndex = idx,
                            targetSelect = targetSelect
                        )
                    )
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        )
    }
}
