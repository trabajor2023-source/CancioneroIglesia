package com.iglesia.cancionero.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.iglesia.cancionero.ui.screens.AddEditSongScreen
import com.iglesia.cancionero.ui.screens.PlaylistDetailScreen
import com.iglesia.cancionero.ui.screens.PlaylistsScreen
import com.iglesia.cancionero.ui.screens.SettingsScreen
import com.iglesia.cancionero.ui.screens.SongDetailScreen
import com.iglesia.cancionero.ui.screens.SongsScreen
import com.iglesia.cancionero.ui.viewmodel.CancioneroViewModel

private sealed class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    data object Songs : BottomTab("songs", "Cancionero", Icons.Rounded.LibraryMusic)
    data object Playlists : BottomTab("playlists", "Repertorios", Icons.Rounded.QueueMusic)
    data object Settings : BottomTab("settings", "Respaldo", Icons.Rounded.Settings)
}

@Composable
fun CancioneroRoot(viewModel: CancioneroViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val bottomTabs = listOf(BottomTab.Songs, BottomTab.Playlists, BottomTab.Settings)
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomTab.Songs.route,
            modifier = Modifier.padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else innerPadding.calculateBottomPadding())
        ) {
            composable(BottomTab.Songs.route) {
                SongsScreen(
                    viewModel = viewModel,
                    onSongClick = { id -> navController.navigate("song/$id") },
                    onAddSongClick = { navController.navigate("edit/0") }
                )
            }

            composable(BottomTab.Playlists.route) {
                PlaylistsScreen(
                    viewModel = viewModel,
                    onPlaylistClick = { id -> navController.navigate("playlist/$id") }
                )
            }

            composable(BottomTab.Settings.route) {
                SettingsScreen(viewModel = viewModel)
            }

            composable(
                route = "song/{songId}?playlistId={playlistId}",
                arguments = listOf(
                    navArgument("songId") { type = NavType.LongType },
                    navArgument("playlistId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val songId = entry.arguments?.getLong("songId") ?: return@composable
                val rawPlaylistId = entry.arguments?.getLong("playlistId") ?: -1L
                val playlistId = rawPlaylistId.takeIf { it > 0L }

                SongDetailScreen(
                    songId = songId,
                    playlistId = playlistId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate("edit/$id") },
                    onOpenSong = { nextId ->
                        val target = if (playlistId != null) {
                            "song/$nextId?playlistId=$playlistId"
                        } else {
                            "song/$nextId"
                        }
                        navController.navigate(target) {
                            popUpTo(entry.destination.id) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = "edit/{songId}",
                arguments = listOf(navArgument("songId") { type = NavType.LongType })
            ) { entry ->
                val rawId = entry.arguments?.getLong("songId") ?: 0L
                val songId = rawId.takeIf { it > 0L }

                AddEditSongScreen(
                    songId = songId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onSaved = { savedId ->
                        if (songId == null) {
                            navController.navigate("song/$savedId") {
                                popUpTo("edit/0") { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    }
                )
            }

            composable(
                route = "playlist/{playlistId}",
                arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
            ) { entry ->
                val playlistId = entry.arguments?.getLong("playlistId") ?: return@composable
                PlaylistDetailScreen(
                    playlistId = playlistId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSong = { songId, pId ->
                        navController.navigate("song/$songId?playlistId=$pId")
                    }
                )
            }
        }
    }
}
