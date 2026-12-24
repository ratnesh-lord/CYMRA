package com.fable.audio.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fable.audio.core.designsystem.FableColors
import com.fable.audio.presentation.FableViewModel
import com.fable.audio.presentation.custom_editor.CustomPresetBuilderScreen
import com.fable.audio.presentation.explore.ExploreScreen
import com.fable.audio.presentation.home.HomeScreen
import com.fable.audio.presentation.preset_details.PresetDetailsScreen
import com.fable.audio.presentation.settings.SettingsScreen
import com.fable.audio.presentation.studio.StudioScreen

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab("home", "Home", Icons.Rounded.Home),
    BottomTab("explore", "Explore", Icons.Rounded.AutoAwesome),
    BottomTab("studio", "Studio", Icons.Rounded.GraphicEq),
    BottomTab("settings", "Settings", Icons.Rounded.Settings)
)

@Composable
fun FableAppRoot(viewModel: FableViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    val statusMessage by viewModel.statusMessage.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    if (!prefs.onboardingCompleted) {
        AlertDialog(
            onDismissRequest = { viewModel.completeOnboarding() },
            containerColor = FableColors.SurfaceElevated,
            title = { Text("Welcome to CYMRA", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column {
                    Text(
                        "Feel Every Frequency — powered by a real-time 10-band DSP engine tuned for your Nothing Phone (2a).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "• Full DSP processing works on CYMRA's Sound Demo, imported files, and local music.\n" +
                            "• Spotify, Apple Music, and Amazon Music block raw audio access with DRM, so CYMRA never fakes processing on them.\n" +
                            "• Everything runs 100% on-device with zero uploads.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.completeOnboarding() },
                    colors = ButtonDefaults.buttonColors(containerColor = FableColors.Violet)
                ) {
                    Text("Start Listening")
                }
            }
        )
    }

    Scaffold(
        containerColor = FableColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(FableColors.Surface.copy(alpha = 0.96f))
                        .border(1.dp, FableColors.BorderSoft, RoundedCornerShape(24.dp))
                ) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo("home") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = FableColors.Cyan,
                                    selectedTextColor = FableColors.Cyan,
                                    indicatorColor = FableColors.Cyan.copy(alpha = 0.14f),
                                    unselectedIconColor = FableColors.TextMuted,
                                    unselectedTextColor = FableColors.TextMuted
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = "home"
            ) {
                composable("home") {
                    HomeScreen(
                        viewModel = viewModel,
                        onOpenPresetDetails = { id -> navController.navigate("details/$id") },
                        onOpenExplore = { navController.navigate("explore") { launchSingleTop = true } },
                        onOpenStudio = { navController.navigate("studio") { launchSingleTop = true } },
                        onOpenSettings = { navController.navigate("settings") { launchSingleTop = true } }
                    )
                }
                composable("explore") {
                    ExploreScreen(
                        viewModel = viewModel,
                        onOpenDetails = { id -> navController.navigate("details/$id") },
                        onCreateCustom = { navController.navigate("builder/animated_epic") }
                    )
                }
                composable("studio") {
                    StudioScreen(
                        viewModel = viewModel,
                        onOpenCustomBuilder = { id -> navController.navigate("builder/$id") }
                    )
                }
                composable("settings") {
                    SettingsScreen(viewModel = viewModel)
                }
                composable(
                    route = "details/{presetId}",
                    arguments = listOf(navArgument("presetId") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("presetId") ?: "animated_epic"
                    PresetDetailsScreen(
                        presetId = id,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onEditCustom = { srcId -> navController.navigate("builder/$srcId") },
                        onOpenRelated = { relId -> navController.navigate("details/$relId") }
                    )
                }
                composable(
                    route = "builder/{presetId}",
                    arguments = listOf(navArgument("presetId") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("presetId") ?: "animated_epic"
                    CustomPresetBuilderScreen(
                        sourcePresetId = id,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
