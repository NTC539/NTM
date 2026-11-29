package com.example.ntm.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.ntm.activity.*
import com.example.ntm.ui.viewmodel.ArtistViewModel
import com.example.ntm.ui.viewmodel.LyricsViewModel
import com.example.ntm.ui.viewmodel.MainViewModel
import com.example.ntm.ui.viewmodel.PlayerViewModel
import com.example.ntm.ui.viewmodel.PlaylistViewModel

@Composable
fun AppNavHost(
    navController: NavHostController,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    playlistViewModel: PlaylistViewModel,
    artistViewModel: ArtistViewModel,
    lyricsViewModel: LyricsViewModel,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Destination.Home.route,
        modifier = modifier
    ) {
        composable(Destination.Home.route) {
            HomeScreen(navController, mainViewModel, playerViewModel, playlistViewModel)
        }
        composable(Destination.Search.route) {
            SearchScreen(
                navController = navController,
                mainViewModel = mainViewModel,
                artistViewModel = artistViewModel,
                playlistViewModel = playlistViewModel,
                playerViewModel = playerViewModel
            )
        }
        composable(Destination.Settings.route) {
            SettingsScreen(mainViewModel)
        }
        composable(Destination.Route.PLAYER) {
            PlayerScreen(navController, playerViewModel)
        }
        composable(Destination.Route.QUEUE) {
            QueueScreen(navController, playerViewModel)
        }
        composable(Destination.Route.LYRICS) {
            LyricsScreen(navController, playerViewModel, lyricsViewModel)
        }
        composable(Destination.Route.PLAYLISTS) {
            PlaylistsScreen(navController, playlistViewModel)
        }
        composable("${Destination.Route.PLAYLIST_DETAIL}/{playlistId}") { backStackEntry ->
            val playlistId = backStackEntry.arguments?.getString("playlistId")?.toLongOrNull() ?: 0L
            PlaylistDetailScreen(navController, playlistViewModel, mainViewModel, playerViewModel, playlistId)
        }
        composable(Destination.Route.ARTISTS) {
            ArtistsScreen(navController, artistViewModel)
        }
        composable("${Destination.Route.ARTIST_DETAIL}/{artistId}") { backStackEntry ->
            val artistId = backStackEntry.arguments?.getString("artistId")?.toLongOrNull() ?: 0L
            ArtistDetailScreen(navController, artistViewModel, playerViewModel, playlistViewModel, artistId)
        }
    }
}