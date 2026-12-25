package com.varsel.expensetracker.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Provides the vertical bottom clearance required by the overlaid floating navigation pill
 * (including the system gesture/navigation bar inset) so tab screens can apply it inside
 * their own scrollable contentPadding instead of clipping the outer viewport.
 */
val LocalFloatingNavPadding = staticCompositionLocalOf { 0.dp }

/**
 * Dynamic animated clearance for bottom FABs/overlays so floating actions glide smoothly
 * down when the bottom navigation bar auto-hides on scroll.
 */
val LocalDynamicBottomBarPadding = staticCompositionLocalOf { 0.dp }

/**
 * Exposes whether the bottom navigation bar is currently visible.
 */
val LocalBottomBarVisible = staticCompositionLocalOf { true }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppShell(
    currentDestination: AppDestination,
    showBottomBar: Boolean,
    destinations: List<AppDestination> = AppDestination.bottomBarItems,
    showNavLabels: Boolean = true,
    isFloatingNavBar: Boolean = false,
    onDestinationSelected: (AppDestination) -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val useFloatingOverlay = showBottomBar && isFloatingNavBar
    val navBarBottomInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val classicBarHeight = if (showNavLabels) 80.dp else 64.dp
    val floatingPillClearance = if (useFloatingOverlay) {
        navBarBottomInset + (if (showNavLabels) 88.dp else 72.dp)
    } else {
        0.dp
    }

    var isBarVisible by remember { mutableStateOf(true) }
    var scrollAccumulator by remember { mutableFloatStateOf(0f) }

    val density = LocalDensity.current
    val hideThresholdPx = with(density) { 20.dp.toPx() }
    val showThresholdPx = with(density) { 8.dp.toPx() }

    // Always restore bottom navigation when switching tabs or toggling bar visibility.
    LaunchedEffect(currentDestination.route, showBottomBar, isFloatingNavBar) {
        isBarVisible = true
        scrollAccumulator = 0f
    }

    val nestedScrollConnection = remember(showBottomBar, hideThresholdPx, showThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!showBottomBar || available.y == 0f) return Offset.Zero

                val deltaY = available.y
                // Reset accumulator on direction change so slight upward scrolls respond immediately.
                if ((deltaY < 0f && scrollAccumulator > 0f) || (deltaY > 0f && scrollAccumulator < 0f)) {
                    scrollAccumulator = 0f
                }
                scrollAccumulator += deltaY

                if (scrollAccumulator <= -hideThresholdPx && isBarVisible) {
                    isBarVisible = false
                    scrollAccumulator = 0f
                } else if (scrollAccumulator >= showThresholdPx && !isBarVisible) {
                    isBarVisible = true
                    scrollAccumulator = 0f
                }
                return Offset.Zero
            }
        }
    }

    val spatialIntSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsFloatSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val dynamicFabClearance by animateDpAsState(
        targetValue = when {
            !showBottomBar -> 0.dp
            useFloatingOverlay && isBarVisible -> floatingPillClearance
            useFloatingOverlay && !isBarVisible -> navBarBottomInset
            !useFloatingOverlay && isBarVisible -> 0.dp
            else -> 0.dp
        },
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dynamic_fab_clearance"
    )

    // Keep one stable Box -> Scaffold -> content slot so navigating to sub-screens or
    // loading floatingNavBar from DataStore never tears down the NavGraph / ViewModel state.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
    ) {
        Scaffold(
            contentWindowInsets = if (useFloatingOverlay || showBottomBar) {
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            } else {
                ScaffoldDefaults.contentWindowInsets
            }
        ) { padding ->
            val effectiveContentBottom = when {
                useFloatingOverlay -> 0.dp
                showBottomBar -> navBarBottomInset + classicBarHeight
                else -> padding.calculateBottomPadding()
            }
            val effectivePadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = effectiveContentBottom
            )
            // Keep scroll viewport bottom inset stable for non-overlay classic mode via
            // LocalFloatingNavPadding so hiding the bar expands visible space smoothly without jitter.
            val stableScrollClearance = when {
                useFloatingOverlay -> floatingPillClearance
                showBottomBar -> navBarBottomInset + classicBarHeight
                else -> 0.dp
            }
            val classicFabPadding by animateDpAsState(
                targetValue = if (!useFloatingOverlay && showBottomBar && isBarVisible) {
                    navBarBottomInset + classicBarHeight
                } else {
                    navBarBottomInset
                },
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "classic_fab_clearance"
            )
            CompositionLocalProvider(
                LocalFloatingNavPadding provides stableScrollClearance,
                LocalDynamicBottomBarPadding provides if (useFloatingOverlay) dynamicFabClearance else classicFabPadding,
                LocalBottomBarVisible provides (showBottomBar && isBarVisible)
            ) {
                content(
                    if (showBottomBar) {
                        PaddingValues(top = padding.calculateTopPadding(), bottom = 0.dp)
                    } else {
                        effectivePadding
                    }
                )
            }
        }

        // Classic M3 NavigationBar overlaid with dynamic scroll hide/show.
        if (!isFloatingNavBar) {
            AnimatedVisibility(
                visible = showBottomBar && isBarVisible,
                enter = slideInVertically(animationSpec = spatialIntSpec) { it } +
                    fadeIn(animationSpec = effectsFloatSpec),
                exit = slideOutVertically(animationSpec = spatialIntSpec) { it } +
                    fadeOut(animationSpec = effectsFloatSpec),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                BottomNavigationBar(
                    currentDestination = currentDestination,
                    destinations = destinations,
                    showLabels = showNavLabels,
                    isFloating = false,
                    onDestinationSelected = onDestinationSelected
                )
            }
        }

        // Floating Expressive Navigation Pill overlaid with dynamic scroll hide/show.
        if (isFloatingNavBar) {
            AnimatedVisibility(
                visible = showBottomBar && isBarVisible,
                enter = slideInVertically(animationSpec = spatialIntSpec) { it + it / 2 } +
                    fadeIn(animationSpec = effectsFloatSpec),
                exit = slideOutVertically(animationSpec = spatialIntSpec) { it + it / 2 } +
                    fadeOut(animationSpec = effectsFloatSpec),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 12.dp, start = 20.dp, end = 20.dp)
            ) {
                BottomNavigationBar(
                    currentDestination = currentDestination,
                    destinations = destinations,
                    showLabels = showNavLabels,
                    isFloating = true,
                    onDestinationSelected = onDestinationSelected
                )
            }
        }
    }
}
