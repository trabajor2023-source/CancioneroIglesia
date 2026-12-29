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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailScreen(
    songId: Long,
    playlistId: Long?,
    viewModel: CancioneroViewModel,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenSong: (Long) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val song by viewModel.observeSong(songId).collectAsState(initial = null)
    val audioState by viewModel.audioState.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val playlistSongs by remember(playlistId) {
        if (playlistId != null) viewModel.observeSongsForPlaylist(playlistId)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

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

    val scrollState = rememberScrollState()

    // Keep screen awake during worship/rehearsal
    DisposableEffect(keepScreenOn) {
        val window = (context as? Activity)?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Load audio metadata when viewing a song with audio
    LaunchedEffect(song?.id, song?.audioPath) {
        song?.let {
            if (!it.audioPath.isNullOrBlank()) {
                viewModel.loadSongAudioIfNeeded(it)
            }
        }
    }

    // Gentle auto-scroll loop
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

    val currentSong = song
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

    val hasPdf = !currentSong.pdfPath.isNullOrBlank()
    val hasAudio = !currentSong.audioPath.isNullOrBlank()
    val resolvedAudio = remember(currentSong.audioPath) { viewModel.resolveFile(currentSong.audioPath) }
    val resolvedPdf = remember(currentSong.pdfPath) { viewModel.resolveFile(currentSong.pdfPath) }
    val isThisAudioLoaded = resolvedAudio != null && audioState.loadedPath == resolvedAudio.absolutePath
    val displayKey = ChordEngine.transposeKey(currentSong.originalKey, transposeSteps, notation)

    // Playlist prev / next helpers
    val currentPlaylistIndex = playlistSongs.indexOfFirst { it.song.id == currentSong.id }
    val prevSongId = if (currentPlaylistIndex > 0) playlistSongs[currentPlaylistIndex - 1].song.id else null
    val nextSongId = if (currentPlaylistIndex in 0 until playlistSongs.lastIndex) playlistSongs[currentPlaylistIndex + 1].song.id else null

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
                    IconButton(onClick = { viewModel.toggleFavorite(currentSong) }) {
                        Icon(
                            imageVector = if (currentSong.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorita",
                            tint = if (currentSong.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onEdit(currentSong.id) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Más opciones")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                                text = { Text("Agregar a repertorio") },
                                onClick = {
                                    showMenu = false
                                    showAddToPlaylistDialog = true
                                }
                            )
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
            )
        },
        bottomBar = {
            Column {
                // Playlist quick navigation bar when opened from a worship setlist
                if (playlistId != null && playlistSongs.size > 1 && currentPlaylistIndex >= 0) {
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
                                text = "${currentPlaylistIndex + 1} / ${playlistSongs.size}",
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

                // Built-in offline audio player when audio file is attached
                if (hasAudio) {
                    AudioPlayerBar(
                        displayName = currentSong.audioDisplayName ?: "Audio adjunto",
                        durationHintMs = currentSong.audioDurationMs,
                        playbackState = audioState,
                        isThisTrackLoaded = isThisAudioLoaded,
                        onPlayPause = { viewModel.playOrToggleSongAudio(currentSong) },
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
            // Optional Lyrics / PDF tabs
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
                // Musician toolbar: chords toggle, transpose +/-, notation, font size, auto-scroll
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

                    // Transposer pill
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

                    // Notation switch (C D E <-> Do Re Mi)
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

                    // Font size controls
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

                    // Auto-scroll toggle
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

                // Lyrics & Chords scroll area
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
                PdfViewerComponent(
                    pdfFile = resolvedPdf,
                    displayName = currentSong.pdfDisplayName ?: "Partitura.pdf",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("¿Eliminar canción?") },
            text = {
                Text("Se eliminará «${currentSong.title}» y sus archivos de audio o PDF guardados dentro de la app.")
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

    if (showAddToPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylistDialog = false },
            title = { Text("Agregar a repertorio") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Aún no tienes repertorios. Ve a la pestaña «Repertorios» para crear uno (ej. Misa Domingo).")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        playlists.forEach { item ->
                            TextButton(
                                onClick = {
                                    viewModel.addSongToPlaylist(item.playlist.id, currentSong.id)
                                    showAddToPlaylistDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.playlist.name)
                                    Text(
                                        "${item.songCount} cantos",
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
