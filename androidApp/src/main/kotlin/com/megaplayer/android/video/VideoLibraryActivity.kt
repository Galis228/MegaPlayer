package com.megaplayer.android.video

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.MainActivity
import com.megaplayer.shared.ui.components.DropdownMenu
import com.megaplayer.shared.ui.components.RecoloredTheme
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.provider.Settings as SystemSettings

@UnstableApi
class VideoLibraryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val dark = isSystemInDarkTheme()
            val scheme =
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
                    dark -> darkColorScheme()
                    else -> lightColorScheme()
                }
            RecoloredTheme(colorScheme = scheme) {
                LibraryScreen(
                    onOpenMusic = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                    },
                )
            }
        }
    }
}

private fun videoPermissions(): Array<String> =
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
        }

        else -> {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

private fun hasVideoAccess(context: Context): Boolean =
    videoPermissions().any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

/** Android 14+ lets the user share only some videos; the rest stay hidden until they allow more. */
private fun hasOnlySelectedVideos(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
        PackageManager.PERMISSION_GRANTED

private enum class SortMode(
    val label: String,
) {
    Date("По дате"),
    Name("По названию"),
    Size("По размеру"),
    Length("По длительности"),
}

@UnstableApi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryScreen(onOpenMusic: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(hasVideoAccess(context)) }
    var onlySelected by remember { mutableStateOf(hasOnlySelectedVideos(context)) }
    var videos by remember { mutableStateOf<List<VideoItem>?>(null) }
    var resume by remember { mutableStateOf<Map<String, ResumeState>>(emptyMap()) }
    var folder by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(SortMode.entries.find { it.name == VideoSettings.librarySort(context) } ?: SortMode.Date) }
    var sortMenu by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted = hasVideoAccess(context)
            refreshKey++
        }

    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(videoPermissions())
    }

    // Reload when coming back from the player so progress bars and "continue" stay current.
    LaunchedEffect(lifecycleOwner, granted, refreshKey) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Access may have changed in the system settings meanwhile.
            granted = hasVideoAccess(context)
            onlySelected = hasOnlySelectedVideos(context)
            if (granted) {
                videos = withContext(Dispatchers.IO) { VideoStore.loadVideos(context) }
            }
            resume = withContext(Dispatchers.IO) { ResumeStore.all(context) }
        }
    }

    val all = videos.orEmpty()
    val folders =
        remember(all) {
            all
                .groupBy { it.folder }
                .toList()
                .sortedByDescending { it.second.size }
                .map { it.first }
        }
    val shown =
        remember(all, folder, query, sort) {
            all
                .filter { folder == null || it.folder == folder }
                .filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
                .let { list ->
                    when (sort) {
                        SortMode.Date -> list.sortedByDescending { it.dateAddedSec }
                        SortMode.Name -> list.sortedWith(compareBy(NaturalOrder) { it.title })
                        SortMode.Size -> list.sortedByDescending { it.sizeBytes }
                        SortMode.Length -> list.sortedByDescending { it.durationMs }
                    }
                }
        }
    val continueList =
        remember(all, resume) {
            val byUri = all.associateBy { it.uri.toString() }
            resume.entries
                .filter { (_, state) -> state.positionMs in 1..<state.durationMs }
                .sortedByDescending { it.value.updatedAt }
                .mapNotNull { (uri, _) -> byUri[uri] }
                .take(12)
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Поиск видео") },
                            singleLine = true,
                            colors =
                                TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text("Видео", fontWeight = FontWeight.SemiBold)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        searching = !searching
                        if (!searching) query = ""
                    }) {
                        Icon(if (searching) MegaPlayerIcons.Filled.Close else MegaPlayerIcons.Filled.Search, "Поиск")
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) { Icon(MegaPlayerIcons.Outlined.Tune, "Сортировка") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            mode.label,
                                            fontWeight = if (mode == sort) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (mode == sort) MaterialTheme.colorScheme.primary else Color.Unspecified,
                                        )
                                    },
                                    onClick = {
                                        sort = mode
                                        VideoSettings.setLibrarySort(context, mode.name)
                                        sortMenu = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onOpenMusic) { Icon(MegaPlayerIcons.Filled.MusicNote, "Музыка") }
                },
            )
        },
    ) { padding ->
        when {
            !granted -> {
                Column(
                    Modifier.fillMaxSize().padding(padding).padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(MegaPlayerIcons.Filled.Movie, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text("Нужен доступ к видео на телефоне", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    FilledTonalButton(onClick = { permissionLauncher.launch(videoPermissions()) }) { Text("Разрешить") }
                }
            }

            videos == null -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { Text("Загрузка…") }
            }

            all.isEmpty() -> {
                Column(
                    Modifier.fillMaxSize().padding(padding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Видео не найдено")
                    if (onlySelected) LimitedAccessCard(onSelectMore = { permissionLauncher.launch(videoPermissions()) })
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (onlySelected) {
                        item { LimitedAccessCard(onSelectMore = { permissionLauncher.launch(videoPermissions()) }) }
                    }
                    if (continueList.isNotEmpty() && query.isBlank() && folder == null) {
                        item {
                            Text(
                                "Продолжить просмотр",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(continueList, key = { it.id }) { video ->
                                    ContinueCard(video, resume[video.uri.toString()]) {
                                        val siblings =
                                            all.filter { it.folder == video.folder }.sortedWith(
                                                compareBy(NaturalOrder) { it.title },
                                            )
                                        VideoPlayerActivity.open(context, siblings, siblings.indexOf(video).coerceAtLeast(0))
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                FilterChip(selected = folder == null, onClick = { folder = null }, label = { Text("Все · ${all.size}") })
                            }
                            items(folders) { name ->
                                val count = all.count { it.folder == name }
                                FilterChip(
                                    selected = folder == name,
                                    onClick = { folder = if (folder == name) null else name },
                                    label = { Text("${name.ifBlank { "Без папки" }} · $count") },
                                )
                            }
                        }
                    }
                    items(shown, key = { it.id }) { video ->
                        VideoRow(video, resume[video.uri.toString()]) {
                            VideoPlayerActivity.open(context, shown, shown.indexOf(video))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LimitedAccessCard(onSelectMore: () -> Unit) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Text("Открыт доступ только к выбранным видео", style = MaterialTheme.typography.titleSmall)
            Row {
                TextButton(onClick = onSelectMore) { Text("Выбрать ещё") }
                TextButton(onClick = {
                    context.startActivity(
                        Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                }) { Text("Открыть все") }
            }
        }
    }
}

@Composable
private fun ContinueCard(
    video: VideoItem,
    state: ResumeState?,
    onClick: () -> Unit,
) {
    Column(Modifier.width(200.dp).clickable(onClick = onClick)) {
        Thumbnail(video, Modifier.fillMaxWidth().aspectRatio(16 / 9f), state)
        Text(
            video.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 6.dp),
        )
        state?.let {
            Text(
                "Осталось ${formatDuration(it.durationMs - it.positionMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VideoRow(
    video: VideoItem,
    state: ResumeState?,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Thumbnail(video, Modifier.width(144.dp).aspectRatio(16 / 9f), state)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            val details =
                buildList {
                    add(formatSize(video.sizeBytes))
                    if (video.height > 0) add("${minOf(video.width, video.height)}p")
                    if (state != null && state.durationMs > 0 && state.positionMs >= state.durationMs) add("просмотрено")
                }.joinToString(" · ")
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val thumbCache = LruCache<Long, Bitmap>(120)

@Composable
private fun Thumbnail(
    video: VideoItem,
    modifier: Modifier,
    state: ResumeState?,
) {
    val context = LocalContext.current
    val bitmap by produceState(thumbCache.get(video.id), video.id) {
        if (value == null) {
            value =
                withContext(Dispatchers.IO) {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            context.contentResolver.loadThumbnail(video.uri, Size(384, 216), null)
                        } else {
                            MediaMetadataRetriever().run {
                                try {
                                    setDataSource(context, video.uri)
                                    getFrameAtTime(1_000_000)
                                } finally {
                                    release()
                                }
                            }
                        }
                    }.getOrNull()?.also { thumbCache.put(video.id, it) }
                }
        }
    }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        bitmap?.let {
            Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Surface(
            color = Color.Black.copy(alpha = 0.7f),
            contentColor = Color.White,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
        ) {
            Text(formatDuration(video.durationMs), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
        }
        if (state != null && state.durationMs > 0 && state.positionMs in 1..<state.durationMs) {
            LinearProgressIndicator(
                progress = { state.positionMs.toFloat() / state.durationMs },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                drawStopIndicator = {},
                gapSize = 0.dp,
            )
        }
    }
}

private fun formatSize(bytes: Long): String =
    when {
        bytes >= 1L shl 30 -> "%.1f ГБ".format(bytes / (1L shl 30).toDouble())
        bytes >= 1L shl 20 -> "%.0f МБ".format(bytes / (1L shl 20).toDouble())
        else -> "%.0f КБ".format(bytes / 1024.0)
    }

/** Sorts "Episode 2" before "Episode 10". */
private object NaturalOrder : Comparator<String> {
    private val chunk = Regex("\\d+|\\D+")

    override fun compare(
        a: String,
        b: String,
    ): Int {
        val left = chunk.findAll(a.lowercase()).map { it.value }.toList()
        val right = chunk.findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(left.size, right.size)) {
            val x = left[i]
            val y = right[i]
            val result =
                if (x[0].isDigit() && y[0].isDigit()) {
                    x
                        .trimStart('0')
                        .length
                        .compareTo(y.trimStart('0').length)
                        .takeIf { it != 0 } ?: x.compareTo(y)
                } else {
                    x.compareTo(y)
                }
            if (result != 0) return result
        }
        return left.size.compareTo(right.size)
    }
}
