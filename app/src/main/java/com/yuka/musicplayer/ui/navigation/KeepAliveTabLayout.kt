package com.yuka.musicplayer.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.theme.OtoMotion
import kotlinx.coroutines.yield

internal const val MAIN_PAGER_PAGE_COUNT = 4

internal val MainTabOrder = listOf(
    ViewState.HOME,
    ViewState.LIBRARY,
    ViewState.FOLDERS,
    ViewState.PLAYLIST
)

/**
 * Provides the active [ViewState] as a [State] holder so tab roots don't need raw boolean
 * arguments just to gate leaf [BackHandler] composables.
 */
internal val LocalActiveMainTabState = compositionLocalOf<State<ViewState>?> { null }

internal fun resolveTabPageIndex(
    viewState: ViewState,
    currentPage: Int,
    activeTabs: List<ViewState> = MainTabOrder
): Int {
    val idx = activeTabs.indexOf(viewState)
    return if (idx >= 0) idx else currentPage.coerceIn(0, (activeTabs.size - 1).coerceAtLeast(0))
}

@Immutable
internal data class TabTransitionLayerState(
    val outgoingAlpha: Float,
    val outgoingTranslationX: Float,
    val incomingAlpha: Float,
    val incomingTranslationX: Float
)

/**
 * Pure dual-layer GPU transition math for 4-tab switches:
 * - Outgoing tab fades out smoothly over `0.00..0.55` with a subtle exit nudge.
 * - Incoming tab overlaps cleanly over `0.08..0.75` and finishes its micro-slide at `1.0`
 *   using [OtoMotion.EmphasizedDecelerate], avoiding any dark background flash.
 */
internal fun computeTabTransitionLayerState(
    progress: Float,
    direction: Float,
    enterShiftPx: Float,
    exitShiftPx: Float
): TabTransitionLayerState {
    val p = progress.coerceIn(0f, 1f)
    val slideEased = FastOutSlowInEasing.transform(p)
    val outT = (p / 0.65f).coerceIn(0f, 1f)
    val outgoingAlpha = (1f - outT * outT * (3f - 2f * outT)).coerceIn(0f, 1f)
    val inT = (p / 0.65f).coerceIn(0f, 1f)
    val incomingAlpha = (inT * inT * (3f - 2f * inT)).coerceIn(0f, 1f)
    return TabTransitionLayerState(
        outgoingAlpha = outgoingAlpha,
        outgoingTranslationX = -direction * exitShiftPx * slideEased,
        incomingAlpha = incomingAlpha,
        incomingTranslationX = direction * enterShiftPx * (1f - slideEased)
    )
}

/**
 * Lazy-mounted + keep-alive 4-tab container with zero-flash dual-layer GPU choreography:
 * - Mounts secondary tabs on first visit synchronously on the pending frame while hidden at `alpha = 0f`.
 * - Animates outgoing + incoming tabs in `placeWithLayer {}` across [OtoMotion.TabSwitchMs] (240ms).
 * - Measures and places ONLY `activeTab` when settled (0 layout/draw cost for inactive tabs).
 */
@Composable
internal fun KeepAliveTabLayout(
    activeTab: ViewState,
    saveableStateHolder: SaveableStateHolder,
    modifier: Modifier = Modifier,
    activeTabs: List<ViewState> = MainTabOrder,
    tabContent: @Composable (ViewState) -> Unit
) {
    val resolvedTabs = remember(activeTabs) { normalizeNavBarTabs(activeTabs) }
    var mountedTabs by remember { mutableStateOf(setOf(activeTab)) }
    var pendingYieldTab by remember { mutableStateOf<ViewState?>(null) }
    if (activeTab !in mountedTabs) {
        mountedTabs = mountedTabs + activeTab
        pendingYieldTab = activeTab
    }

    val progressAnim = remember { Animatable(1f) }
    var committedTab by remember { mutableStateOf(activeTab) }
    var outgoingTab by remember { mutableStateOf<ViewState?>(null) }
    var transitionDirection by remember { mutableFloatStateOf(1f) }

    val isPendingStart = activeTab != committedTab
    val effectiveOutgoing = if (isPendingStart) committedTab else outgoingTab
    val effectiveDirection = if (isPendingStart) {
        val targetIdx = resolveTabPageIndex(activeTab, 0, resolvedTabs)
        val fromIdx = resolveTabPageIndex(committedTab, 0, resolvedTabs)
        if (targetIdx >= fromIdx) 1f else -1f
    } else {
        transitionDirection
    }

    LaunchedEffect(activeTab, resolvedTabs) {
        if (activeTab != committedTab) {
            val from = committedTab
            val targetIdx = resolveTabPageIndex(activeTab, 0, resolvedTabs)
            val fromIdx = resolveTabPageIndex(from, 0, resolvedTabs)
            transitionDirection = if (targetIdx >= fromIdx) 1f else -1f
            outgoingTab = from
            progressAnim.snapTo(0f)
            committedTab = activeTab
            if (pendingYieldTab == activeTab) {
                pendingYieldTab = null
                yield()
            }
            try {
                progressAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = OtoMotion.TabSwitchMs,
                        easing = LinearEasing
                    )
                )
            } finally {
                if (committedTab == activeTab && progressAnim.value >= 0.999f) {
                    outgoingTab = null
                }
            }
        }
    }

    val density = LocalDensity.current
    val enterShiftPx = with(density) { 24.dp.toPx() }
    val exitShiftPx = with(density) { 20.dp.toPx() }

    Layout(
        modifier = modifier.clipToBounds(),
        content = {
            resolvedTabs.forEach { tab ->
                if (tab in mountedTabs) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layoutId(tab)
                    ) {
                        saveableStateHolder.SaveableStateProvider(key = tab) {
                            tabContent(tab)
                        }
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val activeMeasurable = measurables.firstOrNull { it.layoutId == activeTab }
        val activePlaceable = activeMeasurable?.measure(constraints)
        val outgoingTarget = effectiveOutgoing?.takeIf { it != activeTab }
        val outgoingPlaceable = outgoingTarget?.let { target ->
            measurables.firstOrNull { it.layoutId == target }?.measure(constraints)
        }

        layout(constraints.maxWidth, constraints.maxHeight) {
            if (outgoingPlaceable == null && !isPendingStart) {
                activePlaceable?.place(0, 0)
            } else {
                outgoingPlaceable?.placeWithLayer(0, 0, zIndex = 0f) {
                    val p = if (isPendingStart) 0f else progressAnim.value
                    val layer = computeTabTransitionLayerState(
                        progress = p,
                        direction = effectiveDirection,
                        enterShiftPx = enterShiftPx,
                        exitShiftPx = exitShiftPx
                    )
                    alpha = layer.outgoingAlpha
                    translationX = layer.outgoingTranslationX
                }
                activePlaceable?.placeWithLayer(0, 0, zIndex = 1f) {
                    val p = if (isPendingStart) 0f else progressAnim.value
                    val layer = computeTabTransitionLayerState(
                        progress = p,
                        direction = effectiveDirection,
                        enterShiftPx = enterShiftPx,
                        exitShiftPx = exitShiftPx
                    )
                    alpha = layer.incomingAlpha
                    translationX = layer.incomingTranslationX
                }
            }
        }
    }
}
