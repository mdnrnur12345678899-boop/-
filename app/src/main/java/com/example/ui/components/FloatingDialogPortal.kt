package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * True when RcCreateFbApp is hosted inside the Floating Bubble TYPE_APPLICATION_OVERLAY window.
 */
val LocalInFloatingOverlay = compositionLocalOf { false }

/**
 * Portal host used inside the Floating Bubble window so Compose dialogs render
 * inside the floating overlay surface instead of spawning child TYPE_APPLICATION_PANEL
 * windows (which throw BadTokenException inside a Service overlay).
 */
val LocalFloatingDialogHost = compositionLocalOf<FloatingDialogHostState?> { null }

@Stable
internal class FloatingDialogEntry(
    onDismissRequest: () -> Unit,
    properties: DialogProperties,
    content: @Composable () -> Unit
) {
    var onDismissRequest by mutableStateOf(onDismissRequest)
    var properties by mutableStateOf(properties)
    var content by mutableStateOf(content)
}

@Stable
class FloatingDialogHostState {
    internal val entries = mutableStateListOf<FloatingDialogEntry>()

    val hasDialogs: Boolean
        get() = entries.isNotEmpty()

    internal fun add(entry: FloatingDialogEntry) {
        if (!entries.contains(entry)) {
            entries.add(entry)
        }
    }

    internal fun remove(entry: FloatingDialogEntry) {
        entries.remove(entry)
    }

    fun dismissTop(): Boolean {
        val top = entries.lastOrNull() ?: return false
        if (top.properties.dismissOnBackPress) {
            top.onDismissRequest()
        }
        return true
    }

    fun clear() {
        entries.clear()
    }
}

@Composable
fun FloatingDialogOverlayLayer(
    host: FloatingDialogHostState,
    modifier: Modifier = Modifier
) {
    if (host.entries.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        host.entries.forEachIndexed { index, entry ->
            val isTop = index == host.entries.lastIndex
            val dismissInteraction = remember(entry) { MutableInteractionSource() }
            val consumeInteraction = remember(entry) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isTop) Color.Black.copy(alpha = 0.62f)
                        else Color.Black.copy(alpha = 0.25f)
                    )
                    .clickable(
                        interactionSource = dismissInteraction,
                        indication = null
                    ) {
                        if (isTop && entry.properties.dismissOnClickOutside) {
                            entry.onDismissRequest()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                        .clickable(
                            interactionSource = consumeInteraction,
                            indication = null
                        ) { /* consume touches so dialog doesn't dismiss on inner taps */ },
                    contentAlignment = Alignment.Center
                ) {
                    entry.content()
                }
            }
        }
    }
}

/**
 * Drop-in replacement for androidx.compose.ui.window.Dialog.
 * Delegates verbatim to the platform Dialog in MainActivity, and routes into
 * FloatingDialogOverlayLayer when hosted inside the Floating Bubble window.
 */
@Composable
fun RcSafeDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    val inOverlay = LocalInFloatingOverlay.current
    val host = LocalFloatingDialogHost.current
    if (!inOverlay || host == null) {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = properties,
            content = content
        )
        return
    }

    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val latestProps by rememberUpdatedState(properties)
    val latestContent by rememberUpdatedState(content)

    val entry = remember {
        FloatingDialogEntry(
            onDismissRequest = { latestDismiss() },
            properties = latestProps,
            content = { latestContent() }
        )
    }

    SideEffect {
        entry.onDismissRequest = { latestDismiss() }
        entry.properties = latestProps
        entry.content = { latestContent() }
    }

    DisposableEffect(host, entry) {
        host.add(entry)
        onDispose {
            host.remove(entry)
        }
    }
}

/**
 * Drop-in replacement for androidx.compose.material3.AlertDialog.
 * Delegates verbatim to Material 3 AlertDialog in MainActivity, and renders inside
 * FloatingDialogOverlayLayer when hosted inside the Floating Bubble window.
 */
@Composable
fun RcSafeAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    val inOverlay = LocalInFloatingOverlay.current
    val host = LocalFloatingDialogHost.current
    if (!inOverlay || host == null) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            icon = icon,
            title = title,
            text = text,
            shape = shape,
            containerColor = containerColor,
            iconContentColor = iconContentColor,
            titleContentColor = titleContentColor,
            textContentColor = textContentColor,
            tonalElevation = tonalElevation,
            properties = properties
        )
        return
    }

    RcSafeDialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth(0.95f)
                .widthIn(min = 240.dp, max = 440.dp)
                .heightIn(max = 560.dp),
            shape = shape,
            color = containerColor,
            tonalElevation = tonalElevation,
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                            icon()
                        }
                    }
                }
                if (title != null) {
                    CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                        ProvideTextStyle(MaterialTheme.typography.headlineSmall.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize)) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                title()
                            }
                        }
                    }
                }
                if (text != null) {
                    CompositionLocalProvider(LocalContentColor provides textContentColor) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                            ) {
                                text()
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        Box(modifier = Modifier.padding(end = 8.dp)) {
                            dismissButton()
                        }
                    }
                    confirmButton()
                }
            }
        }
    }
}
