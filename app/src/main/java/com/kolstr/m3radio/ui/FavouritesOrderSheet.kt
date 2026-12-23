@file:OptIn(ExperimentalMaterial3Api::class)

package com.kolstr.m3radio.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kolstr.m3radio.data.Station
import com.kolstr.m3radio.ui.components.StationArtwork
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val ROW_HEIGHT = 64.dp
private const val VISIBLE_ROWS = 7

@Composable
fun FavouritesOrderSheet(
    favorites: List<Station>,
    onMove: (Station, Int) -> Unit,
    onChangeArtwork: (Station, Uri) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    ) {
        FavouritesOrderContent(
            favorites = favorites,
            onMove = onMove,
            onChangeArtwork = onChangeArtwork,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun FavouritesOrderContent(
    favorites: List<Station>,
    onMove: (Station, Int) -> Unit,
    onChangeArtwork: (Station, Uri) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var pendingArtworkStation by remember { mutableStateOf<Station?>(null) }
    val artworkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val station = pendingArtworkStation
        pendingArtworkStation = null
        if (uri != null && station != null) onChangeArtwork(station, uri)
    }

    val density = LocalDensity.current
    val rowHeightPx = with(density) { ROW_HEIGHT.toPx() }
    val maxListHeightPx = with(density) { (ROW_HEIGHT * VISIBLE_ROWS).toPx() }
    val dragElevationPx = with(density) { 6.dp.toPx() }
    val scrollStepPx = with(density) { 8.dp.toPx() }
    val scrollState = rememberScrollState()

    val latestFavorites by rememberUpdatedState(favorites)
    val latestOnMove by rememberUpdatedState(onMove)

    var displayList by remember { mutableStateOf(favorites) }
    var draggingUuid by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var autoScrollDirection by remember { mutableIntStateOf(0) }

    // Keep the local order in sync with persisted favourites unless a drag is in progress.
    LaunchedEffect(favorites) {
        if (draggingUuid == null) displayList = favorites
    }

    fun updateDragTarget() {
        val uuid = draggingUuid ?: return
        if (displayList.isEmpty()) return
        val target = (dragStartIndex + (dragOffset / rowHeightPx).roundToInt())
            .coerceIn(0, displayList.lastIndex)
        val current = displayList.indexOfFirst { it.uuid == uuid }
        if (current >= 0 && target != current) {
            displayList = displayList.toMutableList().apply {
                add(target, removeAt(current))
            }
        }
    }

    fun finishDrag() {
        val uuid = draggingUuid
        if (uuid != null) {
            val from = latestFavorites.indexOfFirst { it.uuid == uuid }
            val to = displayList.indexOfFirst { it.uuid == uuid }
            if (from >= 0 && to >= 0 && from != to) {
                latestOnMove(displayList[to], to - from)
            }
        }
        draggingUuid = null
        dragStartIndex = -1
        dragOffset = 0f
        autoScrollDirection = 0
    }

    // Scroll the list while a dragged row is held near the top or bottom edge.
    LaunchedEffect(draggingUuid) {
        while (draggingUuid != null) {
            if (autoScrollDirection != 0) {
                val consumed = scrollState.dispatchRawDelta(autoScrollDirection * scrollStepPx)
                if (consumed != 0f) {
                    dragOffset += consumed
                    updateDragTarget()
                }
            }
            delay(16)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
    ) {
        Text("Edit favourites", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Drag a station by its handle to change the order. Tap an icon to pick a custom image from files or pictures.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = ROW_HEIGHT * VISIBLE_ROWS)
                .verticalScroll(scrollState),
        ) {
            displayList.forEachIndexed { index, station ->
                key(station.uuid) {
                    val isDragging = draggingUuid == station.uuid
                    val translationY = if (isDragging) {
                        dragOffset - (index - dragStartIndex) * rowHeightPx
                    } else {
                        0f
                    }
                    val rowShape = MaterialTheme.shapes.large
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ROW_HEIGHT)
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                this.translationY = translationY
                                shadowElevation = if (isDragging) dragElevationPx else 0f
                                shape = rowShape
                                clip = isDragging
                            }
                            .background(
                                color = if (isDragging) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    Color.Transparent
                                },
                                shape = rowShape,
                            )
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(24.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(onClickLabel = "Change icon for ${station.displayName}") {
                                    pendingArtworkStation = station
                                    artworkPicker.launch(arrayOf("image/*"))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            StationArtwork(
                                station = station,
                                modifier = Modifier.size(44.dp),
                                shape = MaterialTheme.shapes.medium,
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(18.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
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
                            Text(
                                text = station.subtitle.ifBlank { "Live radio" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .pointerInput(station.uuid) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingUuid = station.uuid
                                            dragStartIndex =
                                                displayList.indexOfFirst { it.uuid == station.uuid }
                                            dragOffset = 0f
                                            autoScrollDirection = 0
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffset += dragAmount.y
                                            updateDragTarget()
                                            val visualTop = dragStartIndex * rowHeightPx +
                                                dragOffset - scrollState.value
                                            val edge = rowHeightPx * 0.75f
                                            autoScrollDirection = when {
                                                visualTop < edge -> -1
                                                visualTop + rowHeightPx > maxListHeightPx - edge -> 1
                                                else -> 0
                                            }
                                        },
                                        onDragEnd = { finishDrag() },
                                        onDragCancel = {
                                            displayList = latestFavorites
                                            finishDrag()
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Drag ${station.displayName} to reorder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
            Text("Done")
        }
    }
}
