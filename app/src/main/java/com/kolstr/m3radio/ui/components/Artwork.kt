package com.kolstr.m3radio.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kolstr.m3radio.data.Station

/** Station UUID to user-picked custom artwork URI. Provided at the app root. */
val LocalCustomArtwork = compositionLocalOf<Map<String, String>> { emptyMap() }

@Composable
fun StationArtwork(
    station: Station,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    imageUrl: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    initialsStyle: TextStyle = MaterialTheme.typography.titleLarge,
) {
    val customArtwork = LocalCustomArtwork.current[station.uuid]
        ?: station.customArtwork.takeIf { it.isNotBlank() }
    val resolvedImageUrl = imageUrl
        ?: customArtwork
        ?: station.favicon.takeIf { it.isNotBlank() }
    val (containerColor, contentColor) = artworkColors(station)
    Box(
        modifier = modifier.clip(shape).background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = station.initials,
            style = initialsStyle,
            color = contentColor,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
        if (resolvedImageUrl != null) {
            val context = LocalContext.current
            val model = remember(resolvedImageUrl) {
                ImageRequest.Builder(context).data(resolvedImageUrl).crossfade(true).build()
            }
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
private fun artworkColors(station: Station): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (Math.floorMod(station.uuid.hashCode(), 4)) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        2 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
    }
}

@Composable
fun PlayingBars(
    color: Color,
    modifier: Modifier = Modifier,
    barHeight: Dp = 16.dp,
) {
    val transition = rememberInfiniteTransition(label = "playing-bars")
    val bars = List(3) { index ->
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420 + index * 110, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(index * 130),
            ),
            label = "bar-$index",
        )
    }
    Row(
        modifier = modifier.height(barHeight),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        bars.forEach { bar ->
            Box(
                Modifier
                    .width(3.dp)
                    .height(barHeight * bar.value)
                    .background(color, RoundedCornerShape(2.dp)),
            )
        }
    }
}
