package com.palia.spliter

import android.net.Uri
import android.os.Bundle
import android.os.Environment
import java.io.File
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaItem.ClippingConfiguration
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.delay
import android.os.Handler
import android.os.Looper
import java.util.Locale

private val Blue = Color(0xFF0866F5)
private val Cyan = Color(0xFF20C7FF)
private val Ink = Color(0xFF101828)
private val Page = Color(0xFFF7FAFF)
private val Line = Color(0xFFE5EDFA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SpliterApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpliterApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(1800); showSplash = false }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var tab by remember { mutableStateOf("Home") }
    var duration by remember { mutableLongStateOf(0L) }
    var playhead by remember { mutableLongStateOf(0L) }
    val cuts = remember { mutableStateListOf<Long>() }
    val player = remember { ExoPlayer.Builder(context).build() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedVideo = uri
            cuts.clear()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = false
            tab = "Split"
        }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    LaunchedEffect(selectedVideo) {
        while (selectedVideo != null) {
            if (player.duration > 0) duration = player.duration
            playhead = player.currentPosition.coerceAtLeast(0L)
            delay(200)
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Cyan, background = Page, surface = Color.White, onSurface = Ink)) {
        if (showSplash) {
            SplashScreen()
        } else {
            Scaffold(
                containerColor = Page,
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        val items = listOf("Home", "Split", "Projects", "Profile")
                        val icons = listOf(Icons.Default.Home, Icons.Default.ContentCut, Icons.Default.VideoLibrary, Icons.Default.Person)
                        items.forEachIndexed { index, label ->
                            NavigationBarItem(
                                selected = tab == label,
                                onClick = { tab = label },
                                icon = { Icon(icons[index], contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = Blue, selectedTextColor = Blue, indicatorColor = Color(0xFFEAF2FF))
                            )
                        }
                    }
                }
            ) { padding ->
                when (tab) {
                    "Split" -> EditorScreen(
                        Modifier.padding(padding), selectedVideo, player, duration, playhead, cuts,
                        onPick = { picker.launch("video/*") },
                        onSeek = { player.seekTo(it) },
                        onSplit = {
                            val point = player.currentPosition
                            if (point > 0 && point < duration && cuts.none { kotlin.math.abs(it - point) < 400 }) {
                                cuts.add(point)
                                Toast.makeText(context, "Split marker added", Toast.LENGTH_SHORT).show()
                            } else Toast.makeText(context, "Move to a valid position first", Toast.LENGTH_SHORT).show()
                        },
                        onRemove = { cuts.remove(it) },
                        onExport = { exportSplitClips(context, selectedVideo, duration, cuts.toList()) }
                    )
                    "Projects" -> InfoPage("My Projects", "Your saved editing projects will appear here.")
                    "Profile" -> InfoPage("Profile", "By PaliaAPK HUB • Developer by ShanPalia")
                    else -> HomeScreen(Modifier.padding(padding), { picker.launch("video/*") }, { tab = "Split" })
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(112.dp).background(Blue, RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = "Spliter", tint = Color.White, modifier = Modifier.size(62.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text("Spliter", style = MaterialTheme.typography.headlineLarge, color = Blue, fontWeight = FontWeight.Black)
            Text("Video Splitter & Cutter", color = Ink.copy(alpha = .7f), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(28.dp))
            Text("By PaliaAPK HUB", color = Blue, fontWeight = FontWeight.Bold)
            Text("Developer by ShanPalia", color = Ink.copy(alpha = .6f), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun HomeScreen(modifier: Modifier, onPick: () -> Unit, onEditor: () -> Unit) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Spliter", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Blue)
                Text("Video Editor & Cutter", color = Ink.copy(alpha = .65f))
            }
            IconButton(onClick = {}) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF4FF)), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp)) {
                Text("Create videos your way", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Split clips, add music, style text and build your story.", color = Ink.copy(alpha = .7f))
                Spacer(Modifier.height(16.dp))
                Button(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Select Video")
                }
            }
        }
        Text("Quick Tools", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard("Split Video", Icons.Default.ContentCut, Modifier.weight(1f), onEditor)
            ToolCard("Trim Video", Icons.Default.VideoLibrary, Modifier.weight(1f), onEditor)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard("Add Music", Icons.Default.LibraryMusic, Modifier.weight(1f), onEditor)
            ToolCard("Add Text", Icons.Default.TextFields, Modifier.weight(1f), onEditor)
        }
        Spacer(Modifier.weight(1f))
        Text("By PaliaAPK HUB", color = Blue, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("Developer by ShanPalia", color = Ink.copy(alpha = .65f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp))
    }
}

