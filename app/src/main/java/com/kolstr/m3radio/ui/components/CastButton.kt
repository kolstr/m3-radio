@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.kolstr.m3radio.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.mediarouter.app.MediaRouteChooserDialog
import androidx.mediarouter.app.MediaRouteControllerDialog
import androidx.mediarouter.app.SystemOutputSwitcherDialogController
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import androidx.mediarouter.media.MediaTransferReceiver
import androidx.media3.cast.Cast
import com.google.android.gms.cast.framework.CastContext
import com.kolstr.m3radio.R
import com.kolstr.m3radio.util.ANDROID_17_SDK
import kotlinx.coroutines.delay

private data class CastRouteState(
    val connected: Boolean = false,
)

@Composable
fun CastButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val selector = rememberCastSelector(context) ?: return
    val routeState = rememberCastRouteState(context, selector)
    var showDialog by remember { mutableStateOf(false) }
    var pendingChooser by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingChooser) {
            pendingChooser = false
            // Without the permission the in-app picker cannot discover devices; the system output
            // switcher discovers Cast devices on the system's behalf.
            if (granted || !tryLaunchOutputSwitcher(context)) showDialog = true
        }
    }

    IconButton(
        onClick = {
            when {
                // Android 17+ blocks local network access, which Cast discovery in the app needs.
                Build.VERSION.SDK_INT >= ANDROID_17_SDK -> {
                    if (hasLocalNetworkPermission(context)) {
                        showDialog = true
                    } else {
                        pendingChooser = true
                        permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                    }
                }

                tryLaunchOutputSwitcher(context) -> Unit

                else -> showDialog = true
            }
        },
        modifier = modifier,
    ) {
        Icon(
            imageVector = if (routeState.connected) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
            contentDescription = stringResource(
                if (routeState.connected) R.string.cast_connected else R.string.cast_disconnected
            ),
        )
    }

    if (showDialog) {
        CastDialog(
            context = context,
            selector = selector,
            isConnected = routeState.connected,
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun rememberCastSelector(context: Context): MediaRouteSelector? {
    var selector by remember { mutableStateOf<MediaRouteSelector?>(null) }
    LaunchedEffect(context) {
        val cast = Cast.getSingletonInstance(context)
        // Cast is initialized asynchronously in Application.onCreate; wait for the CastContext.
        repeat(100) {
            val castContext: CastContext? = runCatching { CastContext.getSharedInstance() }.getOrNull()
            if (castContext != null) {
                selector = runCatching { castContext.mergedSelector }.getOrNull()
                return@LaunchedEffect
            }
            if (cast.getCastContextLoadFailure() != null) return@LaunchedEffect
            delay(100)
        }
    }
    return selector
}

@Composable
private fun rememberCastRouteState(context: Context, selector: MediaRouteSelector): CastRouteState {
    val router = remember(context) { MediaRouter.getInstance(context) }
    var state by remember(selector) { mutableStateOf(CastRouteState()) }
    DisposableEffect(router, selector) {
        fun refresh() {
            val selected = router.selectedRoute
            val connected = !selected.isSystemRoute && selected.matchesSelector(selector)
            state = CastRouteState(connected = connected)
        }
        val callback = object : MediaRouter.Callback() {
            override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
            override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
            override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
            override fun onRouteSelected(
                router: MediaRouter,
                route: MediaRouter.RouteInfo,
                reason: Int,
            ) = refresh()

            override fun onRouteUnselected(
                router: MediaRouter,
                route: MediaRouter.RouteInfo,
                reason: Int,
            ) = refresh()

            override fun onRouteSelected(
                router: MediaRouter,
                route: MediaRouter.RouteInfo,
                reason: Int,
                requestedRoute: MediaRouter.RouteInfo,
            ) = refresh()
        }
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
        refresh()
        onDispose { router.removeCallback(callback) }
    }
    return state
}

@Composable
private fun CastDialog(
    context: Context,
    selector: MediaRouteSelector,
    isConnected: Boolean,
    onDismiss: () -> Unit,
) {
    DisposableEffect(context, selector, isConnected) {
        val dialog = if (isConnected) {
            MediaRouteControllerDialog(context, R.style.Theme_M3Radio_MediaRouteDialog)
        } else {
            MediaRouteChooserDialog(context, R.style.Theme_M3Radio_MediaRouteDialog).apply {
                routeSelector = selector
            }
        }
        dialog.setOnDismissListener { onDismiss() }
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}

@SuppressLint("InlinedApi")
private fun hasLocalNetworkPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) ==
        PackageManager.PERMISSION_GRANTED

private fun tryLaunchOutputSwitcher(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < ANDROID_17_SDK) return false
    val router = MediaRouter.getInstance(context)
    val params = router.routerParams
    val outputSwitcherEnabled = params?.isOutputSwitcherEnabled == true
    val transferEnabled = isTransferReceiverDeclared(context) &&
        (params == null || params.isMediaTransferReceiverEnabled)
    return outputSwitcherEnabled &&
        transferEnabled &&
        SystemOutputSwitcherDialogController.showDialog(context)
}

private fun isTransferReceiverDeclared(context: Context): Boolean {
    val intent = Intent(context, MediaTransferReceiver::class.java).setPackage(context.packageName)
    val receivers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.queryBroadcastReceivers(intent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.queryBroadcastReceivers(intent, 0)
    }
    return receivers.isNotEmpty()
}
