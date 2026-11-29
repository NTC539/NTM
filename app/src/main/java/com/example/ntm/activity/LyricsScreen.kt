package com.example.ntm.activity

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.ntm.navigation.Destination
import com.example.ntm.ui.viewmodel.LyricsViewModel
import com.example.ntm.ui.viewmodel.PlayerViewModel

@Composable
fun LyricsScreen(
    navController: NavHostController? = null,
    playerViewModel: PlayerViewModel,
    lyricsViewModel: LyricsViewModel
) {
    val playerState by playerViewModel.playerState.collectAsState()
    val track = playerState.currentTrack

    if (track == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Нет активного трека", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val lyricsEntity by lyricsViewModel.getLyrics(track.id).collectAsState(initial = null)
    val isLoading by lyricsViewModel.isLoading.collectAsState()
    val error by lyricsViewModel.error.collectAsState()

    var isEditing by remember { mutableStateOf(false) }
    var editableText by remember { mutableStateOf("") }

    LaunchedEffect(lyricsEntity) {
        if (!isEditing) {
            editableText = lyricsEntity?.text ?: ""
        }
    }

    Scaffold(
        bottomBar = {
            PlayerBottomBar(navController = navController, currentRoute = Destination.Route.LYRICS)
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Шапка
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { navController?.popBackStack() }) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Закрыть", tint = MaterialTheme.colorScheme.onBackground)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(track.title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(track.artistName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                if (!lyricsEntity?.text.isNullOrBlank()) {
                    IconButton(onClick = {
                        lyricsViewModel.deleteLyrics(track.id)
                        editableText = ""
                        isEditing = false
                    }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Удалить текст",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = {
                    if (isEditing) {
                        lyricsViewModel.saveManualLyrics(track.id, editableText)
                    }
                    isEditing = !isEditing
                }) {
                    Icon(
                        imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                        contentDescription = if (isEditing) "Сохранить" else "Редактировать",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Кнопки действия
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                OutlinedButton(
                    onClick = { lyricsViewModel.loadFromGenius(track.id, track.artistName, track.title) },
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Genius")
                    }
                }
                OutlinedButton(
                    onClick = {
                        isEditing = true
                        editableText = lyricsEntity?.text ?: ""
                    }
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ручной ввод")
                }
                if (!lyricsEntity?.text.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            lyricsViewModel.deleteLyrics(track.id)
                            editableText = ""
                            isEditing = false
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Удалить текст", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Удалить")
                    }
                }
            }

            if (error != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Текст или поле ввода
            if (isEditing) {
                OutlinedTextField(
                    value = editableText,
                    onValueChange = { editableText = it },
                    modifier = Modifier.fillMaxSize().weight(1f),
                    placeholder = { Text("Введите текст песни...") },
                    textStyle = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!lyricsEntity?.text.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                lyricsViewModel.deleteLyrics(track.id)
                                editableText = ""
                                isEditing = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("Удалить")
                        }
                    }
                    Button(
                        onClick = {
                            lyricsViewModel.saveManualLyrics(track.id, editableText)
                            isEditing = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Сохранить")
                    }
                }
            } else {
                if (editableText.isBlank()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Текст не найден.\nЗагрузите из Genius или введите вручную.",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = editableText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(bottom = 32.dp)
                        )
                    }
                }
            }
        }
    }
}
