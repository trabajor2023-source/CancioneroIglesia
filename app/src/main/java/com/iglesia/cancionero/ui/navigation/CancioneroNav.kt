package com.iglesia.cancionero.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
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
import com.iglesia.cancionero.ui.screens.LoginScreen
import com.iglesia.cancionero.ui.screens.PlaylistDetailScreen
import com.iglesia.cancionero.ui.screens.PlaylistsScreen
import com.iglesia.cancionero.ui.screens.ProfileScreen
import com.iglesia.cancionero.ui.screens.SongDetailScreen
import com.iglesia.cancionero.ui.screens.SongsScreen
import com.iglesia.cancionero.ui.viewmodel.CancioneroViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private sealed class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    data object Songs : BottomTab("songs", "Cancionero", Icons.Rounded.LibraryMusic)
    data object Playlists : BottomTab("playlists", "Repertorios", Icons.AutoMirrored.Rounded.QueueMusic)
    data object Profile : BottomTab("profile", "Perfil", Icons.Rounded.Person)
}

private fun encodeArg(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
private fun decodeArg(value: String): String = URLDecoder.decode(value, StandardCharsets.UTF_8.name())

@Composable
fun CancioneroRoot(viewModel: CancioneroViewModel) {
    val authUid by viewModel.authUid.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    if (authUid == null) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            LoginScreen(
                viewModel = viewModel,
                modifier = Modifier.padding(padding)
            )
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val bottomTabs = listOf(BottomTab.Songs, BottomTab.Playlists, BottomTab.Profile)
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
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(BottomTab.Songs.route) {
                SongsScreen(
                    viewModel = viewModel,
                    onSongClick = { id -> navController.navigate("song/${encodeArg(id)}") },
                    onAddSongClick = { navController.navigate("edit/new") }
                )
            }

            composable(BottomTab.Playlists.route) {
                PlaylistsScreen(
                    viewModel = viewModel,
                    onPlaylistClick = { id -> navController.navigate("playlist/${encodeArg(id)}") }
                )
            }

            composable(BottomTab.Profile.route) {
                ProfileScreen(viewModel = viewModel)
            }

            composable(
                route = "song/{songId}?playlistId={playlistId}",
                arguments = listOf(
                    navArgument("songId") { type = NavType.StringType },
                    navArgument("playlistId") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { entry ->
                val songId = decodeArg(entry.arguments?.getString("songId") ?: return@composable)
                val rawPlaylistId = entry.arguments?.getString("playlistId").orEmpty()
                val playlistId = rawPlaylistId.takeIf { it.isNotBlank() }?.let(::decodeArg)

                SongDetailScreen(
                    songId = songId,
                    playlistId = playlistId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate("edit/${encodeArg(id)}") },
                    onOpenSong = { nextId ->
                        val target = if (playlistId != null) {
                            "song/${encodeArg(nextId)}?playlistId=${encodeArg(playlistId)}"
                        } else {
                            "song/${encodeArg(nextId)}"
                        }
                        navController.navigate(target) {
                            popUpTo(entry.destination.id) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = "edit/{songId}",
                arguments = listOf(navArgument("songId") { type = NavType.StringType })
            ) { entry ->
                val rawId = entry.arguments?.getString("songId") ?: "new"
                val songId = rawId.takeIf { it != "new" }?.let(::decodeArg)

                AddEditSongScreen(
                    songId = songId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onSaved = { savedId ->
                        if (songId == null) {
                            navController.navigate("song/${encodeArg(savedId)}") {
                                popUpTo("edit/new") { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    }
                )
            }

            composable(
                route = "playlist/{playlistId}",
                arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
            ) { entry ->
                val playlistId = decodeArg(entry.arguments?.getString("playlistId") ?: return@composable)
                PlaylistDetailScreen(
                    playlistId = playlistId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSong = { songId, pId ->
                        navController.navigate("song/${encodeArg(songId)}?playlistId=${encodeArg(pId)}")
                    }
                )
            }
        }
    }
}
