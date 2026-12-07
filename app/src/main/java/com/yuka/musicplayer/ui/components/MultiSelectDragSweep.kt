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

internal data class VisibleTrackBounds(
    val trackIndex: Int,
    val offsetPx: Int,
    val sizePx: Int
)

/**
 * Resolves the track index under [pointerY] (in LazyColumn viewport coordinates) by accounting
 * for [beforeContentPaddingPx] so `LazyListItemInfo.offset` aligns 1:1 with visual row bounds.
 */
internal fun resolveMultiSelectTrackIndexAtY(
    pointerY: Float,
    beforeContentPaddingPx: Int,
    visibleTracks: List<VisibleTrackBounds>,
    allowClampToBounds: Boolean,
    gapTolerancePx: Float = 0f
): Int {
    if (visibleTracks.isEmpty()) return -1
    val contentY = pointerY - beforeContentPaddingPx.toFloat()
    val exact = visibleTracks.firstOrNull {
        contentY >= it.offsetPx.toFloat() && contentY <= (it.offsetPx + it.sizePx).toFloat()
    }
    if (exact != null) return exact.trackIndex

    if (!allowClampToBounds) {
        if (gapTolerancePx > 0f) {
            val near = visibleTracks
                .filter {
                    contentY >= it.offsetPx.toFloat() - gapTolerancePx &&
                        contentY <= (it.offsetPx + it.sizePx).toFloat() + gapTolerancePx
                }
                .minByOrNull { abs(contentY - (it.offsetPx + it.sizePx * 0.5f)) }
            if (near != null) return near.trackIndex
        }
        return -1
    }

    val first = visibleTracks.first()
    val last = visibleTracks.last()
    return when {
        contentY < first.offsetPx.toFloat() -> first.trackIndex
        contentY > (last.offsetPx + last.sizePx).toFloat() -> last.trackIndex
        else -> visibleTracks.minByOrNull {
            abs(contentY - (it.offsetPx + it.sizePx * 0.5f))
        }?.trackIndex ?: last.trackIndex
    }
}

internal fun computeMultiSelectAutoScrollSpeedPx(
    pointerY: Float,
    viewportHeightPx: Float,
    beforeContentPaddingPx: Int,
    afterContentPaddingPx: Int,
    edgeZonePx: Float,
    maxScrollPerFramePx: Float
): Float {
    if (viewportHeightPx <= 0f || edgeZonePx <= 0f || maxScrollPerFramePx <= 0f) return 0f
    val topEdgeEndPx = (beforeContentPaddingPx.toFloat() + edgeZonePx)
        .coerceAtMost(viewportHeightPx * 0.35f)
    val bottomEdgeStartPx = (viewportHeightPx - afterContentPaddingPx.toFloat() - edgeZonePx)
        .coerceAtLeast(viewportHeightPx * 0.65f)
    return when {
        pointerY < topEdgeEndPx -> {
            -((topEdgeEndPx - pointerY) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
        }
        pointerY > bottomEdgeStartPx -> {
            ((pointerY - bottomEdgeStartPx) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
        }
        else -> 0f
    }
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
    val pathToIndexMap = remember(selectablePaths) {
        HashMap<String, Int>(selectablePaths.size).apply {
            selectablePaths.forEachIndexed { index, path ->
                putIfAbsent(path, index)
            }
        }
    }
    val currentPathToIndexMap by rememberUpdatedState(pathToIndexMap)
    val currentSelectedPaths by rememberUpdatedState(selectedPaths)
    val currentKeyToPath by rememberUpdatedState(itemKeyToPath)
    val currentOnSelectedPathsChange by rememberUpdatedState(onSelectedPathsChange)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeZonePx = with(density) { 56.dp.toPx() }
    val maxScrollPerFramePx = with(density) { 18.dp.toPx() }
    val startGapTolerancePx = with(density) { 4.dp.toPx() }

    var isDragging by remember { mutableStateOf(false) }
    var anchorIndex by remember { mutableIntStateOf(-1) }
    var lastAppliedIndex by remember { mutableIntStateOf(-1) }
    var initialSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var targetSelect by remember { mutableStateOf(true) }
    var latestPointerY by remember { mutableFloatStateOf(0f) }
    var autoScrollSpeedPx by remember { mutableFloatStateOf(0f) }

    val resolveTrackIndexAtY: (Float, Boolean) -> Int = { pointerY, allowClampToBounds ->
        val paths = currentSelectablePaths
        if (paths.isEmpty()) {
            -1
        } else {
            val layoutInfo = listState.layoutInfo
            val indexMap = currentPathToIndexMap
            val trackItems = layoutInfo.visibleItemsInfo.mapNotNull { info ->
                val path = currentKeyToPath(info.key) ?: return@mapNotNull null
                val idx = indexMap[path] ?: return@mapNotNull null
                VisibleTrackBounds(
                    trackIndex = idx,
                    offsetPx = info.offset,
                    sizePx = info.size
                )
            }
            resolveMultiSelectTrackIndexAtY(
                pointerY = pointerY,
                beforeContentPaddingPx = layoutInfo.beforeContentPadding,
                visibleTracks = trackItems,
                allowClampToBounds = allowClampToBounds,
                gapTolerancePx = if (allowClampToBounds) 0f else startGapTolerancePx
            )
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            isDragging = false
            autoScrollSpeedPx = 0f
            anchorIndex = -1
            lastAppliedIndex = -1
        }
    }

    LaunchedEffect(isDragging, autoScrollSpeedPx) {
        if (!isDragging || abs(autoScrollSpeedPx) < 0.5f) return@LaunchedEffect
        while (isActive && isDragging && abs(autoScrollSpeedPx) >= 0.5f) {
            delay(16L)
            listState.scrollBy(autoScrollSpeedPx)
            val idx = resolveTrackIndexAtY(latestPointerY, true)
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

    return this.pointerInput(enabled, listState) {
        if (!enabled) return@pointerInput
        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                if (!currentEnabled) return@detectDragGesturesAfterLongPress
                val idx = resolveTrackIndexAtY(offset.y, false)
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
                val layoutInfo = listState.layoutInfo
                val viewportH = layoutInfo.viewportSize.height.toFloat().coerceAtLeast(1f)
                autoScrollSpeedPx = computeMultiSelectAutoScrollSpeedPx(
                    pointerY = y,
                    viewportHeightPx = viewportH,
                    beforeContentPaddingPx = layoutInfo.beforeContentPadding,
                    afterContentPaddingPx = layoutInfo.afterContentPadding,
                    edgeZonePx = edgeZonePx,
                    maxScrollPerFramePx = maxScrollPerFramePx
                )
                val idx = resolveTrackIndexAtY(y, true)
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
