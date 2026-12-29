package com.iglesia.cancionero.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iglesia.cancionero.data.db.SongEntity
import com.iglesia.cancionero.domain.ChordEngine
import com.iglesia.cancionero.domain.SongCategory
import com.iglesia.cancionero.domain.formatDuration
import com.iglesia.cancionero.ui.components.ChordLyricsView
import com.iglesia.cancionero.ui.theme.LocalSanctuaryColors
import com.iglesia.cancionero.ui.viewmodel.CancioneroViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSongScreen(
    songId: Long?,
    viewModel: CancioneroViewModel,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsState()
    val extraColors = LocalSanctuaryColors.current
    val isEditing = songId != null && songId > 0L

    var loadedOriginal by remember { mutableStateOf<SongEntity?>(null) }
    var isLoading by remember { mutableStateOf(isEditing) }
    var isImporting by remember { mutableStateOf(false) }

    var numberText by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SongCategory.ALABANZA) }
    var originalKey by remember { mutableStateOf("G") }
    var tempoBpm by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var lyricsField by remember { mutableStateOf(TextFieldValue("")) }
    var isFavorite by remember { mutableStateOf(false) }

    var audioPath by remember { mutableStateOf<String?>(null) }
    var audioDisplayName by remember { mutableStateOf<String?>(null) }
    var audioDurationMs by remember { mutableLongStateOf(0L) }

    var pdfPath by remember { mutableStateOf<String?>(null) }
    var pdfDisplayName by remember { mutableStateOf<String?>(null) }

    var categoryExpanded by remember { mutableStateOf(false) }
    var editorTab by remember { mutableIntStateOf(0) } // 0 = Editor, 1 = Vista previa
    var titleError by remember { mutableStateOf<String?>(null) }

    // Load existing song or suggest next number
    LaunchedEffect(songId) {
        if (isEditing && songId != null) {
            val existing = viewModel.getSongById(songId)
            loadedOriginal = existing
            if (existing != null) {
                numberText = existing.number?.toString().orEmpty()
                title = existing.title
                author = existing.author
                category = SongCategory.fromLabel(existing.category)
                originalKey = existing.originalKey.ifBlank { "G" }
                tempoBpm = existing.tempoBpm
                notes = existing.notes
                lyricsField = TextFieldValue(existing.lyrics)
                isFavorite = existing.isFavorite
                audioPath = existing.audioPath
                audioDisplayName = existing.audioDisplayName
                audioDurationMs = existing.audioDurationMs
                pdfPath = existing.pdfPath
                pdfDisplayName = existing.pdfDisplayName
            }
            isLoading = false
        } else {
            val next = viewModel.getNextSongNumber()
            numberText = next.toString()
        }
    }

    // SAF Pickers — copy files into app-private storage so they stay 100% offline
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            viewModel.importAudioFile(uri)
                .onSuccess { info ->
                    val oldTemp = audioPath
                    if (oldTemp != null && oldTemp != loadedOriginal?.audioPath) {
                        viewModel.discardTempFile(oldTemp)
                    }
                    audioPath = info.relativePath
                    audioDisplayName = info.displayName
                    audioDurationMs = info.durationMs
                    if (title.isBlank()) {
                        title = info.displayName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                    }
                    viewModel.showMessage("Audio cargado: ${info.displayName}")
                }
                .onFailure {
                    viewModel.showMessage("No se pudo importar el audio: ${it.localizedMessage ?: "error"}")
                }
            isImporting = false
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            viewModel.importPdfFile(uri)
                .onSuccess { info ->
                    val oldTemp = pdfPath
                    if (oldTemp != null && oldTemp != loadedOriginal?.pdfPath) {
                        viewModel.discardTempFile(oldTemp)
                    }
                    pdfPath = info.relativePath
                    pdfDisplayName = info.displayName
                    if (title.isBlank()) {
                        title = info.displayName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                    }
                    viewModel.showMessage("PDF cargado: ${info.displayName}")
                }
                .onFailure {
                    viewModel.showMessage("No se pudo importar el PDF: ${it.localizedMessage ?: "error"}")
                }
            isImporting = false
        }
    }

    val lyricsFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            viewModel.importLyricsTextFile(uri)
                .onSuccess { (fileName, content) ->
                    lyricsField = TextFieldValue(content)
                    if (title.isBlank()) {
                        title = fileName.substringBeforeLast('.').replace('_', ' ').trim()
                    }
                    viewModel.showMessage("Letra importada desde $fileName")
                }
                .onFailure {
                    viewModel.showMessage("No se pudo leer el archivo de texto.")
                }
            isImporting = false
        }
    }

    fun insertAtCursor(snippet: String) {
        val text = lyricsField.text
        val start = lyricsField.selection.start.coerceIn(0, text.length)
        val end = lyricsField.selection.end.coerceIn(0, text.length)
        val newText = text.replaceRange(minOf(start, end), maxOf(start, end), snippet)
        val newCursor = minOf(start, end) + snippet.length
        lyricsField = TextFieldValue(newText, TextRange(newCursor))
    }

    fun performSave() {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            titleError = "Ingresa un título para la canción"
            return
        }
        val song = SongEntity(
            id = loadedOriginal?.id ?: 0L,
            number = numberText.trim().toIntOrNull(),
            title = cleanTitle,
            author = author.trim(),
            category = category.name,
            originalKey = originalKey.trim(),
            tempoBpm = tempoBpm.trim(),
            lyrics = lyricsField.text,
            notes = notes.trim(),
            isFavorite = isFavorite,
            audioPath = audioPath,
            audioDisplayName = audioDisplayName,
            audioDurationMs = audioDurationMs,
            pdfPath = pdfPath,
            pdfDisplayName = pdfDisplayName,
            createdAt = loadedOriginal?.createdAt ?: System.currentTimeMillis()
        )
        viewModel.saveSong(song, onSaved = onSaved)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cancelar")
                    }
                },
                title = {
                    Text(if (isEditing) "Editar canción" else "Subir canción")
                },
                actions = {
                    Button(
                        onClick = ::performSave,
                        enabled = !isImporting,
                        modifier = Modifier.padding(end = 12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar")
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section 1: Upload files from device
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Archivos desde tu equipo",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (isImporting) {
                            Spacer(modifier = Modifier.weight(1f))
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                    Text(
                        text = "Los archivos se copian dentro de la app para funcionar sin internet aunque borres el original.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Audio attachment slot
                    if (audioPath != null) {
                        Surface(
                            color = extraColors.audioBadgeBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = extraColors.audioBadge)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = audioDisplayName ?: "Audio adjunto",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = extraColors.audioBadge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (audioDurationMs > 0L) {
                                        Text(
                                            text = "Duración: ${formatDuration(audioDurationMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extraColors.audioBadge.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val old = audioPath
                                        if (old != null && old != loadedOriginal?.audioPath) {
                                            viewModel.discardTempFile(old)
                                        }
                                        audioPath = null
                                        audioDisplayName = null
                                        audioDurationMs = 0L
                                    }
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Quitar audio", tint = extraColors.audioBadge)
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Subir audio (MP3, M4A, WAV)")
                        }
                    }

                    // PDF attachment slot
                    if (pdfPath != null) {
                        Surface(
                            color = extraColors.pdfBadgeBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = extraColors.pdfBadge)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = pdfDisplayName ?: "Partitura PDF",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extraColors.pdfBadge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val old = pdfPath
                                        if (old != null && old != loadedOriginal?.pdfPath) {
                                            viewModel.discardTempFile(old)
                                        }
                                        pdfPath = null
                                        pdfDisplayName = null
                                    }
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Quitar PDF", tint = extraColors.pdfBadge)
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Subir partitura o letra en PDF")
                        }
                    }

                    TextButton(
                        onClick = {
                            lyricsFilePicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Importar letra desde archivo .txt / .cho")
                    }
                }
            }

            // Section 2: Metadata
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Datos del canto", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = numberText,
                            onValueChange = { numberText = it.filter(Char::isDigit).take(4) },
                            label = { Text("N.º") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(86.dp)
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                title = it
                                titleError = null
                            },
                            label = { Text("Título *") },
                            isError = titleError != null,
                            supportingText = titleError?.let { err -> { Text(err) } },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = author,
                        onValueChange = { author = it },
                        label = { Text("Autor / Ministerio (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = category.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Momento / Categoría") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false }
                            ) {
                                SongCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            category = cat
                                            categoryExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = tempoBpm,
                            onValueChange = { tempoBpm = it },
                            label = { Text("Ritmo / BPM") },
                            placeholder = { Text("ej. 76 BPM") },
                            singleLine = true,
                            modifier = Modifier.width(120.dp)
                        )
                    }

                    Text(
                        text = "Tonalidad original",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ChordEngine.AVAILABLE_KEYS) { key ->
                            FilterChip(
                                selected = originalKey == key,
                                onClick = { originalKey = key },
                                label = { Text(key) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notas para el coro / músicos") },
                        placeholder = { Text("ej. Capo en traste 2, repetir coro al final") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Section 3: Lyrics & Chords Editor + Live Preview
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TabRow(
                        selectedTabIndex = editorTab,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Tab(
                            selected = editorTab == 0,
                            onClick = { editorTab = 0 },
                            text = { Text("Letra y Acordes") }
                        )
                        Tab(
                            selected = editorTab == 1,
                            onClick = { editorTab = 1 },
                            text = { Text("Vista previa") }
                        )
                    }

                    if (editorTab == 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Escribe los acordes entre corchetes antes de la sílaba: [G]Sublime [C]gracia. También funciona pegando acordes en una línea arriba.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val suggestedChords = remember(originalKey, settings.chordNotation) {
                                ChordEngine.suggestedChordsForKey(originalKey, settings.chordNotation)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    AssistChip(
                                        onClick = { insertAtCursor("[Coro]\n") },
                                        label = { Text("+ Coro") }
                                    )
                                }
                                item {
                                    AssistChip(
                                        onClick = { insertAtCursor("[Estrofa 1]\n") },
                                        label = { Text("+ Estrofa") }
                                    )
                                }
                                items(suggestedChords) { chord ->
                                    AssistChip(
                                        onClick = { insertAtCursor("[$chord]") },
                                        label = {
                                            Text(
                                                text = chord,
                                                fontWeight = FontWeight.Bold,
                                                color = extraColors.chord
                                            )
                                        }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = lyricsField,
                                onValueChange = { lyricsField = it },
                                placeholder = {
                                    Text("[Estrofa 1]\n[G]Ejemplo de letra [C]con acordes [D]arriba\n\n[Coro]\n…")
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                minLines = 9,
                                maxLines = 18,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            ChordLyricsView(
                                rawLyrics = lyricsField.text,
                                originalKey = originalKey,
                                semitones = 0,
                                notation = settings.chordNotation,
                                showChords = true,
                                fontSizeSp = settings.defaultFontSizeSp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
