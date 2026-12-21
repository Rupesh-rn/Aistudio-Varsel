package com.varsel.expensetracker.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp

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
    val layoutDirection = LocalLayoutDirection.current

    if (showBottomBar && isFloatingNavBar) {
        val floatingExtraBottom = if (showNavLabels) 88.dp else 72.dp
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold { padding ->
                val adjustedPadding = PaddingValues(
                    start = padding.calculateStartPadding(layoutDirection),
                    top = padding.calculateTopPadding(),
                    end = padding.calculateEndPadding(layoutDirection),
                    bottom = padding.calculateBottomPadding() + floatingExtraBottom
                )
                content(adjustedPadding)
            }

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
    } else {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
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
            content(padding)
        }
    }
}
