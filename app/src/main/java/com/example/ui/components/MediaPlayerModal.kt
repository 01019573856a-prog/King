package com.example.ui.components

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.toRect
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.local.DownloadEntity
import com.example.data.local.MediaType
import com.example.service.SrtCue
import com.example.service.SrtHelper
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralPrimary
import com.example.viewmodel.VideoPlayerMode
import kotlinx.coroutines.delay

@Composable
fun ActiveMediaSessionHost(
    playingItem: DownloadEntity?,
    playerMode: VideoPlayerMode,
    isInPipMode: Boolean,
    availableSubtitles: List<DownloadEntity>,
    onChangePlayerMode: (VideoPlayerMode) -> Unit,
    onDismiss: () -> Unit,
    appContent: @Composable (Modifier) -> Unit,
) {
    if (playingItem == null) {
        appContent(Modifier.fillMaxSize())
        return
    }

    val isImage = playingItem.mediaType == MediaType.IMAGE || playingItem.mimeType.startsWith("image/")
    val isSubtitleFile = playingItem.mediaType == MediaType.SUBTITLE

    if (isImage || isSubtitleFile) {
        appContent(Modifier.fillMaxSize())
        StaticMediaViewerDialog(
            item = playingItem,
            isImage = isImage,
            onDismiss = onDismiss,
        )
        return
    }

    val context = LocalContext.current
    val mediaUri = playingItem.localUri?.toUri() ?: playingItem.mediaUrl.toUri()

    val exoPlayer = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            prepare()
            playWhenReady = true
        }
    }

    var isPlaying by remember(exoPlayer) { mutableStateOf(true) }
    var currentVideoSize by remember(exoPlayer) { mutableStateOf(VideoSize.UNKNOWN) }
    var playerBoundsRect by remember { mutableStateOf<Rect?>(null) }

    var selectedSrtUri by remember(playingItem.id) { mutableStateOf<Uri?>(null) }
    var selectedSrtName by remember(playingItem.id) { mutableStateOf<String?>(null) }
    var activeCues by remember(playingItem.id) { mutableStateOf<List<SrtCue>>(emptyList()) }
    var currentSubtitleText by remember(playingItem.id) { mutableStateOf<String?>(null) }
    var showSubtitlePicker by remember { mutableStateOf(false) }

    val srtFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { picked ->
        if (picked != null) {
            selectedSrtUri = picked
            selectedSrtName = "ملف ترجمة محلي"
            showSubtitlePicker = false
        }
    }

    LaunchedEffect(selectedSrtUri) {
        val uri = selectedSrtUri
        activeCues = if (uri != null) SrtHelper.loadSrtCues(context, uri) else emptyList()
        if (uri == null) currentSubtitleText = null
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                currentVideoSize = videoSize
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Keep Android 12+ auto-PiP and aspect ratio synchronized with playback state
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    LaunchedEffect(isPlaying, currentVideoSize, playerBoundsRect, playingItem.id) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val activity = context.findActivity()
            val canAutoPip = latestIsPlaying && playingItem.mediaType != MediaType.AUDIO
            buildPipParams(
                videoSize = currentVideoSize,
                autoEnter = canAutoPip,
                sourceRect = playerBoundsRect,
            )?.let { params ->
                runCatching { activity?.setPictureInPictureParams(params) }
            }
        }
    }

    LaunchedEffect(exoPlayer, activeCues) {
        if (activeCues.isEmpty()) {
            currentSubtitleText = null
        } else {
            while (true) {
                val cue = SrtHelper.findActiveCue(activeCues, exoPlayer.currentPosition)
                currentSubtitleText = cue?.text
                delay(150L)
            }
        }
    }

    val pipModifier = Modifier.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            playerBoundsRect = coords.boundsInWindow().toAndroidRectF().toRect()
        }
    }

    val triggerSystemPip = {
        val entered = context.enterVideoPipMode(
            videoSize = currentVideoSize,
            sourceRect = playerBoundsRect,
        )
        if (!entered) {
            onChangePlayerMode(VideoPlayerMode.FLOATING)
        }
    }

    when {
        isInPipMode -> {
            // Pure video surface for Android System Picture-in-Picture over other apps
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) view.player = exoPlayer
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                if (!currentSubtitleText.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = currentSubtitleText.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        playerMode == VideoPlayerMode.SPLIT_SCREEN -> {
            SplitScreenVideoScaffold(
                item = playingItem,
                exoPlayer = exoPlayer,
                subtitleText = currentSubtitleText,
                hasActiveSubtitles = selectedSrtUri != null,
                onOpenSubtitles = { showSubtitlePicker = true },
                onSwitchToFloating = { onChangePlayerMode(VideoPlayerMode.FLOATING) },
                onEnterSystemPip = triggerSystemPip,
                onExpandFullscreen = { onChangePlayerMode(VideoPlayerMode.FULLSCREEN) },
                onCloseVideo = onDismiss,
                appContent = appContent,
            )
        }

        playerMode == VideoPlayerMode.FLOATING -> {
            Box(modifier = Modifier.fillMaxSize()) {
                appContent(Modifier.fillMaxSize())
                FloatingDraggableVideoOverlay(
                    item = playingItem,
                    exoPlayer = exoPlayer,
                    isPlaying = isPlaying,
                    subtitleText = currentSubtitleText,
                    onExpandFullscreen = { onChangePlayerMode(VideoPlayerMode.FULLSCREEN) },
                    onEnterSplitScreen = { onChangePlayerMode(VideoPlayerMode.SPLIT_SCREEN) },
                    onEnterSystemPip = triggerSystemPip,
                    onClose = onDismiss,
                    modifier = pipModifier,
                )
            }
        }

        else -> {
            BackHandler(onBack = onDismiss)
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("player_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق المشغل",
                                tint = Color.White,
                            )
                        }

                        Text(
                            text = playingItem.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                        )

                        if (playingItem.mediaType != MediaType.AUDIO) {
                            IconButton(
                                onClick = { onChangePlayerMode(VideoPlayerMode.FLOATING) },
                                modifier = Modifier.testTag("player_floating_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BrandingWatermark,
                                    contentDescription = "تشغيل عائم أثناء التصفح",
                                    tint = Color.White,
                                )
                            }

                            IconButton(
                                onClick = { onChangePlayerMode(VideoPlayerMode.SPLIT_SCREEN) },
                                modifier = Modifier.testTag("player_split_screen_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Splitscreen,
                                    contentDescription = "تقسيم الشاشة",
                                    tint = Color.White,
                                )
                            }

                            IconButton(
                                onClick = triggerSystemPip,
                                modifier = Modifier.testTag("player_pip_over_apps_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = "الظهور فوق التطبيقات",
                                    tint = AmberAccent,
                                )
                            }

                            IconButton(
                                onClick = { showSubtitlePicker = true },
                                modifier = Modifier.testTag("player_subtitle_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Subtitles,
                                    contentDescription = "اختيار ترجمة SRT",
                                    tint = if (selectedSrtUri != null) AmberAccent else Color.White,
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = playingItem.mimeType
                                    putExtra(Intent.EXTRA_STREAM, mediaUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "مشاركة الملف"))
                            },
                            modifier = Modifier.testTag("player_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "مشاركة الملف",
                                tint = Color.White,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(pipModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playingItem.mediaType == MediaType.AUDIO) {
                            Box(
                                modifier = Modifier
                                    .size(160.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        shape = MaterialTheme.shapes.extraLarge,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(72.dp),
                                )
                            }
                        }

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

                        val cueText = currentSubtitleText
                        if (!cueText.isNullOrBlank()) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 24.dp, vertical = 92.dp),
                            ) {
                                Text(
                                    text = cueText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubtitlePicker) {
        AlertDialog(
            onDismissRequest = { showSubtitlePicker = false },
            title = { Text("ترجمة SRT للفيديو") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!selectedSrtName.isNullOrBlank()) {
                        Text(
                            text = "النشطة حالياً: $selectedSrtName (${activeCues.size} سطر)",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralPrimary,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            srtFilePicker.launch(
                                arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/octet-stream", "*/*"),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("اختيار ملف SRT من الجهاز")
                    }

                    if (availableSubtitles.isNotEmpty()) {
                        Text(
                            text = "ترجمات SRT في مكتبتك:",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.height((availableSubtitles.size * 56).coerceAtMost(220).dp),
                        ) {
                            items(availableSubtitles, key = { it.id }) { sub ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedSrtUri = sub.localUri?.toUri()
                                            selectedSrtName = sub.title
                                            showSubtitlePicker = false
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = AmberAccent)
                                        Text(
                                            text = sub.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedSrtUri != null) {
                        TextButton(
                            onClick = {
                                selectedSrtUri = null
                                selectedSrtName = null
                                showSubtitlePicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.SubtitlesOff, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("إيقاف الترجمة")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitlePicker = false }) {
                    Text("إغلاق")
                }
            },
        )
    }
}

@Composable
private fun StaticMediaViewerDialog(
    item: DownloadEntity,
    isImage: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val mediaUri = item.localUri?.toUri() ?: item.mediaUrl.toUri()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("player_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = item.mimeType
                                putExtra(Intent.EXTRA_STREAM, mediaUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "مشاركة الملف"))
                        },
                        modifier = Modifier.testTag("player_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "مشاركة الملف", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isImage) {
                        AsyncImage(
                            model = mediaUri,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        SrtReaderView(uri = mediaUri)
                    }
                }
            }
        }
    }
}

@Composable
private fun SrtReaderView(uri: Uri) {
    val context = LocalContext.current
    var cues by remember(uri) { mutableStateOf<List<SrtCue>>(emptyList()) }
    var loaded by remember(uri) { mutableStateOf(false) }

    LaunchedEffect(uri) {
        cues = SrtHelper.loadSrtCues(context, uri)
        loaded = true
    }

    if (loaded && cues.isEmpty()) {
        Text(
            text = "تعذر قراءة محتوى ملف الترجمة أو الملف فارغ",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f),
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(cues, key = { "${it.index}_${it.startMs}" }) { cue ->
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "#${cue.index}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CoralPrimary,
                            )
                            Text(
                                text = "${SrtHelper.formatTimestamp(cue.startMs)} → ${SrtHelper.formatTimestamp(cue.endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAccent,
                            )
                        }
                        Text(
                            text = cue.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
