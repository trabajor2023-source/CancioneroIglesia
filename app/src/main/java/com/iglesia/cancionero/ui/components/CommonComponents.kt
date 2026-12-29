package com.iglesia.cancionero.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iglesia.cancionero.ui.theme.LocalSanctuaryColors

@Composable
fun SongNumberBadge(
    number: Int?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number?.let { if (it < 10) "0$it" else "$it" } ?: "♪",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
fun SmallMediaPill(
    label: String,
    icon: ImageVector? = null,
    contentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor
        )
    }
}

@Composable
fun AudioBadgePill(modifier: Modifier = Modifier) {
    val extra = LocalSanctuaryColors.current
    SmallMediaPill(
        label = "Audio",
        icon = Icons.Rounded.AudioFile,
        contentColor = extra.audioBadge,
        containerColor = extra.audioBadgeBg,
        modifier = modifier
    )
}

@Composable
fun PdfBadgePill(modifier: Modifier = Modifier) {
    val extra = LocalSanctuaryColors.current
    SmallMediaPill(
        label = "PDF",
        icon = Icons.Rounded.PictureAsPdf,
        contentColor = extra.pdfBadge,
        containerColor = extra.pdfBadgeBg,
        modifier = modifier
    )
}
