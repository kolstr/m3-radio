package com.kolstr.m3radio.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kolstr.m3radio.data.Station
import com.kolstr.m3radio.ui.components.LocalCustomArtwork

@Composable
fun M3RadioApp(viewModel: RadioViewModel) {
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val popular by viewModel.popular.collectAsStateWithLifecycle()
    val countries by viewModel.countries.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()

    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    var pendingStation by remember { mutableStateOf<Station?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        pendingStation?.let(viewModel::playStation)
        pendingStation = null
    }
    var notificationPermissionAsked by rememberSaveable { mutableStateOf(false) }

    val playStation: (Station) -> Unit = { station ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationPermissionAsked &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionAsked = true
            pendingStation = station
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.playStation(station)
        }
    }

    val favoriteIds = remember(favorites) { favorites.map { it.uuid }.toSet() }
    val customArtwork = remember(favorites) {
        favorites.mapNotNull { station ->
            station.customArtwork.takeIf { it.isNotBlank() }?.let { station.uuid to it }
        }.toMap()
    }

    LaunchedEffect(playback.station) {
        if (playback.station == null && showPlayer) showPlayer = false
    }

    BackHandler(enabled = showSearch) { showSearch = false }

    CompositionLocalProvider(LocalCustomArtwork provides customArtwork) {
        if (showSearch) {
            SearchScreen(
                state = search,
                playback = playback,
                countries = countries,
                favoriteIds = favoriteIds,
                onQueryChange = viewModel::onQueryChange,
                onModeChange = viewModel::onModeChange,
                onSelectTag = viewModel::selectTag,
                onSelectCountry = viewModel::selectCountry,
                onRetryCountries = viewModel::loadCountries,
                onBack = { showSearch = false },
                onPlay = playStation,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenPlayer = { showPlayer = true },
                onTogglePlayPause = viewModel::togglePlayPause,
            )
        } else {
            HomeScreen(
                favorites = favorites,
                popular = popular,
                playback = playback,
                favoriteIds = favoriteIds,
                onPlay = playStation,
                onToggleFavorite = viewModel::toggleFavorite,
                onMoveFavorite = viewModel::moveFavorite,
                onSetCustomArtwork = viewModel::setCustomArtwork,
                onOpenSearch = { showSearch = true },
                onOpenPlayer = { showPlayer = true },
                onRetryPopular = viewModel::loadPopular,
                onTogglePlayPause = viewModel::togglePlayPause,
            )
        }

        if (showPlayer && playback.station != null) {
            PlayerSheet(
                playback = playback,
                isFavorite = playback.station?.let { it.uuid in favoriteIds } == true,
                onDismiss = { showPlayer = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onToggleFavorite = { playback.station?.let(viewModel::toggleFavorite) },
                onRetry = viewModel::retry,
                onStop = {
                    showPlayer = false
                    viewModel.stop()
                },
            )
        }
    }
}
