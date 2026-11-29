package com.example.ntm.activity

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.example.ntm.R
import com.example.ntm.activity.component.PlaylistCover
import com.example.ntm.data.toUiTrack
import com.example.ntm.db.entity.PlaylistEntity
import com.example.ntm.db.entity.TrackWithCover
import com.example.ntm.navigation.Destination
import com.example.ntm.ui.viewmodel.MainViewModel
import com.example.ntm.ui.viewmodel.PlayerViewModel
import com.example.ntm.ui.viewmodel.PlaylistViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    navController: NavHostController?,
    playlistViewModel: PlaylistViewModel,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    playlistId: Long
) {
    val playlistData by remember(playlistId) {
        playlistViewModel.getPlaylistDetails(playlistId)
    }.collectAsState(initial = null)
    val allLibraryTracks by mainViewModel.tracksWithCovers.collectAsState()

    var showAddTrackDialog by remember { mutableStateOf(false) }
    var showCoverOptions by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            playlistData?.playlist?.let { pl -> playlistViewModel.setCustomCover(pl, it) }
        }
    }

    if (playlistData == null) return

    val playlist = playlistData!!.playlist
    val tracks = playlistData!!.tracks
    val customCoverPath = playlistData!!.customCoverPath

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { navController?.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Опции плейлиста")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Переименовать") },
                                onClick = {
                                    showMenu = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Удалить плейлист", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMenu = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showCoverOptions = true },
                ) {
                    PlaylistCover(
                        playlist = playlist,
                        tracks = tracks,
                        customCoverPath = customCoverPath,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                            .padding(4.dp)
                    ) {
                        Icon(Icons.Default.Edit, "Изменить обложку", modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(playlist.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        pluralStringResource(R.plurals.track_count, tracks.size, tracks.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    Row {
                        Button(
                            onClick = {
                                if (tracks.isNotEmpty()) {
                                    playerViewModel.playTrack(
                                        selectedTrack = tracks.first().toUiTrack(),
                                        rawTracks = tracks
                                    )
                                    navController?.navigate(Destination.Route.PLAYER)
                                }
                            },
                            enabled = tracks.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Слушать")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (tracks.isNotEmpty()) {
                                    val shuffled = tracks.shuffled()
                                    playerViewModel.playTrack(
                                        selectedTrack = shuffled.first().toUiTrack(),
                                        rawTracks = shuffled
                                    )
                                    navController?.navigate(Destination.Route.PLAYER)
                                }
                            },
                            enabled = tracks.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Треки", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = { showAddTrackDialog = true }) {
                    Icon(Icons.Default.AddCircle, contentDescription = "Добавить трек", tint = MaterialTheme.colorScheme.primary)
                }
            }

            if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("В плейлисте пока нет треков", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { showAddTrackDialog = true }) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Добавить треки")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(tracks, key = { it.track.id }) { trackWithCover ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    playerViewModel.playTrack(
                                        selectedTrack = trackWithCover.toUiTrack(),
                                        rawTracks = tracks
                                    )
                                    navController?.navigate(Destination.Route.PLAYER)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (trackWithCover.cover?.path != null) {
                                AsyncImage(
                                    model = File(trackWithCover.cover.path),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(trackWithCover.track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    trackWithCover.artist?.name ?: "Неизвестный исполнитель",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                playlistViewModel.removeTrackFromPlaylist(playlist.id, trackWithCover.track.id)
                            }) {
                                Icon(
                                    Icons.Default.RemoveCircleOutline,
                                    contentDescription = "Удалить из плейлиста",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCoverOptions) {
        AlertDialog(
            onDismissRequest = { showCoverOptions = false },
            title = { Text("Обложка плейлиста") },
            text = {
                Column {
                    TextButton(onClick = { playlistViewModel.updateCoverType(playlist, 0); showCoverOptions = false }) {
                        Text("Последний добавленный трек")
                    }
                    TextButton(onClick = { playlistViewModel.updateCoverType(playlist, 1); showCoverOptions = false }) {
                        Text("Сетка из 4 треков")
                    }
                    TextButton(onClick = {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        showCoverOptions = false
                    }) {
                        Text("Выбрать из галереи")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCoverOptions = false }) { Text("Закрыть") }
            }
        )
    }

    if (showRenameDialog) {
        var newName by remember { mutableStateOf(playlist.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Переименовать плейлист") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        playlistViewModel.renamePlaylist(playlist, newName.trim())
                    }
                    showRenameDialog = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить плейлист?") },
            text = { Text("Вы уверены, что хотите удалить плейлист «${playlist.name}»?") },
            confirmButton = {
                TextButton(onClick = {
                    playlistViewModel.deletePlaylist(playlist)
                    showDeleteDialog = false
                    navController?.popBackStack()
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showAddTrackDialog) {
        var searchQuery by remember { mutableStateOf("") }
        val existingIds = tracks.map { it.track.id }.toSet()
        val availableTracks = allLibraryTracks.filter { it.track.id !in existingIds && (
            searchQuery.isBlank() ||
            it.track.title.contains(searchQuery, ignoreCase = true) ||
            (it.artist?.name?.contains(searchQuery, ignoreCase = true) == true)
        ) }

        AlertDialog(
            onDismissRequest = { showAddTrackDialog = false },
            title = { Text("Добавить трек") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Поиск трека...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    if (availableTracks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Нет доступных треков", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.height(260.dp)) {
                            items(availableTracks, key = { it.track.id }) { trackWithCover ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            playlistViewModel.addTrackToPlaylist(playlist.id, trackWithCover.track.id)
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(trackWithCover.track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            trackWithCover.artist?.name ?: "Неизвестный исполнитель",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(Icons.Default.Add, contentDescription = "Добавить", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddTrackDialog = false }) { Text("Готово") } }
        )
    }
}