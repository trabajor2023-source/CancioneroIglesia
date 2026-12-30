package com.iglesia.cancionero.ui.screens

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iglesia.cancionero.domain.ChordEngine
import com.iglesia.cancionero.domain.ChordNotation
import com.iglesia.cancionero.domain.SongCategory
import com.iglesia.cancionero.ui.components.AudioPlayerBar
import com.iglesia.cancionero.ui.components.ChordLyricsView
import com.iglesia.cancionero.ui.components.PdfViewerComponent
import com.iglesia.cancionero.ui.viewmodel.CancioneroViewModel
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailScreen(
    songId: String,
    playlistId: String?,
    viewModel: CancioneroViewModel,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenSong: (String) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val allSongs by viewModel.allSongs.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val audioState by viewModel.audioState.collectAsState()
    val profile by viewModel.userProfile.collectAsState()
    val isAdmin = profile?.isAdmin == true

    val currentSong = allSongs.firstOrNull { it.id == songId }
    val activePlaylist = playlistId?.let { id -> playlists.firstOrNull { it.id == id } }
    val playlistSongIds = activePlaylist?.songIds.orEmpty()

    var transposeSteps by remember(songId) { mutableIntStateOf(0) }
    var showChords by remember(songId) { mutableStateOf(settings.showChordsByDefault) }
    var notation by remember(songId) { mutableStateOf(settings.chordNotation) }
    var fontSizeSp by remember(songId) { mutableFloatStateOf(settings.defaultFontSizeSp) }
    var selectedTab by remember(songId) { mutableIntStateOf(0) }
    var autoScroll by remember(songId) { mutableStateOf(false) }
    var keepScreenOn by remember { mutableStateOf(settings.keepScreenOn) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }

    var remotePdfFile by remember(songId) { mutableStateOf<File?>(null) }
    var isPdfLoading by remember(songId) { mutableStateOf(false) }
    var pdfError by remember(songId) { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()

    DisposableEffect(keepScreenOn) {
        val window = (context as? Activity)?.window
        if (keepScreenOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    LaunchedEffect(currentSong?.id, currentSong?.audioUrl) {
        currentSong?.let {
            if (!it.audioUrl.isNullOrBlank()) viewModel.prepareTrackMetadata(it)
        }
    }

    LaunchedEffect(selectedTab, currentSong?.pdfUrl) {
        val pdfUrl = currentSong?.pdfUrl
        if (selectedTab == 1 && !pdfUrl.isNullOrBlank() && remotePdfFile == null && !isPdfLoading) {
            isPdfLoading = true
            pdfError = null
            viewModel.fetchRemotePdf(pdfUrl, "${currentSong.id}_${currentSong.updatedAt}")
                .onSuccess { remotePdfFile = it }
                .onFailure { pdfError = "No se pudo descargar el PDF. Revisa tu conexión." }
            isPdfLoading = false
        }
    }

    LaunchedEffect(autoScroll) {
        while (autoScroll) {
            if (scrollState.value < scrollState.maxValue) {
                scrollState.scrollTo(scrollState.value + 1)
                delay(42L)
            } else {
                autoScroll = false
            }
        }
    }

    if (currentSong == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Cargando…") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Canción no encontrada", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val hasPdf = !currentSong.pdfUrl.isNullOrBlank()
    val hasAudio = !currentSong.audioUrl.isNullOrBlank()
    val isThisAudioLoaded = hasAudio && audioState.loadedUrl == currentSong.audioUrl
    val displayKey = ChordEngine.transposeKey(currentSong.originalKey, transposeSteps, notation)

    val currentPlaylistIndex = playlistSongIds.indexOf(currentSong.id)
    val prevSongId = if (currentPlaylistIndex > 0) playlistSongIds[currentPlaylistIndex - 1] else null
    val nextSongId = if (currentPlaylistIndex in 0 until playlistSongIds.lastIndex) playlistSongIds[currentPlaylistIndex + 1] else null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = currentSong.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildList {
                            currentSong.number?.let { add("#$it") }
                            add(SongCategory.fromLabel(currentSong.category).label)
                            if (currentSong.tempoBpm.isNotBlank()) add(currentSong.tempoBpm)
                        }.joinToString(" • ")
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (isAdmin) {
                        IconButton(onClick = { onEdit(currentSong.id) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Editar")
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Más opciones")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            if (isAdmin) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                                    text = { Text("Agregar a repertorio") },
                                    onClick = {
                                        showMenu = false
                                        showAddToPlaylistDialog = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                text = { Text("Compartir letra y acordes") },
                                onClick = {
                                    showMenu = false
                                    val text = ChordEngine.toShareableText(
                                        title = currentSong.title,
                                        author = currentSong.author,
                                        originalKey = currentSong.originalKey,
                                        lyrics = currentSong.lyrics,
                                        semitones = transposeSteps,
                                        notation = notation,
                                        includeChords = showChords
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, currentSong.title)
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Compartir canto"))
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.WbSunny,
                                        contentDescription = null,
                                        tint = if (keepScreenOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                text = {
                                    Text(if (keepScreenOn) "Pantalla encendida: Sí" else "Pantalla encendida: No")
                                },
                                onClick = {
                                    keepScreenOn = !keepScreenOn
                                    showMenu = false
                                }
                            )
                            if (isAdmin) {
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    text = { Text("Eliminar canción", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column {
                if (activePlaylist != null && playlistSongIds.size > 1 && currentPlaylistIndex >= 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = { prevSongId?.let(onOpenSong) },
                                enabled = prevSongId != null
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                                Text("Anterior")
                            }
                            Text(
                                text = "${currentPlaylistIndex + 1} / ${playlistSongIds.size}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            TextButton(
                                onClick = { nextSongId?.let(onOpenSong) },
                                enabled = nextSongId != null
                            ) {
                                Text("Siguiente")
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                }

                if (hasAudio) {
                    AudioPlayerBar(
                        displayName = currentSong.audioDisplayName ?: "Pista MP3",
                        durationHintMs = currentSong.audioDurationMs,
                        playbackState = audioState,
                        isThisTrackLoaded = isThisAudioLoaded,
                        onPlayPause = { viewModel.playOrToggleTrack(currentSong) },
                        onSeek = viewModel::seekAudio,
                        onToggleLoop = viewModel::toggleAudioLoop,
                        onCycleSpeed = viewModel::cycleAudioSpeed
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (hasPdf) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Letra y Acordes") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Partitura PDF") }
                    )
                }
            }

            if (selectedTab == 0 || !hasPdf) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = showChords,
                            onClick = { showChords = !showChords },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (showChords) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(if (showChords) "Acordes" else "Solo letra") }
                        )
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 4.dp)
                        ) {
                            IconButton(
                                onClick = { transposeSteps-- },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Remove,
                                    contentDescription = "Bajar medio tono",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = when {
                                    displayKey.isNotBlank() -> displayKey
                                    transposeSteps == 0 -> "Tono"
                                    transposeSteps > 0 -> "+$transposeSteps"
                                    else -> "$transposeSteps"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { transposeSteps++ },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Subir medio tono",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (transposeSteps != 0) {
                                IconButton(
                                    onClick = { transposeSteps = 0 },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.RestartAlt,
                                        contentDescription = "Tono original",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        FilterChip(
                            selected = notation == ChordNotation.LATIN,
                            onClick = {
                                notation = if (notation == ChordNotation.ENGLISH) ChordNotation.LATIN else ChordNotation.ENGLISH
                            },
                            label = {
                                Text(if (notation == ChordNotation.LATIN) "Do Re Mi" else "C D E")
                            }
                        )
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { fontSizeSp = (fontSizeSp - 1.5f).coerceAtLeast(13f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.TextDecrease, contentDescription = "Reducir letra", modifier = Modifier.size(18.dp))
                            }
                            FilledTonalIconButton(
                                onClick = { fontSizeSp = (fontSizeSp + 1.5f).coerceAtMost(30f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.TextIncrease, contentDescription = "Aumentar letra", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    item {
                        FilterChip(
                            selected = autoScroll,
                            onClick = { autoScroll = !autoScroll },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (autoScroll) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Auto-scroll") }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    AnimatedVisibility(visible = currentSong.author.isNotBlank() || currentSong.notes.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(12.dp)
                        ) {
                            if (currentSong.author.isNotBlank()) {
                                Text(
                                    text = currentSong.author,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (currentSong.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = currentSong.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    ChordLyricsView(
                        rawLyrics = currentSong.lyrics,
                        originalKey = currentSong.originalKey,
                        semitones = transposeSteps,
                        notation = notation,
                        showChords = showChords,
                        fontSizeSp = fontSizeSp
                    )

                    if (transposeSteps != 0 && currentSong.originalKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(20.dp))
                        val diffLabel = if (transposeSteps > 0) "+$transposeSteps" else "$transposeSteps"
                        Text(
                            text = "Transportada $diffLabel semitonos (original: ${currentSong.originalKey})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(80.dp))
                }
            } else {
                when {
                    isPdfLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator()
                                Text("Cargando partitura PDF…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    pdfError != null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(pdfError.orEmpty(), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    else -> {
                        PdfViewerComponent(
                            pdfFile = remotePdfFile,
                            displayName = currentSong.pdfDisplayName ?: "Partitura.pdf",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && isAdmin) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("¿Eliminar canción?") },
            text = {
                Text("Se eliminará «${currentSong.title}» y su pista MP3 / PDF para todos los usuarios.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteSong(currentSong, onDeleted = onBack)
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showAddToPlaylistDialog && isAdmin) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylistDialog = false },
            title = { Text("Agregar a repertorio") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Aún no tienes repertorios. Ve a la pestaña «Repertorios» para crear uno.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        playlists.forEach { item ->
                            TextButton(
                                onClick = {
                                    viewModel.addSongToPlaylist(item, currentSong.id)
                                    showAddToPlaylistDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.name)
                                    Text(
                                        "${item.songIds.size} cantos",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddToPlaylistDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }
}
