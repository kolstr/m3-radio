package com.kolstr.m3radio.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.media3.cast.MediaRouteButton
import androidx.media3.common.util.UnstableApi

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun CastButton(modifier: Modifier = Modifier) {
    MediaRouteButton(modifier = modifier)
}
