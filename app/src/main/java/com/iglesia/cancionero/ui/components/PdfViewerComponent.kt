package com.iglesia.cancionero.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline PDF viewer powered by Android's built-in PdfRenderer with page switching and zoom.
 */
@Composable
fun PdfViewerComponent(
    pdfFile: File?,
    displayName: String,
    modifier: Modifier = Modifier
) {
    if (pdfFile == null || !pdfFile.exists()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "El archivo PDF no se encuentra disponible en el dispositivo.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    var pageIndex by remember(pdfFile.absolutePath) { mutableIntStateOf(0) }
    var pageCount by remember(pdfFile.absolutePath) { mutableIntStateOf(0) }
    var bitmap by remember(pdfFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var errorMessage by remember(pdfFile.absolutePath) { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var isLoading by remember { mutableStateOf(true) }

    val rendererHolder = remember(pdfFile.absolutePath) {
        try {
            val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(fd)
            pageCount = renderer.pageCount
            Pair(fd, renderer)
        } catch (e: Exception) {
            errorMessage = "No se pudo abrir el PDF: ${e.localizedMessage ?: "archivo inválido"}"
            null
        }
    }

    DisposableEffect(rendererHolder) {
        onDispose {
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
        }
    }

    LaunchedEffect(rendererHolder, pageIndex) {
        val renderer = rendererHolder?.second ?: run {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        val rendered = withContext(Dispatchers.IO) {
            try {
                val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                renderer.openPage(safeIndex).use { page ->
                    val targetWidth = (page.width * 2).coerceIn(900, 1800)
                    val targetHeight = (page.height * (targetWidth.toFloat() / page.width)).toInt()
                    val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            } catch (e: Exception) {
                errorMessage = "Error al renderizar la página."
                null
            }
        }
        bitmap = rendered
        isLoading = false
    }

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 3f)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Controls strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (pageIndex > 0) pageIndex-- },
                        enabled = pageIndex > 0
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Página anterior")
                    }
                    Text(
                        text = if (pageCount > 0) "Pág. ${pageIndex + 1} / $pageCount" else displayName,
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                        enabled = pageIndex < pageCount - 1
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Página siguiente")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { scale = (scale - 0.25f).coerceAtLeast(1f) },
                        enabled = scale > 1f
                    ) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Alejar")
                    }
                    Text(
                        text = "${(scale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(
                        onClick = { scale = (scale + 0.25f).coerceAtMost(3f) },
                        enabled = scale < 3f
                    ) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Acercar")
                    }
                }
            }
        }

        if (errorMessage != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else if (isLoading && bitmap == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .verticalScroll(rememberScrollState())
                    .transformable(state = transformState),
                contentAlignment = Alignment.TopCenter
            ) {
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Partitura PDF página ${pageIndex + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale
                            )
                    )
                }
            }
        }
    }
}
