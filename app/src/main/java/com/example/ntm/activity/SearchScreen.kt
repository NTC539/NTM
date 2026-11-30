package com.example.ntm.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.example.ntm.R
import com.example.ntm.activity.component.AddToPlaylistDialog
import com.example.ntm.activity.component.PlaylistCover
import com.example.ntm.data.toUiTrack
import com.example.ntm.db.entity.TrackWithCover
import com.example.ntm.navigation.Destination
import com.example.ntm.ui.viewmodel.ArtistViewModel
import com.example.ntm.ui.viewmodel.ArtistWithTracks
import com.example.ntm.ui.viewmodel.MainViewModel
import com.example.ntm.ui.viewmodel.PlayerViewModel
import com.example.ntm.ui.viewmodel.PlaylistViewModel
import com.example.ntm.ui.viewmodel.PlaylistWithTracks
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navController: NavHostController? = null,
    mainViewModel: MainViewModel,
    artistViewModel: ArtistViewModel,
    playlistViewModel: PlaylistViewModel,
    playerViewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val allTracks by mainViewModel.tracksWithCovers.collectAsState()
    val allArtists by artistViewModel.allArtistsWithTracks.collectAsState()
    val allPlaylists by playlistViewModel.allPlaylistsWithTracks.collectAsState()
    var trackToAddToPlaylist by remember { mutableStateOf<TrackWithCover?>(null) }
    var selectedTrackForArtistPicker by remember { mutableStateOf<TrackWithCover?>(null) }

    val filteredTracks = remember(searchQuery, allTracks) {
        if (searchQuery.isBlank()) emptyList()
        else allTracks.filter { trackWithCover ->
            trackWithCover.track.title.contains(searchQuery, ignoreCase = true) ||
            trackWithCover.artists.any { artist -> artist.name.contains(searchQuery, ignoreCase = true) }
        }
    }

    val filteredArtists = remember(searchQuery, allArtists) {
        if (searchQuery.isBlank()) emptyList()
        else allArtists.filter {
            it.artist.name.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredPlaylists = remember(searchQuery, allPlaylists) {
        if (searchQuery.isBlank()) emptyList()
        else allPlaylists.filter {
            it.playlist.name.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(12.dp)),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Очистить")
                    }
                }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = Color.Transparent
            )
        )

        if (searchQuery.isBlank()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Поиск по трекам, артистам и плейлистам",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (filteredTracks.isEmpty() && filteredArtists.isEmpty() && filteredPlaylists.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Ничего не найдено",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                if (filteredTracks.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.filter_tracks)) }
                    items(filteredTracks, key = { "track_${it.track.id}" }) { trackWithCover ->
                        TrackItem(
                            trackWithCover = trackWithCover,
                            onTrackClick = {
                                playerViewModel.playTrack(
                                    selectedTrack = trackWithCover.toUiTrack(),
                                    rawTracks = filteredTracks
                                )
                                navController?.navigate(Destination.Route.PLAYER)
                            },
                            onAddToPlaylistClick = { trackToAddToPlaylist = trackWithCover },
                            onArtistClick = if (trackWithCover.artists.isNotEmpty()) {
                                {
                                    if (trackWithCover.artists.size == 1) {
                                        navController?.navigate("${Destination.Route.ARTIST_DETAIL}/${trackWithCover.artists.first().id}")
                                    } else {
                                        selectedTrackForArtistPicker = trackWithCover
                                    }
                                }
                            } else null
                        )
                    }
                }

                if (filteredArtists.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.nav_artists)) }
                    items(filteredArtists, key = { "artist_${it.artist.id}" }) { artistWithTracks ->
                        SearchArtistRow(artistWithTracks) {
                            navController?.navigate("${Destination.Route.ARTIST_DETAIL}/${artistWithTracks.artist.id}")
                        }
                    }
                }

                if (filteredPlaylists.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.nav_playlists)) }
                    items(filteredPlaylists, key = { "playlist_${it.playlist.id}" }) { playlistWithTracks ->
                        SearchPlaylistRow(playlistWithTracks) {
                            navController?.navigate("${Destination.Route.PLAYLIST_DETAIL}/${playlistWithTracks.playlist.id}")
                        }
                    }
                }
            }
        }
    }

    trackToAddToPlaylist?.let { trackWithCover ->
        AddToPlaylistDialog(
            trackId = trackWithCover.track.id,
            playlistViewModel = playlistViewModel,
            onDismiss = { trackToAddToPlaylist = null }
        )
    }

    selectedTrackForArtistPicker?.let { trackWithCover ->
        AlertDialog(
            onDismissRequest = { selectedTrackForArtistPicker = null },
            title = { Text("Выберите артиста") },
            text = {
                Column {
                    trackWithCover.artists.forEach { artist ->
                        TextButton(
                            onClick = {
                                val artistId = artist.id
                                selectedTrackForArtistPicker = null
                                navController?.navigate("${Destination.Route.ARTIST_DETAIL}/$artistId")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(artist.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTrackForArtistPicker = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
fun SearchArtistRow(item: ArtistWithTracks, onClick: () -> Unit) {
    val coverPath = item.tracks.firstOrNull { it.cover?.path != null }?.cover?.path
    val trackCount = item.tracks.size

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (coverPath != null) {
                AsyncImage(
                    model = File(coverPath),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(item.artist.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
            Text(
                pluralStringResource(R.plurals.track_count, trackCount, trackCount),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun SearchPlaylistRow(item: PlaylistWithTracks, onClick: () -> Unit) {
    val trackCount = item.tracks.size

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            PlaylistCover(
                playlist = item.playlist,
                tracks = item.tracks,
                customCoverPath = item.customCoverPath,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(item.playlist.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
            Text(
                pluralStringResource(R.plurals.track_count, trackCount, trackCount),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
