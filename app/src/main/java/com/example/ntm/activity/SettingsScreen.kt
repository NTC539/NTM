package com.example.ntm.activity

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ntm.R
import com.example.ntm.server.MusicServerService
import com.example.ntm.ui.viewmodel.MainViewModel
import com.example.ntm.utils.NetworkUtils
import com.example.ntm.utils.PathUtils

enum class SettingsCategory {
    MAIN, STORAGE, STREAMING
}

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var currentCategory by remember { mutableStateOf(SettingsCategory.MAIN) }

    when (currentCategory) {
        SettingsCategory.MAIN -> {
            SettingsMainContent(
                onCategoryClick = { category -> currentCategory = category }
            )
        }
        SettingsCategory.STORAGE -> {
            StorageSettingsContent(
                viewModel = viewModel,
                onBackClick = { currentCategory = SettingsCategory.MAIN }
            )
        }
        SettingsCategory.STREAMING -> {
            StreamingServerSettingsContent(
                onBackClick = { currentCategory = SettingsCategory.MAIN }
            )
        }
    }
}

@Composable
private fun SettingsMainContent(
    onCategoryClick: (SettingsCategory) -> Unit
) {
    val options = listOf(
        SettingsOption(R.string.settings_appearance, Icons.Outlined.Palette) {  },
        SettingsOption(R.string.settings_storage_title, Icons.Outlined.Storage) { onCategoryClick(SettingsCategory.STORAGE) },
        SettingsOption("Локальный стриминг-сервер", Icons.Outlined.WifiTethering) { onCategoryClick(SettingsCategory.STREAMING) },
        SettingsOption(R.string.settings_about, Icons.Outlined.Info) {  }
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(16.dp)
        )

        LazyColumn {
            items(options) { option ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { option.onClick() }.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(option.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = option.getTitle(LocalContext.current),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun StreamingServerSettingsContent(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    var isRunning by remember { mutableStateOf(MusicServerService.isRunning) }
    // Fetch IP dynamically so network changes are reflected immediately
    val ip = NetworkUtils.getLocalIpAddress(context) ?: "127.0.0.1"
    val serverUrl = "http://$ip:8080"

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val intent = Intent(context, MusicServerService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        isRunning = true
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                text = "Локальный стриминг-сервер",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(modifier = Modifier.padding(16.dp)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Статус сервера", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (isRunning) "Работает в локальной сети" else "Остановлен",
                                color = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = isRunning,
                            onCheckedChange = { checked ->
                                val intent = Intent(context, MusicServerService::class.java)
                                if (checked) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            context.startForegroundService(intent)
                                        } else {
                                            context.startService(intent)
                                        }
                                        isRunning = true
                                    }
                                } else {
                                    context.stopService(intent)
                                    isRunning = false
                                }
                            }
                        )
                    }

                    if (isRunning) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Адрес для доступа в сети Wi-Fi:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(serverUrl, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text("Доступные API эндпоинты:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text("• GET $serverUrl/api/tracks — список всех треков (JSON)", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text("• GET $serverUrl/api/tracks/{id} — информация о треке", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text("• GET $serverUrl/api/tracks/{id}/stream — стриминг аудио (HTTP Range)", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text("• GET $serverUrl/api/albums — список альбомов", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text("• GET $serverUrl/api/artists — список исполнителей", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun StorageSettingsContent(
    viewModel: MainViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val scanPaths by viewModel.scanPaths.collectAsState()
    val excludedPaths by viewModel.excludedPaths.collectAsState()
    var showClearDialog by remember { mutableStateOf(false) }

    val scanFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                PathUtils.getPathFromTreeUri(context, it)?.let { path -> viewModel.addScanPath(path) }
            } catch (e: SecurityException) {
                Toast.makeText(context, "Ошибка доступа", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val excludeFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                PathUtils.getPathFromTreeUri(context, it)?.let { path -> viewModel.addExcludedPath(path) }
            } catch (e: SecurityException) {
                Toast.makeText(context, "Ошибка доступа", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                text = stringResource(R.string.settings_storage_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { SectionHeader("Пути для сканирования") { scanFolderPicker.launch(null) } }
            if (scanPaths.isEmpty()) {
                item { Text("Сканируется папка Music по умолчанию", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(scanPaths) { pathEntity ->
                PathItem(pathEntity.path) { viewModel.removeScanPath(pathEntity.path) }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }

            item { SectionHeader("Исключенные пути") { excludeFolderPicker.launch(null) } }
            items(excludedPaths) { pathEntity ->
                PathItem(pathEntity.path) { viewModel.removeExcludedPath(pathEntity.path) }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
            item { HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showClearDialog = true }.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_clear_db), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.settings_clear_db_sub), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.dialog_clear_db_title)) },
            text = { Text(stringResource(R.string.dialog_clear_db_message)) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearMediaLibrary(); showClearDialog = false }) {
                    Text(stringResource(R.string.btn_clear), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

data class SettingsOption(
    val titleResId: Int,
    val icon: ImageVector,
    val onClick: () -> Unit
) {
    constructor(titleText: String, icon: ImageVector, onClick: () -> Unit) : this(0, icon, onClick) {
        this.titleText = titleText
    }
    var titleText: String? = null
    fun getTitle(context: android.content.Context): String {
        return titleText ?: context.getString(titleResId)
    }
}

@Composable
private fun SectionHeader(title: String, onAddClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        IconButton(onClick = onAddClick) {
            Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PathItem(path: String, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(path, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
        }
    }
}
