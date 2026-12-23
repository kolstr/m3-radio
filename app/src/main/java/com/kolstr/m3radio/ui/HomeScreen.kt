@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kolstr.m3radio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kolstr.m3radio.data.Station
import com.kolstr.m3radio.ui.components.CastButton
import com.kolstr.m3radio.ui.components.ErrorBox
import com.kolstr.m3radio.ui.components.FavouriteTile
import com.kolstr.m3radio.ui.components.LoadingBox
import com.kolstr.m3radio.ui.components.SectionHeader
import com.kolstr.m3radio.ui.components.StationArtwork
import com.kolstr.m3radio.ui.components.StationRow

@Composable
fun HomeScreen(
    favorites: List<Station>,
    popular: LoadState<List<Station>>,
    playback: PlaybackState,
    favoriteIds: Set<String>,
    onPlay: (Station) -> Unit,
    onToggleFavorite: (Station) -> Unit,
    onMoveFavorite: (Station, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlayer: () -> Unit,
    onRetryPopular: () -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    var showOrderSheet by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("M3 Radio") },
                subtitle = { Text("Live radio, one tap away") },
                actions = {
                    CastButton()
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search stations")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            if (playback.station != null) {
                MiniPlayer(
                    playback = playback,
                    onExpand = onOpenPlayer,
                    onTogglePlayPause = onTogglePlayPause,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "favorites-header") {
                SectionHeader(
                    title = "Favourites",
                    subtitle = if (favorites.isEmpty()) {
                        "Your quick-play stations live here"
                    } else {
                        "${favorites.size} station${if (favorites.size == 1) "" else "s"} at your fingertips"
                    },
                    action = {
                        if (favorites.size > 1) {
                            TextButton(onClick = { showOrderSheet = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapVert,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Reorder")
                            }
                        }
                    },
                )
            }
            item(key = "favorites") {
                if (favorites.isEmpty()) {
                    EmptyFavouritesCard(onOpenSearch)
                } else {
                    FavouritesRow(
                        favorites = favorites,
                        playback = playback,
                        onPlay = onPlay,
                        onLongClick = { showOrderSheet = true },
                        onToggleFavorite = onToggleFavorite,
                    )
                }
            }
            item(key = "popular-header") {
                SectionHeader(
                    title = "Trending now",
                    subtitle = "Most played stations on Radio Browser",
                )
            }
            when (val state = popular) {
                LoadState.Idle, LoadState.Loading -> item(key = "popular-loading") { LoadingBox() }
                is LoadState.Error -> item(key = "popular-error") { ErrorBox(state.message, onRetryPopular) }
                is LoadState.Data -> items(
                    items = state.value,
                    key = { it.uuid.ifBlank { it.streamUrl } },
                ) { station ->
                    StationRow(
                        station = station,
                        isFavorite = station.uuid in favoriteIds,
                        isCurrent = playback.station?.uuid == station.uuid,
                        isPlaying = playback.isPlaying,
                        onClick = { onPlay(station) },
                        onToggleFavorite = { onToggleFavorite(station) },
                    )
                }
            }
        }
    }

    if (showOrderSheet) {
        FavouritesOrderSheet(
            favorites = favorites,
            onMove = onMoveFavorite,
            onDismiss = { showOrderSheet = false },
        )
    }
}

@Composable
private fun FavouritesRow(
    favorites: List<Station>,
    playback: PlaybackState,
    onPlay: (Station) -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: (Station) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(favorites, key = { it.uuid.ifBlank { it.streamUrl } }) { station ->
            FavouriteTile(
                station = station,
                isCurrent = playback.station?.uuid == station.uuid,
                isPlaying = playback.isPlaying,
                onClick = { onPlay(station) },
                onLongClick = onLongClick,
                onToggleFavorite = { onToggleFavorite(station) },
            )
        }
    }
}

@Composable
private fun EmptyFavouritesCard(onOpenSearch: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.FavoriteBorder, contentDescription = null)
                Text("Your favourites, at a glance", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Search for a station and tap the heart to pin it here for one-tap playback.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FilledTonalButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(8.dp))
                Text("Find stations")
            }
        }
    }
}

@Composable
fun MiniPlayer(
    playback: PlaybackState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val station = playback.station ?: return
    Surface(
        onClick = onExpand,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StationArtwork(
                station = station,
                modifier = Modifier.size(52.dp),
                shape = MaterialTheme.shapes.large,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = station.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val nowPlaying = playback.nowPlaying
                val secondary = when {
                    playback.error != null -> playback.error
                    nowPlaying != null -> nowPlaying.displayText
                    else -> station.subtitle.ifBlank { "Live radio" }
                }
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        playback.error != null -> MaterialTheme.colorScheme.error
                        playback.nowPlaying != null -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (playback.isBuffering) {
                LoadingIndicator(modifier = Modifier.size(40.dp))
            } else {
                FilledIconButton(onClick = onTogglePlayPause, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    )
                }
            }
        }
    }
}
