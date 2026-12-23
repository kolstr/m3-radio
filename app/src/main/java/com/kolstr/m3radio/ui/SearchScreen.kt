@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.kolstr.m3radio.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kolstr.m3radio.data.SearchField
import com.kolstr.m3radio.data.Station
import com.kolstr.m3radio.ui.components.CastButton
import com.kolstr.m3radio.ui.components.ErrorBox
import com.kolstr.m3radio.ui.components.LoadingBox
import com.kolstr.m3radio.ui.components.StationRow

@Composable
fun SearchScreen(
    state: SearchState,
    playback: PlaybackState,
    countries: LoadState<List<String>>,
    favoriteIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onModeChange: (SearchField) -> Unit,
    onSelectTag: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onRetryCountries: () -> Unit,
    onBack: () -> Unit,
    onPlay: (Station) -> Unit,
    onToggleFavorite: (Station) -> Unit,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // The search field is not attached yet; focus is optional.
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { CastButton() },
            )
        },
        bottomBar = {
            // The mini player would sit behind the keyboard anyway, but Scaffold would still
            // reserve its height in the content padding, squeezing the results upwards.
            if (playback.station != null && !WindowInsets.isImeVisible) {
                MiniPlayer(
                    playback = playback,
                    onExpand = onOpenPlayer,
                    onTogglePlayPause = onTogglePlayPause,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // The scaffold padding already covers the bottom inset the keyboard includes,
                // so consume it before adding the remaining IME inset.
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            SearchInput(
                query = state.query,
                onQueryChange = onQueryChange,
                focusRequester = focusRequester,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchField.entries.forEach { field ->
                    ToggleButton(
                        checked = state.mode == field,
                        onCheckedChange = { checked -> if (checked) onModeChange(field) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(field.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            if (state.query.isBlank()) {
                if (state.mode == SearchField.COUNTRY) {
                    SuggestionChips(
                        title = "Browse by country",
                        suggestions = (countries as? LoadState.Data)?.value.orEmpty(),
                        onSelect = onSelectCountry,
                        isLoading = countries is LoadState.Loading || countries is LoadState.Idle,
                        error = (countries as? LoadState.Error)?.message,
                        onRetry = onRetryCountries,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                } else {
                    TagSuggestions(
                        onSelectTag = onSelectTag,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            } else {
                when (val results = state.results) {
                    LoadState.Idle, LoadState.Loading -> LoadingBox(
                        modifier = Modifier.weight(1f),
                        label = "Searching stations…",
                    )

                    is LoadState.Error -> ErrorBox(
                        message = results.message,
                        onRetry = { onQueryChange(state.query) },
                        modifier = Modifier.weight(1f),
                    )

                    is LoadState.Data -> if (results.value.isEmpty()) {
                        EmptySearchResult(
                            query = state.query,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            items(results.value, key = { it.uuid.ifBlank { it.streamUrl } }) { station ->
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
            }
        }
    }
}

@Composable
private fun SearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(56.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search stations, genres, countries…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}

@Composable
private fun TagSuggestions(
    onSelectTag: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SuggestionChips(
        title = "Browse by genre",
        suggestions = GENRES,
        onSelect = onSelectTag,
        modifier = modifier,
        footer = {
            Text(
                text = "Tip: switch between name, genre and country to narrow down the results.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@Composable
private fun SuggestionChips(
    title: String,
    suggestions: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    error: String? = null,
    onRetry: (() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        when {
            isLoading -> LoadingBox(label = "Loading…")
            error != null -> ErrorBox(message = error, onRetry = { onRetry?.invoke() })
            suggestions.isEmpty() -> Text(
                text = "Nothing to show yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.forEach { suggestion ->
                    ToggleButton(
                        checked = false,
                        onCheckedChange = { onSelect(suggestion) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(suggestion, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        footer?.invoke()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun EmptySearchResult(
    query: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("No stations found", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "Nothing matched \u201C$query\u201D. Try a different spelling or switch the filter above.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val GENRES = listOf(
    "Jazz", "Rock", "Pop", "Classical", "News", "Electronic", "Hip Hop", "Dance",
    "Country", "Oldies", "Blues", "Metal", "Chillout", "80s",
)
