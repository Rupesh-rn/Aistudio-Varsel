package com.varsel.expensetracker.ui.navigation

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Provides the vertical bottom clearance required by the overlaid floating navigation pill
 * (including the system gesture/navigation bar inset) so tab screens can apply it inside
 * their own scrollable contentPadding and FAB offsets instead of clipping the outer viewport.
 */
val LocalFloatingNavPadding = staticCompositionLocalOf { 0.dp }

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
    val floatingPillClearance = if (useFloatingOverlay) {
        navBarBottomInset + (if (showNavLabels) 88.dp else 72.dp)
    } else {
        0.dp
    }

    // Keep one stable Box -> Scaffold -> content slot so navigating to sub-screens or
    // loading floatingNavBar from DataStore never tears down the NavGraph / ViewModel state.
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = if (useFloatingOverlay) {
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            } else {
                ScaffoldDefaults.contentWindowInsets
            },
            bottomBar = {
                if (showBottomBar && !isFloatingNavBar) {
                    BottomNavigationBar(
                        currentDestination = currentDestination,
                        destinations = destinations,
                        showLabels = showNavLabels,
                        isFloating = false,
                        onDestinationSelected = onDestinationSelected
                    )
                }
            }
        ) { padding ->
            CompositionLocalProvider(LocalFloatingNavPadding provides floatingPillClearance) {
                content(padding)
            }
        }

        if (useFloatingOverlay) {
            BottomNavigationBar(
                currentDestination = currentDestination,
                destinations = destinations,
                showLabels = showNavLabels,
                isFloating = true,
                onDestinationSelected = onDestinationSelected,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 12.dp, start = 20.dp, end = 20.dp)
            )
        }
    }
}
