package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.MediaType
import com.example.network.AnalysisUiState
import com.example.network.MediaStreamOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkAnalysisSheet(
    state: AnalysisUiState,
    onDismiss: () -> Unit,
    onDownloadStream: (MediaStreamOption, String, String?, String, Boolean) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onWatchFloating: ((MediaStreamOption, String, String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state) {
                is AnalysisUiState.Idle -> Unit
                is AnalysisUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "جارٍ فحص الرابط واستخراج الصيغ المتاحة...",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = state.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                is AnalysisUiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "خطأ في التحليل",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "تعذر الاستخراج التلقائي",
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { onOpenInBrowser(state.url) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_error_in_browser_button"),
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("فتح في المتصفح الذكي لاكتشاف الفيديو")
                        }
                    }
                }
                is AnalysisUiState.Success -> {
                    val result = state.result
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!result.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = result.thumbnailUrl,
                                contentDescription = result.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = result.platformName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Text(
                                text = result.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (result.streams.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "هذه الصفحة تعتمد على التحميل التفاعلي أو البث المحمي",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "افتح الرابط في المتصفح الذكي وشغّل الفيديو ليلتقطه مستكشف الوسائط تلقائياً إن كان متاحاً للتحميل.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { onOpenInBrowser(result.sourceUrl) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_in_smart_browser_button"),
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("فتح في المتصفح الذكي")
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "الصيغ والجودات المتاحة (${result.streams.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((result.streams.size * 76).coerceAtMost(320).dp),
                        ) {
                            items(result.streams, key = { it.id }) { stream ->
                                StreamOptionRow(
                                    stream = stream,
                                    onDownloadClick = { audioOnly ->
                                        onDownloadStream(
                                            stream,
                                            result.sourceUrl,
                                            result.thumbnailUrl,
                                            result.platformName,
                                            audioOnly,
                                        )
                                    },
                                    onPlayFloatingClick = onWatchFloating?.let { callback ->
                                        {
                                            callback(stream, result.sourceUrl, result.platformName)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun StreamOptionRow(
    stream: MediaStreamOption,
    onDownloadClick: (audioOnly: Boolean) -> Unit,
    onPlayFloatingClick: (() -> Unit)? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val icon = when (stream.mediaType) {
                MediaType.AUDIO -> Icons.Rounded.AudioFile
                MediaType.IMAGE -> Icons.Rounded.Image
                MediaType.SUBTITLE -> Icons.Rounded.Subtitles
                else -> Icons.Rounded.VideoFile
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stream.qualityLabel,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatBytes(stream.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (stream.mediaType == MediaType.VIDEO && onPlayFloatingClick != null) {
                IconButton(
                    onClick = onPlayFloatingClick,
                    modifier = Modifier.testTag("play_floating_btn_${stream.qualityLabel}"),
                ) {
                    Icon(
                        Icons.Rounded.BrandingWatermark,
                        contentDescription = "تشغيل عائم",
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            if (stream.mediaType == MediaType.VIDEO) {
                OutlinedButton(
                    onClick = { onDownloadClick(true) },
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("download_audio_btn_${stream.qualityLabel}"),
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                ) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = "تحميل كصوت",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("صوت", style = MaterialTheme.typography.labelMedium)
                }
            }

            Button(
                onClick = { onDownloadClick(false) },
                modifier = Modifier
                    .height(44.dp)
                    .testTag("download_stream_btn_${stream.qualityLabel}"),
            ) {
                Icon(
                    Icons.Rounded.Download,
                    contentDescription = "تحميل",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("تحميل", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
