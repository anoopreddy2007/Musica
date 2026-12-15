package com.musica.app.ui.settings

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.musica.app.data.extractor.AudioStreamResolver
import com.musica.app.data.local.AppSettings
import com.musica.app.data.local.DatabaseProvider
import com.musica.app.data.local.LibraryBackupHelper
import com.musica.app.data.local.SongCache
import com.musica.app.data.local.StreamQuality
import com.musica.app.data.local.ThemeMode
import com.musica.app.data.model.Song
import com.musica.app.ui.library.LibraryViewModel
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    appSettings: AppSettings,
    libraryViewModel: LibraryViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember { DatabaseProvider.getDatabase(context) }
    val songCache = remember { SongCache(context) }
    val streamResolver = remember { AudioStreamResolver(context) }

    val themeMode by appSettings.themeMode.collectAsState()
    val streamQuality by appSettings.streamQuality.collectAsState()
    val relatedAutoplay by appSettings.relatedAutoplay.collectAsState()
    val resumeOnStart by appSettings.resumeOnStart.collectAsState()
    val lastExtractionTime by appSettings.lastExtractionTime.collectAsState()
    val lastExtractionStatus by appSettings.lastExtractionStatus.collectAsState()

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var isTestingStream by remember { mutableStateOf(false) }
    var testStreamMessage by remember { mutableStateOf<String?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = LibraryBackupHelper.exportJson(database)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(json)
                }
                Toast.makeText(context, "Library backup exported", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream)).readText()
                } ?: throw Exception("Unable to read file")

                val summary = LibraryBackupHelper.importJson(database, json)
                Toast.makeText(
                    context,
                    "Imported ${summary.likedCount} likes, ${summary.playlistCount} playlists",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 165.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Settings",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // ==========================================
            // APPEARANCE
            // ==========================================
            item {
                SettingsSection(title = "Appearance") {
                    Text(
                        text = "Theme",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            SettingsChip(
                                label = mode.label,
                                selected = themeMode == mode,
                                onClick = { appSettings.setThemeMode(mode) }
                            )
                        }
                    }
                }
            }

            // ==========================================
            // PLAYBACK
            // ==========================================
            item {
                SettingsSection(title = "Playback & Audio") {
                    Text(
                        text = "Stream Quality",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StreamQuality.entries.forEach { quality ->
                            SettingsChip(
                                label = quality.label,
                                selected = streamQuality == quality,
                                onClick = { appSettings.setStreamQuality(quality) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    SettingsSwitchRow(
                        title = "Related-song autoplay",
                        subtitle = "Automatically queue similar songs when queue ends",
                        checked = relatedAutoplay,
                        onCheckedChange = { appSettings.setRelatedAutoplay(it) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "Resume playback on app start",
                        subtitle = "Restore last session queue when opening Musica",
                        checked = resumeOnStart,
                        onCheckedChange = { appSettings.setResumeOnStart(it) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    GlassPillButton(
                        text = "Open System Equalizer",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val eqIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
                            eqIntent.putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                            eqIntent.putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                            if (eqIntent.resolveActivity(context.packageManager) != null) {
                                context.startActivity(eqIntent)
                            } else {
                                Toast.makeText(
                                    context,
                                    "No system equalizer found on this device",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }

            // ==========================================
            // LIBRARY & STORAGE
            // ==========================================
            item {
                SettingsSection(title = "Library & Cache") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryPillButton(
                            text = "Export JSON",
                            modifier = Modifier.weight(1f),
                            onClick = { exportJsonLauncher.launch("musica_library_backup.json") }
                        )
                        GlassPillButton(
                            text = "Import JSON",
                            modifier = Modifier.weight(1f),
                            onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPillButton(
                            text = "Clear Images",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                context.imageLoader.memoryCache?.clear()
                                context.imageLoader.diskCache?.clear()
                                Toast.makeText(context, "Image cache cleared", Toast.LENGTH_SHORT).show()
                            }
                        )
                        GlassPillButton(
                            text = "Clear Cache",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                songCache.clearAll()
                                Toast.makeText(context, "Extractor & search cache cleared", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    GlassPillButton(
                        text = "Clear Listening History",
                        textColor = Color(0xFFFF6B6B),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showClearHistoryDialog = true }
                    )
                }
            }

            // ==========================================
            // EXTRACTOR DIAGNOSTICS
            // ==========================================
            item {
                SettingsSection(title = "Extractor Diagnostics") {
                    Text(
                        text = "Extractor: NewPipeExtractor v0.26.5",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Status: $lastExtractionStatus",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val formattedTime = if (lastExtractionTime > 0L) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(lastExtractionTime))
                    } else {
                        "Never"
                    }
                    Text(
                        text = "Last successful extraction: $formattedTime",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    PrimaryPillButton(
                        text = if (isTestingStream) "Testing..." else "Test Stream",
                        enabled = !isTestingStream,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            isTestingStream = true
                            testStreamMessage = "Testing stream..."
                            scope.launch {
                                val testSong = Song(
                                    videoId = "jfKfPfyJRdk",
                                    title = "Test Stream"
                                )
                                val result = streamResolver.resolve(testSong)
                                testStreamMessage = result.fold(
                                    onSuccess = { "Success (${it.bitrate} kbps)" },
                                    onFailure = { "Failed: ${it.message}" }
                                )
                                isTestingStream = false
                            }
                        }
                    )

                    testStreamMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = msg,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // ==========================================
            // ABOUT & NOTICE
            // ==========================================
            item {
                SettingsSection(title = "About") {
                    Text(
                        text = "Musica v1.3.0",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Unofficial client notice: Musica is an independent, unofficial music player. It does not require a Google account or login and is not affiliated with YouTube or Google.",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassPillButton(
                        text = "Open Source Licenses",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showLicensesDialog = true }
                    )
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear listening history?") },
            text = { Text("All listening history will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        libraryViewModel.clearHistory()
                        showClearHistoryDialog = false
                        Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Clear", color = Color(0xFFFF6B6B))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open Source Licenses") },
            text = {
                Text(
                    "• Jetpack Compose & AndroidX (Apache 2.0)\n" +
                        "• AndroidX Media3 / ExoPlayer (Apache 2.0)\n" +
                        "• NewPipeExtractor (GPL-3.0)\n" +
                        "• Coil (Apache 2.0)\n" +
                        "• Retrofit & OkHttp (Apache 2.0)\n" +
                        "• Gson (Apache 2.0)\n" +
                        "• Room (Apache 2.0)"
                )
            },
            confirmButton = {
                Button(onClick = { showLicensesDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp)
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SettingsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) Color.White else Color.White.copy(alpha = 0.10f)
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (selected) Color.White else Color.White.copy(alpha = 0.12f)
                ),
                RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun PrimaryPillButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(CircleShape)
            .background(if (enabled) Color.White else Color.White.copy(alpha = 0.35f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.Black,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun GlassPillButton(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                CircleShape
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.18f)
            )
        )
    }
}