@Composable
private fun ToolCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.height(112.dp).clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Line), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EditorScreen(
    modifier: Modifier, video: Uri?, player: ExoPlayer, duration: Long, playhead: Long, cuts: List<Long>,
    onPick: () -> Unit, onSeek: (Long) -> Unit, onSplit: () -> Unit, onRemove: (Long) -> Unit, onExport: () -> Unit
) {
    Column(modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Editor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onPick) { Text("Change video") }
        }
        if (video == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = onPick) { Text("Choose a video to edit") }
            }
        } else {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.Black)) {
                AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } }, modifier = Modifier.fillMaxWidth().height(220.dp))
            }
            Text("${stamp(playhead)} / ${stamp(duration)}", fontWeight = FontWeight.SemiBold)
            Slider(value = if (duration > 0) playhead.toFloat().coerceIn(0f, duration.toFloat()) else 0f, onValueChange = { onSeek(it.toLong()) }, valueRange = 0f..duration.coerceAtLeast(1L).toFloat())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSplit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.ContentCut, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Split here")
                }
                OutlinedButton(onClick = { player.seekTo(0) }, modifier = Modifier.weight(1f)) { Text("Go to start") }
            }
            Text("Timeline • ${cuts.size + 1} clip sections", fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Line)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Video track", color = Blue, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().height(38.dp).background(Color(0xFFE8F2FF), RoundedCornerShape(8.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat((cuts.size + 1).coerceAtLeast(1)) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(Blue.copy(alpha = .78f), RoundedCornerShape(4.dp)))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Split markers", style = MaterialTheme.typography.labelLarge)
                    if (cuts.isEmpty()) Text("Seek the video and tap Split here.", color = Ink.copy(alpha = .6f))
                    else LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(cuts.sorted()) { point ->
                            AssistChip(onClick = { onSeek(point) }, label = { Text(stamp(point) + "  ×") }, modifier = Modifier.clickable { onRemove(point) })
                        }
                    }
                }
            }
            Button(onClick = onExport, modifier = Modifier.fillMaxWidth(), enabled = duration > 0) {
                Icon(Icons.Default.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Export all clips")
            }
            Text("Exports each section between split markers as a separate MP4 file.", color = Ink.copy(alpha = .6f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InfoPage(title: String, message: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(message, color = Ink.copy(alpha = .65f))
    }
}

private fun stamp(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
}

private fun exportSplitClips(context: android.content.Context, source: Uri?, durationMs: Long, cutPoints: List<Long>) {
    if (source == null || durationMs <= 0L) {
        Toast.makeText(context, "Please select a video first", Toast.LENGTH_SHORT).show()
        return
    }
    val boundaries = (listOf(0L) + cutPoints.distinct().filter { it > 0L && it < durationMs }.sorted() + durationMs)
    val ranges = boundaries.zipWithNext().filter { it.second > it.first }
    if (ranges.isEmpty()) {
        Toast.makeText(context, "No valid clip sections found", Toast.LENGTH_SHORT).show()
        return
    }

    val outputDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "Spliter")
    if (!outputDir.exists()) outputDir.mkdirs()
    val mainHandler = Handler(Looper.getMainLooper())
    var index = 0

    fun exportNext() {
        if (index >= ranges.size) {
            Toast.makeText(context, "Done! ${ranges.size} MP4 clips saved in Spliter app Movies folder.", Toast.LENGTH_LONG).show()
            return
        }
        val (startMs, endMs) = ranges[index]
        val output = File(outputDir, "Spliter_Part_${index + 1}.mp4")
        if (output.exists()) output.delete()
        val clipping = ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build()
        val mediaItem = MediaItem.Builder().setUri(source).setClippingConfiguration(clipping).build()
        val editedItem = EditedMediaItem.Builder(mediaItem).build()
        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    index += 1
                    mainHandler.post { exportNext() }
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    mainHandler.post { Toast.makeText(context, "Export failed on Part ${index + 1}: ${exportException.message}", Toast.LENGTH_LONG).show() }
                }
            }).build()
        try { transformer.start(editedItem, output.absolutePath) }
        catch (error: Exception) { Toast.makeText(context, "Could not export Part ${index + 1}: ${error.message}", Toast.LENGTH_LONG).show() }
    }
    Toast.makeText(context, "Exporting ${ranges.size} clips…", Toast.LENGTH_SHORT).show()
    exportNext()
}
