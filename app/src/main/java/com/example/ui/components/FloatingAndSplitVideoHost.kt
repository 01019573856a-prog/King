package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.local.DownloadEntity
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralPrimary
import kotlin.math.roundToInt

@Composable
fun FloatingDraggableVideoOverlay(
    item: DownloadEntity,
    exoPlayer: ExoPlayer,
    isPlaying: Boolean,
    subtitleText: String?,
    onExpandFullscreen: () -> Unit,
    onEnterSplitScreen: () -> Unit,
    onEnterSystemPip: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var showControls by remember { mutableStateOf(true) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        val cardWidthDp = 232.dp
        val cardHeightDp = 144.dp
        val maxWidthPx = with(density) { (maxWidth - cardWidthDp - 12.dp).coerceAtLeast(0.dp).toPx() }
        val maxHeightPx = with(density) { (maxHeight - cardHeightDp - 76.dp).coerceAtLeast(0.dp).toPx() }

        var offsetX by remember(maxWidthPx) { mutableFloatStateOf(16f) }
        var offsetY by remember(maxHeightPx) { mutableFloatStateOf((maxHeightPx - 16f).coerceAtLeast(16f)) }

        Card(
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black),
            modifier = Modifier
                .offset {
                    IntOffset(
                        offsetX.coerceIn(0f, maxWidthPx).roundToInt(),
                        offsetY.coerceIn(0f, maxHeightPx).roundToInt(),
                    )
                }
                .size(width = cardWidthDp, height = cardHeightDp)
                .pointerInput(maxWidthPx, maxHeightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxWidthPx)
                        offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxHeightPx)
                    }
                }
                .clickable { showControls = !showControls }
                .testTag("floating_video_card"),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (!subtitleText.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(4.dp),
                    ) {
                        // Top bar: drag handle + Over Apps PiP + Split + Expand + Close
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = "سحب النافذة العائمة",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(64.dp),
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onEnterSystemPip,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("floating_pip_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = "الظهور فوق التطبيقات",
                                        tint = AmberAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onEnterSplitScreen,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("floating_split_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Splitscreen,
                                        contentDescription = "تقسيم الشاشة",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onExpandFullscreen,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("floating_expand_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Fullscreen,
                                        contentDescription = "تكبير الفيديو",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("floating_close_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "إغلاق الفيديو العائم",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }

                        // Center Play / Pause button
                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CoralPrimary.copy(alpha = 0.88f))
                                .testTag("floating_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SplitScreenVideoScaffold(
    item: DownloadEntity,
    exoPlayer: ExoPlayer,
    subtitleText: String?,
    hasActiveSubtitles: Boolean,
    onOpenSubtitles: () -> Unit,
    onSwitchToFloating: () -> Unit,
    onEnterSystemPip: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onCloseVideo: () -> Unit,
    appContent: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 700.dp

        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .background(Color.Black)
                        .statusBarsPadding(),
                ) {
                    SplitScreenControlStrip(
                        title = item.title,
                        hasActiveSubtitles = hasActiveSubtitles,
                        onOpenSubtitles = onOpenSubtitles,
                        onSwitchToFloating = onSwitchToFloating,
                        onEnterSystemPip = onEnterSystemPip,
                        onExpandFullscreen = onExpandFullscreen,
                        onCloseVideo = onCloseVideo,
                    )
                    SplitVideoSurface(
                        exoPlayer = exoPlayer,
                        subtitleText = subtitleText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
                VerticalDivider()
                appContent(
                    Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.39f)
                        .background(Color.Black)
                        .statusBarsPadding(),
                ) {
                    SplitScreenControlStrip(
                        title = item.title,
                        hasActiveSubtitles = hasActiveSubtitles,
                        onOpenSubtitles = onOpenSubtitles,
                        onSwitchToFloating = onSwitchToFloating,
                        onEnterSystemPip = onEnterSystemPip,
                        onExpandFullscreen = onExpandFullscreen,
                        onCloseVideo = onCloseVideo,
                    )
                    SplitVideoSurface(
                        exoPlayer = exoPlayer,
                        subtitleText = subtitleText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
                HorizontalDivider(color = CoralPrimary, thickness = 2.dp)
                appContent(
                    Modifier
                        .fillMaxWidth()
                        .weight(0.61f),
                )
            }
        }
    }
}

@Composable
private fun SplitVideoSurface(
    exoPlayer: ExoPlayer,
    subtitleText: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (!subtitleText.isNullOrBlank()) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 54.dp),
            ) {
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SplitScreenControlStrip(
    title: String,
    hasActiveSubtitles: Boolean,
    onOpenSubtitles: () -> Unit,
    onSwitchToFloating: () -> Unit,
    onEnterSystemPip: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onCloseVideo: () -> Unit,
) {
    Surface(
        color = Color(0xFF0F172A),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "تقسيم الشاشة • $title",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenSubtitles, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.Subtitles,
                        contentDescription = "الترجمة SRT",
                        tint = if (hasActiveSubtitles) AmberAccent else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onSwitchToFloating,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("split_to_floating_button"),
                ) {
                    Icon(
                        Icons.Rounded.BrandingWatermark,
                        contentDescription = "فيديو عائم",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onEnterSystemPip,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("split_to_pip_button"),
                ) {
                    Icon(
                        Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "الظهور فوق التطبيقات",
                        tint = AmberAccent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onExpandFullscreen,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("split_expand_button"),
                ) {
                    Icon(
                        Icons.Rounded.Fullscreen,
                        contentDescription = "ملء الشاشة",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onCloseVideo,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("split_close_button"),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "إغلاق المشغل",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
