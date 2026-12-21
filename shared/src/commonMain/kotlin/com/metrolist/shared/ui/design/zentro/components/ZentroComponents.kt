package com.metrolist.shared.ui.design.zentro.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.design.zentro.theme.ZentroShapes
import com.metrolist.shared.ui.design.zentro.theme.ZentroSpacing
import org.jetbrains.compose.resources.stringResource

@Composable
fun ZentroWordmark(modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    val pulse = MaterialTheme.colorScheme.secondary
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZentroSpacing.gap),
    ) {
        Canvas(Modifier.size(28.dp)) {
            val unit = size.minDimension / 28f

            fun segment(
                x1: Float,
                y1: Float,
                x2: Float,
                y2: Float,
            ) = drawLine(ink, Offset(x1 * unit, y1 * unit), Offset(x2 * unit, y2 * unit), 4f * unit, StrokeCap.Round)
            segment(5f, 5f, 23f, 5f)
            segment(23f, 5f, 17.8f, 10.2f)
            segment(10.2f, 17.8f, 5f, 23f)
            segment(5f, 23f, 23f, 23f)
            drawCircle(pulse, 2.4f * unit)
        }
        Text(
            text = stringResource(Res.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ZentroArtwork(
    url: String?,
    modifier: Modifier = Modifier,
    shape: Shape = ZentroShapes.artwork,
    contentDescription: String? = null,
) {
    AsyncImage(url = url, modifier = modifier.aspectRatio(1f), shape = shape, contentDescription = contentDescription)
}

@Composable
fun ZentroIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(ZentroSpacing.touchTarget, ZentroSpacing.touchTarget),
    ) {
        Icon(imageVector = icon, contentDescription = description)
    }
}

@Composable
fun ZentroSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZentroSpacing.gap),
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        action?.invoke()
    }
}

@Composable
private fun TrackLabels(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ZentroSongItem(
    title: String,
    artist: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ZentroSpacing.gutter, vertical = ZentroSpacing.gap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZentroSpacing.gutter),
    ) {
        ZentroArtwork(artworkUrl, Modifier.size(ZentroSpacing.thumbnail), ZentroShapes.compact)
        TrackLabels(title, artist, Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun ZentroAlbumCard(
    title: String,
    artist: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.width(152.dp).clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(ZentroSpacing.gap),
    ) {
        ZentroArtwork(artworkUrl, Modifier.fillMaxWidth())
        TrackLabels(title, artist)
    }
}

@Composable
fun ZentroEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(ZentroSpacing.section),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZentroSpacing.gap),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ZentroSpacing.touchTarget), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}
